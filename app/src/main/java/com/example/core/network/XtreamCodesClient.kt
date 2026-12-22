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

/**
 * Compatible Xtream Codes API client (player_api.php).
 * Authenticates and fetches Live TV, VOD, and Series catalogs safely without logging secrets.
 */
class XtreamCodesClient(private val client: OkHttpClient) {

    data class AuthResult(
        val authenticated: Boolean,
        val status: String,
        val serverMessage: String = "",
    )

    fun parseAuthResponse(jsonBody: String): AuthResult {
        val root = JSONObject(jsonBody)
        val userInfo = root.optJSONObject("user_info")
            ?: return AuthResult(false, "invalid_response", "Missing user_info object")
        val auth = userInfo.optInt("auth", 0)
        val status = userInfo.optString("status", "Unknown")
        val message = userInfo.optString("message", "")
        return AuthResult(authenticated = auth == 1, status = status, serverMessage = message)
    }

    fun fetchAllChannels(
        serverUrl: String,
        username: String,
        password: String,
        onProgress: ((String) -> Unit)? = null,
    ): List<ParsedChannel> {
        val base = UrlValidator.normalizeServerUrl(serverUrl)
        if (!UrlValidator.isValidHttpUrl(base)) {
            throw IllegalArgumentException("Invalid server URL")
        }

        // 1. Authenticate
        onProgress?.invoke("Authenticating…")
        val authJson = executeApi(base, username, password, action = null)
        val authResult = parseAuthResponse(authJson)
        if (!authResult.authenticated) {
            throw IOException("Authentication failed (${authResult.status})")
        }

        val combined = ArrayList<ParsedChannel>()
        var nextNum = 1

        // 2. Live categories & streams
        onProgress?.invoke("Loading live categories…")
        val liveCategories = runCatching {
            parseCategoryMap(executeApi(base, username, password, "get_live_categories"))
        }.getOrDefault(emptyMap())

        onProgress?.invoke("Loading live channels…")
        val liveJson = executeApi(base, username, password, "get_live_streams")
        val liveParsed = parseStreamsArray(
            json = liveJson,
            base = base,
            username = username,
            password = password,
            categories = liveCategories,
            contentType = ContentType.LIVE,
            startNumber = nextNum,
        )
        combined.addAll(liveParsed)
        nextNum += liveParsed.size

        // 3. VOD categories & streams (optional if supported by provider)
        runCatching {
            onProgress?.invoke("Loading movies…")
            val vodCats = parseCategoryMap(executeApi(base, username, password, "get_vod_categories"))
            val vodJson = executeApi(base, username, password, "get_vod_streams")
            val vodParsed = parseStreamsArray(
                json = vodJson,
                base = base,
                username = username,
                password = password,
                categories = vodCats,
                contentType = ContentType.VOD,
                startNumber = nextNum,
            )
            combined.addAll(vodParsed)
            nextNum += vodParsed.size
        }

        // 4. Series categories & entries (optional if supported by provider)
        runCatching {
            onProgress?.invoke("Loading series…")
            val seriesCats = parseCategoryMap(executeApi(base, username, password, "get_series_categories"))
            val seriesJson = executeApi(base, username, password, "get_series")
            val seriesParsed = parseSeriesArray(
                json = seriesJson,
                base = base,
                username = username,
                password = password,
                categories = seriesCats,
                startNumber = nextNum,
            )
            combined.addAll(seriesParsed)
        }

        return combined
    }

    fun parseCategoryMap(json: String): Map<String, String> {
        val map = mutableMapOf<String, String>()
        val trimmed = json.trim()
        if (!trimmed.startsWith("[")) return map
        val arr = JSONArray(trimmed)
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val id = obj.optString("category_id", "").trim()
            val name = obj.optString("category_name", "").trim()
            if (id.isNotEmpty() && name.isNotEmpty()) map[id] = name
        }
        return map
    }

    fun parseStreamsArray(
        json: String,
        base: String,
        username: String,
        password: String,
        categories: Map<String, String>,
        contentType: ContentType,
        startNumber: Int = 1,
    ): List<ParsedChannel> {
        val list = ArrayList<ParsedChannel>()
        val trimmed = json.trim()
        if (!trimmed.startsWith("[")) return list
        val arr = JSONArray(trimmed)
        var num = startNumber
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val streamId = obj.optString("stream_id", "").ifBlank { obj.optInt("stream_id", -1).toString() }
            if (streamId.isBlank() || streamId == "-1") continue
            val name = obj.optString("name", "").trim().ifBlank { "Channel $streamId" }
            val catId = obj.optString("category_id", "").trim()
            val group = categories[catId].orEmpty().ifBlank {
                if (contentType == ContentType.VOD) "VOD" else "Live"
            }
            val logo = obj.optString("stream_icon", "").trim()
            val epgId = obj.optString("epg_channel_id", "").trim()
            val ext = obj.optString("container_extension", "").trim().ifBlank {
                if (contentType == ContentType.VOD) "mp4" else "ts"
            }

            val streamUrl = when (contentType) {
                ContentType.LIVE -> "$base/live/$username/$password/$streamId.m3u8"
                ContentType.VOD -> "$base/movie/$username/$password/$streamId.$ext"
                ContentType.SERIES -> "$base/series/$username/$password/$streamId.$ext"
            }
            list.add(
                ParsedChannel(
                    channelNumber = num++,
                    name = name,
                    groupTitle = group,
                    contentType = contentType,
                    streamUrl = streamUrl,
                    logoUrl = logo,
                    tvgId = epgId,
                    tvgName = name,
                ),
            )
        }
        return list
    }

    fun parseSeriesArray(
        json: String,
        base: String,
        username: String,
        password: String,
        categories: Map<String, String>,
        startNumber: Int = 1,
    ): List<ParsedChannel> {
        val list = ArrayList<ParsedChannel>()
        val trimmed = json.trim()
        if (!trimmed.startsWith("[")) return list
        val arr = JSONArray(trimmed)
        var num = startNumber
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val seriesId = obj.optString("series_id", "").ifBlank { obj.optInt("series_id", -1).toString() }
            if (seriesId.isBlank() || seriesId == "-1") continue
            val name = obj.optString("name", "").trim().ifBlank { "Series $seriesId" }
            val catId = obj.optString("category_id", "").trim()
            val group = categories[catId].orEmpty().ifBlank { "Series" }
            val cover = obj.optString("cover", "").trim()
            // Store API reference URL cleanly (playback requires selecting episode from series API on compatible servers)
            val url = "$base/player_api.php?action=get_series_info&series_id=$seriesId"
            list.add(
                ParsedChannel(
                    channelNumber = num++,
                    name = name,
                    groupTitle = group,
                    contentType = ContentType.SERIES,
                    streamUrl = url,
                    logoUrl = cover,
                    tvgName = name,
                ),
            )
        }
        return list
    }

    private fun executeApi(base: String, username: String, password: String, action: String?): String {
        val httpUrl = "$base/player_api.php".toHttpUrlOrNull()
            ?.newBuilder()
            ?.addQueryParameter("username", username)
            ?.addQueryParameter("password", password)
            ?.apply { if (action != null) addQueryParameter("action", action) }
            ?.build()
            ?: throw IllegalArgumentException("Malformed Xtream server URL")

        val request = Request.Builder().url(httpUrl).get().build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code} from Xtream server")
            }
            return response.body?.string().orEmpty()
        }
    }
}
