package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import coil.Coil
import com.example.IptvApplication
import com.example.R
import com.example.core.common.DeviceCapabilities
import com.example.core.database.ChannelEntity
import com.example.core.database.EpgProgramEntity
import com.example.core.database.EpgSourceEntity
import com.example.core.database.LocalMediaEntity
import com.example.core.database.PlaylistEntity
import com.example.core.database.WatchHistoryEntity
import com.example.core.datastore.BufferProfile
import com.example.core.datastore.OrientationMode
import com.example.core.datastore.SortMode
import com.example.core.datastore.UserPreferences
import com.example.core.network.DevicePairingManager
import com.example.core.network.M3uParser
import com.example.core.network.NetworkMonitor
import com.example.core.network.NetworkSnapshot
import com.example.core.network.StalkerPortalClient
import com.example.core.player.SleepTimerManager
import com.example.core.security.CredentialVault
import com.example.domain.model.ContentType
import com.example.domain.model.DrmScheme
import com.example.domain.model.PlaybackRequest
import com.example.ui.theme.AccentOption
import com.example.ui.theme.KurdishFontOption
import com.example.ui.theme.ThemeMode
import com.example.work.PlaylistRefreshWorker
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class OperationStatus(
    val isBusy: Boolean = false,
    val progressMessage: String = "",
    val feedbackMessage: String? = null,
    val isError: Boolean = false,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as IptvApplication
    private val repository = app.repository
    private val prefsRepo = app.preferencesRepository

    val deviceCapabilities: DeviceCapabilities = app.deviceCapabilities
    val sleepTimer = SleepTimerManager(viewModelScope)

    // Real network monitor — pauses automatically 5s after all UI subscribers stop
    val networkSnapshot: StateFlow<NetworkSnapshot> = NetworkMonitor.observeNetwork(app, intervalMs = 1500L)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NetworkSnapshot())

    private val _measuredLatencyMs = MutableStateFlow<Int?>(null)
    val measuredLatencyMs: StateFlow<Int?> = _measuredLatencyMs.asStateFlow()

    private val _isTestingLatency = MutableStateFlow(false)
    val isTestingLatency: StateFlow<Boolean> = _isTestingLatency.asStateFlow()

    private val _latencyTestAttempted = MutableStateFlow(false)
    val latencyTestAttempted: StateFlow<Boolean> = _latencyTestAttempted.asStateFlow()

    private val _selectedPreviewChannel = MutableStateFlow<ChannelEntity?>(null)
    val selectedPreviewChannel: StateFlow<ChannelEntity?> = _selectedPreviewChannel.asStateFlow()

    val preferences: StateFlow<UserPreferences> = prefsRepo.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserPreferences())

    val playlists: StateFlow<List<PlaylistEntity>> = repository.playlistsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val allChannels: StateFlow<List<ChannelEntity>> = repository.channelsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val favorites: StateFlow<List<ChannelEntity>> = repository.favoritesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val recentlyWatched: StateFlow<List<ChannelEntity>> = repository.recentlyWatchedFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val allGroups: StateFlow<List<String>> = repository.allGroupsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val hiddenGroups: StateFlow<List<String>> = repository.hiddenGroupsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val totalChannelCount: StateFlow<Int> = repository.totalChannelCountFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val favoriteCount: StateFlow<Int> = repository.favoriteCountFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val epgSources: StateFlow<List<EpgSourceEntity>> = repository.epgSourcesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val epgTotalCount: StateFlow<Int> = repository.epgCountFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val watchHistory: StateFlow<List<WatchHistoryEntity>> = repository.watchHistoryFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val localMedia: StateFlow<List<LocalMediaEntity>> = repository.localMediaFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // Channel browsing filters
    private val _selectedContentType = MutableStateFlow(ContentType.LIVE)
    val selectedContentType: StateFlow<ContentType> = _selectedContentType.asStateFlow()

    private val _selectedGroup = MutableStateFlow("")
    val selectedGroup: StateFlow<String> = _selectedGroup.asStateFlow()

    private val _channelSearchQuery = MutableStateFlow("")
    val channelSearchQuery: StateFlow<String> = _channelSearchQuery.asStateFlow()

    val filteredChannels: StateFlow<List<ChannelEntity>> = combine(
        allChannels,
        hiddenGroups,
        _selectedContentType,
        _selectedGroup,
        _channelSearchQuery,
        preferences,
    ) { args ->
        @Suppress("UNCHECKED_CAST")
        val channels = args[0] as List<ChannelEntity>
        @Suppress("UNCHECKED_CAST")
        val hidden = (args[1] as List<String>).toSet()
        val contentType = args[2] as ContentType
        val group = args[3] as String
        val query = (args[4] as String).trim()
        val prefs = args[5] as UserPreferences

        val filtered = channels.filter { ch ->
            ch.contentType == contentType.key &&
                !hidden.contains(ch.groupTitle) &&
                (group.isEmpty() || ch.groupTitle == group) &&
                (query.isEmpty() || ch.name.contains(query, ignoreCase = true) || ch.groupTitle.contains(query, ignoreCase = true))
        }

        when (prefs.channelSortMode) {
            SortMode.DEFAULT -> filtered
            SortMode.NAME_ASC -> filtered.sortedBy { it.name.lowercase() }
            SortMode.NAME_DESC -> filtered.sortedByDescending { it.name.lowercase() }
            SortMode.RECENT -> filtered.sortedByDescending { it.lastWatchedAt }
            SortMode.CUSTOM -> filtered.sortedBy { it.sortOrder }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // EPG state
    private val _epgSearchQuery = MutableStateFlow("")
    val epgSearchQuery: StateFlow<String> = _epgSearchQuery.asStateFlow()

    val epgPrograms: StateFlow<List<EpgProgramEntity>> = _epgSearchQuery
        .let { queryFlow ->
            val now = System.currentTimeMillis()
            combine(
                queryFlow,
                repository.observeEpgWindow(now - 3_600_000L, now + 24 * 3_600_000L),
            ) { q, window ->
                val trimmed = q.trim()
                if (trimmed.isEmpty()) window
                else window.filter {
                    it.title.contains(trimmed, ignoreCase = true) ||
                        it.description.contains(trimmed, ignoreCase = true) ||
                        it.channelDisplayName.contains(trimmed, ignoreCase = true)
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // Active Playback Request
    private val _activePlayback = MutableStateFlow<PlaybackRequest?>(null)
    val activePlayback: StateFlow<PlaybackRequest?> = _activePlayback.asStateFlow()

    // Operation status / snackbars
    private val _opStatus = MutableStateFlow(OperationStatus())
    val opStatus: StateFlow<OperationStatus> = _opStatus.asStateFlow()

    // Android TV Pairing state
    private val _pairingSession = MutableStateFlow<DevicePairingManager.PairingSession?>(null)
    val pairingSession: StateFlow<DevicePairingManager.PairingSession?> = _pairingSession.asStateFlow()
    private var pairingJob: Job? = null
    private var importJob: Job? = null

    fun clearFeedback() {
        _opStatus.value = _opStatus.value.copy(feedbackMessage = null, isError = false)
    }

    fun postMessage(message: String, isError: Boolean = false) {
        _opStatus.value = _opStatus.value.copy(feedbackMessage = message, isError = isError)
    }

    // --- Channel filtering & actions ---

    fun selectContentType(type: ContentType) {
        _selectedContentType.value = type
        _selectedGroup.value = ""
    }

    fun selectGroup(group: String) {
        _selectedGroup.value = group
    }

    fun selectPreviewChannel(channel: ChannelEntity?) {
        _selectedPreviewChannel.value = channel
    }

    fun measureNetworkLatency() {
        if (_isTestingLatency.value) return
        viewModelScope.launch {
            _isTestingLatency.value = true
            _latencyTestAttempted.value = true
            _measuredLatencyMs.value = NetworkMonitor.measureLatencyMs()
            _isTestingLatency.value = false
        }
    }

    fun updateChannelSearch(query: String) {
        _channelSearchQuery.value = query
    }

    fun updateEpgSearch(query: String) {
        _epgSearchQuery.value = query
    }

    fun toggleFavorite(channel: ChannelEntity) {
        viewModelScope.launch { repository.toggleFavorite(channel) }
    }

    fun moveChannelUp(channel: ChannelEntity) {
        viewModelScope.launch {
            val list = filteredChannels.value
            val idx = list.indexOfFirst { it.id == channel.id }
            if (idx > 0) {
                prefsRepo.setSortMode(SortMode.CUSTOM)
                repository.swapChannelSortOrder(channel, list[idx - 1])
            }
        }
    }

    fun moveChannelDown(channel: ChannelEntity) {
        viewModelScope.launch {
            val list = filteredChannels.value
            val idx = list.indexOfFirst { it.id == channel.id }
            if (idx in 0 until list.lastIndex) {
                prefsRepo.setSortMode(SortMode.CUSTOM)
                repository.swapChannelSortOrder(channel, list[idx + 1])
            }
        }
    }

    fun hideGroup(group: String) {
        viewModelScope.launch {
            repository.hideGroup(group)
            if (_selectedGroup.value == group) _selectedGroup.value = ""
        }
    }

    fun showGroup(group: String) {
        viewModelScope.launch { repository.showGroup(group) }
    }

    fun updateChannelDrm(channelId: Long, scheme: DrmScheme, licenseUrl: String, headersText: String) {
        val headers = parseHeadersBlock(headersText)
        viewModelScope.launch {
            repository.updateChannelDrm(channelId, scheme, licenseUrl, headers)
            postMessage(app.getString(R.string.feedback_drm_saved))
        }
    }

    private fun parseHeadersBlock(raw: String): Map<String, String> {
        val map = mutableMapOf<String, String>()
        raw.lines().forEach { line ->
            val idx = line.indexOf(':')
            if (idx > 0 && idx < line.lastIndex) {
                map[line.substring(0, idx).trim()] = line.substring(idx + 1).trim()
            }
        }
        return map
    }

    // --- Playback control ---

    suspend fun buildPlaybackRequest(channel: ChannelEntity): Result<PlaybackRequest> {
        return runCatching {
            val streamUrl = if (StalkerPortalClient.needsDynamicLink(channel.streamUrl)) {
                repository.resolvePlayableUrl(channel)
            } else {
                channel.streamUrl
            }
            val headersJson = CredentialVault.decrypt(channel.encryptedDrmHeaders)
            val headers = M3uParser.decodeHeadersFromJson(headersJson)
            PlaybackRequest(
                channelId = channel.id,
                title = channel.name,
                streamUrl = streamUrl,
                contentType = ContentType.fromKey(channel.contentType),
                logoUrl = channel.logoUrl,
                groupTitle = channel.groupTitle,
                userAgent = channel.userAgent,
                referrer = channel.referrer,
                drmScheme = DrmScheme.fromKey(channel.drmScheme),
                drmLicenseUrl = channel.drmLicenseUrl,
                drmHeaders = headers,
                resumePositionMs = if (channel.contentType != ContentType.LIVE.key) channel.lastPositionMs else 0L,
            )
        }
    }

    fun openChannelPlayback(channel: ChannelEntity) {
        if (StalkerPortalClient.needsDynamicLink(channel.streamUrl)) {
            viewModelScope.launch {
                _opStatus.value = OperationStatus(isBusy = true, progressMessage = app.getString(R.string.feedback_mac_resolving))
                runCatching { repository.resolvePlayableUrl(channel) }
                    .onSuccess { resolvedUrl ->
                        _opStatus.value = OperationStatus(isBusy = false)
                        launchPlaybackRequest(channel, resolvedUrl)
                    }
                    .onFailure { err ->
                        if (err is kotlinx.coroutines.CancellationException) throw err
                        _opStatus.value = OperationStatus(
                            feedbackMessage = err.message ?: app.getString(R.string.feedback_mac_error),
                            isError = true,
                        )
                    }
            }
        } else {
            launchPlaybackRequest(channel, channel.streamUrl)
        }
    }

    private fun launchPlaybackRequest(channel: ChannelEntity, streamUrl: String) {
        val headersJson = CredentialVault.decrypt(channel.encryptedDrmHeaders)
        val headers = M3uParser.decodeHeadersFromJson(headersJson)
        val req = PlaybackRequest(
            channelId = channel.id,
            title = channel.name,
            streamUrl = streamUrl,
            contentType = ContentType.fromKey(channel.contentType),
            logoUrl = channel.logoUrl,
            groupTitle = channel.groupTitle,
            userAgent = channel.userAgent,
            referrer = channel.referrer,
            drmScheme = DrmScheme.fromKey(channel.drmScheme),
            drmLicenseUrl = channel.drmLicenseUrl,
            drmHeaders = headers,
            resumePositionMs = if (channel.contentType != ContentType.LIVE.key) channel.lastPositionMs else 0L,
        )
        _activePlayback.value = req
        viewModelScope.launch { repository.recordChannelWatched(channel) }
    }

    fun openLocalMediaPlayback(item: LocalMediaEntity) {
        _activePlayback.value = PlaybackRequest(
            channelId = null,
            title = item.displayName,
            streamUrl = item.uri,
            contentType = ContentType.VOD,
            resumePositionMs = item.lastPositionMs,
            isLocalUri = true,
        )
    }

    fun openLocalUriPlayback(uri: Uri, displayName: String, mimeType: String, sizeBytes: Long) {
        viewModelScope.launch {
            repository.recordLocalMedia(uri.toString(), displayName, mimeType, sizeBytes)
        }
        _activePlayback.value = PlaybackRequest(
            channelId = null,
            title = displayName,
            streamUrl = uri.toString(),
            contentType = ContentType.VOD,
            isLocalUri = true,
        )
    }

    fun playHistoryItem(item: WatchHistoryEntity) {
        _activePlayback.value = PlaybackRequest(
            channelId = item.channelId,
            title = item.title,
            streamUrl = item.streamUrl,
            contentType = ContentType.fromKey(item.contentType),
            logoUrl = item.logoUrl,
            groupTitle = item.groupTitle,
            resumePositionMs = if (item.contentType != ContentType.LIVE.key) item.positionMs else 0L,
        )
    }

    fun persistPlaybackProgress(req: PlaybackRequest, positionMs: Long, durationMs: Long) {
        viewModelScope.launch {
            if (req.isLocalUri) {
                repository.updateLocalMediaProgress(req.streamUrl, positionMs, durationMs)
            } else if (req.channelId != null) {
                repository.getChannelById(req.channelId)?.let { ch ->
                    repository.recordChannelWatched(ch, positionMs, durationMs)
                }
            }
        }
    }

    fun playAdjacentChannel(offset: Int): Boolean {
        val currentId = _activePlayback.value?.channelId ?: return false
        val list = filteredChannels.value.ifEmpty { allChannels.value }
        val idx = list.indexOfFirst { it.id == currentId }
        if (idx < 0 || list.size <= 1) return false
        val target = list[(idx + offset + list.size) % list.size]
        openChannelPlayback(target)
        return true
    }

    fun clearActivePlayback() {
        _activePlayback.value = null
    }

    // --- Playlists ---

    fun addM3uUrl(name: String, url: String) {
        importJob?.cancel()
        importJob = viewModelScope.launch {
            _opStatus.value = OperationStatus(isBusy = true, progressMessage = app.getString(R.string.playlist_status_loading))
            repository.addM3uUrlPlaylist(name, url) { msg ->
                _opStatus.value = OperationStatus(isBusy = true, progressMessage = msg)
            }.onSuccess { count ->
                _opStatus.value = OperationStatus(feedbackMessage = app.getString(R.string.feedback_channels_imported, count), isError = false)
            }.onFailure { err ->
                if (err is kotlinx.coroutines.CancellationException) throw err
                _opStatus.value = OperationStatus(feedbackMessage = err.message ?: app.getString(R.string.feedback_import_failed), isError = true)
            }
        }
    }

    fun addM3uFile(name: String, uri: Uri) {
        importJob?.cancel()
        importJob = viewModelScope.launch {
            _opStatus.value = OperationStatus(isBusy = true, progressMessage = app.getString(R.string.playlist_status_loading))
            repository.addM3uFilePlaylist(name, uri) { msg ->
                _opStatus.value = OperationStatus(isBusy = true, progressMessage = msg)
            }.onSuccess { count ->
                _opStatus.value = OperationStatus(feedbackMessage = app.getString(R.string.feedback_channels_imported, count), isError = false)
            }.onFailure { err ->
                if (err is kotlinx.coroutines.CancellationException) throw err
                _opStatus.value = OperationStatus(feedbackMessage = err.message ?: app.getString(R.string.feedback_import_failed), isError = true)
            }
        }
    }

    fun addXtream(name: String, server: String, username: String, password: String) {
        importJob?.cancel()
        importJob = viewModelScope.launch {
            _opStatus.value = OperationStatus(isBusy = true, progressMessage = app.getString(R.string.playlist_status_loading))
            repository.addXtreamPlaylist(name, server, username, password) { msg ->
                _opStatus.value = OperationStatus(isBusy = true, progressMessage = msg)
            }.onSuccess { count ->
                _opStatus.value = OperationStatus(feedbackMessage = app.getString(R.string.feedback_channels_imported, count), isError = false)
            }.onFailure { err ->
                if (err is kotlinx.coroutines.CancellationException) throw err
                _opStatus.value = OperationStatus(feedbackMessage = err.message ?: app.getString(R.string.feedback_import_failed), isError = true)
            }
        }
    }

    fun addStalkerMac(name: String, portalUrl: String, macAddress: String) {
        importJob?.cancel()
        importJob = viewModelScope.launch {
            _opStatus.value = OperationStatus(isBusy = true, progressMessage = app.getString(R.string.feedback_mac_resolving))
            repository.addStalkerMacPlaylist(name, portalUrl, macAddress) { msg ->
                _opStatus.value = OperationStatus(isBusy = true, progressMessage = msg)
            }.onSuccess { count ->
                _opStatus.value = OperationStatus(feedbackMessage = app.getString(R.string.feedback_channels_imported, count), isError = false)
            }.onFailure { err ->
                if (err is kotlinx.coroutines.CancellationException) throw err
                _opStatus.value = OperationStatus(feedbackMessage = err.message ?: app.getString(R.string.feedback_mac_error), isError = true)
            }
        }
    }

    fun cancelActiveImport() {
        importJob?.cancel()
        _opStatus.value = OperationStatus(isBusy = false)
    }

    fun refreshPlaylist(playlist: PlaylistEntity) {
        viewModelScope.launch {
            _opStatus.value = OperationStatus(isBusy = true, progressMessage = playlist.name)
            repository.refreshPlaylist(playlist) { msg ->
                _opStatus.value = OperationStatus(isBusy = true, progressMessage = msg)
            }.onSuccess { count ->
                _opStatus.value = OperationStatus(feedbackMessage = app.getString(R.string.feedback_channels_refreshed, count), isError = false)
            }.onFailure { err ->
                if (err is kotlinx.coroutines.CancellationException) throw err
                _opStatus.value = OperationStatus(feedbackMessage = err.message ?: app.getString(R.string.feedback_refresh_failed), isError = true)
            }
        }
    }

    fun togglePlaylistEnabled(playlist: PlaylistEntity) {
        viewModelScope.launch { repository.setPlaylistEnabled(playlist.id, !playlist.isEnabled) }
    }

    fun editPlaylist(playlist: PlaylistEntity, newName: String, newUrl: String) {
        viewModelScope.launch { repository.updatePlaylistMeta(playlist, newName, newUrl) }
    }

    fun deletePlaylist(playlist: PlaylistEntity) {
        viewModelScope.launch { repository.deletePlaylist(playlist.id) }
    }

    suspend fun exportPlaylistM3u(playlistId: Long): String = repository.exportPlaylistAsM3u(playlistId)

    // --- EPG ---

    fun addEpgUrl(name: String, url: String) {
        viewModelScope.launch {
            _opStatus.value = OperationStatus(isBusy = true, progressMessage = "XMLTV…")
            repository.addEpgUrl(name, url)
                .onSuccess { count -> _opStatus.value = OperationStatus(feedbackMessage = app.getString(R.string.feedback_epg_imported, count)) }
                .onFailure { err ->
                    if (err is kotlinx.coroutines.CancellationException) throw err
                    _opStatus.value = OperationStatus(feedbackMessage = err.message ?: app.getString(R.string.feedback_epg_error), isError = true)
                }
        }
    }

    fun addEpgFile(name: String, uri: Uri) {
        viewModelScope.launch {
            _opStatus.value = OperationStatus(isBusy = true, progressMessage = "XMLTV…")
            repository.addEpgFile(name, uri)
                .onSuccess { count -> _opStatus.value = OperationStatus(feedbackMessage = app.getString(R.string.feedback_epg_imported, count)) }
                .onFailure { err ->
                    if (err is kotlinx.coroutines.CancellationException) throw err
                    _opStatus.value = OperationStatus(feedbackMessage = err.message ?: app.getString(R.string.feedback_epg_error), isError = true)
                }
        }
    }

    fun refreshEpgSource(source: EpgSourceEntity) {
        viewModelScope.launch {
            _opStatus.value = OperationStatus(isBusy = true, progressMessage = source.name)
            repository.refreshEpgSource(source)
                .onSuccess { count -> _opStatus.value = OperationStatus(feedbackMessage = app.getString(R.string.feedback_epg_imported, count)) }
                .onFailure { err ->
                    if (err is kotlinx.coroutines.CancellationException) throw err
                    _opStatus.value = OperationStatus(feedbackMessage = err.message ?: app.getString(R.string.feedback_epg_error), isError = true)
                }
        }
    }

    fun deleteEpgSource(id: Long) {
        viewModelScope.launch { repository.deleteEpgSource(id) }
    }

    // --- History & Local media ---

    fun clearHistory() {
        viewModelScope.launch { repository.clearHistory() }
    }

    fun deleteLocalMedia(id: Long) {
        viewModelScope.launch { repository.deleteLocalMediaEntry(id) }
    }

    // --- Backup & Restore ---

    suspend fun generateBackupJson(includeHistory: Boolean, password: String?): String =
        repository.buildBackupJson(includeHistory, password)

    fun restoreBackup(json: String, password: String?) {
        viewModelScope.launch {
            _opStatus.value = OperationStatus(isBusy = true, progressMessage = "...")
            repository.restoreFromBackupJson(json, password)
                .onSuccess { summary -> _opStatus.value = OperationStatus(feedbackMessage = summary) }
                .onFailure { err ->
                    if (err is kotlinx.coroutines.CancellationException) throw err
                    _opStatus.value = OperationStatus(feedbackMessage = err.message ?: app.getString(R.string.feedback_restore_failed), isError = true)
                }
        }
    }

    // --- Device Pairing (Local Network) ---

    fun startPairingReceiver() {
        pairingJob?.cancel()
        val session = DevicePairingManager.generateSession()
        _pairingSession.value = session
        pairingJob = viewModelScope.launch {
            DevicePairingManager.receiveEncryptedPayload(session.port, session.code, session.expiresAtMs)
                .onSuccess { payload ->
                    repository.restoreFromBackupJson(payload, session.code)
                    prefsRepo.setPairedDeviceLabel("TV / Mobile")
                    _opStatus.value = OperationStatus(feedbackMessage = app.getString(R.string.feedback_pairing_done))
                    _pairingSession.value = null
                }
                .onFailure { err ->
                    if (err is kotlinx.coroutines.CancellationException) {
                        _pairingSession.value = null
                        throw err
                    }
                    _opStatus.value = OperationStatus(feedbackMessage = err.message ?: app.getString(R.string.feedback_pairing_timeout), isError = true)
                    _pairingSession.value = null
                }
        }
    }

    fun sendToPairedDevice(hostIp: String, code: String) {
        viewModelScope.launch {
            _opStatus.value = OperationStatus(isBusy = true, progressMessage = "…")
            val json = runCatching {
                repository.buildBackupJson(includeHistory = false, encryptionPassword = code)
            }.getOrElse { err ->
                if (err is kotlinx.coroutines.CancellationException) throw err
                _opStatus.value = OperationStatus(feedbackMessage = err.message ?: app.getString(R.string.feedback_restore_failed), isError = true)
                return@launch
            }
            DevicePairingManager.sendEncryptedPayload(hostIp, DevicePairingManager.DEFAULT_PORT, code, json)
                .onSuccess {
                    prefsRepo.setPairedDeviceLabel(hostIp.trim())
                    _opStatus.value = OperationStatus(feedbackMessage = app.getString(R.string.feedback_pairing_sent))
                }
                .onFailure { err ->
                    if (err is kotlinx.coroutines.CancellationException) throw err
                    _opStatus.value = OperationStatus(feedbackMessage = err.message ?: app.getString(R.string.feedback_connection_failed), isError = true)
                }
        }
    }

    fun cancelPairing() {
        pairingJob?.cancel()
        _pairingSession.value = null
    }

    fun unlinkDevice() {
        viewModelScope.launch { prefsRepo.setPairedDeviceLabel("") }
    }

    // --- Settings ---

    fun setLanguage(code: String) = viewModelScope.launch { prefsRepo.setLanguage(code) }
    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { prefsRepo.setThemeMode(mode) }
    fun setAccent(accent: AccentOption) = viewModelScope.launch { prefsRepo.setAccent(accent) }
    fun setFontOption(font: KurdishFontOption) = viewModelScope.launch { prefsRepo.setFontOption(font) }
    fun setOrientationMode(mode: OrientationMode) = viewModelScope.launch { prefsRepo.setOrientationMode(mode) }
    fun setHardwareDecoder(enabled: Boolean) = viewModelScope.launch { prefsRepo.setHardwareDecoder(enabled) }
    fun setBufferProfile(profile: BufferProfile) = viewModelScope.launch { prefsRepo.setBufferProfile(profile) }
    fun setAutoReconnect(enabled: Boolean) = viewModelScope.launch { prefsRepo.setAutoReconnect(enabled) }
    fun setKeepScreenOn(enabled: Boolean) = viewModelScope.launch { prefsRepo.setKeepScreenOn(enabled) }
    fun setSubtitleSize(size: Float) = viewModelScope.launch { prefsRepo.setSubtitleSizeSp(size) }
    fun setAudioDelay(ms: Int) = viewModelScope.launch { prefsRepo.setAudioDelayMs(ms) }
    fun setSubtitleDelay(ms: Int) = viewModelScope.launch { prefsRepo.setSubtitleDelayMs(ms) }
    fun setNetworkTimeout(sec: Int) = viewModelScope.launch { prefsRepo.setNetworkTimeoutSec(sec) }
    fun setCustomUserAgent(ua: String) = viewModelScope.launch { prefsRepo.setCustomUserAgent(ua) }
    fun setLogoCacheLimitMb(mb: Int) = viewModelScope.launch { prefsRepo.setLogoCacheLimitMb(mb) }
    fun setLowRamMode(enabled: Boolean) = viewModelScope.launch { prefsRepo.setLowRamMode(enabled) }
    fun setSortMode(mode: SortMode) = viewModelScope.launch { prefsRepo.setSortMode(mode) }
    fun setMultiViewCount(count: Int) = viewModelScope.launch { prefsRepo.setMultiViewCount(count) }

    fun setAutoRefreshHours(hours: Int) {
        viewModelScope.launch {
            prefsRepo.setAutoRefreshHours(hours)
            runCatching { PlaylistRefreshWorker.schedule(app, hours) }
        }
    }

    @OptIn(coil.annotation.ExperimentalCoilApi::class)
    fun clearImageCache() {
        runCatching {
            val loader = Coil.imageLoader(app)
            loader.memoryCache?.clear()
            loader.diskCache?.clear()
        }
    }

    override fun onCleared() {
        super.onCleared()
        sleepTimer.cancel()
        pairingJob?.cancel()
        importJob?.cancel()
    }
}
