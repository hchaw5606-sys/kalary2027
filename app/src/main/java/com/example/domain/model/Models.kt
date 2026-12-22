package com.example.domain.model

enum class SourceType(val key: String) {
    M3U_URL("M3U_URL"),
    M3U_FILE("M3U_FILE"),
    XTREAM("XTREAM");

    companion object {
        fun fromKey(key: String): SourceType = entries.firstOrNull { it.key == key } ?: M3U_URL
    }
}

enum class ContentType(val key: String) {
    LIVE("LIVE"),
    VOD("VOD"),
    SERIES("SERIES");

    companion object {
        fun fromKey(key: String): ContentType = entries.firstOrNull { it.key == key } ?: LIVE
    }
}

enum class DrmScheme(val key: String) {
    NONE("NONE"),
    WIDEVINE("WIDEVINE"),
    CLEARKEY("CLEARKEY");

    companion object {
        fun fromKey(key: String): DrmScheme = entries.firstOrNull { it.key == key } ?: NONE
    }
}

enum class AspectRatioMode(val key: String) {
    FIT("fit"),
    FILL("fill"),
    ZOOM("zoom");
}

data class ParsedChannel(
    val channelNumber: Int,
    val name: String,
    val groupTitle: String,
    val contentType: ContentType,
    val streamUrl: String,
    val logoUrl: String = "",
    val tvgId: String = "",
    val tvgName: String = "",
    val userAgent: String = "",
    val referrer: String = "",
    val drmScheme: DrmScheme = DrmScheme.NONE,
    val drmLicenseUrl: String = "",
    val drmHeaders: Map<String, String> = emptyMap(),
)

data class ParsedEpgProgram(
    val channelId: String,
    val title: String,
    val description: String = "",
    val category: String = "",
    val startTimeMs: Long,
    val endTimeMs: Long,
)

data class ParsedXmltv(
    val channelNames: Map<String, String>,
    val programs: List<ParsedEpgProgram>,
)

data class PlaybackDiagnostics(
    val streamFormat: String = "-",
    val videoCodec: String = "-",
    val resolution: String = "-",
    val audioCodec: String = "-",
    val bitrateKbps: Int = 0,
    val bandwidthEstimateKbps: Int = 0,
    val width: Int = 0,
    val height: Int = 0,
    val frameRate: Float = 0f,
    val droppedFrames: Int = 0,
    val verifiedQualityBadge: String = "",
    val decoderMode: String = "-",
    val drmStatus: String = "None",
    val bufferedMs: Long = 0L,
)

data class TrackItem(
    val groupIndex: Int,
    val trackIndex: Int,
    val label: String,
    val language: String,
    val isSelected: Boolean,
)

data class PlaybackRequest(
    val channelId: Long? = null,
    val title: String,
    val streamUrl: String,
    val contentType: ContentType = ContentType.LIVE,
    val logoUrl: String = "",
    val groupTitle: String = "",
    val userAgent: String = "",
    val referrer: String = "",
    val drmScheme: DrmScheme = DrmScheme.NONE,
    val drmLicenseUrl: String = "",
    val drmHeaders: Map<String, String> = emptyMap(),
    val resumePositionMs: Long = 0L,
    val isLocalUri: Boolean = false,
)

data class LocalMediaItemInfo(
    val uri: String,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val lastPositionMs: Long = 0L,
    val durationMs: Long = 0L,
)
