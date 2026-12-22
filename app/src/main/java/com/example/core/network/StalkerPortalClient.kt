package com.example.core.network

import com.example.core.common.UrlValidator
import com.example.domain.model.ContentType
import com.example.domain.model.ParsedChannel
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder

/**
 * Compatible Stalker / Ministra (MAC Address) IPTV portal client.
 * Performs handshake, fetches Live TV genres/channels and optional VOD catalog,
 * and resolves dynamic `create_link` URLs right before playback.
 */
class StalkerPortalClient(private val client: OkHttpClient) {

    data class ChannelParseResult(
        val channels: List<ParsedChannel>,
        val resolvedEndpoint: String,
    )

    companion object {
        const val STALKER_USER_AGENT =
            "Mozilla/5.0 (QtEmbedded; U; Linux; C) AppleWebKit/533.3 (KHTML, like Gecko) MAG200 stbapp ver: 2 rev: 250 Safari/533.3"
        const val CMD_SCHEME_PREFIX = "stalker_cmd://"
        const val VOD_CMD_PREFIX = "stalker_vod://"

        private val MAC_REGEX = Regex("^[0-9A-F]{2}(:[0-9A-F]{2}){5}$")
        private val CMD_PREFIX_REGEX = Regex("^(ffrt\\d*|ffmpeg|auto|custom)\\s+", RegexOption.IGNORE_CASE)

        fun normalizeMac(raw: String): String {
            val hex = raw.trim().uppercase().replace(Regex("[^0-9A-F]"), "")
            if (hex.length != 12) return raw.trim().uppercase()
            return hex.chunked(2).joinToString(":")
        }

        fun isValidMac(raw: String): Boolean = MAC_REGEX.matches(normalizeMac(raw))

        fun cleanCmdUrl(rawCmd: String): String {
            return rawCmd.trim().replace(CMD_PREFIX_REGEX, "").trim()
        }

        fun needsDynamicLink(streamUrl: String): Boolean {
            return streamUrl.startsWith(CMD_SCHEME_PREFIX) ||
                streamUrl.startsWith(VOD_CMD_PREFIX) ||
                streamUrl.contains("://localhost/") ||
                streamUrl.contains("://127.0.0.1/")
        }

        /**
         * Builds ordered candidate API endpoints for a user-supplied Stalker/Ministra portal URL.
         */
        fun buildCandidateEndpoints(portalUrl: String): List<String> {
            val clean = portalUrl.trim().trimEnd('/')
            val lower = clean.lowercase()
            if (lower.endsWith("portal.php") || lower.endsWith("load.php")) {
                return listOf(clean)
            }
            val withoutC = clean
                .removeSuffix("/c")
                .removeSuffix("/C")
                .trimEnd('/')
            val hostRoot = clean.toHttpUrlOrNull()?.let { "${it.scheme}://${it.host}${if (it.port != 80 && it.port != 443) ":${it.port}" else ""}" }
            val candidates = linkedSetOf(
                "$withoutC/portal.php",
                "$withoutC/server/load.php",
                "$withoutC/stalker_portal/server/load.php",
            )
            if (hostRoot != null) {
                candidates.add("$hostRoot/portal.php")
                candidates.add("$hostRoot/server/load.php")
                candidates.add("$hostRoot/stalker_portal/server/load.php")
            }
            return candidates.toList()
        }
    }

    fun fetchAllChannels(
        portalUrl: String,
        macAddress: String,
        onProgress: ((String) -> Unit)? = null,
    ): ChannelParseResult {
        val normalizedMac = normalizeMac(macAddress)
        require(UrlValidator.isValidHttpUrl(portalUrl)) { "Invalid portal URL" }
        require(isValidMac(normalizedMac)) { "Invalid MAC address (expected 00:1A:79:XX:XX:XX)" }

        onProgress?.invoke("Connecting to MAC portal…")
        val (endpoint, token) = performHandshake(portalUrl, normalizedMac)
        val combined = ArrayList<ParsedChannel>()
        var nextNumber = 1

        // 1. Live TV Genres
        onProgress?.invoke("Loading live categories…")
        val genres = runCatching {
            val json = executeGet(endpoint, normalizedMac, token, mapOf("type" to "itv", "action" to "get_genres"))
            parseGenres(json)
        }.getOrDefault(emptyMap())

        // 2. Live TV Channels
        onProgress?.invoke("Loading live channels…")
        val liveJson = executeGet(
            endpoint = endpoint,
            mac = normalizedMac,
            token = token,
            params = mapOf("type" to "itv", "action" to "get_all_channels"),
        )
        val liveChannels = parseLiveChannels(liveJson, genres, nextNumber)
        combined.addAll(liveChannels)
        nextNumber += liveChannels.size

        // 3. Optional VOD catalog (first 2 pages so huge portals stay responsive & low-RAM safe)
        runCatching {
            onProgress?.invoke("Loading VOD catalog…")
            val vodCatsJson = executeGet(endpoint, normalizedMac, token, mapOf("type" to "vod", "action" to "get_categories"))
            val vodCats = parseGenres(vodCatsJson)
            for (page in 1..2) {
                val vodJson = executeGet(
                    endpoint = endpoint,
                    mac = normalizedMac,
                    token = token,
                    params = mapOf(
                        "type" to "vod",
                        "action" to "get_ordered_list",
                        "movie_id" to "0",
                        "season_id" to "0",
                        "episode_id" to "0",
                        "p" to page.toString(),
                        "sortby" to "added",
                    ),
                )
                val parsedVod = parseVodItems(vodJson, vodCats, nextNumber)
                if (parsedVod.isEmpty()) break
                combined.addAll(parsedVod)
                nextNumber += parsedVod.size
            }
        }

        if (combined.isEmpty()) {
            throw IOException("Portal authenticated, but returned 0 channels")
        }
        return ChannelParseResult(channels = combined, resolvedEndpoint = endpoint)
    }

    /**
     * Resolves a dynamic Stalker `cmd` into a fresh playable HTTP(S) stream URL via `create_link`.
     */
    fun resolveStreamLink(
        portalUrl: String,
        macAddress: String,
        rawStreamUrl: String,
        contentType: ContentType,
    ): String {
        val normalizedMac = normalizeMac(macAddress)
        if (!needsDynamicLink(rawStreamUrl)) return rawStreamUrl

        val rawCmd = rawStreamUrl
            .removePrefix(CMD_SCHEME_PREFIX)
            .removePrefix(VOD_CMD_PREFIX)
            .trim()
        val type = if (rawStreamUrl.startsWith(VOD_CMD_PREFIX) || contentType == ContentType.VOD) "vod" else "itv"
        val (endpoint, token) = performHandshake(portalUrl, normalizedMac)
        val responseJson = executeGet(
            endpoint = endpoint,
            mac = normalizedMac,
            token = token,
            params = mapOf(
                "type" to type,
                "action" to "create_link",
                "cmd" to rawCmd,
                "series" to "",
                "forced_storage" to "0",
                "disable_ad" to "0",
            ),
        )
        val resolved = parseCreateLinkUrl(responseJson)
        if (resolved.isBlank() || !UrlValidator.isValidHttpUrl(resolved)) {
            throw IOException("Portal did not return a playable stream URL")
        }
        return resolved
    }

    fun parseToken(jsonBody: String): String {
        val js = extractJsObject(jsonBody) ?: return ""
        return js.optString("token", "").trim()
    }

    fun parseGenres(jsonBody: String): Map<String, String> {
        val map = mutableMapOf<String, String>()
        val arr = extractJsArray(jsonBody) ?: return map
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val id = obj.optString("id", "").trim()
            val title = obj.optString("title", "").trim().ifBlank { obj.optString("alias", "").trim() }
            if (id.isNotEmpty() && title.isNotEmpty() && id != "*") {
                map[id] = title
            }
        }
        return map
    }

    fun parseLiveChannels(
        jsonBody: String,
        genres: Map<String, String>,
        startNumber: Int = 1,
    ): List<ParsedChannel> {
        val list = ArrayList<ParsedChannel>()
        val arr = extractJsArray(jsonBody) ?: return list
        var num = startNumber
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val rawCmd = obj.optString("cmd", "").trim()
            if (rawCmd.isBlank()) continue
            val id = obj.optString("id", "").trim()
            val name = obj.optString("name", "").trim().ifBlank { "Channel ${id.ifBlank { num.toString() }}" }
            val genreId = obj.optString("tv_genre_id", "").trim()
            val group = genres[genreId].orEmpty().ifBlank { "Live TV" }
            val logo = obj.optString("logo", "").trim().let { if (UrlValidator.isValidHttpUrl(it)) it else "" }
            val xmltvId = obj.optString("xmltv_id", "").trim().ifBlank { obj.optString("epg_id", "").trim() }
            val chNum = obj.optString("number", "").toIntOrNull() ?: num

            val cleaned = cleanCmdUrl(rawCmd)
            val streamUrl = if (UrlValidator.isValidHttpUrl(cleaned) && !needsDynamicLink(cleaned)) {
                cleaned
            } else {
                "$CMD_SCHEME_PREFIX$rawCmd"
            }

            list.add(
                ParsedChannel(
                    channelNumber = chNum,
                    name = name,
                    groupTitle = group,
                    contentType = ContentType.LIVE,
                    streamUrl = streamUrl,
                    logoUrl = logo,
                    tvgId = xmltvId,
                    tvgName = name,
                    userAgent = STALKER_USER_AGENT,
                ),
            )
            num++
        }
        return list
    }

    fun parseVodItems(
        jsonBody: String,
        categories: Map<String, String>,
        startNumber: Int = 1,
    ): List<ParsedChannel> {
        val list = ArrayList<ParsedChannel>()
        val arr = extractJsArray(jsonBody) ?: return list
        var num = startNumber
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val rawCmd = obj.optString("cmd", "").trim()
            if (rawCmd.isBlank()) continue
            val name = obj.optString("name", "").trim().ifBlank { obj.optString("o_name", "").trim() }
            if (name.isBlank()) continue
            val catId = obj.optString("category_id", "").trim()
            val group = categories[catId].orEmpty().ifBlank { "VOD" }
            val poster = obj.optString("screenshot_uri", "").trim().let { if (UrlValidator.isValidHttpUrl(it)) it else "" }
            val cleaned = cleanCmdUrl(rawCmd)
            val streamUrl = if (UrlValidator.isValidHttpUrl(cleaned) && !needsDynamicLink(cleaned)) {
                cleaned
            } else {
                "$VOD_CMD_PREFIX$rawCmd"
            }
            list.add(
                ParsedChannel(
                    channelNumber = num++,
                    name = name,
                    groupTitle = group,
                    contentType = ContentType.VOD,
                    streamUrl = streamUrl,
                    logoUrl = poster,
                    tvgName = name,
                    userAgent = STALKER_USER_AGENT,
                ),
            )
        }
        return list
    }

    fun parseCreateLinkUrl(jsonBody: String): String {
        val js = extractJsObject(jsonBody) ?: return ""
        return cleanCmdUrl(js.optString("cmd", ""))
    }

    private fun performHandshake(portalUrl: String, mac: String): Pair<String, String> {
        val candidates = buildCandidateEndpoints(portalUrl)
        var lastError: Throwable? = null
        for (endpoint in candidates) {
            try {
                val json = executeGet(
                    endpoint = endpoint,
                    mac = mac,
                    token = null,
                    params = mapOf(
                        "type" to "stb",
                        "action" to "handshake",
                        "token" to "",
                    ),
                )
                val token = parseToken(json)
                if (token.isNotBlank()) {
                    return endpoint to token
                }
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw IOException(lastError?.message ?: "MAC portal handshake failed. Verify portal URL and MAC address.")
    }

    private fun executeGet(
        endpoint: String,
        mac: String,
        token: String?,
        params: Map<String, String>,
    ): String {
        val urlBuilder = endpoint.toHttpUrlOrNull()?.newBuilder()
            ?: throw IllegalArgumentException("Malformed Stalker portal URL")
        params.forEach { (k, v) -> urlBuilder.addQueryParameter(k, v) }
        urlBuilder.addQueryParameter("JsHttpRequest", "1-xml")

        val encodedMac = URLEncoder.encode(mac, "UTF-8")
        val reqBuilder = Request.Builder()
            .url(urlBuilder.build())
            .header("User-Agent", STALKER_USER_AGENT)
            .header("X-User-Agent", "Model: MAG250; Link: WiFi")
            .header("Cookie", "mac=$encodedMac; stb_lang=en; timezone=GMT")
            .header("Accept", "*/*")
        if (!token.isNullOrBlank()) {
            reqBuilder.header("Authorization", "Bearer $token")
        }

        client.newCall(reqBuilder.build()).execute().use { res ->
            if (!res.isSuccessful) {
                throw IOException("HTTP ${res.code} from MAC portal")
            }
            return res.body?.string().orEmpty()
        }
    }

    private fun extractJsObject(jsonBody: String): JSONObject? {
        val trimmed = jsonBody.trim()
        if (!trimmed.startsWith("{")) return null
        val root = JSONObject(trimmed)
        return root.optJSONObject("js")
    }

    private fun extractJsArray(jsonBody: String): JSONArray? {
        val trimmed = jsonBody.trim()
        if (!trimmed.startsWith("{")) return null
        val root = JSONObject(trimmed)
        val direct = root.optJSONArray("js")
        if (direct != null) return direct
        val jsObj = root.optJSONObject("js") ?: return null
        return jsObj.optJSONArray("data")
    }
}
