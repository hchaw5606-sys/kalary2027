package com.example

import android.app.PictureInPictureParams
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.datastore.OrientationMode
import com.example.ui.MainViewModel
import com.example.ui.screens.BackupScreen
import com.example.ui.screens.ChannelsScreen
import com.example.ui.screens.EpgScreen
import com.example.ui.screens.FavoritesScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LocalMediaScreen
import com.example.ui.screens.MoreHubScreen
import com.example.ui.screens.MultiViewScreen
import com.example.ui.screens.PlayerScreen
import com.example.ui.screens.PlaylistsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SleepTimerDialog
import com.example.ui.screens.TvPairingScreen
import com.example.ui.theme.KurdishIptvTheme
import java.util.Locale

private enum class AppRoute {
    RECEIVER,
    MENU_HUB,
    EPG,
    PLAYLISTS,
    MORE,
    FAVORITES,
    HISTORY,
    MULTIVIEW,
    LOCAL_MEDIA,
    TV_PAIRING,
    BACKUP,
    SETTINGS,
}

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()
    private var appliedLanguage: String = "ku"

    override fun attachBaseContext(newBase: android.content.Context) {
        val langCode = runCatching {
            val langPrefs = newBase.getSharedPreferences("iptv_lang_sync", android.content.Context.MODE_PRIVATE)
            langPrefs.getString("lang", "ku") ?: "ku"
        }.getOrDefault("ku")
        appliedLanguage = if (langCode == "en") "en" else "ku"
        val locale = if (appliedLanguage == "ku") Locale.forLanguageTag("ckb") else Locale.forLanguageTag("en")
        Locale.setDefault(locale)
        val config = Configuration(newBase.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        super.attachBaseContext(newBase.createConfigurationContext(config))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        runCatching {
            requestedOrientation = if (viewModel.deviceCapabilities.isAndroidTv) {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            } else {
                ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
            }
        }

        setContent {
            val prefs by viewModel.preferences.collectAsStateWithLifecycle()
            val isRtl = appliedLanguage == "ku"

            LaunchedEffect(prefs.orientationMode, viewModel.deviceCapabilities.isAndroidTv) {
                runCatching {
                    requestedOrientation = when (prefs.orientationMode) {
                        OrientationMode.AUTO -> if (viewModel.deviceCapabilities.isAndroidTv) {
                            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                        } else {
                            ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
                        }
                        OrientationMode.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                        OrientationMode.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    }
                }
            }

            LaunchedEffect(prefs.languageCode) {
                if (prefs.languageCode != appliedLanguage) {
                    runCatching {
                        getSharedPreferences("iptv_lang_sync", android.content.Context.MODE_PRIVATE)
                            .edit()
                            .putString("lang", prefs.languageCode)
                            .apply()
                        recreate()
                    }
                }
            }

            CompositionLocalProvider(
                LocalLayoutDirection provides if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
            ) {
                KurdishIptvTheme(
                    themeMode = prefs.themeMode,
                    accent = prefs.accent,
                    fontOption = prefs.fontOption,
                ) {
                    KurdishIptvAppRoot(
                        viewModel = viewModel,
                        onEnterPip = { enterPipSafely() },
                        onExitApp = { finish() },
                    )
                }
            }
        }
    }

    private fun enterPipSafely() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && viewModel.deviceCapabilities.supportsPictureInPicture) {
            runCatching {
                val params = PictureInPictureParams.Builder()
                    .setAspectRatio(Rational(16, 9))
                    .build()
                enterPictureInPictureMode(params)
            }
        }
    }
}

@Composable
private fun KurdishIptvAppRoot(
    viewModel: MainViewModel,
    onEnterPip: () -> Unit,
    onExitApp: () -> Unit,
) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val allChannels by viewModel.allChannels.collectAsStateWithLifecycle()
    val filteredChannels by viewModel.filteredChannels.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val recentlyWatched by viewModel.recentlyWatched.collectAsStateWithLifecycle()
    val allGroups by viewModel.allGroups.collectAsStateWithLifecycle()
    val hiddenGroups by viewModel.hiddenGroups.collectAsStateWithLifecycle()
    val selectedContentType by viewModel.selectedContentType.collectAsStateWithLifecycle()
    val selectedGroup by viewModel.selectedGroup.collectAsStateWithLifecycle()
    val channelSearch by viewModel.channelSearchQuery.collectAsStateWithLifecycle()
    val totalChannelCount by viewModel.totalChannelCount.collectAsStateWithLifecycle()
    val favoriteCount by viewModel.favoriteCount.collectAsStateWithLifecycle()
    val epgSources by viewModel.epgSources.collectAsStateWithLifecycle()
    val epgPrograms by viewModel.epgPrograms.collectAsStateWithLifecycle()
    val epgTotalCount by viewModel.epgTotalCount.collectAsStateWithLifecycle()
    val epgSearch by viewModel.epgSearchQuery.collectAsStateWithLifecycle()
    val watchHistory by viewModel.watchHistory.collectAsStateWithLifecycle()
    val localMedia by viewModel.localMedia.collectAsStateWithLifecycle()
    val activePlayback by viewModel.activePlayback.collectAsStateWithLifecycle()
    val opStatus by viewModel.opStatus.collectAsStateWithLifecycle()
    val pairingSession by viewModel.pairingSession.collectAsStateWithLifecycle()
    val sleepRemaining by viewModel.sleepTimer.remainingSeconds.collectAsStateWithLifecycle()
    val networkSnapshot by viewModel.networkSnapshot.collectAsStateWithLifecycle()
    val measuredLatencyMs by viewModel.measuredLatencyMs.collectAsStateWithLifecycle()
    val isTestingLatency by viewModel.isTestingLatency.collectAsStateWithLifecycle()
    val latencyTestAttempted by viewModel.latencyTestAttempted.collectAsStateWithLifecycle()
    val selectedPreviewChannel by viewModel.selectedPreviewChannel.collectAsStateWithLifecycle()

    var currentRoute by remember { mutableStateOf(AppRoute.RECEIVER) }
    var openAddPlaylistOnNav by remember { mutableStateOf(false) }
    var showSleepDialog by remember { mutableStateOf(false) }
    var receiverSearchExpanded by remember { mutableStateOf(false) }
    var receiverInfoRequested by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(opStatus.feedbackMessage) {
        val msg = opStatus.feedbackMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    // Full-screen Media3 Player overlay when a channel or local file is active
    val playbackReq = activePlayback
    if (playbackReq != null) {
        PlayerScreen(
            request = playbackReq,
            prefs = prefs,
            channels = filteredChannels.ifEmpty { allChannels },
            epgPrograms = epgPrograms,
            networkSnapshot = networkSnapshot,
            sleepTimer = viewModel.sleepTimer,
            supportsPip = viewModel.deviceCapabilities.supportsPictureInPicture,
            onEnterPip = onEnterPip,
            onPreviousChannel = { viewModel.playAdjacentChannel(-1) },
            onNextChannel = { viewModel.playAdjacentChannel(1) },
            onSelectChannel = { viewModel.openChannelPlayback(it) },
            onSaveProgress = { pos, dur -> viewModel.persistPlaybackProgress(playbackReq, pos, dur) },
            onClose = { viewModel.clearActivePlayback() },
        )
        return
    }

    if (currentRoute != AppRoute.RECEIVER) {
        BackHandler {
            currentRoute = when (currentRoute) {
                AppRoute.BACKUP -> AppRoute.MENU_HUB
                else -> AppRoute.RECEIVER
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val native = keyEvent.nativeKeyEvent
                if (native.repeatCount > 0) return@onPreviewKeyEvent false
                when (native.keyCode) {
                    KeyEvent.KEYCODE_MENU -> {
                        currentRoute = if (currentRoute == AppRoute.MENU_HUB) AppRoute.RECEIVER else AppRoute.MENU_HUB
                        true
                    }
                    KeyEvent.KEYCODE_INFO -> {
                        if (currentRoute == AppRoute.RECEIVER) {
                            receiverInfoRequested = true
                            true
                        } else {
                            false
                        }
                    }
                    KeyEvent.KEYCODE_PROG_RED -> {
                        if (currentRoute == AppRoute.RECEIVER) {
                            onExitApp()
                        } else {
                            currentRoute = AppRoute.RECEIVER
                        }
                        true
                    }
                    KeyEvent.KEYCODE_PROG_GREEN -> {
                        currentRoute = AppRoute.RECEIVER
                        receiverSearchExpanded = !receiverSearchExpanded
                        true
                    }
                    KeyEvent.KEYCODE_PROG_YELLOW -> {
                        openAddPlaylistOnNav = false
                        currentRoute = AppRoute.PLAYLISTS
                        true
                    }
                    KeyEvent.KEYCODE_PROG_BLUE -> {
                        currentRoute = AppRoute.SETTINGS
                        true
                    }
                    else -> false
                }
            },
    ) {
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                when (currentRoute) {
                    AppRoute.RECEIVER -> ChannelsScreen(
                        channels = filteredChannels,
                        allGroups = allGroups,
                        hiddenGroups = hiddenGroups,
                        networkSnapshot = networkSnapshot,
                        prefs = prefs,
                        selectedContentType = selectedContentType,
                        selectedGroup = selectedGroup,
                        searchQuery = channelSearch,
                        sortMode = prefs.channelSortMode,
                        lowRamMode = prefs.lowRamMode || viewModel.deviceCapabilities.isLowRamDevice,
                        isTvMode = viewModel.deviceCapabilities.isAndroidTv,
                        selectedPreviewChannel = selectedPreviewChannel,
                        searchExpanded = receiverSearchExpanded,
                        infoDialogRequested = receiverInfoRequested,
                        onSearchExpandedChange = { receiverSearchExpanded = it },
                        onInfoDialogConsumed = { receiverInfoRequested = false },
                        onSelectPreviewChannel = viewModel::selectPreviewChannel,
                        onSelectContentType = viewModel::selectContentType,
                        onSelectGroup = viewModel::selectGroup,
                        onSearchChange = viewModel::updateChannelSearch,
                        onSortModeChange = viewModel::setSortMode,
                        onHideGroup = viewModel::hideGroup,
                        onShowGroup = viewModel::showGroup,
                        onOpenChannel = viewModel::openChannelPlayback,
                        onResolveChannelRequest = viewModel::buildPlaybackRequest,
                        onToggleFavorite = viewModel::toggleFavorite,
                        onMoveUp = viewModel::moveChannelUp,
                        onMoveDown = viewModel::moveChannelDown,
                        onSaveDrmConfig = viewModel::updateChannelDrm,
                        onAddPlaylistClick = {
                            openAddPlaylistOnNav = true
                            currentRoute = AppRoute.PLAYLISTS
                        },
                        onNavigatePlaylists = {
                            openAddPlaylistOnNav = false
                            currentRoute = AppRoute.PLAYLISTS
                        },
                        onNavigateSettings = { currentRoute = AppRoute.SETTINGS },
                        onNavigateMenu = { currentRoute = AppRoute.MENU_HUB },
                        onExitClick = onExitApp,
                    )

                    AppRoute.MENU_HUB -> HomeScreen(
                        playlistCount = playlists.size,
                        channelCount = totalChannelCount,
                        favoriteCount = favoriteCount,
                        epgCount = epgTotalCount,
                        recentChannels = recentlyWatched,
                        favoriteChannels = favorites,
                        networkSnapshot = networkSnapshot,
                        lowRamMode = prefs.lowRamMode || viewModel.deviceCapabilities.isLowRamDevice,
                        isTvMode = viewModel.deviceCapabilities.isAndroidTv,
                        onAddPlaylistClick = {
                            openAddPlaylistOnNav = true
                            currentRoute = AppRoute.PLAYLISTS
                        },
                        onOpenChannel = { viewModel.openChannelPlayback(it) },
                        onNavigateMultiView = { currentRoute = AppRoute.MULTIVIEW },
                        onNavigateLocalMedia = { currentRoute = AppRoute.LOCAL_MEDIA },
                        onNavigateFavorites = { currentRoute = AppRoute.FAVORITES },
                        onNavigateHistory = { currentRoute = AppRoute.HISTORY },
                        onNavigateEpg = { currentRoute = AppRoute.EPG },
                        onNavigateTv = { currentRoute = AppRoute.TV_PAIRING },
                        onNavigateBackup = { currentRoute = AppRoute.BACKUP },
                        onNavigateSettings = { currentRoute = AppRoute.SETTINGS },
                        onNavigateChannels = { currentRoute = AppRoute.RECEIVER },
                    )

                    AppRoute.EPG -> EpgScreen(
                        sources = epgSources,
                        programs = epgPrograms,
                        searchQuery = epgSearch,
                        onSearchChange = viewModel::updateEpgSearch,
                        onAddEpgUrl = viewModel::addEpgUrl,
                        onAddEpgFile = viewModel::addEpgFile,
                        onRefreshSource = viewModel::refreshEpgSource,
                        onDeleteSource = viewModel::deleteEpgSource,
                    )

                    AppRoute.PLAYLISTS -> PlaylistsScreen(
                        playlists = playlists,
                        opStatus = opStatus,
                        onAddM3uUrl = viewModel::addM3uUrl,
                        onAddM3uFile = viewModel::addM3uFile,
                        onAddXtream = viewModel::addXtream,
                        onAddStalkerMac = viewModel::addStalkerMac,
                        onCancelImport = viewModel::cancelActiveImport,
                        onRefresh = viewModel::refreshPlaylist,
                        onToggleEnabled = viewModel::togglePlaylistEnabled,
                        onEdit = viewModel::editPlaylist,
                        onDelete = viewModel::deletePlaylist,
                        onExportM3u = viewModel::exportPlaylistM3u,
                        openAddDialogInitially = openAddPlaylistOnNav,
                        onAddDialogConsumed = { openAddPlaylistOnNav = false },
                    )

                    AppRoute.MORE -> MoreHubScreen(
                        onNavigateMultiView = { currentRoute = AppRoute.MULTIVIEW },
                        onNavigateLocalMedia = { currentRoute = AppRoute.LOCAL_MEDIA },
                        onNavigateFavorites = { currentRoute = AppRoute.FAVORITES },
                        onNavigateHistory = { currentRoute = AppRoute.HISTORY },
                        onNavigateTv = { currentRoute = AppRoute.TV_PAIRING },
                        onNavigateBackup = { currentRoute = AppRoute.BACKUP },
                        onNavigateSettings = { currentRoute = AppRoute.SETTINGS },
                        onOpenSleepTimer = { showSleepDialog = true },
                    )

                    AppRoute.FAVORITES -> FavoritesScreen(
                        favorites = favorites,
                        lowRamMode = prefs.lowRamMode || viewModel.deviceCapabilities.isLowRamDevice,
                        onOpenChannel = viewModel::openChannelPlayback,
                        onToggleFavorite = viewModel::toggleFavorite,
                        onBack = { currentRoute = AppRoute.RECEIVER },
                    )

                    AppRoute.HISTORY -> HistoryScreen(
                        history = watchHistory,
                        lowRamMode = prefs.lowRamMode || viewModel.deviceCapabilities.isLowRamDevice,
                        onPlayItem = viewModel::playHistoryItem,
                        onClearHistory = viewModel::clearHistory,
                        onBack = { currentRoute = AppRoute.RECEIVER },
                    )

                    AppRoute.MULTIVIEW -> MultiViewScreen(
                        channels = allChannels,
                        prefs = prefs,
                        capabilities = viewModel.deviceCapabilities,
                        onLayoutCountChanged = viewModel::setMultiViewCount,
                        onOpenFullscreen = viewModel::openChannelPlayback,
                        onBack = { currentRoute = AppRoute.RECEIVER },
                    )

                    AppRoute.LOCAL_MEDIA -> LocalMediaScreen(
                        recentItems = localMedia,
                        onPlayUri = viewModel::openLocalUriPlayback,
                        onPlayRecent = viewModel::openLocalMediaPlayback,
                        onDeleteRecent = viewModel::deleteLocalMedia,
                        onBack = { currentRoute = AppRoute.RECEIVER },
                    )

                    AppRoute.TV_PAIRING -> TvPairingScreen(
                        isTvDevice = viewModel.deviceCapabilities.isAndroidTv,
                        pairedDeviceLabel = prefs.pairedDeviceLabel,
                        pairingSession = pairingSession,
                        onStartReceiver = viewModel::startPairingReceiver,
                        onCancelReceiver = viewModel::cancelPairing,
                        onSendToDevice = viewModel::sendToPairedDevice,
                        onUnlink = viewModel::unlinkDevice,
                        onBack = { currentRoute = AppRoute.RECEIVER },
                    )

                    AppRoute.BACKUP -> BackupScreen(
                        onGenerateBackup = viewModel::generateBackupJson,
                        onRestoreBackup = viewModel::restoreBackup,
                        onPostMessage = viewModel::postMessage,
                        onBack = { currentRoute = AppRoute.MENU_HUB },
                    )

                    AppRoute.SETTINGS -> SettingsScreen(
                        prefs = prefs,
                        capabilities = viewModel.deviceCapabilities,
                        networkSnapshot = networkSnapshot,
                        measuredLatencyMs = measuredLatencyMs,
                        isTestingLatency = isTestingLatency,
                        latencyTestAttempted = latencyTestAttempted,
                        onTestLatency = viewModel::measureNetworkLatency,
                        onLanguageChange = viewModel::setLanguage,
                        onThemeChange = viewModel::setThemeMode,
                        onAccentChange = viewModel::setAccent,
                        onFontChange = viewModel::setFontOption,
                        onOrientationChange = viewModel::setOrientationMode,
                        onHwDecoderChange = viewModel::setHardwareDecoder,
                        onBufferChange = viewModel::setBufferProfile,
                        onAutoReconnectChange = viewModel::setAutoReconnect,
                        onKeepScreenOnChange = viewModel::setKeepScreenOn,
                        onSubtitleSizeChange = viewModel::setSubtitleSize,
                        onAudioDelayChange = viewModel::setAudioDelay,
                        onSubtitleDelayChange = viewModel::setSubtitleDelay,
                        onTimeoutChange = viewModel::setNetworkTimeout,
                        onUserAgentChange = viewModel::setCustomUserAgent,
                        onLowRamChange = viewModel::setLowRamMode,
                        onAutoRefreshChange = viewModel::setAutoRefreshHours,
                        onClearCache = viewModel::clearImageCache,
                        onNavigateBackup = { currentRoute = AppRoute.BACKUP },
                        onBack = { currentRoute = AppRoute.RECEIVER },
                    )
                }
            }
        }
    }

    if (showSleepDialog) {
        SleepTimerDialog(
            activeRemainingSec = sleepRemaining,
            onSetMinutes = { viewModel.sleepTimer.start(it); showSleepDialog = false },
            onCancelTimer = { viewModel.sleepTimer.cancel(); showSleepDialog = false },
            onDismiss = { showSleepDialog = false },
        )
    }
}
