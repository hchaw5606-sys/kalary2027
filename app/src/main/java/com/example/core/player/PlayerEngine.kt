package com.example.core.player

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.example.core.datastore.BufferProfile
import com.example.core.datastore.UserPreferences
import com.example.domain.model.DrmScheme
import com.example.domain.model.PlaybackDiagnostics
import com.example.domain.model.PlaybackRequest
import com.example.domain.model.TrackItem
import java.util.Locale

enum class PlaybackErrorKind {
    NONE,
    DRM,
    UNSUPPORTED_FORMAT,
    NETWORK,
    UNKNOWN,
}

@OptIn(UnstableApi::class)
object PlayerEngine {

    fun createExoPlayer(
        context: Context,
        prefs: UserPreferences,
        lowMemoryMode: Boolean = false,
    ): ExoPlayer {
        val profile = if (lowMemoryMode) BufferProfile.LOW_RAM else prefs.bufferProfile
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                profile.minBufferMs,
                profile.maxBufferMs,
                profile.playbackMs,
                profile.playbackMs * 2,
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        val renderersFactory = DefaultRenderersFactory(context)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)
            .setEnableDecoderFallback(!prefs.hardwareDecoder)

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        return ExoPlayer.Builder(context, renderersFactory)
            .setLoadControl(loadControl)
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .build()
    }

    fun prepareMedia(
        context: Context,
        player: ExoPlayer,
        request: PlaybackRequest,
        prefs: UserPreferences,
        externalSubtitleUri: Uri? = null,
    ) {
        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent(request.userAgent.ifBlank { prefs.customUserAgent })
            .setConnectTimeoutMs(prefs.networkTimeoutSec * 1000)
            .setReadTimeoutMs(prefs.networkTimeoutSec * 2000)
            .setAllowCrossProtocolRedirects(true)

        val defaultHeaders = mutableMapOf<String, String>()
        if (request.referrer.isNotBlank()) {
            defaultHeaders["Referer"] = request.referrer
        }
        if (defaultHeaders.isNotEmpty()) {
            httpFactory.setDefaultRequestProperties(defaultHeaders)
        }

        val dataSourceFactory = DefaultDataSource.Factory(context, httpFactory)
        val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)

        val itemBuilder = MediaItem.Builder().setUri(Uri.parse(request.streamUrl))

        // Explicit MIME hint for common streaming containers
        val lowerUrl = request.streamUrl.lowercase(Locale.ROOT)
        when {
            lowerUrl.contains(".m3u8") -> itemBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
            lowerUrl.contains(".mpd") -> itemBuilder.setMimeType(MimeTypes.APPLICATION_MPD)
            lowerUrl.contains(".ism") -> itemBuilder.setMimeType(MimeTypes.APPLICATION_SS)
        }

        // Standards-compliant DRM configuration (Widevine / ClearKey) when authorized license URL is supplied
        if (request.drmScheme != DrmScheme.NONE && request.drmLicenseUrl.isNotBlank()) {
            val uuid = when (request.drmScheme) {
                DrmScheme.WIDEVINE -> C.WIDEVINE_UUID
                DrmScheme.CLEARKEY -> C.CLEARKEY_UUID
                DrmScheme.NONE -> C.UUID_NIL
            }
            if (uuid != C.UUID_NIL) {
                val drmBuilder = MediaItem.DrmConfiguration.Builder(uuid)
                    .setLicenseUri(request.drmLicenseUrl.trim())
                    .setMultiSession(false)
                if (request.drmHeaders.isNotEmpty()) {
                    drmBuilder.setLicenseRequestHeaders(request.drmHeaders)
                }
                itemBuilder.setDrmConfiguration(drmBuilder.build())
            }
        }

        // Optional external subtitle (.srt / .vtt)
        if (externalSubtitleUri != null) {
            val subMime = if (externalSubtitleUri.toString().lowercase(Locale.ROOT).endsWith(".vtt")) {
                MimeTypes.TEXT_VTT
            } else {
                MimeTypes.APPLICATION_SUBRIP
            }
            val subConfig = MediaItem.SubtitleConfiguration.Builder(externalSubtitleUri)
                .setMimeType(subMime)
                .setLanguage("ckb")
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()
            itemBuilder.setSubtitleConfigurations(listOf(subConfig))
        }

        val mediaSource = mediaSourceFactory.createMediaSource(itemBuilder.build())
        player.setMediaSource(mediaSource)
        if (request.resumePositionMs > 0L) {
            player.seekTo(request.resumePositionMs)
        }
        player.prepare()
        player.playWhenReady = true
    }

    fun classifyError(error: PlaybackException): PlaybackErrorKind {
        return when (error.errorCode) {
            PlaybackException.ERROR_CODE_DRM_UNSPECIFIED,
            PlaybackException.ERROR_CODE_DRM_SCHEME_UNSUPPORTED,
            PlaybackException.ERROR_CODE_DRM_PROVISIONING_FAILED,
            PlaybackException.ERROR_CODE_DRM_CONTENT_ERROR,
            PlaybackException.ERROR_CODE_DRM_LICENSE_ACQUISITION_FAILED,
            PlaybackException.ERROR_CODE_DRM_DISALLOWED_OPERATION,
            PlaybackException.ERROR_CODE_DRM_SYSTEM_ERROR,
            PlaybackException.ERROR_CODE_DRM_DEVICE_REVOKED,
            PlaybackException.ERROR_CODE_DRM_LICENSE_EXPIRED,
            -> PlaybackErrorKind.DRM

            PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
            PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED,
            PlaybackException.ERROR_CODE_DECODING_FAILED,
            PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES,
            PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
            PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED,
            -> PlaybackErrorKind.UNSUPPORTED_FORMAT

            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
            PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
            PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
            -> PlaybackErrorKind.NETWORK

            else -> PlaybackErrorKind.UNKNOWN
        }
    }

    fun extractTracks(tracks: Tracks, trackType: @C.TrackType Int): List<TrackItem> {
        val result = mutableListOf<TrackItem>()
        tracks.groups.forEachIndexed { groupIdx, group ->
            if (group.type == trackType) {
                for (i in 0 until group.length) {
                    val format = group.getTrackFormat(i)
                    val lang = format.language.orEmpty()
                    val label = buildString {
                        if (!format.label.isNullOrBlank()) append(format.label)
                        else if (lang.isNotBlank()) append(lang.uppercase(Locale.ROOT))
                        else append("Track ${i + 1}")
                        if (trackType == C.TRACK_TYPE_AUDIO && format.channelCount > 0) {
                            append(" (${format.channelCount}ch)")
                        }
                    }
                    result.add(
                        TrackItem(
                            groupIndex = groupIdx,
                            trackIndex = i,
                            label = label,
                            language = lang,
                            isSelected = group.isTrackSelected(i),
                        ),
                    )
                }
            }
        }
        return result
    }

    fun selectTrack(player: Player, item: TrackItem) {
        val group = player.currentTracks.groups.getOrNull(item.groupIndex) ?: return
        val params = player.trackSelectionParameters.buildUpon()
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, item.trackIndex))
            .setTrackTypeDisabled(group.type, false)
            .build()
        player.trackSelectionParameters = params
    }

    fun disableSubtitles(player: Player) {
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            .build()
    }

    fun readDiagnostics(player: ExoPlayer, hardwareEnabled: Boolean, drmScheme: DrmScheme): PlaybackDiagnostics {
        val vFormat = player.videoFormat
        val aFormat = player.audioFormat
        val w = vFormat?.width?.coerceAtLeast(0) ?: 0
        val h = vFormat?.height?.coerceAtLeast(0) ?: 0
        val resolution = if (w > 0 && h > 0) "${w}×${h}" else "-"
        val fps = vFormat?.frameRate?.takeIf { it > 0f } ?: 0f
        val dropped = runCatching { player.videoDecoderCounters?.droppedBufferCount ?: 0 }.getOrDefault(0)
        val formatBitrate = ((vFormat?.bitrate ?: 0).coerceAtLeast(0) + (aFormat?.bitrate ?: 0).coerceAtLeast(0)) / 1000
        val quality = com.example.core.network.NetworkMonitor.verifiedQualityBadge(h)
        return PlaybackDiagnostics(
            streamFormat = vFormat?.containerMimeType ?: aFormat?.containerMimeType ?: "-",
            videoCodec = vFormat?.sampleMimeType ?: "-",
            resolution = resolution,
            audioCodec = aFormat?.sampleMimeType ?: "-",
            bitrateKbps = formatBitrate,
            bandwidthEstimateKbps = formatBitrate,
            width = w,
            height = h,
            frameRate = fps,
            droppedFrames = dropped,
            verifiedQualityBadge = quality,
            decoderMode = if (hardwareEnabled) "Hardware (Fallback enabled)" else "Adaptive Fallback",
            drmStatus = drmScheme.key,
            bufferedMs = player.totalBufferedDuration.coerceAtLeast(0L),
        )
    }
}
