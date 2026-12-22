package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.core.common.UrlValidator
import com.example.core.database.AppDatabase
import com.example.core.database.ChannelEntity
import com.example.core.database.EpgProgramEntity
import com.example.core.database.EpgSourceEntity
import com.example.core.database.HiddenGroupEntity
import com.example.core.database.LocalMediaEntity
import com.example.core.database.PlaylistEntity
import com.example.core.database.WatchHistoryEntity
import com.example.core.datastore.PreferencesRepository
import com.example.core.datastore.UserPreferences
import com.example.core.network.BackupManager
import com.example.core.network.HttpClientFactory
import com.example.core.network.M3uParser
import com.example.core.network.StalkerPortalClient
import com.example.core.network.XmltvParser
import com.example.core.network.XtreamCodesClient
import com.example.core.security.CredentialVault
import com.example.domain.model.ContentType
import com.example.domain.model.DrmScheme
import com.example.domain.model.ParsedChannel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.IOException
import java.io.InputStreamReader

class IptvRepository(
    private val context: Context,
    private val database: AppDatabase,
    val preferencesRepository: PreferencesRepository,
) {
    private val playlistDao = database.playlistDao()
    private val channelDao = database.channelDao()
    private val epgDao = database.epgDao()
    private val hiddenGroupDao = database.hiddenGroupDao()
    private val watchHistoryDao = database.watchHistoryDao()
    private val localMediaDao = database.localMediaDao()

    val playlistsFlow: Flow<List<PlaylistEntity>> = playlistDao.observeAll()
    val channelsFlow: Flow<List<ChannelEntity>> = channelDao.observeEnabledChannels()
    val favoritesFlow: Flow<List<ChannelEntity>> = channelDao.observeFavorites()
    val recentlyWatchedFlow: Flow<List<ChannelEntity>> = channelDao.observeRecentlyWatched()
    val allGroupsFlow: Flow<List<String>> = channelDao.observeAllGroups()
    val totalChannelCountFlow: Flow<Int> = channelDao.observeTotalCount()
    val favoriteCountFlow: Flow<Int> = channelDao.observeFavoriteCount()
    val hiddenGroupsFlow: Flow<List<String>> = hiddenGroupDao.observeHiddenGroupNames()
    val watchHistoryFlow: Flow<List<WatchHistoryEntity>> = watchHistoryDao.observeAll()
    val epgSourcesFlow: Flow<List<EpgSourceEntity>> = epgDao.observeSources()
    val epgCountFlow: Flow<Int> = epgDao.observeTotalCount()
    val localMediaFlow: Flow<List<LocalMediaEntity>> = localMediaDao.observeAll()

    fun observeEpgWindow(fromMs: Long, toMs: Long): Flow<List<EpgProgramEntity>> =
        epgDao.observeProgramsInWindow(fromMs, toMs)

    fun searchEpgPrograms(query: String): Flow<List<EpgProgramEntity>> =
        epgDao.searchPrograms(query)

    suspend fun getUpcomingProgramsForChannel(channel: ChannelEntity): List<EpgProgramEntity> =
        epgDao.getUpcomingForChannel(
            channelId = channel.tvgId.ifBlank { channel.name },
            fallbackName = channel.name,
            nowMs = System.currentTimeMillis(),
        )

    suspend fun addM3uUrlPlaylist(
        name: String,
        url: String,
        onProgress: ((String) -> Unit)? = null,
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            require(name.isNotBlank()) { "Empty playlist name" }
            require(UrlValidator.isValidHttpUrl(url)) { "Invalid URL" }
            val entity = PlaylistEntity(
                name = name.trim(),
                sourceType = "M3U_URL",
                sourceUrl = url.trim(),
            )
            val id = playlistDao.insert(entity)
            try {
                val count = fetchAndStoreM3uUrl(id, url.trim(), onProgress)
                count
            } catch (e: Exception) {
                playlistDao.updateSyncStatus(id, 0, System.currentTimeMillis(), safeErrorMessage(e))
                throw e
            }
        }
    }

    suspend fun addM3uFilePlaylist(
        name: String,
        contentUri: Uri,
        onProgress: ((String) -> Unit)? = null,
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            require(name.isNotBlank()) { "Empty playlist name" }
            onProgress?.invoke("Reading playlist file…")
            val parsed = context.contentResolver.openInputStream(contentUri)?.use { stream ->
                InputStreamReader(stream, Charsets.UTF_8).use { reader ->
                    M3uParser.parseReader(reader)
                }
            } ?: throw IOException("Unable to read selected file")

            val id = playlistDao.insert(
                PlaylistEntity(
                    name = name.trim(),
                    sourceType = "M3U_FILE",
                    sourceUrl = contentUri.toString(),
                    channelCount = parsed.size,
                    lastRefreshedAt = System.currentTimeMillis(),
                ),
            )
            channelDao.replacePlaylistChannels(id, parsed.map { it.toEntity(id) })
            parsed.size
        }
    }

    suspend fun addXtreamPlaylist(
        name: String,
        serverUrl: String,
        username: String,
        password: String,
        onProgress: ((String) -> Unit)? = null,
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            require(name.isNotBlank()) { "Empty playlist name" }
            require(UrlValidator.isValidHttpUrl(serverUrl)) { "Invalid server URL" }
            require(username.isNotBlank() && password.isNotBlank()) { "Missing credentials" }

            val prefs = preferencesRepository.preferencesFlow.first()
            val client = HttpClientFactory.create(prefs.networkTimeoutSec, prefs.customUserAgent)
            val xtream = XtreamCodesClient(client)
            val channels = xtream.fetchAllChannels(serverUrl, username.trim(), password, onProgress)

            val encPassword = CredentialVault.encrypt(password)
            val id = playlistDao.insert(
                PlaylistEntity(
                    name = name.trim(),
                    sourceType = "XTREAM",
                    sourceUrl = UrlValidator.normalizeServerUrl(serverUrl),
                    username = username.trim(),
                    encryptedPassword = encPassword,
                    channelCount = channels.size,
                    lastRefreshedAt = System.currentTimeMillis(),
                ),
            )
            channelDao.replacePlaylistChannels(id, channels.map { it.toEntity(id) })
            channels.size
        }
    }

    suspend fun addStalkerMacPlaylist(
        name: String,
        portalUrl: String,
        macAddress: String,
        onProgress: ((String) -> Unit)? = null,
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val normalizedMac = StalkerPortalClient.normalizeMac(macAddress)
            require(name.isNotBlank()) { "Empty playlist name" }
            require(UrlValidator.isValidHttpUrl(portalUrl)) { "Invalid portal URL" }
            require(StalkerPortalClient.isValidMac(normalizedMac)) { "Invalid MAC address" }

            val prefs = preferencesRepository.preferencesFlow.first()
            val client = HttpClientFactory.create(prefs.networkTimeoutSec, StalkerPortalClient.STALKER_USER_AGENT)
            val result = StalkerPortalClient(client).fetchAllChannels(portalUrl.trim(), normalizedMac, onProgress)

            val encMac = CredentialVault.encrypt(normalizedMac)
            val id = playlistDao.insert(
                PlaylistEntity(
                    name = name.trim(),
                    sourceType = "STALKER_MAC",
                    sourceUrl = result.resolvedEndpoint,
                    username = normalizedMac,
                    encryptedPassword = encMac,
                    channelCount = result.channels.size,
                    lastRefreshedAt = System.currentTimeMillis(),
                ),
            )
            channelDao.replacePlaylistChannels(id, result.channels.map { it.toEntity(id) })
            result.channels.size
        }
    }

    suspend fun resolvePlayableUrl(channel: ChannelEntity): String = withContext(Dispatchers.IO) {
        if (!StalkerPortalClient.needsDynamicLink(channel.streamUrl)) {
            return@withContext channel.streamUrl
        }
        val playlist = playlistDao.getById(channel.playlistId)
            ?: throw IOException("Playlist not found for channel")
        if (playlist.sourceType != "STALKER_MAC") {
            return@withContext channel.streamUrl
        }
        val mac = playlist.username.ifBlank { CredentialVault.decrypt(playlist.encryptedPassword) }
        val prefs = preferencesRepository.preferencesFlow.first()
        val client = HttpClientFactory.create(prefs.networkTimeoutSec, StalkerPortalClient.STALKER_USER_AGENT)
        StalkerPortalClient(client).resolveStreamLink(
            portalUrl = playlist.sourceUrl,
            macAddress = mac,
            rawStreamUrl = channel.streamUrl,
            contentType = ContentType.fromKey(channel.contentType),
        )
    }

    suspend fun refreshPlaylist(
        playlist: PlaylistEntity,
        onProgress: ((String) -> Unit)? = null,
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val count = when (playlist.sourceType) {
                "M3U_URL" -> fetchAndStoreM3uUrl(playlist.id, playlist.sourceUrl, onProgress)
                "M3U_FILE" -> {
                    val uri = Uri.parse(playlist.sourceUrl)
                    val parsed = context.contentResolver.openInputStream(uri)?.use { stream ->
                        InputStreamReader(stream, Charsets.UTF_8).use { M3uParser.parseReader(it) }
                    } ?: throw IOException("Unable to re-read local playlist file")
                    channelDao.replacePlaylistChannels(playlist.id, parsed.map { it.toEntity(playlist.id) })
                    playlistDao.updateSyncStatus(playlist.id, parsed.size, System.currentTimeMillis(), null)
                    parsed.size
                }
                "XTREAM" -> {
                    val pw = CredentialVault.decrypt(playlist.encryptedPassword)
                    if (pw.isBlank()) throw IOException("Stored credentials unavailable")
                    val prefs = preferencesRepository.preferencesFlow.first()
                    val client = HttpClientFactory.create(prefs.networkTimeoutSec, prefs.customUserAgent)
                    val channels = XtreamCodesClient(client).fetchAllChannels(
                        playlist.sourceUrl,
                        playlist.username,
                        pw,
                        onProgress,
                    )
                    channelDao.replacePlaylistChannels(playlist.id, channels.map { it.toEntity(playlist.id) })
                    playlistDao.updateSyncStatus(playlist.id, channels.size, System.currentTimeMillis(), null)
                    channels.size
                }
                "STALKER_MAC" -> {
                    val mac = playlist.username.ifBlank { CredentialVault.decrypt(playlist.encryptedPassword) }
                    if (!StalkerPortalClient.isValidMac(mac)) throw IOException("Stored MAC address unavailable")
                    val prefs = preferencesRepository.preferencesFlow.first()
                    val client = HttpClientFactory.create(prefs.networkTimeoutSec, StalkerPortalClient.STALKER_USER_AGENT)
                    val result = StalkerPortalClient(client).fetchAllChannels(playlist.sourceUrl, mac, onProgress)
                    channelDao.replacePlaylistChannels(playlist.id, result.channels.map { it.toEntity(playlist.id) })
                    playlistDao.updateSyncStatus(playlist.id, result.channels.size, System.currentTimeMillis(), null)
                    result.channels.size
                }
                else -> 0
            }
            count
        }.onFailure { err ->
            playlistDao.updateSyncStatus(playlist.id, playlist.channelCount, System.currentTimeMillis(), safeErrorMessage(err))
        }
    }

    suspend fun renamePlaylist(id: Long, newName: String) = playlistDao.rename(id, newName.trim())

    suspend fun setPlaylistEnabled(id: Long, enabled: Boolean) = playlistDao.setEnabled(id, enabled)

    suspend fun deletePlaylist(id: Long) = playlistDao.deleteById(id)

    suspend fun updatePlaylistMeta(playlist: PlaylistEntity, newName: String, newUrl: String) {
        val updated = playlist.copy(
            name = newName.trim().ifBlank { playlist.name },
            sourceUrl = if (playlist.sourceType == "M3U_URL" || playlist.sourceType == "XTREAM" || playlist.sourceType == "STALKER_MAC") newUrl.trim() else playlist.sourceUrl,
        )
        playlistDao.update(updated)
    }

    suspend fun exportPlaylistAsM3u(playlistId: Long): String = withContext(Dispatchers.IO) {
        val channels = channelDao.getByPlaylistId(playlistId).map {
            ParsedChannel(
                channelNumber = it.channelNumber,
                name = it.name,
                groupTitle = it.groupTitle,
                contentType = ContentType.fromKey(it.contentType),
                streamUrl = it.streamUrl,
                logoUrl = it.logoUrl,
                tvgId = it.tvgId,
                tvgName = it.tvgName,
                userAgent = it.userAgent,
                referrer = it.referrer,
            )
        }
        M3uParser.exportToM3u(channels)
    }

    private suspend fun fetchAndStoreM3uUrl(
        playlistId: Long,
        url: String,
        onProgress: ((String) -> Unit)?,
    ): Int {
        onProgress?.invoke("Downloading playlist…")
        val prefs = preferencesRepository.preferencesFlow.first()
        val client = HttpClientFactory.create(prefs.networkTimeoutSec, prefs.customUserAgent)
        val request = Request.Builder().url(url).get().build()
        val parsed = client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code}")
            }
            val body = response.body ?: throw IOException("Empty response body")
            onProgress?.invoke("Parsing M3U entries…")
            body.charStream().use { reader -> M3uParser.parseReader(reader) }
        }
        channelDao.replacePlaylistChannels(playlistId, parsed.map { it.toEntity(playlistId) })
        playlistDao.updateSyncStatus(playlistId, parsed.size, System.currentTimeMillis(), null)
        return parsed.size
    }

    // --- Channel Actions ---

    suspend fun getChannelById(id: Long): ChannelEntity? = channelDao.getById(id)

    suspend fun toggleFavorite(channel: ChannelEntity) {
        channelDao.setFavorite(channel.id, !channel.isFavorite)
    }

    suspend fun swapChannelSortOrder(first: ChannelEntity, second: ChannelEntity) {
        val firstOrder = first.sortOrder
        val secondOrder = second.sortOrder
        val finalFirst = if (firstOrder == secondOrder) secondOrder + 1 else secondOrder
        val finalSecond = if (firstOrder == secondOrder) firstOrder else firstOrder
        channelDao.updateSortOrder(first.id, finalFirst)
        channelDao.updateSortOrder(second.id, finalSecond)
    }

    suspend fun recordChannelWatched(channel: ChannelEntity, positionMs: Long = 0L, durationMs: Long = 0L) {
        val now = System.currentTimeMillis()
        channelDao.markWatched(channel.id, now, positionMs)
        preferencesRepository.setLastWatchedChannelId(channel.id)
        watchHistoryDao.insert(
            WatchHistoryEntity(
                channelId = channel.id,
                title = channel.name,
                groupTitle = channel.groupTitle,
                streamUrl = channel.streamUrl,
                logoUrl = channel.logoUrl,
                contentType = channel.contentType,
                positionMs = positionMs,
                durationMs = durationMs,
                watchedAt = now,
            ),
        )
    }

    suspend fun updateChannelDrm(
        channelId: Long,
        scheme: DrmScheme,
        licenseUrl: String,
        headers: Map<String, String>,
    ) {
        val encHeaders = if (headers.isEmpty()) "" else CredentialVault.encrypt(M3uParser.encodeHeadersToJson(headers))
        channelDao.updateDrmConfig(channelId, scheme.key, licenseUrl.trim(), encHeaders)
    }

    suspend fun hideGroup(groupName: String) {
        hiddenGroupDao.hide(HiddenGroupEntity(groupName))
    }

    suspend fun showGroup(groupName: String) {
        hiddenGroupDao.show(groupName)
    }

    suspend fun clearHistory() = watchHistoryDao.clearAll()

    // --- EPG XMLTV ---

    suspend fun addEpgUrl(name: String, url: String): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            require(UrlValidator.isValidHttpUrl(url)) { "Invalid XMLTV URL" }
            val id = epgDao.insertSource(
                EpgSourceEntity(
                    name = name.ifBlank { "XMLTV" }.trim(),
                    sourceType = "XMLTV_URL",
                    sourceUrl = url.trim(),
                ),
            )
            try {
                refreshEpgSourceInternal(id, "XMLTV_URL", url.trim())
            } catch (e: Exception) {
                epgDao.updateSourceStatus(id, 0, System.currentTimeMillis(), safeErrorMessage(e))
                throw e
            }
        }
    }

    suspend fun addEpgFile(name: String, contentUri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val id = epgDao.insertSource(
                EpgSourceEntity(
                    name = name.ifBlank { "XMLTV File" }.trim(),
                    sourceType = "XMLTV_FILE",
                    sourceUrl = contentUri.toString(),
                ),
            )
            refreshEpgSourceInternal(id, "XMLTV_FILE", contentUri.toString())
        }
    }

    suspend fun refreshEpgSource(source: EpgSourceEntity): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            refreshEpgSourceInternal(source.id, source.sourceType, source.sourceUrl)
        }.onFailure { err ->
            epgDao.updateSourceStatus(source.id, source.programCount, System.currentTimeMillis(), safeErrorMessage(err))
        }
    }

    suspend fun deleteEpgSource(sourceId: Long) = epgDao.deleteSource(sourceId)

    private suspend fun refreshEpgSourceInternal(sourceId: Long, sourceType: String, url: String): Int {
        val parsed = if (sourceType == "XMLTV_FILE") {
            val uri = Uri.parse(url)
            context.contentResolver.openInputStream(uri)?.use { stream ->
                InputStreamReader(stream, Charsets.UTF_8).use { XmltvParser.parseReader(it) }
            } ?: throw IOException("Unable to read XMLTV file")
        } else {
            val prefs = preferencesRepository.preferencesFlow.first()
            val client = HttpClientFactory.create(prefs.networkTimeoutSec, prefs.customUserAgent)
            val req = Request.Builder().url(url).get().build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) throw IOException("HTTP ${res.code}")
                val body = res.body ?: throw IOException("Empty XMLTV body")
                body.charStream().use { XmltvParser.parseReader(it) }
            }
        }

        val entities = parsed.programs.map { prog ->
            EpgProgramEntity(
                epgSourceId = sourceId,
                channelId = prog.channelId,
                channelDisplayName = parsed.channelNames[prog.channelId].orEmpty(),
                title = prog.title,
                description = prog.description,
                category = prog.category,
                startTimeMs = prog.startTimeMs,
                endTimeMs = prog.endTimeMs,
            )
        }
        epgDao.replacePrograms(sourceId, entities)
        epgDao.updateSourceStatus(sourceId, entities.size, System.currentTimeMillis(), null)
        return entities.size
    }

    // --- Local Media ---

    suspend fun recordLocalMedia(
        uri: String,
        displayName: String,
        mimeType: String,
        sizeBytes: Long,
        positionMs: Long = 0L,
        durationMs: Long = 0L,
    ) {
        val existing = localMediaDao.getByUri(uri)
        localMediaDao.upsert(
            LocalMediaEntity(
                id = existing?.id ?: 0L,
                uri = uri,
                displayName = displayName,
                mimeType = mimeType,
                sizeBytes = sizeBytes,
                lastPositionMs = if (positionMs > 0L) positionMs else existing?.lastPositionMs ?: 0L,
                durationMs = if (durationMs > 0L) durationMs else existing?.durationMs ?: 0L,
                lastPlayedAt = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun updateLocalMediaProgress(uri: String, positionMs: Long, durationMs: Long) {
        localMediaDao.updateProgress(uri, positionMs, durationMs, System.currentTimeMillis())
    }

    suspend fun deleteLocalMediaEntry(id: Long) = localMediaDao.deleteById(id)

    // --- Backup & Restore ---

    suspend fun buildBackupJson(
        includeHistory: Boolean,
        encryptionPassword: String?,
    ): String = withContext(Dispatchers.IO) {
        val prefs = preferencesRepository.preferencesFlow.first()
        BackupManager.exportJson(
            playlists = playlistDao.getAll(),
            favoriteUrls = channelDao.getFavoriteStreamUrls(),
            hiddenGroups = hiddenGroupDao.getAllHiddenNames(),
            epgSources = epgDao.getAllSources(),
            history = if (includeHistory) watchHistoryDao.getAll() else emptyList(),
            preferences = prefs,
            includeHistory = includeHistory,
            encryptionPassword = encryptionPassword,
        )
    }

    suspend fun restoreFromBackupJson(
        json: String,
        decryptionPassword: String?,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val backup = BackupManager.parseAndValidate(json, decryptionPassword)
            backup.playlists.forEach { playlistDao.insert(it) }
            backup.hiddenGroups.forEach { hiddenGroupDao.hide(HiddenGroupEntity(it)) }
            backup.epgSources.forEach { epgDao.insertSource(it) }
            if (backup.favoriteUrls.isNotEmpty()) {
                backup.favoriteUrls.chunked(200).forEach { channelDao.markFavoritesByUrls(it) }
            }
            backup.history.forEach { watchHistoryDao.insert(it) }
            backup.preferences?.let { preferencesRepository.restoreFromBackup(it) }
            "Playlists: ${backup.playlists.size}, Favorites: ${backup.favoriteUrls.size}, Hidden: ${backup.hiddenGroups.size}"
        }
    }

    suspend fun refreshAllEnabledSources() = withContext(Dispatchers.IO) {
        playlistDao.getAll().filter { it.isEnabled && it.sourceType != "M3U_FILE" }.forEach {
            runCatching { refreshPlaylist(it) }
        }
        epgDao.getAllSources().filter { it.sourceType == "XMLTV_URL" }.forEach {
            runCatching { refreshEpgSource(it) }
        }
    }

    private fun ParsedChannel.toEntity(playlistId: Long): ChannelEntity {
        val encHeaders = if (drmHeaders.isEmpty()) "" else CredentialVault.encrypt(M3uParser.encodeHeadersToJson(drmHeaders))
        return ChannelEntity(
            playlistId = playlistId,
            channelNumber = channelNumber,
            name = name,
            groupTitle = groupTitle,
            contentType = contentType.key,
            streamUrl = streamUrl,
            logoUrl = logoUrl,
            tvgId = tvgId,
            tvgName = tvgName,
            userAgent = userAgent,
            referrer = referrer,
            drmScheme = drmScheme.key,
            drmLicenseUrl = drmLicenseUrl,
            encryptedDrmHeaders = encHeaders,
        )
    }

    private fun safeErrorMessage(error: Throwable): String {
        val raw = error.message?.take(120).orEmpty()
        return raw.ifBlank { error.javaClass.simpleName }
    }
}
