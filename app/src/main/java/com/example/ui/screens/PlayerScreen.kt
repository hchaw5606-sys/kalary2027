package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.net.Uri
import android.os.SystemClock
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.res.ResourcesCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.core.common.TimeFormatter
import com.example.core.database.ChannelEntity
import com.example.core.database.EpgProgramEntity
import com.example.core.datastore.OrientationMode
import com.example.core.datastore.UserPreferences
import com.example.core.network.NetworkMonitor
import com.example.core.network.NetworkSnapshot
import com.example.core.network.NetworkTransport
import com.example.core.player.PlaybackErrorKind
import com.example.core.player.PlayerEngine
import com.example.core.player.SleepTimerManager
import com.example.domain.model.AspectRatioMode
import com.example.domain.model.ContentType
import com.example.domain.model.PlaybackDiagnostics
import com.example.domain.model.PlaybackRequest
import com.example.domain.model.TrackItem
import com.example.ui.components.ChannelLogo
import com.example.ui.components.LtrText
import com.example.ui.components.OpenAtvDivider
import com.example.ui.components.ReceiverBadge
import com.example.ui.components.formatChannelNumber
import com.example.ui.theme.KurdishFontOption
import com.example.ui.theme.RxPurpleBright
import com.example.ui.theme.RxPurpleNeon
import com.example.ui.theme.RxPurpleSelectedTop
import com.example.ui.theme.RxSilverBorder
import androidx.compose.ui.graphics.Brush
import kotlinx.coroutines.delay
import java.util.Locale

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    request: PlaybackRequest,
    prefs: UserPreferences,
    channels: List<ChannelEntity>,
    epgPrograms: List<EpgProgramEntity> = emptyList(),
    networkSnapshot: NetworkSnapshot = NetworkSnapshot(),
    sleepTimer: SleepTimerManager,
    supportsPip: Boolean,
    onEnterPip: () -> Unit,
    onPreviousChannel: () -> Unit,
    onNextChannel: () -> Unit,
    onSelectChannel: (ChannelEntity) -> Unit,
    onSaveProgress: (Long, Long) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val lifecycleOwner = LocalLifecycleOwner.current
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }
    val focusRequester = remember { FocusRequester() }

    var controlsVisible by remember { mutableStateOf(true) }
    var isPlaying by remember { mutableStateOf(false) }
    var isBuffering by remember { mutableStateOf(true) }
    var errorKind by remember { mutableStateOf(PlaybackErrorKind.NONE) }
    var errorDetail by remember { mutableStateOf("") }
    var currentPosMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var aspectMode by remember { mutableStateOf(AspectRatioMode.FIT) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var externalSubtitleUri by remember { mutableStateOf<Uri?>(null) }
    var audioTracks by remember { mutableStateOf<List<TrackItem>>(emptyList()) }
    var subtitleTracks by remember { mutableStateOf<List<TrackItem>>(emptyList()) }
    var diagnostics by remember { mutableStateOf(PlaybackDiagnostics()) }
    var reconnectAttempt by remember { mutableIntStateOf(0) }
    var lastZapTimeMs by remember { mutableLongStateOf(0L) }

    var showTracksDialog by remember { mutableStateOf(false) }
    var showDiagnosticsDialog by remember { mutableStateOf(false) }
    var showChannelsSheet by remember { mutableStateOf(false) }
    var showSpeedDialog by remember { mutableStateOf(false) }
    var showSleepDialog by remember { mutableStateOf(false) }
    var volumeLevel by remember {
        val ratio = runCatching {
            val maxV = audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC)?.coerceAtLeast(1) ?: 1
            val curV = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 0
            curV.toFloat() / maxV.toFloat()
        }.getOrDefault(0.5f)
        mutableFloatStateOf(ratio)
    }
    var brightnessLevel by remember { mutableFloatStateOf(0.7f) }
    var hudHint by remember { mutableStateOf<String?>(null) }

    val sleepRemainingSec by sleepTimer.remainingSeconds.collectAsState()
    val anyDialogOpen = showTracksDialog || showDiagnosticsDialog || showChannelsSheet || showSpeedDialog || showSleepDialog
    val isLiveZappingAllowed = request.contentType == ContentType.LIVE && request.channelId != null && channels.size > 1 && !anyDialogOpen

    val activeChannel = remember(request.channelId, channels) {
        channels.firstOrNull { it.id == request.channelId }
    }

    val player = remember(prefs.hardwareDecoder, prefs.bufferProfile) {
        PlayerEngine.createExoPlayer(context, prefs, lowMemoryMode = prefs.lowRamMode)
    }

    val subtitlePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            externalSubtitleUri = uri
        }
    }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    // Stop playback on sleep timer expiry
    DisposableEffect(player) {
        sleepTimer.setOnExpire {
            player.pause()
            controlsVisible = true
        }
        onDispose { sleepTimer.setOnExpire {} }
    }

    // Keep screen on flag
    DisposableEffect(prefs.keepScreenOn) {
        if (prefs.keepScreenOn) {
            activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // Reset diagnostics & prepare media cleanly whenever stream changes (zero stale metadata!)
    LaunchedEffect(request.streamUrl, externalSubtitleUri, reconnectAttempt) {
        errorKind = PlaybackErrorKind.NONE
        errorDetail = ""
        isBuffering = true
        diagnostics = PlaybackDiagnostics(drmStatus = request.drmScheme.key)
        audioTracks = emptyList()
        subtitleTracks = emptyList()
        PlayerEngine.prepareMedia(context, player, request, prefs, externalSubtitleUri)
    }

    // Playback listeners & cleanup
    DisposableEffect(player, lifecycleOwner) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    reconnectAttempt = 0
                    diagnostics = PlayerEngine.readDiagnostics(player, prefs.hardwareDecoder, request.drmScheme)
                }
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onTracksChanged(tracks: Tracks) {
                audioTracks = PlayerEngine.extractTracks(tracks, C.TRACK_TYPE_AUDIO)
                subtitleTracks = PlayerEngine.extractTracks(tracks, C.TRACK_TYPE_TEXT)
                diagnostics = PlayerEngine.readDiagnostics(player, prefs.hardwareDecoder, request.drmScheme)
            }

            override fun onPlayerError(error: PlaybackException) {
                val kind = PlayerEngine.classifyError(error)
                errorKind = kind
                errorDetail = error.errorCodeName
                isBuffering = false
                if (kind == PlaybackErrorKind.NETWORK && prefs.autoReconnect && reconnectAttempt < 2) {
                    reconnectAttempt += 1
                }
            }
        }
        player.addListener(listener)

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    onSaveProgress(player.currentPosition, player.duration.coerceAtLeast(0L))
                    if (activity?.isInPictureInPictureMode != true) {
                        player.pause()
                    }
                }
                Lifecycle.Event.ON_STOP -> {
                    if (activity?.isInPictureInPictureMode != true) {
                        player.pause()
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            onSaveProgress(player.currentPosition, player.duration.coerceAtLeast(0L))
            lifecycleOwner.lifecycle.removeObserver(observer)
            player.removeListener(listener)
            player.release()
            // Restore global orientation preference when exiting player
            runCatching {
                val isTv = activity?.packageManager?.hasSystemFeature("android.software.leanback") == true
                activity?.requestedOrientation = when (prefs.orientationMode) {
                    OrientationMode.AUTO -> if (isTv) {
                        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    } else {
                        ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
                    }
                    OrientationMode.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                    OrientationMode.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                }
            }
        }
    }

    // Periodic progress & live ExoPlayer diagnostics refresh
    LaunchedEffect(player, request.streamUrl, prefs.hardwareDecoder, request.drmScheme) {
        while (true) {
            currentPosMs = player.currentPosition.coerceAtLeast(0L)
            durationMs = player.duration.coerceAtLeast(0L)
            if (player.playbackState == Player.STATE_READY || player.playbackState == Player.STATE_BUFFERING) {
                diagnostics = PlayerEngine.readDiagnostics(player, prefs.hardwareDecoder, request.drmScheme)
            }
            delay(1_000L)
        }
    }

    LaunchedEffect(hudHint) {
        if (hudHint != null) {
            delay(1_200L)
            hudHint = null
        }
    }

    BackHandler {
        if (showChannelsSheet) showChannelsSheet = false
        else onClose()
    }

    val transportLabel = when (networkSnapshot.transport) {
        NetworkTransport.WIFI -> stringResource(R.string.network_transport_wifi)
        NetworkTransport.ETHERNET -> stringResource(R.string.network_transport_ethernet)
        NetworkTransport.CELLULAR -> stringResource(R.string.network_transport_cellular)
        NetworkTransport.VPN -> stringResource(R.string.network_transport_vpn)
        NetworkTransport.OTHER -> "NET"
        NetworkTransport.NONE -> stringResource(R.string.network_transport_offline)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(focusRequester)
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val native = keyEvent.nativeKeyEvent
                if (native.repeatCount > 0) return@onPreviewKeyEvent false
                when (native.keyCode) {
                    KeyEvent.KEYCODE_DPAD_RIGHT -> {
                        if (isLiveZappingAllowed) {
                            val now = SystemClock.elapsedRealtime()
                            if (now - lastZapTimeMs > 300L) {
                                lastZapTimeMs = now
                                controlsVisible = true
                                onNextChannel()
                            }
                            true
                        } else {
                            false
                        }
                    }
                    KeyEvent.KEYCODE_DPAD_LEFT -> {
                        if (isLiveZappingAllowed) {
                            val now = SystemClock.elapsedRealtime()
                            if (now - lastZapTimeMs > 300L) {
                                lastZapTimeMs = now
                                controlsVisible = true
                                onPreviousChannel()
                            }
                            true
                        } else {
                            false
                        }
                    }
                    KeyEvent.KEYCODE_INFO, KeyEvent.KEYCODE_MENU -> {
                        if (!anyDialogOpen) {
                            controlsVisible = !controlsVisible
                            true
                        } else false
                    }
                    KeyEvent.KEYCODE_PROG_RED, KeyEvent.KEYCODE_ESCAPE -> {
                        if (!anyDialogOpen) {
                            onClose()
                            true
                        } else false
                    }
                    KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                        if (player.isPlaying) player.pause() else player.play()
                        controlsVisible = true
                        true
                    }
                    else -> false
                }
            }
            .focusable()
            .pointerInput(Unit) {
                detectVerticalDragGestures { change, dragAmount ->
                    val width = size.width.coerceAtLeast(1)
                    val delta = -dragAmount / (size.height.coerceAtLeast(1) * 0.7f)
                    if (change.position.x < width / 2f) {
                        brightnessLevel = (brightnessLevel + delta).coerceIn(0.05f, 1f)
                        runCatching {
                            activity?.window?.let { win ->
                                win.attributes = win.attributes.apply {
                                    screenBrightness = brightnessLevel
                                }
                            }
                        }
                        hudHint = context.getString(R.string.player_hud_brightness, (brightnessLevel * 100).toInt())
                    } else {
                        volumeLevel = (volumeLevel + delta).coerceIn(0f, 1f)
                        runCatching {
                            val maxV = audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 1
                            audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, (volumeLevel * maxV).toInt(), 0)
                        }
                        hudHint = context.getString(R.string.player_hud_volume, (volumeLevel * 100).toInt())
                    }
                }
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { controlsVisible = !controlsVisible },
    ) {
        // Media3 Player Surface
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    this.player = player
                    subtitleView?.setFixedTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, prefs.subtitleSizeSp)
                    val subtitleFontRes = when (prefs.fontOption) {
                        KurdishFontOption.AMIRI_NASKH -> R.font.amiri_regular
                        KurdishFontOption.NOTO_NASKH -> R.font.noto_naskh_arabic
                        KurdishFontOption.NOTO_SANS -> R.font.noto_sans_arabic
                    }
                    val subtitleTypeface = runCatching {
                        ResourcesCompat.getFont(ctx, subtitleFontRes)
                    }.getOrNull()
                    subtitleView?.setStyle(
                        CaptionStyleCompat(
                            android.graphics.Color.WHITE,
                            android.graphics.Color.argb(170, 0, 0, 0),
                            android.graphics.Color.TRANSPARENT,
                            CaptionStyleCompat.EDGE_TYPE_OUTLINE,
                            android.graphics.Color.BLACK,
                            subtitleTypeface,
                        ),
                    )
                }
            },
            update = { view ->
                view.player = player
                view.resizeMode = when (aspectMode) {
                    AspectRatioMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                    AspectRatioMode.FILL -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                    AspectRatioMode.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                }
                view.subtitleView?.setFixedTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, prefs.subtitleSizeSp)
            },
            modifier = Modifier.fillMaxSize(),
        )

        // Buffering indicator
        if (isBuffering && errorKind == PlaybackErrorKind.NONE) {
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                strokeWidth = 3.dp,
                modifier = Modifier.align(Alignment.Center),
            )
        }

        // Gesture HUD hint
        hudHint?.let { hint ->
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = Color(0xE0090C11),
                modifier = Modifier
                    .align(Alignment.Center)
                    .border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(4.dp)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = if (hint.startsWith("Brightness")) Icons.Filled.BrightnessHigh else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = null,
                        tint = Color.White,
                    )
                    Text(hint, color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Flat OpenATV Error Overlay
        if (errorKind != PlaybackErrorKind.NONE) {
            val errorMsg = when (errorKind) {
                PlaybackErrorKind.DRM -> stringResource(R.string.player_error_drm)
                PlaybackErrorKind.UNSUPPORTED_FORMAT -> stringResource(R.string.player_error_unsupported)
                PlaybackErrorKind.NETWORK -> stringResource(R.string.player_error_network)
                else -> stringResource(R.string.player_error_title)
            }
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = Color(0xF010151E),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp)
                    .border(1.dp, MaterialTheme.colorScheme.error, RoundedCornerShape(4.dp)),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = stringResource(R.string.player_error_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.error,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(text = errorMsg, style = MaterialTheme.typography.bodyMedium, color = Color.White)
                    Spacer(modifier = Modifier.height(4.dp))
                    LtrText(text = errorDetail, color = Color(0xFF9BA6B6))
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { reconnectAttempt += 1 }, shape = RoundedCornerShape(4.dp)) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.action_retry))
                        }
                        OutlinedButton(onClick = onClose, shape = RoundedCornerShape(4.dp)) {
                            Text(stringResource(R.string.action_close), color = Color.White)
                        }
                    }
                }
            }
        }

        // OpenATV / Enigma2 Flat Infobar Overlay (low overdraw, fast fade)
        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Slim Receiver Top Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xDD090C11))
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .align(Alignment.TopCenter),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onClose, modifier = Modifier.testTag("player_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = Color.White)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = request.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (diagnostics.verifiedQualityBadge.isNotEmpty()) {
                                ReceiverBadge(
                                    label = diagnostics.verifiedQualityBadge,
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = Color.White,
                                    borderColor = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        if (sleepRemainingSec > 0L) {
                            Text(
                                text = stringResource(R.string.player_sleep_remaining, TimeFormatter.formatDurationMs(sleepRemainingSec * 1000L)),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        } else if (isLiveZappingAllowed) {
                            Text(
                                text = stringResource(R.string.receiver_zap_hint),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF9BA6B6),
                            )
                        }
                    }
                    IconButton(onClick = { showSleepDialog = true }) {
                        Icon(Icons.Filled.Bedtime, contentDescription = stringResource(R.string.action_sleep_timer), tint = Color.White)
                    }
                    IconButton(onClick = { showDiagnosticsDialog = true }) {
                        Icon(Icons.Filled.Info, contentDescription = stringResource(R.string.player_diagnostics), tint = Color.White)
                    }
                    if (supportsPip) {
                        IconButton(onClick = onEnterPip) {
                            Icon(Icons.Filled.PictureInPictureAlt, contentDescription = stringResource(R.string.player_pip), tint = Color.White)
                        }
                    }
                }

                // Glossy Black + Silver + Purple Neon Receiver Bottom Infobar (NO EPG lines)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(Brush.verticalGradient(listOf(Color(0xEE121524), Color(0xF506070C))))
                        .navigationBarsPadding(),
                ) {
                    // Purple neon + silver top accent bar
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(RxSilverBorder.copy(alpha = 0.5f), RxPurpleNeon, RxPurpleBright, RxPurpleNeon, RxSilverBorder.copy(alpha = 0.5f)),
                                ),
                            ),
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        // Row 1: Logo, 4-digit Channel # + Name, Group, Real Network Status
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                ChannelLogo(
                                    logoUrl = request.logoUrl,
                                    title = request.title,
                                    size = 40.dp,
                                    lowRamMode = prefs.lowRamMode,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        if ((activeChannel?.channelNumber ?: 0) > 0) {
                                            ReceiverBadge(
                                                label = formatChannelNumber(activeChannel?.channelNumber ?: 0),
                                                containerColor = RxPurpleSelectedTop,
                                                contentColor = Color.White,
                                                borderColor = RxPurpleBright,
                                            )
                                        }
                                        Text(
                                            text = request.title,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (request.groupTitle.isNotBlank()) {
                                        Text(
                                            text = request.groupTitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFFA8B1C4),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = if (networkSnapshot.isConnected) Icons.Filled.Wifi else Icons.Filled.WifiOff,
                                        contentDescription = null,
                                        tint = if (networkSnapshot.isValidated) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    LtrText(
                                        text = if (networkSnapshot.isConnected && networkSnapshot.trafficStatsSupported) {
                                            "$transportLabel ${NetworkMonitor.formatBytesRate(networkSnapshot.downloadKBytePerSec)}"
                                        } else {
                                            transportLabel
                                        },
                                        color = Color(0xFFCBD5E1),
                                    )
                                }
                                if (networkSnapshot.wifiRssiDbm != null) {
                                    LtrText(text = "${networkSnapshot.wifiRssiDbm} dBm", color = Color(0xFF9BA6B6))
                                }
                            }
                        }

                        // VOD Seek Slider (no EPG schedule bars)
                        if (durationMs > 0L && request.contentType != ContentType.LIVE) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                LtrText(TimeFormatter.formatDurationMs(currentPosMs), color = Color.White)
                                Slider(
                                    value = currentPosMs.toFloat().coerceIn(0f, durationMs.toFloat()),
                                    onValueChange = { player.seekTo(it.toLong()) },
                                    valueRange = 0f..durationMs.toFloat(),
                                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                                )
                                LtrText(TimeFormatter.formatDurationMs(durationMs), color = Color.White)
                            }
                        }

                        OpenAtvDivider()

                        // Real Stream Telemetry Strip (Kurdish Sorani status labels, zero fabricated values)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val stateText = when {
                                isPlaying -> stringResource(R.string.diag_status_play)
                                isBuffering -> stringResource(R.string.diag_status_buffer)
                                else -> stringResource(R.string.diag_status_pause)
                            }
                            ReceiverBadge(
                                label = stateText,
                                containerColor = if (isPlaying) RxPurpleSelectedTop else Color(0xFF141826),
                                contentColor = if (isPlaying) RxPurpleBright else Color.White,
                                borderColor = if (isPlaying) RxPurpleNeon else RxSilverBorder.copy(alpha = 0.5f),
                            )
                            if (diagnostics.resolution != "-") {
                                ReceiverBadge(label = diagnostics.resolution)
                            }
                            if (diagnostics.frameRate > 0f) {
                                ReceiverBadge(label = String.format(Locale.US, "%.0ffps", diagnostics.frameRate))
                            }
                            if (diagnostics.bitrateKbps > 0) {
                                ReceiverBadge(label = NetworkMonitor.formatBitrateKbps(diagnostics.bitrateKbps))
                            }
                            ReceiverBadge(label = "${diagnostics.bufferedMs}ms")
                            if (diagnostics.droppedFrames > 0) {
                                ReceiverBadge(
                                    label = "${stringResource(R.string.diag_status_drop)} ${diagnostics.droppedFrames}",
                                    contentColor = RxPurpleBright,
                                )
                            }
                        }

                        // Transport & Receiver Utility Controls
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (request.channelId != null) {
                                    IconButton(onClick = onPreviousChannel) {
                                        Icon(Icons.Filled.SkipPrevious, contentDescription = stringResource(R.string.player_previous), tint = Color.White)
                                    }
                                }
                                IconButton(onClick = { player.seekTo((player.currentPosition - 10_000L).coerceAtLeast(0L)) }) {
                                    Icon(Icons.Filled.Replay10, contentDescription = stringResource(R.string.player_seek_back), tint = Color.White)
                                }
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(4.dp))
                                        .clickable { if (player.isPlaying) player.pause() else player.play() }
                                        .testTag("player_play_pause_btn"),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                            contentDescription = stringResource(R.string.cd_play_pause),
                                            tint = Color.White,
                                            modifier = Modifier.size(26.dp),
                                        )
                                    }
                                }
                                IconButton(onClick = { player.seekTo(player.currentPosition + 10_000L) }) {
                                    Icon(Icons.Filled.Forward10, contentDescription = stringResource(R.string.player_seek_forward), tint = Color.White)
                                }
                                if (request.channelId != null) {
                                    IconButton(onClick = onNextChannel) {
                                        Icon(Icons.Filled.SkipNext, contentDescription = stringResource(R.string.player_next), tint = Color.White)
                                    }
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = {
                                    aspectMode = when (aspectMode) {
                                        AspectRatioMode.FIT -> AspectRatioMode.FILL
                                        AspectRatioMode.FILL -> AspectRatioMode.ZOOM
                                        AspectRatioMode.ZOOM -> AspectRatioMode.FIT
                                    }
                                    hudHint = aspectMode.key.uppercase()
                                }) {
                                    Icon(Icons.Filled.AspectRatio, contentDescription = stringResource(R.string.player_aspect_ratio), tint = Color.White)
                                }
                                IconButton(onClick = { showTracksDialog = true }) {
                                    Icon(Icons.Filled.ClosedCaption, contentDescription = stringResource(R.string.player_tracks), tint = Color.White)
                                }
                                IconButton(onClick = { showSpeedDialog = true }) {
                                    Icon(Icons.Filled.Speed, contentDescription = stringResource(R.string.player_speed), tint = Color.White)
                                }
                                IconButton(onClick = {
                                    runCatching {
                                        val current = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                                        activity?.requestedOrientation = if (current == ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE) {
                                            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                                        } else {
                                            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                        }
                                    }
                                }) {
                                    Icon(Icons.Filled.ScreenRotation, contentDescription = stringResource(R.string.player_rotate), tint = Color.White)
                                }
                                if (channels.isNotEmpty()) {
                                    IconButton(onClick = { showChannelsSheet = true }) {
                                        Icon(Icons.AutoMirrored.Filled.List, contentDescription = stringResource(R.string.player_channels_overlay), tint = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showTracksDialog) {
        AlertDialog(
            onDismissRequest = { showTracksDialog = false },
            shape = RoundedCornerShape(4.dp),
            title = { Text(stringResource(R.string.player_tracks)) },
            text = {
                LazyColumn(modifier = Modifier.height(280.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        Text(stringResource(R.string.player_audio_tracks), style = MaterialTheme.typography.labelLarge)
                    }
                    items(audioTracks) { track ->
                        TextButton(onClick = { PlayerEngine.selectTrack(player, track); showTracksDialog = false }) {
                            Text(if (track.isSelected) "✓ ${track.label}" else track.label)
                        }
                    }
                    item {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(stringResource(R.string.player_subtitle_tracks), style = MaterialTheme.typography.labelLarge)
                        TextButton(onClick = { PlayerEngine.disableSubtitles(player); showTracksDialog = false }) {
                            Text(stringResource(R.string.player_no_subtitle))
                        }
                    }
                    items(subtitleTracks) { track ->
                        TextButton(onClick = { PlayerEngine.selectTrack(player, track); showTracksDialog = false }) {
                            Text(if (track.isSelected) "✓ ${track.label}" else track.label)
                        }
                    }
                    item {
                        OutlinedButton(onClick = {
                            runCatching { subtitlePicker.launch(arrayOf("*/*")) }
                            showTracksDialog = false
                        }, shape = RoundedCornerShape(4.dp)) {
                            Text(stringResource(R.string.player_external_subtitle))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTracksDialog = false }) { Text(stringResource(R.string.action_close)) }
            },
        )
    }

    if (showSpeedDialog) {
        val speeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
        AlertDialog(
            onDismissRequest = { showSpeedDialog = false },
            shape = RoundedCornerShape(4.dp),
            title = { Text(stringResource(R.string.player_speed)) },
            text = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    speeds.chunked(3).forEach { col ->
                        Column(modifier = Modifier.weight(1f)) {
                            col.forEach { spd ->
                                FilterChip(
                                    selected = playbackSpeed == spd,
                                    shape = RoundedCornerShape(4.dp),
                                    onClick = {
                                        playbackSpeed = spd
                                        player.setPlaybackSpeed(spd)
                                        showSpeedDialog = false
                                    },
                                    label = { Text("${spd}x") },
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSpeedDialog = false }) { Text(stringResource(R.string.action_close)) }
            },
        )
    }

    if (showDiagnosticsDialog) {
        AlertDialog(
            onDismissRequest = { showDiagnosticsDialog = false },
            shape = RoundedCornerShape(4.dp),
            title = { Text(stringResource(R.string.player_diagnostics)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    DiagRow(stringResource(R.string.diag_format), diagnostics.streamFormat)
                    DiagRow(stringResource(R.string.diag_video), "${diagnostics.videoCodec} (${diagnostics.resolution})")
                    DiagRow(stringResource(R.string.receiver_fps), if (diagnostics.frameRate > 0f) String.format(Locale.US, "%.2f", diagnostics.frameRate) else "-")
                    DiagRow(stringResource(R.string.diag_audio), diagnostics.audioCodec)
                    DiagRow(stringResource(R.string.receiver_bitrate), NetworkMonitor.formatBitrateKbps(diagnostics.bitrateKbps))
                    DiagRow(stringResource(R.string.receiver_dropped_frames), diagnostics.droppedFrames.toString())
                    DiagRow(stringResource(R.string.receiver_decoder), diagnostics.decoderMode)
                    DiagRow("DRM", diagnostics.drmStatus)
                    DiagRow(stringResource(R.string.receiver_buffer), "${diagnostics.bufferedMs} ms")
                    OpenAtvDivider()
                    DiagRow(stringResource(R.string.network_download_speed), if (networkSnapshot.trafficStatsSupported) NetworkMonitor.formatBytesRate(networkSnapshot.downloadKBytePerSec) else stringResource(R.string.network_unavailable))
                    DiagRow(stringResource(R.string.network_upload_speed), if (networkSnapshot.trafficStatsSupported) NetworkMonitor.formatBytesRate(networkSnapshot.uploadKBytePerSec) else stringResource(R.string.network_unavailable))
                    DiagRow(stringResource(R.string.network_wifi_rssi), networkSnapshot.wifiRssiDbm?.let { "$it dBm" } ?: stringResource(R.string.network_unavailable))
                }
            },
            confirmButton = {
                TextButton(onClick = { showDiagnosticsDialog = false }) { Text(stringResource(R.string.action_close)) }
            },
        )
    }

    if (showSleepDialog) {
        SleepTimerDialog(
            activeRemainingSec = sleepRemainingSec,
            onSetMinutes = { min -> sleepTimer.start(min); showSleepDialog = false },
            onCancelTimer = { sleepTimer.cancel(); showSleepDialog = false },
            onDismiss = { showSleepDialog = false },
        )
    }

    if (showChannelsSheet) {
        AlertDialog(
            onDismissRequest = { showChannelsSheet = false },
            shape = RoundedCornerShape(4.dp),
            title = { Text(stringResource(R.string.player_channels_overlay)) },
            text = {
                LazyColumn(modifier = Modifier.height(320.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    items(channels, key = { it.id }) { ch ->
                        val isCurrent = ch.id == request.channelId
                        TextButton(
                            onClick = {
                                onSelectChannel(ch)
                                showChannelsSheet = false
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (isCurrent) MaterialTheme.colorScheme.primaryContainer else Color.Transparent),
                        ) {
                            Text(
                                text = (if (ch.channelNumber > 0) "${ch.channelNumber}. " else "") + ch.name,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = if (isCurrent) Color.White else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        OpenAtvDivider()
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showChannelsSheet = false }) { Text(stringResource(R.string.action_close)) }
            },
        )
    }
}

@Composable
internal fun DiagRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        LtrText(value, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
fun SleepTimerDialog(
    activeRemainingSec: Long,
    onSetMinutes: (Int) -> Unit,
    onCancelTimer: () -> Unit,
    onDismiss: () -> Unit,
) {
    var customMinutes by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(4.dp),
        title = { Text(stringResource(R.string.sleep_timer_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (activeRemainingSec > 0L) {
                    Text(
                        text = stringResource(R.string.sleep_timer_active, TimeFormatter.formatDurationMs(activeRemainingSec * 1000L)),
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(15, 30, 60).forEach { m ->
                        OutlinedButton(onClick = { onSetMinutes(m) }, shape = RoundedCornerShape(4.dp), modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.sleep_timer_minutes, m))
                        }
                    }
                }
                OutlinedTextField(
                    value = customMinutes,
                    onValueChange = { customMinutes = it.filter(Char::isDigit) },
                    label = { Text(stringResource(R.string.sleep_timer_custom)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                shape = RoundedCornerShape(4.dp),
                onClick = {
                    val mins = customMinutes.toIntOrNull()
                    if (mins != null && mins > 0) onSetMinutes(mins) else onDismiss()
                },
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            if (activeRemainingSec > 0L) {
                TextButton(onClick = onCancelTimer) { Text(stringResource(R.string.action_cancel)) }
            } else {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) }
            }
        },
    )
}
