package com.example.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PlaylistDao {
    @Query("SELECT * FROM playlists ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlists ORDER BY createdAt DESC")
    suspend fun getAll(): List<PlaylistEntity>

    @Query("SELECT * FROM playlists WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): PlaylistEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(playlist: PlaylistEntity): Long

    @Update
    suspend fun update(playlist: PlaylistEntity)

    @Query("UPDATE playlists SET isEnabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: Long, enabled: Boolean)

    @Query("UPDATE playlists SET name = :name WHERE id = :id")
    suspend fun rename(id: Long, name: String)

    @Query("UPDATE playlists SET channelCount = :count, lastRefreshedAt = :refreshedAt, lastError = :error WHERE id = :id")
    suspend fun updateSyncStatus(id: Long, count: Int, refreshedAt: Long, error: String?)

    @Query("DELETE FROM playlists WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface ChannelDao {
    @Query(
        """
        SELECT c.* FROM channels c
        INNER JOIN playlists p ON c.playlistId = p.id
        WHERE p.isEnabled = 1
        ORDER BY c.sortOrder ASC, c.channelNumber ASC, c.id ASC
        """,
    )
    fun observeEnabledChannels(): Flow<List<ChannelEntity>>

    @Query("SELECT * FROM channels WHERE isFavorite = 1 ORDER BY sortOrder ASC, name ASC")
    fun observeFavorites(): Flow<List<ChannelEntity>>

    @Query("SELECT * FROM channels WHERE lastWatchedAt > 0 ORDER BY lastWatchedAt DESC LIMIT 20")
    fun observeRecentlyWatched(): Flow<List<ChannelEntity>>

    @Query("SELECT * FROM channels WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ChannelEntity?

    @Query("SELECT * FROM channels WHERE playlistId = :playlistId")
    suspend fun getByPlaylistId(playlistId: Long): List<ChannelEntity>

    @Query("SELECT DISTINCT groupTitle FROM channels c INNER JOIN playlists p ON c.playlistId = p.id WHERE p.isEnabled = 1 AND c.groupTitle != '' ORDER BY groupTitle ASC")
    fun observeAllGroups(): Flow<List<String>>

    @Query("SELECT COUNT(*) FROM channels c INNER JOIN playlists p ON c.playlistId = p.id WHERE p.isEnabled = 1")
    fun observeTotalCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM channels WHERE isFavorite = 1")
    fun observeFavoriteCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(channels: List<ChannelEntity>)

    @Query("DELETE FROM channels WHERE playlistId = :playlistId")
    suspend fun deleteByPlaylistId(playlistId: Long)

    @Transaction
    suspend fun replacePlaylistChannels(playlistId: Long, channels: List<ChannelEntity>) {
        // Preserve favorites and custom sort orders across playlist refresh by matching streamUrl or (name+group)
        val existing = getByPlaylistId(playlistId)
        val favByUrl = existing.filter { it.isFavorite }.map { it.streamUrl }.toSet()
        val sortByUrl = existing.associate { it.streamUrl to it.sortOrder }
        val watchedByUrl = existing.associate { it.streamUrl to Pair(it.lastWatchedAt, it.lastPositionMs) }

        deleteByPlaylistId(playlistId)
        val merged = channels.mapIndexed { index, ch ->
            val watched = watchedByUrl[ch.streamUrl]
            ch.copy(
                isFavorite = favByUrl.contains(ch.streamUrl) || ch.isFavorite,
                sortOrder = sortByUrl[ch.streamUrl] ?: index,
                lastWatchedAt = watched?.first ?: ch.lastWatchedAt,
                lastPositionMs = watched?.second ?: ch.lastPositionMs,
            )
        }
        merged.chunked(500).forEach { batch -> insertAll(batch) }
    }

    @Query("UPDATE channels SET isFavorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean)

    @Query("UPDATE channels SET sortOrder = :sortOrder WHERE id = :id")
    suspend fun updateSortOrder(id: Long, sortOrder: Int)

    @Query("UPDATE channels SET lastWatchedAt = :watchedAt, lastPositionMs = :positionMs WHERE id = :id")
    suspend fun markWatched(id: Long, watchedAt: Long, positionMs: Long = 0L)

    @Query("UPDATE channels SET drmScheme = :scheme, drmLicenseUrl = :licenseUrl, encryptedDrmHeaders = :encryptedHeaders WHERE id = :id")
    suspend fun updateDrmConfig(id: Long, scheme: String, licenseUrl: String, encryptedHeaders: String)

    @Query("SELECT streamUrl FROM channels WHERE isFavorite = 1")
    suspend fun getFavoriteStreamUrls(): List<String>

    @Query("UPDATE channels SET isFavorite = 1 WHERE streamUrl IN (:urls)")
    suspend fun markFavoritesByUrls(urls: List<String>)
}

@Dao
interface EpgDao {
    @Query("SELECT * FROM epg_sources ORDER BY lastRefreshedAt DESC")
    fun observeSources(): Flow<List<EpgSourceEntity>>

    @Query("SELECT * FROM epg_sources ORDER BY id ASC")
    suspend fun getAllSources(): List<EpgSourceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSource(source: EpgSourceEntity): Long

    @Query("UPDATE epg_sources SET programCount = :count, lastRefreshedAt = :refreshedAt, lastError = :error WHERE id = :id")
    suspend fun updateSourceStatus(id: Long, count: Int, refreshedAt: Long, error: String?)

    @Query("DELETE FROM epg_sources WHERE id = :id")
    suspend fun deleteSource(id: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPrograms(programs: List<EpgProgramEntity>)

    @Query("DELETE FROM epg_programs WHERE epgSourceId = :sourceId")
    suspend fun deleteProgramsBySource(sourceId: Long)

    @Transaction
    suspend fun replacePrograms(sourceId: Long, programs: List<EpgProgramEntity>) {
        deleteProgramsBySource(sourceId)
        programs.chunked(500).forEach { insertPrograms(it) }
    }

    @Query(
        """
        SELECT * FROM epg_programs
        WHERE endTimeMs >= :fromMs AND startTimeMs <= :toMs
        ORDER BY startTimeMs ASC
        LIMIT 800
        """,
    )
    fun observeProgramsInWindow(fromMs: Long, toMs: Long): Flow<List<EpgProgramEntity>>

    @Query(
        """
        SELECT * FROM epg_programs
        WHERE (LOWER(channelId) = LOWER(:channelId) OR LOWER(channelDisplayName) = LOWER(:fallbackName))
          AND endTimeMs >= :nowMs
        ORDER BY startTimeMs ASC
        LIMIT 10
        """,
    )
    suspend fun getUpcomingForChannel(channelId: String, fallbackName: String, nowMs: Long): List<EpgProgramEntity>

    @Query(
        """
        SELECT * FROM epg_programs
        WHERE title LIKE '%' || :query || '%' OR description LIKE '%' || :query || '%' OR channelDisplayName LIKE '%' || :query || '%'
        ORDER BY startTimeMs ASC
        LIMIT 150
        """,
    )
    fun searchPrograms(query: String): Flow<List<EpgProgramEntity>>

    @Query("SELECT COUNT(*) FROM epg_programs")
    fun observeTotalCount(): Flow<Int>
}

@Dao
interface HiddenGroupDao {
    @Query("SELECT groupName FROM hidden_groups ORDER BY groupName ASC")
    fun observeHiddenGroupNames(): Flow<List<String>>

    @Query("SELECT groupName FROM hidden_groups")
    suspend fun getAllHiddenNames(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun hide(entity: HiddenGroupEntity)

    @Query("DELETE FROM hidden_groups WHERE groupName = :groupName")
    suspend fun show(groupName: String)

    @Query("DELETE FROM hidden_groups")
    suspend fun clearAll()
}

@Dao
interface WatchHistoryDao {
    @Query("SELECT * FROM watch_history ORDER BY watchedAt DESC LIMIT 100")
    fun observeAll(): Flow<List<WatchHistoryEntity>>

    @Query("SELECT * FROM watch_history ORDER BY watchedAt DESC LIMIT 100")
    suspend fun getAll(): List<WatchHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: WatchHistoryEntity)

    @Query("DELETE FROM watch_history")
    suspend fun clearAll()
}

@Dao
interface LocalMediaDao {
    @Query("SELECT * FROM local_media ORDER BY lastPlayedAt DESC")
    fun observeAll(): Flow<List<LocalMediaEntity>>

    @Query("SELECT * FROM local_media WHERE uri = :uri LIMIT 1")
    suspend fun getByUri(uri: String): LocalMediaEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: LocalMediaEntity)

    @Query("UPDATE local_media SET lastPositionMs = :positionMs, durationMs = :durationMs, lastPlayedAt = :playedAt WHERE uri = :uri")
    suspend fun updateProgress(uri: String, positionMs: Long, durationMs: Long, playedAt: Long)

    @Query("DELETE FROM local_media WHERE id = :id")
    suspend fun deleteById(id: Long)
}
