package com.example.core.network

import com.example.domain.model.ContentType
import com.example.domain.model.DrmScheme
import com.example.domain.model.ParsedChannel
import org.json.JSONObject
import java.io.BufferedReader
import java.io.Reader
import java.io.StringReader
import java.util.Locale

/**
 * Memory-efficient streaming parser for M3U / M3U8 playlists.
 * Supports EXTINF attributes, EXTGRP, EXTVLCOPT, and KODIPROP DRM metadata.
 * Skips malformed entries safely and deduplicates channels by stream URL.
 */
object M3uParser {
    private val ATTR_REGEX = Regex("""([a-zA-Z0-9_-]+)="([^"]*)"""")

    fun parse(content: String): List<ParsedChannel> = parseReader(StringReader(content))

    fun parseReader(reader: Reader): List<ParsedChannel> {
        val result = ArrayList<ParsedChannel>()
        val seenUrls = HashSet<String>()
        val buffered = if (reader is BufferedReader) reader else BufferedReader(reader, 16 * 1024)

        var pendingName = ""
        var pendingGroup = ""
        var pendingLogo = ""
        var pendingTvgId = ""
        var pendingTvgName = ""
        var pendingUserAgent = ""
        var pendingReferrer = ""
        var pendingDrmScheme = DrmScheme.NONE
        var pendingDrmLicense = ""
        var pendingDrmHeaders = mutableMapOf<String, String>()
        var channelNumber = 1
        var isFirstLine = true

        buffered.forEachLine { rawLine ->
            var line = rawLine.trim()
            if (isFirstLine) {
                isFirstLine = false
                if (line.startsWith("\uFEFF")) {
                    line = line.removePrefix("\uFEFF").trim()
                }
            }
            if (line.isEmpty()) return@forEachLine

            when {
                line.startsWith("#EXTM3U", ignoreCase = true) -> {
                    // Header line — ignored safely
                }
                line.startsWith("#EXTINF:", ignoreCase = true) -> {
                    val attrs = mutableMapOf<String, String>()
                    ATTR_REGEX.findAll(line).forEach { match ->
                        attrs[match.groupValues[1].lowercase(Locale.ROOT)] = match.groupValues[2].trim()
                    }
                    pendingTvgId = attrs["tvg-id"].orEmpty()
                    pendingTvgName = attrs["tvg-name"].orEmpty()
                    pendingLogo = attrs["tvg-logo"].orEmpty()
                    if (pendingGroup.isEmpty()) {
                        pendingGroup = attrs["group-title"].orEmpty()
                    }
                    pendingName = extractChannelTitle(line).ifBlank { pendingTvgName }
                }
                line.startsWith("#EXTGRP:", ignoreCase = true) -> {
                    val grp = line.substringAfter(":").trim()
                    if (grp.isNotEmpty()) pendingGroup = grp
                }
                line.startsWith("#EXTVLCOPT:", ignoreCase = true) -> {
                    val opt = line.substringAfter(":").trim()
                    when {
                        opt.startsWith("http-user-agent=", ignoreCase = true) -> {
                            pendingUserAgent = opt.substringAfter("=").trim()
                        }
                        opt.startsWith("http-referrer=", ignoreCase = true) -> {
                            pendingReferrer = opt.substringAfter("=").trim()
                        }
                    }
                }
                line.startsWith("#KODIPROP:", ignoreCase = true) -> {
                    val prop = line.substringAfter(":").trim()
                    when {
                        prop.startsWith("inputstream.adaptive.license_type=", ignoreCase = true) -> {
                            val type = prop.substringAfter("=").trim().lowercase(Locale.ROOT)
                            pendingDrmScheme = when {
                                type.contains("widevine") -> DrmScheme.WIDEVINE
                                type.contains("clearkey") -> DrmScheme.CLEARKEY
                                else -> DrmScheme.NONE
                            }
                        }
                        prop.startsWith("inputstream.adaptive.license_key=", ignoreCase = true) -> {
                            val rawKey = prop.substringAfter("=").trim()
                            if (rawKey.startsWith("http://", ignoreCase = true) ||
                                rawKey.startsWith("https://", ignoreCase = true)
                            ) {
                                // Standard authorized license server URL (optionally followed by |Header=Val)
                                val parts = rawKey.split("|", limit = 2)
                                pendingDrmLicense = parts[0].trim()
                                if (parts.size == 2) {
                                    parseHeaderString(parts[1], pendingDrmHeaders)
                                }
                            } else if (rawKey.isNotEmpty()) {
                                pendingDrmLicense = rawKey
                            }
                        }
                    }
                }
                line.startsWith("#") -> {
                    // Other comment or directive
                }
                else -> {
                    val streamUrl = line
                    if (isSupportedStreamUrl(streamUrl) && seenUrls.add(streamUrl)) {
                        val finalName = pendingName.ifBlank { deriveNameFromUrl(streamUrl) }
                        val contentType = detectContentType(streamUrl, pendingGroup)
                        result.add(
                            ParsedChannel(
                                channelNumber = channelNumber++,
                                name = finalName,
                                groupTitle = pendingGroup.ifBlank { "General" },
                                contentType = contentType,
                                streamUrl = streamUrl,
                                logoUrl = pendingLogo,
                                tvgId = pendingTvgId,
                                tvgName = pendingTvgName,
                                userAgent = pendingUserAgent,
                                referrer = pendingReferrer,
                                drmScheme = pendingDrmScheme,
                                drmLicenseUrl = pendingDrmLicense,
                                drmHeaders = pendingDrmHeaders.toMap(),
                            ),
                        )
                    }
                    // Reset per-entry state
                    pendingName = ""
                    pendingGroup = ""
                    pendingLogo = ""
                    pendingTvgId = ""
                    pendingTvgName = ""
                    pendingUserAgent = ""
                    pendingReferrer = ""
                    pendingDrmScheme = DrmScheme.NONE
                    pendingDrmLicense = ""
                    pendingDrmHeaders = mutableMapOf()
                }
            }
        }
        return result
    }

    fun exportToM3u(channels: List<ParsedChannel>): String {
        val sb = StringBuilder("#EXTM3U\n")
        for (ch in channels) {
            sb.append("#EXTINF:-1")
            if (ch.tvgId.isNotBlank()) sb.append(""" tvg-id="${sanitizeAttr(ch.tvgId)}"""")
            if (ch.tvgName.isNotBlank()) sb.append(""" tvg-name="${sanitizeAttr(ch.tvgName)}"""")
            if (ch.logoUrl.isNotBlank()) sb.append(""" tvg-logo="${sanitizeAttr(ch.logoUrl)}"""")
            if (ch.groupTitle.isNotBlank()) sb.append(""" group-title="${sanitizeAttr(ch.groupTitle)}"""")
            sb.append(',').append(ch.name.replace('\n', ' ')).append('\n')
            if (ch.userAgent.isNotBlank()) sb.append("#EXTVLCOPT:http-user-agent=").append(ch.userAgent).append('\n')
            if (ch.referrer.isNotBlank()) sb.append("#EXTVLCOPT:http-referrer=").append(ch.referrer).append('\n')
            sb.append(ch.streamUrl).append('\n')
        }
        return sb.toString()
    }

    private fun extractChannelTitle(extInfLine: String): String {
        var inQuotes = false
        var lastCommaIndex = -1
        for (i in extInfLine.indices) {
            val c = extInfLine[i]
            if (c == '"') inQuotes = !inQuotes
            else if (c == ',' && !inQuotes) lastCommaIndex = i
        }
        return if (lastCommaIndex >= 0 && lastCommaIndex < extInfLine.lastIndex) {
            extInfLine.substring(lastCommaIndex + 1).trim()
        } else {
            ""
        }
    }

    private fun isSupportedStreamUrl(url: String): Boolean {
        val lower = url.lowercase(Locale.ROOT)
        return lower.startsWith("http://") ||
            lower.startsWith("https://") ||
            lower.startsWith("rtsp://") ||
            lower.startsWith("rtmp://") ||
            lower.startsWith("udp://") ||
            lower.startsWith("content://")
    }

    private fun detectContentType(url: String, group: String): ContentType {
        val lowerUrl = url.lowercase(Locale.ROOT)
        val lowerGroup = group.lowercase(Locale.ROOT)
        return when {
            lowerUrl.contains("/series/") || lowerGroup.contains("series") || lowerGroup.contains("زنجیرە") -> ContentType.SERIES
            lowerUrl.contains("/movie/") || lowerGroup.contains("movie") || lowerGroup.contains("vod") || lowerGroup.contains("فیلم") -> ContentType.VOD
            else -> ContentType.LIVE
        }
    }

    private fun deriveNameFromUrl(url: String): String {
        val segment = url.substringAfterLast('/').substringBefore('?').trim()
        return segment.ifBlank { "Channel" }
    }

    private fun parseHeaderString(raw: String, target: MutableMap<String, String>) {
        raw.split('&').forEach { pair ->
            val idx = pair.indexOf('=')
            if (idx > 0 && idx < pair.lastIndex) {
                target[pair.substring(0, idx).trim()] = pair.substring(idx + 1).trim()
            }
        }
    }

    private fun sanitizeAttr(value: String): String = value.replace("\"", "").replace("\n", " ").trim()

    fun encodeHeadersToJson(headers: Map<String, String>): String {
        if (headers.isEmpty()) return ""
        val obj = JSONObject()
        headers.forEach { (k, v) -> obj.put(k, v) }
        return obj.toString()
    }

    fun decodeHeadersFromJson(json: String): Map<String, String> {
        if (json.isBlank()) return emptyMap()
        return try {
            val obj = JSONObject(json)
            val map = mutableMapOf<String, String>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                map[k] = obj.optString(k, "")
            }
            map
        } catch (_: Exception) {
            emptyMap()
        }
    }
}
