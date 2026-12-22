package com.example.core.common

import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.media.MediaDrm
import android.os.Build
import java.net.URI
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class DrmCapabilityInfo(
    val widevineSupported: Boolean,
    val widevineSecurityLevel: String,
    val clearKeySupported: Boolean,
)

data class DeviceCapabilities(
    val totalRamMb: Int,
    val availableRamMb: Int,
    val isLowRamDevice: Boolean,
    val isAndroidTv: Boolean,
    val maxSafeMultiViewStreams: Int,
    val supportsPictureInPicture: Boolean,
)

object DeviceCapabilityChecker {
    private val WIDEVINE_UUID = UUID.fromString("edef8ba9-79d6-4ace-a3c8-27dcd51d21ed")
    private val CLEARKEY_UUID = UUID.fromString("e2719d58-a985-b3c9-781a-b030af78d30e")

    @Volatile
    private var cachedDrmInfo: DrmCapabilityInfo? = null

    fun inspect(context: Context): DeviceCapabilities {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)
        val totalMb = (memInfo.totalMem / (1024L * 1024L)).toInt().coerceAtLeast(512)
        val availMb = (memInfo.availMem / (1024L * 1024L)).toInt().coerceAtLeast(128)
        val isLowRam = (am?.isLowRamDevice == true) || totalMb <= 1600

        val uiMode = context.resources.configuration.uiMode and Configuration.UI_MODE_TYPE_MASK
        val isTv = uiMode == Configuration.UI_MODE_TYPE_TELEVISION ||
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)

        val maxStreams = when {
            isLowRam -> 1
            totalMb < 2800 -> 2
            totalMb < 4200 -> 3
            else -> 4
        }

        val supportsPip = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !isTv &&
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)

        return DeviceCapabilities(
            totalRamMb = totalMb,
            availableRamMb = availMb,
            isLowRamDevice = isLowRam,
            isAndroidTv = isTv,
            maxSafeMultiViewStreams = maxStreams,
            supportsPictureInPicture = supportsPip,
        )
    }

    /** Lazily probes device DRM support and caches the result so app startup never triggers HIDL DRM errors. */
    fun inspectDrm(): DrmCapabilityInfo {
        cachedDrmInfo?.let { return it }

        val level = runCatching {
            val drm = MediaDrm(WIDEVINE_UUID)
            try {
                drm.getPropertyString("securityLevel").ifBlank { "L3" }
            } finally {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    drm.close()
                } else {
                    @Suppress("DEPRECATION")
                    drm.release()
                }
            }
        }.getOrNull()

        val clearKeySupported = runCatching {
            MediaDrm.isCryptoSchemeSupported(CLEARKEY_UUID)
        }.getOrDefault(false)

        val info = DrmCapabilityInfo(
            widevineSupported = level != null,
            widevineSecurityLevel = level ?: "N/A",
            clearKeySupported = clearKeySupported,
        )
        cachedDrmInfo = info
        return info
    }
}

object UrlValidator {
    fun isValidHttpUrl(raw: String): Boolean {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return false
        return try {
            val uri = URI(trimmed)
            val scheme = uri.scheme?.lowercase(Locale.ROOT)
            (scheme == "http" || scheme == "https") && !uri.host.isNullOrBlank()
        } catch (_: Exception) {
            false
        }
    }

    fun normalizeServerUrl(raw: String): String {
        val trimmed = raw.trim().trimEnd('/')
        return trimmed
    }

    /** Redacts credentials/query strings before displaying or logging URLs. */
    fun redactUrlForDisplay(raw: String): String {
        return try {
            val uri = URI(raw.trim())
            val portPart = if (uri.port > 0) ":${uri.port}" else ""
            val host = uri.host ?: return "<invalid-url>"
            "${uri.scheme ?: "http"}://$host$portPart/…"
        } catch (_: Exception) {
            "<redacted-url>"
        }
    }
}

object TimeFormatter {
    fun formatClock(epochMs: Long): String {
        val sdf = SimpleDateFormat("HH:mm", Locale.US)
        return sdf.format(Date(epochMs))
    }

    fun formatDateTime(epochMs: Long): String {
        if (epochMs <= 0L) return "-"
        val sdf = SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.US)
        return sdf.format(Date(epochMs))
    }

    fun formatDurationMs(durationMs: Long): String {
        val totalSec = (durationMs / 1000L).coerceAtLeast(0L)
        val hours = totalSec / 3600L
        val minutes = (totalSec % 3600L) / 60L
        val seconds = totalSec % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }
}
