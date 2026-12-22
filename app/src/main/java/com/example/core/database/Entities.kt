package com.example.core.database

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** M3U_URL, M3U_FILE, or XTREAM */
    val sourceType: String,
    val sourceUrl: String = "",
    val username: String = "",
    /** Encrypted via CredentialVault (Android Keystore AES-256-GCM) */
    val encryptedPassword: String = "",
    val isEnabled: Boolean = true,
    val channelCount: Int = 0,
    val lastRefreshedAt: Long = 0L,
    val lastError: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "channels",
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("playlistId"),
        Index("groupTitle"),
        Index("contentType"),
        Index("isFavorite"),
        Index("tvgId"),
    ],
)
data class ChannelEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val playlistId: Long,
    val channelNumber: Int = 0,
    val name: String,
    val groupTitle: String = "",
    /** LIVE, VOD, SERIES */
    val contentType: String = "LIVE",
    val streamUrl: String,
    val logoUrl: String = "",
    val tvgId: String = "",
    val tvgName: String = "",
    val userAgent: String = "",
    val referrer: String = "",
    /** NONE, WIDEVINE, CLEARKEY */
    val drmScheme: String = "NONE",
    val drmLicenseUrl: String = "",
    /** Encrypted JSON map of HTTP headers for authorized DRM license requests */
    val encryptedDrmHeaders: String = "",
    val isFavorite: Boolean = false,
    val sortOrder: Int = 0,
    val lastWatchedAt: Long = 0L,
    val lastPositionMs: Long = 0L,
)

@Entity(tableName = "epg_sources")
data class EpgSourceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** XMLTV_URL or XMLTV_FILE */
    val sourceType: String,
    val sourceUrl: String = "",
    val lastRefreshedAt: Long = 0L,
    val programCount: Int = 0,
    val lastError: String? = null,
)

@Entity(
    tableName = "epg_programs",
    foreignKeys = [
        ForeignKey(
            entity = EpgSourceEntity::class,
            parentColumns = ["id"],
            childColumns = ["epgSourceId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("epgSourceId"),
        Index("channelId"),
        Index("startTimeMs"),
        Index("endTimeMs"),
    ],
)
data class EpgProgramEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val epgSourceId: Long,
    val channelId: String,
    val channelDisplayName: String = "",
    val title: String,
    val description: String = "",
    val category: String = "",
    val startTimeMs: Long,
    val endTimeMs: Long,
)

@Entity(tableName = "hidden_groups")
data class HiddenGroupEntity(
    @PrimaryKey val groupName: String,
    val hiddenAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "watch_history",
    indices = [Index("watchedAt"), Index("channelId")],
)
data class WatchHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val channelId: Long? = null,
    val title: String,
    val groupTitle: String = "",
    val streamUrl: String,
    val logoUrl: String = "",
    val contentType: String = "LIVE",
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val watchedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "local_media", indices = [Index("uri", unique = true)])
data class LocalMediaEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uri: String,
    val displayName: String,
    val mimeType: String = "",
    val sizeBytes: Long = 0L,
    val lastPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val lastPlayedAt: Long = System.currentTimeMillis(),
)
