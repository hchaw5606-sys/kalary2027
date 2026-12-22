package com.example.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.AccentOption
import com.example.ui.theme.KurdishFontOption
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.iptvDataStore: DataStore<Preferences> by preferencesDataStore(name = "iptv_prefs")

enum class BufferProfile(val key: String, val minBufferMs: Int, val maxBufferMs: Int, val playbackMs: Int) {
    LOW_RAM("low_ram", 8_000, 18_000, 1_500),
    BALANCED("balanced", 15_000, 45_000, 2_500),
    HIGH("high", 30_000, 90_000, 4_000);

    companion object {
        fun fromKey(key: String): BufferProfile = entries.firstOrNull { it.key == key } ?: BALANCED
    }
}

enum class SortMode(val key: String) {
    DEFAULT("default"),
    NAME_ASC("name_asc"),
    NAME_DESC("name_desc"),
    RECENT("recent"),
    CUSTOM("custom");

    companion object {
        fun fromKey(key: String): SortMode = entries.firstOrNull { it.key == key } ?: DEFAULT
    }
}

enum class OrientationMode(val key: String) {
    AUTO("auto"),
    PORTRAIT("portrait"),
    LANDSCAPE("landscape");

    companion object {
        fun fromKey(key: String): OrientationMode = entries.firstOrNull { it.key == key } ?: AUTO
    }
}

data class UserPreferences(
    val languageCode: String = "ku",
    val themeMode: ThemeMode = ThemeMode.RECEIVER,
    val accent: AccentOption = AccentOption.PURPLE,
    val fontOption: KurdishFontOption = KurdishFontOption.AMIRI_NASKH,
    val orientationMode: OrientationMode = OrientationMode.AUTO,
    val hardwareDecoder: Boolean = true,
    val bufferProfile: BufferProfile = BufferProfile.BALANCED,
    val autoReconnect: Boolean = true,
    val keepScreenOn: Boolean = true,
    val subtitleSizeSp: Float = 18f,
    val audioDelayMs: Int = 0,
    val subtitleDelayMs: Int = 0,
    val networkTimeoutSec: Int = 15,
    val customUserAgent: String = "KurdishIPTVPlayer/1.0 (Android)",
    val logoCacheLimitMb: Int = 32,
    val lowRamMode: Boolean = false,
    val autoRefreshHours: Int = 12,
    val channelSortMode: SortMode = SortMode.DEFAULT,
    val lastWatchedChannelId: Long = -1L,
    val multiViewLayoutCount: Int = 2,
    val pairedDeviceLabel: String = "",
)

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val LANGUAGE = stringPreferencesKey("language_code")
        val THEME_MODE = stringPreferencesKey("theme_mode_v2")
        val ACCENT = stringPreferencesKey("accent_option")
        val FONT = stringPreferencesKey("font_option_v3")
        val ORIENTATION_MODE = stringPreferencesKey("orientation_mode")
        val HW_DECODER = booleanPreferencesKey("hw_decoder")
        val BUFFER_PROFILE = stringPreferencesKey("buffer_profile")
        val AUTO_RECONNECT = booleanPreferencesKey("auto_reconnect")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val SUBTITLE_SIZE = floatPreferencesKey("subtitle_size_sp")
        val AUDIO_DELAY = intPreferencesKey("audio_delay_ms")
        val SUBTITLE_DELAY = intPreferencesKey("subtitle_delay_ms")
        val TIMEOUT_SEC = intPreferencesKey("network_timeout_sec")
        val USER_AGENT = stringPreferencesKey("custom_user_agent")
        val LOGO_CACHE_MB = intPreferencesKey("logo_cache_mb")
        val LOW_RAM_MODE = booleanPreferencesKey("low_ram_mode")
        val AUTO_REFRESH_HOURS = intPreferencesKey("auto_refresh_hours")
        val SORT_MODE = stringPreferencesKey("channel_sort_mode")
        val LAST_CHANNEL_ID = longPreferencesKey("last_watched_channel_id")
        val MULTIVIEW_COUNT = intPreferencesKey("multiview_layout_count")
        val PAIRED_DEVICE = stringPreferencesKey("paired_device_label")
    }

    val preferencesFlow: Flow<UserPreferences> = context.iptvDataStore.data.map { prefs ->
        UserPreferences(
            languageCode = prefs[Keys.LANGUAGE] ?: "ku",
            themeMode = ThemeMode.fromKey(prefs[Keys.THEME_MODE] ?: ThemeMode.RECEIVER.key),
            accent = AccentOption.fromKey(prefs[Keys.ACCENT] ?: AccentOption.PURPLE.key),
            fontOption = KurdishFontOption.fromKey(prefs[Keys.FONT] ?: KurdishFontOption.AMIRI_NASKH.key),
            orientationMode = OrientationMode.fromKey(prefs[Keys.ORIENTATION_MODE] ?: OrientationMode.AUTO.key),
            hardwareDecoder = prefs[Keys.HW_DECODER] ?: true,
            bufferProfile = BufferProfile.fromKey(prefs[Keys.BUFFER_PROFILE] ?: BufferProfile.BALANCED.key),
            autoReconnect = prefs[Keys.AUTO_RECONNECT] ?: true,
            keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: true,
            subtitleSizeSp = prefs[Keys.SUBTITLE_SIZE] ?: 18f,
            audioDelayMs = prefs[Keys.AUDIO_DELAY] ?: 0,
            subtitleDelayMs = prefs[Keys.SUBTITLE_DELAY] ?: 0,
            networkTimeoutSec = prefs[Keys.TIMEOUT_SEC] ?: 15,
            customUserAgent = prefs[Keys.USER_AGENT] ?: "KurdishIPTVPlayer/1.0 (Android)",
            logoCacheLimitMb = prefs[Keys.LOGO_CACHE_MB] ?: 32,
            lowRamMode = prefs[Keys.LOW_RAM_MODE] ?: false,
            autoRefreshHours = prefs[Keys.AUTO_REFRESH_HOURS] ?: 12,
            channelSortMode = SortMode.fromKey(prefs[Keys.SORT_MODE] ?: SortMode.DEFAULT.key),
            lastWatchedChannelId = prefs[Keys.LAST_CHANNEL_ID] ?: -1L,
            multiViewLayoutCount = prefs[Keys.MULTIVIEW_COUNT] ?: 2,
            pairedDeviceLabel = prefs[Keys.PAIRED_DEVICE] ?: "",
        )
    }

    suspend fun setLanguage(code: String) {
        context.iptvDataStore.edit { it[Keys.LANGUAGE] = code }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.iptvDataStore.edit { it[Keys.THEME_MODE] = mode.key }
    }

    suspend fun setAccent(accent: AccentOption) {
        context.iptvDataStore.edit { it[Keys.ACCENT] = accent.key }
    }

    suspend fun setFontOption(font: KurdishFontOption) {
        context.iptvDataStore.edit { it[Keys.FONT] = font.key }
    }

    suspend fun setOrientationMode(mode: OrientationMode) {
        context.iptvDataStore.edit { it[Keys.ORIENTATION_MODE] = mode.key }
    }

    suspend fun setHardwareDecoder(enabled: Boolean) {
        context.iptvDataStore.edit { it[Keys.HW_DECODER] = enabled }
    }

    suspend fun setBufferProfile(profile: BufferProfile) {
        context.iptvDataStore.edit { it[Keys.BUFFER_PROFILE] = profile.key }
    }

    suspend fun setAutoReconnect(enabled: Boolean) {
        context.iptvDataStore.edit { it[Keys.AUTO_RECONNECT] = enabled }
    }

    suspend fun setKeepScreenOn(enabled: Boolean) {
        context.iptvDataStore.edit { it[Keys.KEEP_SCREEN_ON] = enabled }
    }

    suspend fun setSubtitleSizeSp(size: Float) {
        context.iptvDataStore.edit { it[Keys.SUBTITLE_SIZE] = size.coerceIn(12f, 34f) }
    }

    suspend fun setAudioDelayMs(delayMs: Int) {
        context.iptvDataStore.edit { it[Keys.AUDIO_DELAY] = delayMs.coerceIn(-2000, 2000) }
    }

    suspend fun setSubtitleDelayMs(delayMs: Int) {
        context.iptvDataStore.edit { it[Keys.SUBTITLE_DELAY] = delayMs.coerceIn(-5000, 5000) }
    }

    suspend fun setNetworkTimeoutSec(sec: Int) {
        context.iptvDataStore.edit { it[Keys.TIMEOUT_SEC] = sec.coerceIn(5, 60) }
    }

    suspend fun setCustomUserAgent(ua: String) {
        context.iptvDataStore.edit { it[Keys.USER_AGENT] = ua.trim().ifEmpty { "KurdishIPTVPlayer/1.0 (Android)" } }
    }

    suspend fun setLogoCacheLimitMb(mb: Int) {
        context.iptvDataStore.edit { it[Keys.LOGO_CACHE_MB] = mb.coerceIn(8, 128) }
    }

    suspend fun setLowRamMode(enabled: Boolean) {
        context.iptvDataStore.edit { it[Keys.LOW_RAM_MODE] = enabled }
    }

    suspend fun setAutoRefreshHours(hours: Int) {
        context.iptvDataStore.edit { it[Keys.AUTO_REFRESH_HOURS] = hours.coerceIn(0, 72) }
    }

    suspend fun setSortMode(mode: SortMode) {
        context.iptvDataStore.edit { it[Keys.SORT_MODE] = mode.key }
    }

    suspend fun setLastWatchedChannelId(channelId: Long) {
        context.iptvDataStore.edit { it[Keys.LAST_CHANNEL_ID] = channelId }
    }

    suspend fun setMultiViewCount(count: Int) {
        context.iptvDataStore.edit { it[Keys.MULTIVIEW_COUNT] = count.coerceIn(1, 4) }
    }

    suspend fun setPairedDeviceLabel(label: String) {
        context.iptvDataStore.edit { it[Keys.PAIRED_DEVICE] = label }
    }

    suspend fun restoreFromBackup(prefs: UserPreferences) {
        context.iptvDataStore.edit {
            it[Keys.LANGUAGE] = prefs.languageCode
            it[Keys.THEME_MODE] = prefs.themeMode.key
            it[Keys.ACCENT] = prefs.accent.key
            it[Keys.FONT] = prefs.fontOption.key
            it[Keys.ORIENTATION_MODE] = prefs.orientationMode.key
            it[Keys.HW_DECODER] = prefs.hardwareDecoder
            it[Keys.BUFFER_PROFILE] = prefs.bufferProfile.key
            it[Keys.AUTO_RECONNECT] = prefs.autoReconnect
            it[Keys.KEEP_SCREEN_ON] = prefs.keepScreenOn
            it[Keys.SUBTITLE_SIZE] = prefs.subtitleSizeSp
            it[Keys.AUDIO_DELAY] = prefs.audioDelayMs
            it[Keys.SUBTITLE_DELAY] = prefs.subtitleDelayMs
            it[Keys.TIMEOUT_SEC] = prefs.networkTimeoutSec
            it[Keys.USER_AGENT] = prefs.customUserAgent
            it[Keys.LOGO_CACHE_MB] = prefs.logoCacheLimitMb
            it[Keys.LOW_RAM_MODE] = prefs.lowRamMode
            it[Keys.AUTO_REFRESH_HOURS] = prefs.autoRefreshHours
            it[Keys.SORT_MODE] = prefs.channelSortMode.key
        }
    }
}
