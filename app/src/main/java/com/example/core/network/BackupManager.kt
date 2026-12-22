package com.example.core.network

import com.example.core.database.EpgSourceEntity
import com.example.core.database.PlaylistEntity
import com.example.core.database.WatchHistoryEntity
import com.example.core.datastore.BufferProfile
import com.example.core.datastore.OrientationMode
import com.example.core.datastore.SortMode
import com.example.core.datastore.UserPreferences
import com.example.core.security.CredentialVault
import com.example.core.security.PasswordCrypto
import com.example.ui.theme.AccentOption
import com.example.ui.theme.KurdishFontOption
import com.example.ui.theme.ThemeMode
import org.json.JSONArray
import org.json.JSONObject

/**
 * Exports and validates app backups (.kibak JSON).
 * Never exports passwords or DRM secrets in plain text — optional AES-256-GCM encryption
 * protected by a user-supplied password is required to include credentials.
 */
object BackupManager {
    private const val BACKUP_FORMAT = "kurdish_iptv_backup"
    private const val BACKUP_VERSION = 1

    data class RestoredBackup(
        val playlists: List<PlaylistEntity>,
        val favoriteUrls: List<String>,
        val hiddenGroups: List<String>,
        val epgSources: List<EpgSourceEntity>,
        val history: List<WatchHistoryEntity>,
        val preferences: UserPreferences?,
        val credentialsIncluded: Boolean,
    )

    fun exportJson(
        playlists: List<PlaylistEntity>,
        favoriteUrls: List<String>,
        hiddenGroups: List<String>,
        epgSources: List<EpgSourceEntity>,
        history: List<WatchHistoryEntity>,
        preferences: UserPreferences,
        includeHistory: Boolean,
        encryptionPassword: String?,
    ): String {
        val root = JSONObject()
        root.put("format", BACKUP_FORMAT)
        root.put("version", BACKUP_VERSION)
        root.put("createdAt", System.currentTimeMillis())

        val playlistArr = JSONArray()
        val secretsObj = JSONObject()
        for (p in playlists) {
            val obj = JSONObject()
            obj.put("id", p.id)
            obj.put("name", p.name)
            obj.put("sourceType", p.sourceType)
            obj.put("sourceUrl", p.sourceUrl)
            obj.put("username", p.username)
            obj.put("isEnabled", p.isEnabled)
            playlistArr.put(obj)
            if (!encryptionPassword.isNullOrBlank() && p.encryptedPassword.isNotBlank()) {
                val plain = CredentialVault.decrypt(p.encryptedPassword)
                if (plain.isNotBlank()) secretsObj.put(p.id.toString(), plain)
            }
        }
        root.put("playlists", playlistArr)

        if (!encryptionPassword.isNullOrBlank() && secretsObj.length() > 0) {
            val encrypted = PasswordCrypto.encryptWithPassword(secretsObj.toString(), encryptionPassword)
            root.put("encryptedCredentials", encrypted)
        }

        val favArr = JSONArray()
        favoriteUrls.forEach { favArr.put(it) }
        root.put("favorites", favArr)

        val hiddenArr = JSONArray()
        hiddenGroups.forEach { hiddenArr.put(it) }
        root.put("hiddenGroups", hiddenArr)

        val epgArr = JSONArray()
        for (e in epgSources) {
            epgArr.put(
                JSONObject()
                    .put("name", e.name)
                    .put("sourceType", e.sourceType)
                    .put("sourceUrl", e.sourceUrl),
            )
        }
        root.put("epgSources", epgArr)

        if (includeHistory) {
            val histArr = JSONArray()
            for (h in history) {
                histArr.put(
                    JSONObject()
                        .put("title", h.title)
                        .put("groupTitle", h.groupTitle)
                        .put("streamUrl", h.streamUrl)
                        .put("logoUrl", h.logoUrl)
                        .put("contentType", h.contentType)
                        .put("positionMs", h.positionMs)
                        .put("durationMs", h.durationMs)
                        .put("watchedAt", h.watchedAt),
                )
            }
            root.put("history", histArr)
        }

        val prefsObj = JSONObject()
            .put("languageCode", preferences.languageCode)
            .put("themeMode", preferences.themeMode.key)
            .put("accent", preferences.accent.key)
            .put("fontOption", preferences.fontOption.key)
            .put("orientationMode", preferences.orientationMode.key)
            .put("hardwareDecoder", preferences.hardwareDecoder)
            .put("bufferProfile", preferences.bufferProfile.key)
            .put("autoReconnect", preferences.autoReconnect)
            .put("keepScreenOn", preferences.keepScreenOn)
            .put("subtitleSizeSp", preferences.subtitleSizeSp.toDouble())
            .put("audioDelayMs", preferences.audioDelayMs)
            .put("subtitleDelayMs", preferences.subtitleDelayMs)
            .put("networkTimeoutSec", preferences.networkTimeoutSec)
            .put("customUserAgent", preferences.customUserAgent)
            .put("logoCacheLimitMb", preferences.logoCacheLimitMb)
            .put("lowRamMode", preferences.lowRamMode)
            .put("autoRefreshHours", preferences.autoRefreshHours)
            .put("channelSortMode", preferences.channelSortMode.key)
        root.put("preferences", prefsObj)

        return root.toString(2)
    }

    fun parseAndValidate(json: String, decryptionPassword: String?): RestoredBackup {
        val root = JSONObject(json)
        val format = root.optString("format", "")
        val version = root.optInt("version", 0)
        require(format == BACKUP_FORMAT && version in 1..BACKUP_VERSION) {
            "Invalid backup file format or unsupported version"
        }

        var decryptedSecrets = JSONObject()
        var credsIncluded = false
        val encBlob = root.optString("encryptedCredentials", "")
        if (encBlob.isNotBlank() && !decryptionPassword.isNullOrBlank()) {
            val plainSecrets = PasswordCrypto.decryptWithPassword(encBlob, decryptionPassword)
            decryptedSecrets = JSONObject(plainSecrets)
            credsIncluded = true
        }

        val playlists = mutableListOf<PlaylistEntity>()
        val playlistArr = root.optJSONArray("playlists") ?: JSONArray()
        for (i in 0 until playlistArr.length()) {
            val obj = playlistArr.optJSONObject(i) ?: continue
            val oldId = obj.optLong("id", -1L).toString()
            val plainPw = decryptedSecrets.optString(oldId, "")
            val encPw = if (plainPw.isNotBlank()) CredentialVault.encrypt(plainPw) else ""
            playlists.add(
                PlaylistEntity(
                    name = obj.optString("name", "Playlist").ifBlank { "Playlist" },
                    sourceType = obj.optString("sourceType", "M3U_URL"),
                    sourceUrl = obj.optString("sourceUrl", ""),
                    username = obj.optString("username", ""),
                    encryptedPassword = encPw,
                    isEnabled = obj.optBoolean("isEnabled", true),
                ),
            )
        }

        val favs = mutableListOf<String>()
        val favArr = root.optJSONArray("favorites") ?: JSONArray()
        for (i in 0 until favArr.length()) {
            val u = favArr.optString(i, "")
            if (u.isNotBlank()) favs.add(u)
        }

        val hidden = mutableListOf<String>()
        val hiddenArr = root.optJSONArray("hiddenGroups") ?: JSONArray()
        for (i in 0 until hiddenArr.length()) {
            val g = hiddenArr.optString(i, "")
            if (g.isNotBlank()) hidden.add(g)
        }

        val epgs = mutableListOf<EpgSourceEntity>()
        val epgArr = root.optJSONArray("epgSources") ?: JSONArray()
        for (i in 0 until epgArr.length()) {
            val obj = epgArr.optJSONObject(i) ?: continue
            epgs.add(
                EpgSourceEntity(
                    name = obj.optString("name", "XMLTV"),
                    sourceType = obj.optString("sourceType", "XMLTV_URL"),
                    sourceUrl = obj.optString("sourceUrl", ""),
                ),
            )
        }

        val history = mutableListOf<WatchHistoryEntity>()
        val histArr = root.optJSONArray("history") ?: JSONArray()
        for (i in 0 until histArr.length()) {
            val obj = histArr.optJSONObject(i) ?: continue
            history.add(
                WatchHistoryEntity(
                    title = obj.optString("title", ""),
                    groupTitle = obj.optString("groupTitle", ""),
                    streamUrl = obj.optString("streamUrl", ""),
                    logoUrl = obj.optString("logoUrl", ""),
                    contentType = obj.optString("contentType", "LIVE"),
                    positionMs = obj.optLong("positionMs", 0L),
                    durationMs = obj.optLong("durationMs", 0L),
                    watchedAt = obj.optLong("watchedAt", System.currentTimeMillis()),
                ),
            )
        }

        val prefsObj = root.optJSONObject("preferences")
        val prefs = prefsObj?.let {
            UserPreferences(
                languageCode = it.optString("languageCode", "ku"),
                themeMode = ThemeMode.fromKey(it.optString("themeMode", "receiver")),
                accent = AccentOption.fromKey(it.optString("accent", "purple")),
                fontOption = KurdishFontOption.fromKey(it.optString("fontOption", "amiri_naskh")),
                orientationMode = OrientationMode.fromKey(it.optString("orientationMode", "auto")),
                hardwareDecoder = it.optBoolean("hardwareDecoder", true),
                bufferProfile = BufferProfile.fromKey(it.optString("bufferProfile", "balanced")),
                autoReconnect = it.optBoolean("autoReconnect", true),
                keepScreenOn = it.optBoolean("keepScreenOn", true),
                subtitleSizeSp = it.optDouble("subtitleSizeSp", 18.0).toFloat(),
                audioDelayMs = it.optInt("audioDelayMs", 0),
                subtitleDelayMs = it.optInt("subtitleDelayMs", 0),
                networkTimeoutSec = it.optInt("networkTimeoutSec", 15),
                customUserAgent = it.optString("customUserAgent", "KurdishIPTVPlayer/1.0 (Android)"),
                logoCacheLimitMb = it.optInt("logoCacheLimitMb", 32),
                lowRamMode = it.optBoolean("lowRamMode", false),
                autoRefreshHours = it.optInt("autoRefreshHours", 12),
                channelSortMode = SortMode.fromKey(it.optString("channelSortMode", "default")),
            )
        }

        return RestoredBackup(
            playlists = playlists,
            favoriteUrls = favs,
            hiddenGroups = hidden,
            epgSources = epgs,
            history = history,
            preferences = prefs,
            credentialsIncluded = credsIncluded,
        )
    }
}
