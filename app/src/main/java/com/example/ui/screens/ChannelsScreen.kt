package com.example.ui.screens

import androidx.annotation.OptIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.core.common.TimeFormatter
import com.example.core.common.UrlValidator
import com.example.core.database.ChannelEntity
import com.example.core.datastore.SortMode
import com.example.core.datastore.UserPreferences
import com.example.core.network.M3uParser
import com.example.core.network.NetworkMonitor
import com.example.core.network.NetworkSnapshot
import com.example.core.network.NetworkTransport
import com.example.core.network.StalkerPortalClient
import com.example.core.player.PlayerEngine
import com.example.core.security.CredentialVault
import com.example.domain.model.ContentType
import com.example.domain.model.DrmScheme
import com.example.domain.model.PlaybackDiagnostics
import com.example.domain.model.PlaybackRequest
import com.example.ui.components.ChannelLogo
import com.example.ui.components.LtrText
import com.example.ui.components.OpenAtvDivider
import com.example.ui.components.ReceiverBadge
import com.example.ui.components.ReceiverPanel
import com.example.ui.components.ReceiverPill
import com.example.ui.components.RemoteLegendBar
import com.example.ui.components.carbonFiberBackground
import com.example.ui.components.formatChannelNumber
import com.example.ui.components.formatKurdishDayName
import com.example.ui.components.formatReceiverDate
import com.example.ui.components.tvFocusHighlight
import com.example.ui.theme.RxBlack
import com.example.ui.theme.RxGreenOnline
import com.example.ui.theme.RxPurpleBright
import com.example.ui.theme.RxPurpleNeon
import com.example.ui.theme.RxPurpleSelectedBottom
import com.example.ui.theme.RxPurpleSelectedTop
import com.example.ui.theme.RxRedOffline
import com.example.ui.theme.RxSilverBorder
import com.example.ui.theme.RxSilverBright
import com.example.ui.theme.RxSilverHairline
import com.example.ui.theme.RxSurfaceGlossBottom
import com.example.ui.theme.RxSurfaceGlossTop
import com.example.ui.theme.RxTextMuted
import com.example.ui.theme.RxTextPrimary
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun ChannelsScreen(
    channels: List<ChannelEntity>,
    allGroups: List<String>,
    hiddenGroups: List<String>,
    networkSnapshot: NetworkSnapshot = NetworkSnapshot(),
    prefs: UserPreferences = UserPreferences(),
    selectedContentType: ContentType,
    selectedGroup: String,
    searchQuery: String,
    sortMode: SortMode,
    lowRamMode: Boolean,
    isTvMode: Boolean = false,
    selectedPreviewChannel: ChannelEntity? = null,
    searchExpanded: Boolean = false,
    infoDialogRequested: Boolean = false,
    onSearchExpandedChange: (Boolean) -> Unit = {},
    onInfoDialogConsumed: () -> Unit = {},
    onSelectPreviewChannel: (ChannelEntity?) -> Unit = {},
    onSelectContentType: (ContentType) -> Unit,
    onSelectGroup: (String) -> Unit,
    onSearchChange: (String) -> Unit,
    onSortModeChange: (SortMode) -> Unit,
    onHideGroup: (String) -> Unit,
    onShowGroup: (String) -> Unit,
    onOpenChannel: (ChannelEntity) -> Unit,
    onResolveChannelRequest: suspend (ChannelEntity) -> Result<PlaybackRequest> = { ch ->
        Result.success(
            PlaybackRequest(
                channelId = ch.id,
                title = ch.name,
                streamUrl = ch.streamUrl,
                contentType = ContentType.fromKey(ch.contentType),
                logoUrl = ch.logoUrl,
                groupTitle = ch.groupTitle,
                userAgent = ch.userAgent,
                referrer = ch.referrer,
                drmScheme = DrmScheme.fromKey(ch.drmScheme),
                drmLicenseUrl = ch.drmLicenseUrl,
            ),
        )
    },
    onToggleFavorite: (ChannelEntity) -> Unit,
    onMoveUp: (ChannelEntity) -> Unit,
    onMoveDown: (ChannelEntity) -> Unit,
    onSaveDrmConfig: (Long, DrmScheme, String, String) -> Unit,
    onAddPlaylistClick: () -> Unit = {},
    onNavigatePlaylists: () -> Unit = {},
    onNavigateSettings: () -> Unit = {},
    onNavigateMenu: () -> Unit = {},
    onExitClick: () -> Unit = {},
) {
    var showSortMenu by remember { mutableStateOf(false) }
    var showGroupsDialog by remember { mutableStateOf(false) }
    var detailChannel by remember { mutableStateOf<ChannelEntity?>(null) }
    var showReceiverInfoDialog by remember { mutableStateOf(false) }
    var liveDiagnostics by remember { mutableStateOf(PlaybackDiagnostics()) }

    LaunchedEffect(infoDialogRequested) {
        if (infoDialogRequested) {
            showReceiverInfoDialog = true
            onInfoDialogConsumed()
        }
    }

    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(15_000L)
        }
    }

    val visibleGroups = remember(allGroups, hiddenGroups) {
        val hiddenSet = hiddenGroups.toSet()
        allGroups.filterNot { hiddenSet.contains(it) }
    }

    val previewChannel = remember(selectedPreviewChannel, channels) {
        selectedPreviewChannel?.takeIf { sel -> channels.any { it.id == sel.id } } ?: channels.firstOrNull()
    }

    val cycleGroup: (Int) -> Unit = { delta ->
        val options = listOf("") + visibleGroups
        if (options.size > 1) {
            val currentIdx = options.indexOf(selectedGroup).coerceAtLeast(0)
            val nextIdx = (currentIdx + delta + options.size) % options.size
            onSelectGroup(options[nextIdx])
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .carbonFiberBackground(),
    ) {
        val isWideReceiver = maxWidth >= 600.dp

        Column(modifier = Modifier.fillMaxSize()) {
            // =========================================================================
            // TOP SATELLITE RECEIVER OSD BAR (No OpenATV logo — exact app name kept!)
            // =========================================================================
            ReceiverTopBar(
                selectedContentType = selectedContentType,
                nowMs = nowMs,
                isWide = isWideReceiver,
                isTvMode = isTvMode,
                onSelectContentType = onSelectContentType,
                onMenuClick = onNavigateMenu,
                onInfoClick = { showReceiverInfoDialog = true },
            )

            // =========================================================================
            // MAIN 2-PANEL RECEIVER AREA — NO EPG PANEL!
            // LEFT: Numbered Channel List (purple neon selected border)
            // RIGHT: Large Live TV Video Player (real ExoPlayer)
            // =========================================================================
            if (isWideReceiver) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // LEFT PANEL (~32%) — Channel List
                    ReceiverPanel(
                        modifier = Modifier
                            .width(305.dp)
                            .fillMaxHeight(),
                        borderColor = RxSilverBorder.copy(alpha = 0.8f),
                        cornerRadius = 8.dp,
                    ) {
                        ChannelListPanelContent(
                            channels = channels,
                            selectedGroup = selectedGroup,
                            searchQuery = searchQuery,
                            searchExpanded = searchExpanded,
                            sortMode = sortMode,
                            lowRamMode = lowRamMode,
                            previewChannel = previewChannel,
                            liveDiagnostics = liveDiagnostics,
                            onCyclePrevGroup = { cycleGroup(-1) },
                            onCycleNextGroup = { cycleGroup(1) },
                            onToggleSearch = { onSearchExpandedChange(!searchExpanded) },
                            onSearchChange = onSearchChange,
                            onOpenGroups = { showGroupsDialog = true },
                            onOpenSort = { showSortMenu = true },
                            showSortMenu = showSortMenu,
                            onDismissSort = { showSortMenu = false },
                            onSortModeChange = onSortModeChange,
                            onSelectChannel = { ch ->
                                if (previewChannel?.id == ch.id) {
                                    onOpenChannel(ch)
                                } else {
                                    onSelectPreviewChannel(ch)
                                }
                            },
                            onFocusChannel = { ch -> onSelectPreviewChannel(ch) },
                            onToggleFavorite = onToggleFavorite,
                            onInfoChannel = { ch -> detailChannel = ch },
                            onMoveUp = onMoveUp,
                            onMoveDown = onMoveDown,
                            onAddPlaylistClick = onAddPlaylistClick,
                        )
                    }

                    // RIGHT PANEL (weight 1f) — Prominent Live TV Video Player Bezel
                    ReceiverPanel(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        borderColor = RxPurpleNeon.copy(alpha = 0.85f),
                        cornerRadius = 8.dp,
                    ) {
                        LiveReceiverPlayerPane(
                            channel = previewChannel,
                            prefs = prefs,
                            onResolveChannelRequest = onResolveChannelRequest,
                            onDiagnosticsChanged = { liveDiagnostics = it },
                            onOpenFullscreen = { previewChannel?.let(onOpenChannel) },
                            onToggleFavorite = { previewChannel?.let(onToggleFavorite) },
                            onInfoClick = { showReceiverInfoDialog = true },
                            onAddPlaylistClick = onAddPlaylistClick,
                            showPrimaryCtaOnEmpty = true,
                        )
                    }
                }
            } else {
                // =========================================================================
                // COMPACT MOBILE PORTRAIT RECEIVER LAYOUT (Same Carbon + Purple Neon OSD)
                // =========================================================================
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    // Compact category pill strip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        CategoryTopTab(
                            label = stringResource(R.string.receiver_live_tv),
                            selected = selectedContentType == ContentType.LIVE,
                            modifier = Modifier.weight(1f),
                            onClick = { onSelectContentType(ContentType.LIVE) },
                        )
                        CategoryTopTab(
                            label = stringResource(R.string.receiver_movies),
                            selected = selectedContentType == ContentType.VOD,
                            modifier = Modifier.weight(1f),
                            onClick = { onSelectContentType(ContentType.VOD) },
                        )
                        CategoryTopTab(
                            label = stringResource(R.string.receiver_series),
                            selected = selectedContentType == ContentType.SERIES,
                            modifier = Modifier.weight(1f),
                            onClick = { onSelectContentType(ContentType.SERIES) },
                        )
                    }

                    // Prominent embedded player bezel (16:9-friendly) or welcome CTA when empty
                    ReceiverPanel(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (previewChannel != null) {
                                    Modifier.height(196.dp)
                                } else {
                                    Modifier.heightIn(min = 176.dp)
                                },
                            ),
                        borderColor = RxPurpleNeon.copy(alpha = 0.85f),
                        cornerRadius = 8.dp,
                    ) {
                        LiveReceiverPlayerPane(
                            channel = previewChannel,
                            prefs = prefs,
                            onResolveChannelRequest = onResolveChannelRequest,
                            onDiagnosticsChanged = { liveDiagnostics = it },
                            onOpenFullscreen = { previewChannel?.let(onOpenChannel) },
                            onToggleFavorite = { previewChannel?.let(onToggleFavorite) },
                            onInfoClick = { showReceiverInfoDialog = true },
                            onAddPlaylistClick = onAddPlaylistClick,
                            showPrimaryCtaOnEmpty = true,
                            fillEmptyHeight = false,
                        )
                    }

                    // Numbered channel list panel
                    ReceiverPanel(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        borderColor = RxSilverBorder.copy(alpha = 0.8f),
                        cornerRadius = 8.dp,
                    ) {
                        ChannelListPanelContent(
                            channels = channels,
                            selectedGroup = selectedGroup,
                            searchQuery = searchQuery,
                            searchExpanded = searchExpanded,
                            sortMode = sortMode,
                            lowRamMode = lowRamMode,
                            previewChannel = previewChannel,
                            liveDiagnostics = liveDiagnostics,
                            onCyclePrevGroup = { cycleGroup(-1) },
                            onCycleNextGroup = { cycleGroup(1) },
                            onToggleSearch = { onSearchExpandedChange(!searchExpanded) },
                            onSearchChange = onSearchChange,
                            onOpenGroups = { showGroupsDialog = true },
                            onOpenSort = { showSortMenu = true },
                            showSortMenu = showSortMenu,
                            onDismissSort = { showSortMenu = false },
                            onSortModeChange = onSortModeChange,
                            onSelectChannel = { ch ->
                                if (previewChannel?.id == ch.id) {
                                    onOpenChannel(ch)
                                } else {
                                    onSelectPreviewChannel(ch)
                                }
                            },
                            onFocusChannel = { ch -> onSelectPreviewChannel(ch) },
                            onToggleFavorite = onToggleFavorite,
                            onInfoChannel = { ch -> detailChannel = ch },
                            onMoveUp = onMoveUp,
                            onMoveDown = onMoveDown,
                            onAddPlaylistClick = onAddPlaylistClick,
                        )
                    }
                }
            }

            // =========================================================================
            // BOTTOM REAL STATUS PILL BAR (ZERO fake Astra / frequency / SNR / AGC!)
            // =========================================================================
            ReceiverRealStatusPillBar(
                channel = previewChannel,
                diagnostics = liveDiagnostics,
                networkSnapshot = networkSnapshot,
                compact = !isWideReceiver,
            )

            // =========================================================================
            // BOTTOM REMOTE CONTROL LEGEND BAR (Clickable + Real TV Remote Key Mapping)
            // =========================================================================
            RemoteLegendBar(
                onExit = onExitClick,
                onSearch = { onSearchExpandedChange(!searchExpanded) },
                onPlaylists = onNavigatePlaylists,
                onSettings = onNavigateSettings,
                onMenu = onNavigateMenu,
                onInfo = { showReceiverInfoDialog = true },
                compact = !isWideReceiver,
            )
        }
    }

    if (showGroupsDialog) {
        AlertDialog(
            onDismissRequest = { showGroupsDialog = false },
            shape = RoundedCornerShape(8.dp),
            title = { Text(stringResource(R.string.channels_manage_groups)) },
            text = {
                LazyColumn(
                    modifier = Modifier.height(280.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    itemsIndexed(allGroups, key = { _, grp -> grp }) { _, grp ->
                        val isHidden = hiddenGroups.contains(grp)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                if (isHidden) {
                                    Icon(
                                        Icons.Filled.VisibilityOff,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                }
                                Text(grp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Switch(
                                checked = !isHidden,
                                onCheckedChange = { show -> if (show) onShowGroup(grp) else onHideGroup(grp) },
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showGroupsDialog = false }) {
                    Text(stringResource(R.string.action_close))
                }
            },
        )
    }

    if (showReceiverInfoDialog) {
        ReceiverInfoDialog(
            channel = previewChannel,
            diagnostics = liveDiagnostics,
            networkSnapshot = networkSnapshot,
            onEditDrm = {
                showReceiverInfoDialog = false
                previewChannel?.let { detailChannel = it }
            },
            onDismiss = { showReceiverInfoDialog = false },
        )
    }

    detailChannel?.let { ch ->
        ChannelDetailsDialog(
            channel = ch,
            onDismiss = { detailChannel = null },
            onSaveDrm = { scheme, licenseUrl, headersText ->
                onSaveDrmConfig(ch.id, scheme, licenseUrl, headersText)
                detailChannel = null
            },
        )
    }
}

@Composable
private fun ReceiverTopBar(
    selectedContentType: ContentType,
    nowMs: Long,
    isWide: Boolean,
    isTvMode: Boolean,
    onSelectContentType: (ContentType) -> Unit,
    onMenuClick: () -> Unit,
    onInfoClick: () -> Unit,
) {
    val barBrush = Brush.verticalGradient(listOf(RxSurfaceGlossTop, Color(0xFF0A0C14)))
    val clockStr = TimeFormatter.formatClock(nowMs)
    val dayName = remember(nowMs / 60_000L) { formatKurdishDayName(nowMs) }
    val dateStr = remember(nowMs / 60_000L) { formatReceiverDate(nowMs) }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(barBrush)
                .padding(horizontal = if (isWide) 12.dp else 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            // Brand (Exact app name preserved: Kurdish IPTV Player)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = if (isWide) Modifier else Modifier.weight(1f),
            ) {
                Box(
                    modifier = Modifier
                        .size(if (isWide) 36.dp else 30.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(RxPurpleSelectedBottom)
                        .border(1.dp, RxPurpleNeon.copy(alpha = 0.85f), RoundedCornerShape(6.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(R.drawable.kurdish_iptv_icon_1797855186605),
                        contentDescription = stringResource(R.string.app_name),
                        modifier = Modifier.size(if (isWide) 28.dp else 22.dp),
                    )
                }
                Column {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = (if (isWide) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall)
                            .copy(fontWeight = FontWeight.Bold),
                        color = RxTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (isWide && isTvMode) {
                        ReceiverBadge(
                            label = "TV",
                            containerColor = RxPurpleSelectedTop,
                            contentColor = RxPurpleBright,
                            borderColor = RxPurpleNeon,
                        )
                    }
                }
            }

            // Center Category Switcher on Wide / TV Screens: تیڤی - فیلم - زنجیرە
            if (isWide) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xFF07090F))
                        .border(1.dp, RxSilverBorder.copy(alpha = 0.65f), RoundedCornerShape(50))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CategoryTopTab(
                        label = stringResource(R.string.receiver_live_tv),
                        selected = selectedContentType == ContentType.LIVE,
                        onClick = { onSelectContentType(ContentType.LIVE) },
                    )
                    CategoryTopTab(
                        label = stringResource(R.string.receiver_movies),
                        selected = selectedContentType == ContentType.VOD,
                        onClick = { onSelectContentType(ContentType.VOD) },
                    )
                    CategoryTopTab(
                        label = stringResource(R.string.receiver_series),
                        selected = selectedContentType == ContentType.SERIES,
                        onClick = { onSelectContentType(ContentType.SERIES) },
                    )
                }
            }

            // Right Controls: Menu + Info + Live Clock / Kurdish Day & Date
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (isWide) 8.dp else 4.dp),
            ) {
                ReceiverPill(
                    onClick = onMenuClick,
                    modifier = Modifier.tvFocusHighlight(18.dp).testTag("topbar_menu_btn"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Menu,
                            contentDescription = stringResource(R.string.receiver_menu),
                            tint = RxPurpleBright,
                            modifier = Modifier.size(16.dp),
                        )
                        if (isWide) {
                            Text(
                                text = stringResource(R.string.receiver_menu),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = RxTextPrimary,
                                maxLines = 1,
                            )
                        }
                    }
                }
                ReceiverPill(
                    onClick = onInfoClick,
                    modifier = Modifier.tvFocusHighlight(18.dp).testTag("topbar_info_btn"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Info,
                            contentDescription = stringResource(R.string.receiver_info),
                            tint = RxSilverBright,
                            modifier = Modifier.size(16.dp),
                        )
                        if (isWide) {
                            Text(
                                text = stringResource(R.string.receiver_info),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = RxTextPrimary,
                                maxLines = 1,
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(26.dp)
                        .background(RxSilverHairline),
                )

                Column(horizontalAlignment = Alignment.End) {
                    LtrText(
                        text = clockStr,
                        color = RxTextPrimary,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "$dayName • $dateStr",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 12.sp),
                        color = RxTextMuted,
                        maxLines = 1,
                    )
                }
            }
        }
        // Signature purple neon + silver top bar bottom border
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            RxSilverBorder.copy(alpha = 0.55f),
                            RxPurpleNeon,
                            RxPurpleBright,
                            RxPurpleNeon,
                            RxSilverBorder.copy(alpha = 0.55f),
                        ),
                    ),
                ),
        )
    }
}

@Composable
private fun CategoryTopTab(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                if (selected) {
                    Brush.verticalGradient(listOf(RxPurpleSelectedTop, RxPurpleSelectedBottom))
                } else {
                    Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
                },
            )
            .border(
                width = 1.dp,
                color = if (selected) RxPurpleBright else RxSilverHairline.copy(alpha = 0.4f),
                shape = shape,
            )
            .tvFocusHighlight(18.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            ),
            color = if (selected) Color.White else RxTextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ChannelListPanelContent(
    channels: List<ChannelEntity>,
    selectedGroup: String,
    searchQuery: String,
    searchExpanded: Boolean,
    sortMode: SortMode,
    lowRamMode: Boolean,
    previewChannel: ChannelEntity?,
    liveDiagnostics: PlaybackDiagnostics,
    onCyclePrevGroup: () -> Unit,
    onCycleNextGroup: () -> Unit,
    onToggleSearch: () -> Unit,
    onSearchChange: (String) -> Unit,
    onOpenGroups: () -> Unit,
    onOpenSort: () -> Unit,
    showSortMenu: Boolean,
    onDismissSort: () -> Unit,
    onSortModeChange: (SortMode) -> Unit,
    onSelectChannel: (ChannelEntity) -> Unit,
    onFocusChannel: (ChannelEntity) -> Unit,
    onToggleFavorite: (ChannelEntity) -> Unit,
    onInfoChannel: (ChannelEntity) -> Unit,
    onMoveUp: (ChannelEntity) -> Unit,
    onMoveDown: (ChannelEntity) -> Unit,
    onAddPlaylistClick: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        // Glossy Channel List Header: ◄ [TV] لیستی کەناڵەکان ►
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color(0xFF23133D), RxSurfaceGlossBottom)))
                .padding(horizontal = 4.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(
                onClick = onCyclePrevGroup,
                modifier = Modifier.tvFocusHighlight(6.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = stringResource(R.string.receiver_group_prev),
                    tint = RxSilverBright,
                    modifier = Modifier.size(20.dp),
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = Icons.Filled.Tv,
                    contentDescription = null,
                    tint = RxPurpleBright,
                    modifier = Modifier.size(18.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.receiver_channel_list),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = RxTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (selectedGroup.isNotEmpty()) {
                        Text(
                            text = selectedGroup,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = RxPurpleBright,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                ReceiverBadge(
                    label = "${channels.size}",
                    containerColor = Color(0xFF1A0D30),
                    contentColor = RxPurpleBright,
                    borderColor = RxPurpleNeon.copy(alpha = 0.7f),
                )
            }
            IconButton(
                onClick = onCycleNextGroup,
                modifier = Modifier.tvFocusHighlight(6.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = stringResource(R.string.receiver_group_next),
                    tint = RxSilverBright,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        // Purple neon header underline
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Brush.horizontalGradient(listOf(RxSilverHairline, RxPurpleNeon, RxSilverHairline))),
        )

        // Compact Tool Strip (Search toggle / Group Manager / Sort)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0A0D16))
                .padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = if (selectedGroup.isEmpty()) stringResource(R.string.channels_all_groups) else selectedGroup,
                style = MaterialTheme.typography.labelSmall,
                color = RxTextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onToggleSearch) {
                    Icon(
                        imageVector = if (searchExpanded) Icons.Filled.Close else Icons.Filled.Search,
                        contentDescription = stringResource(R.string.remote_search),
                        tint = if (searchExpanded) RxPurpleBright else RxSilverBright,
                        modifier = Modifier.size(18.dp),
                    )
                }
                IconButton(onClick = onOpenGroups) {
                    Icon(
                        imageVector = Icons.Filled.FilterList,
                        contentDescription = stringResource(R.string.channels_manage_groups),
                        tint = RxSilverBright,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Box {
                    IconButton(onClick = onOpenSort) {
                        Icon(
                            imageVector = Icons.Filled.Sort,
                            contentDescription = stringResource(R.string.channels_sort_order),
                            tint = RxSilverBright,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    DropdownMenu(expanded = showSortMenu, onDismissRequest = onDismissSort) {
                        SortOptionMenuItem(stringResource(R.string.channels_sort_default), sortMode == SortMode.DEFAULT) {
                            onSortModeChange(SortMode.DEFAULT); onDismissSort()
                        }
                        SortOptionMenuItem(stringResource(R.string.channels_sort_name_asc), sortMode == SortMode.NAME_ASC) {
                            onSortModeChange(SortMode.NAME_ASC); onDismissSort()
                        }
                        SortOptionMenuItem(stringResource(R.string.channels_sort_name_desc), sortMode == SortMode.NAME_DESC) {
                            onSortModeChange(SortMode.NAME_DESC); onDismissSort()
                        }
                        SortOptionMenuItem(stringResource(R.string.channels_sort_recent), sortMode == SortMode.RECENT) {
                            onSortModeChange(SortMode.RECENT); onDismissSort()
                        }
                        SortOptionMenuItem(stringResource(R.string.channels_sort_custom), sortMode == SortMode.CUSTOM) {
                            onSortModeChange(SortMode.CUSTOM); onDismissSort()
                        }
                    }
                }
            }
        }

        if (searchExpanded || searchQuery.isNotEmpty()) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                placeholder = {
                    Text(
                        text = stringResource(R.string.channels_search_hint),
                        style = MaterialTheme.typography.bodySmall,
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .testTag("channels_search_input"),
            )
        }

        OpenAtvDivider()

        if (channels.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Outlined.LiveTv,
                        contentDescription = null,
                        tint = RxPurpleBright,
                        modifier = Modifier.size(34.dp),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.channels_empty),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = RxTextPrimary,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    TextButton(onClick = onAddPlaylistClick) {
                        Text(stringResource(R.string.home_add_first_playlist), color = RxPurpleBright)
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 5.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                itemsIndexed(channels, key = { _, ch -> ch.id }) { index, ch ->
                    val isSelected = previewChannel?.id == ch.id
                    val verifiedBadge = if (isSelected) liveDiagnostics.verifiedQualityBadge else ""
                    ChannelListRow(
                        channel = ch,
                        displayIndex = index,
                        isSelected = isSelected,
                        verifiedQualityBadge = verifiedBadge,
                        showReorder = sortMode == SortMode.CUSTOM,
                        lowRamMode = lowRamMode,
                        onFocus = { onFocusChannel(ch) },
                        onClick = { onSelectChannel(ch) },
                        onToggleFavorite = { onToggleFavorite(ch) },
                        onInfoClick = { onInfoChannel(ch) },
                        onMoveUp = { onMoveUp(ch) },
                        onMoveDown = { onMoveDown(ch) },
                    )
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun LiveReceiverPlayerPane(
    channel: ChannelEntity?,
    prefs: UserPreferences,
    onResolveChannelRequest: suspend (ChannelEntity) -> Result<PlaybackRequest>,
    onDiagnosticsChanged: (PlaybackDiagnostics) -> Unit,
    onOpenFullscreen: () -> Unit,
    onToggleFavorite: () -> Unit,
    onInfoClick: () -> Unit,
    onAddPlaylistClick: () -> Unit,
    showPrimaryCtaOnEmpty: Boolean,
    fillEmptyHeight: Boolean = true,
) {
    if (channel == null) {
        LaunchedEffect(Unit) { onDiagnosticsChanged(PlaybackDiagnostics()) }
        Box(
            modifier = Modifier
                .then(if (fillEmptyHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth())
                .background(
                    Brush.radialGradient(
                        listOf(Color(0xFF21103C), Color(0xFF07080E)),
                    ),
                )
                .padding(horizontal = 16.dp, vertical = if (fillEmptyHeight) 18.dp else 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(if (fillEmptyHeight) 54.dp else 44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF170B2A))
                        .border(1.5.dp, RxPurpleNeon, RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LiveTv,
                        contentDescription = null,
                        tint = RxPurpleBright,
                        modifier = Modifier.size(30.dp),
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.home_empty_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = RxTextPrimary,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.receiver_no_channel_selected),
                    style = MaterialTheme.typography.bodySmall,
                    color = RxTextMuted,
                    textAlign = TextAlign.Center,
                )
                if (showPrimaryCtaOnEmpty) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = onAddPlaylistClick,
                        shape = RoundedCornerShape(6.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = RxPurpleNeon,
                            contentColor = Color.White,
                        ),
                        modifier = Modifier
                            .border(1.dp, RxPurpleBright, RoundedCornerShape(6.dp))
                            .tvFocusHighlight(6.dp)
                            .testTag("home_primary_cta"),
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.home_add_first_playlist), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        return
    }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var isBuffering by remember(channel.id) { mutableStateOf(true) }
    var isPlaying by remember(channel.id) { mutableStateOf(false) }
    var hasError by remember(channel.id) { mutableStateOf(false) }
    var activeRequest by remember(channel.id) { mutableStateOf<PlaybackRequest?>(null) }

    // Single lightweight ExoPlayer instance for the embedded live TV bezel
    val player = remember(prefs.hardwareDecoder, prefs.bufferProfile) {
        PlayerEngine.createExoPlayer(context, prefs, lowMemoryMode = true)
    }

    LaunchedEffect(channel.id, channel.streamUrl) {
        hasError = false
        isBuffering = true
        onDiagnosticsChanged(PlaybackDiagnostics(drmStatus = channel.drmScheme))
        onResolveChannelRequest(channel)
            .onSuccess { req ->
                activeRequest = req
                PlayerEngine.prepareMedia(context, player, req, prefs)
            }
            .onFailure {
                hasError = true
                isBuffering = false
            }
    }

    DisposableEffect(player, lifecycleOwner) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    hasError = false
                    onDiagnosticsChanged(
                        PlayerEngine.readDiagnostics(
                            player = player,
                            hardwareEnabled = prefs.hardwareDecoder,
                            drmScheme = activeRequest?.drmScheme ?: DrmScheme.NONE,
                        ),
                    )
                }
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onTracksChanged(tracks: Tracks) {
                onDiagnosticsChanged(
                    PlayerEngine.readDiagnostics(
                        player = player,
                        hardwareEnabled = prefs.hardwareDecoder,
                        drmScheme = activeRequest?.drmScheme ?: DrmScheme.NONE,
                    ),
                )
            }

            override fun onPlayerError(error: PlaybackException) {
                hasError = true
                isBuffering = false
            }
        }
        player.addListener(listener)

        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                player.pause()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            player.removeListener(listener)
            player.release()
        }
    }

    LaunchedEffect(player, channel.id) {
        while (true) {
            if (player.playbackState == Player.STATE_READY || player.playbackState == Player.STATE_BUFFERING) {
                onDiagnosticsChanged(
                    PlayerEngine.readDiagnostics(
                        player = player,
                        hardwareEnabled = prefs.hardwareDecoder,
                        drmScheme = activeRequest?.drmScheme ?: DrmScheme.NONE,
                    ),
                )
            }
            delay(1_500L)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(onClick = onOpenFullscreen),
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    this.player = player
                }
            },
            update = { view ->
                view.player = player
            },
            modifier = Modifier.fillMaxSize(),
        )

        if (isBuffering && !hasError) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                CircularProgressIndicator(
                    color = RxPurpleBright,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(34.dp),
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.receiver_connecting),
                    style = MaterialTheme.typography.labelSmall,
                    color = RxTextPrimary,
                )
            }
        }

        if (hasError) {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = Color(0xE00A0C14),
                modifier = Modifier
                    .align(Alignment.Center)
                    .border(1.dp, RxRedOffline, RoundedCornerShape(6.dp)),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = stringResource(R.string.player_error_title),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = RxRedOffline,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    TextButton(onClick = onOpenFullscreen) {
                        Text(stringResource(R.string.receiver_fullscreen), color = RxPurpleBright)
                    }
                }
            }
        }

        // Top glossy receiver overlay strip inside the live video frame
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .background(Brush.verticalGradient(listOf(Color(0xC805060A), Color.Transparent)))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
            ) {
                ChannelLogo(
                    logoUrl = channel.logoUrl,
                    title = channel.name,
                    size = 32.dp,
                    lowRamMode = prefs.lowRamMode,
                )
                Text(
                    text = channel.name,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { if (player.isPlaying) player.pause() else player.play() }) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = stringResource(R.string.cd_play_pause),
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        imageVector = if (channel.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = stringResource(R.string.cd_favorite),
                        tint = if (channel.isFavorite) RxPurpleBright else Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(onClick = onInfoClick) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = stringResource(R.string.receiver_info),
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(onClick = onOpenFullscreen, modifier = Modifier.testTag("receiver_fullscreen_btn")) {
                    Icon(
                        imageVector = Icons.Filled.Fullscreen,
                        contentDescription = stringResource(R.string.receiver_fullscreen),
                        tint = RxPurpleBright,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ReceiverRealStatusPillBar(
    channel: ChannelEntity?,
    diagnostics: PlaybackDiagnostics,
    networkSnapshot: NetworkSnapshot,
    compact: Boolean,
) {
    val transportText = when (networkSnapshot.transport) {
        NetworkTransport.WIFI -> stringResource(R.string.network_transport_wifi)
        NetworkTransport.ETHERNET -> stringResource(R.string.network_transport_ethernet)
        NetworkTransport.CELLULAR -> stringResource(R.string.network_transport_cellular)
        NetworkTransport.VPN -> stringResource(R.string.network_transport_vpn)
        NetworkTransport.OTHER -> "NET"
        NetworkTransport.NONE -> stringResource(R.string.network_transport_offline)
    }
    val statusShort = if (networkSnapshot.isConnected) {
        stringResource(R.string.receiver_network_connected_short)
    } else {
        stringResource(R.string.receiver_network_offline_short)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF06070C))
            .padding(horizontal = if (compact) 6.dp else 10.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Real Network Transport & Status Pill
        ReceiverPill(modifier = Modifier.weight(if (compact) 1.2f else 1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(
                    imageVector = if (networkSnapshot.isConnected) Icons.Filled.Wifi else Icons.Filled.WifiOff,
                    contentDescription = null,
                    tint = if (networkSnapshot.isValidated) RxGreenOnline else RxRedOffline,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = "$transportText: $statusShort",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 11.sp),
                    color = RxTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Real TrafficStats Throughput Pill (only shown when supported & connected)
        if (networkSnapshot.isConnected && networkSnapshot.trafficStatsSupported) {
            ReceiverPill {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Speed,
                        contentDescription = null,
                        tint = RxPurpleBright,
                        modifier = Modifier.size(14.dp),
                    )
                    LtrText(
                        text = "↓ ${NetworkMonitor.formatBytesRate(networkSnapshot.downloadKBytePerSec)}",
                        color = RxTextPrimary,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        // Real Wi-Fi RSSI in dBm ONLY when reported by Android (never fabricated %)
        if (!compact && networkSnapshot.wifiRssiDbm != null) {
            ReceiverPill {
                LtrText(
                    text = "${networkSnapshot.wifiRssiDbm} dBm",
                    color = RxSilverBright,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        // Real Active Stream Quality / Resolution / FPS Pill (only when playing real video!)
        if (channel != null && diagnostics.resolution != "-" && diagnostics.height > 0) {
            ReceiverPill(highlighted = true) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    if (diagnostics.verifiedQualityBadge.isNotEmpty()) {
                        ReceiverBadge(
                            label = diagnostics.verifiedQualityBadge,
                            containerColor = RxPurpleNeon,
                            contentColor = Color.White,
                            borderColor = RxPurpleBright,
                        )
                    }
                    LtrText(
                        text = if (!compact && diagnostics.frameRate > 0f) {
                            "${diagnostics.height}p • ${String.format(Locale.US, "%.0f", diagnostics.frameRate)}fps"
                        } else {
                            "${diagnostics.height}p"
                        },
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        } else if (!compact && channel != null && diagnostics.bitrateKbps > 0) {
            ReceiverPill {
                LtrText(
                    text = NetworkMonitor.formatBitrateKbps(diagnostics.bitrateKbps),
                    color = RxSilverBright,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun ReceiverInfoDialog(
    channel: ChannelEntity?,
    diagnostics: PlaybackDiagnostics,
    networkSnapshot: NetworkSnapshot,
    onEditDrm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val unavailable = stringResource(R.string.network_unavailable)
    val transportStr = when (networkSnapshot.transport) {
        NetworkTransport.WIFI -> stringResource(R.string.network_transport_wifi)
        NetworkTransport.ETHERNET -> stringResource(R.string.network_transport_ethernet)
        NetworkTransport.CELLULAR -> stringResource(R.string.network_transport_cellular)
        NetworkTransport.VPN -> stringResource(R.string.network_transport_vpn)
        NetworkTransport.OTHER -> "NET"
        NetworkTransport.NONE -> stringResource(R.string.network_transport_offline)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(8.dp),
        containerColor = Color(0xFF0E111B),
        title = {
            Text(
                text = stringResource(R.string.receiver_channel_info_title),
                color = RxTextPrimary,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (channel != null) {
                    Text(
                        text = channel.name,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = RxPurpleBright,
                    )
                    Text(
                        text = "${channel.groupTitle} • ${channel.contentType}",
                        style = MaterialTheme.typography.bodySmall,
                        color = RxTextMuted,
                    )
                    OpenAtvDivider()
                    DiagRow(stringResource(R.string.diag_format), diagnostics.streamFormat)
                    DiagRow(stringResource(R.string.diag_video), "${diagnostics.videoCodec} (${diagnostics.resolution})")
                    DiagRow(stringResource(R.string.diag_audio), diagnostics.audioCodec)
                    DiagRow(
                        stringResource(R.string.receiver_fps),
                        if (diagnostics.frameRate > 0f) String.format(Locale.US, "%.2f", diagnostics.frameRate) else "-",
                    )
                    DiagRow(stringResource(R.string.receiver_bitrate), NetworkMonitor.formatBitrateKbps(diagnostics.bitrateKbps))
                    DiagRow(stringResource(R.string.receiver_decoder), diagnostics.decoderMode)
                    DiagRow(stringResource(R.string.receiver_buffer), "${diagnostics.bufferedMs} ms")
                    OpenAtvDivider()
                }
                DiagRow(transportStr, if (networkSnapshot.isValidated) stringResource(R.string.network_status_validated) else stringResource(R.string.network_status_offline))
                DiagRow(
                    stringResource(R.string.network_download_speed),
                    if (networkSnapshot.trafficStatsSupported && networkSnapshot.isConnected) NetworkMonitor.formatBytesRate(networkSnapshot.downloadKBytePerSec) else unavailable,
                )
                DiagRow(
                    stringResource(R.string.network_wifi_rssi),
                    networkSnapshot.wifiRssiDbm?.let { "$it dBm" } ?: unavailable,
                )
            }
        },
        confirmButton = {
            if (channel != null) {
                TextButton(onClick = onEditDrm) {
                    Text(stringResource(R.string.player_drm_config), color = RxPurpleBright)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close), color = RxSilverBright)
            }
        },
    )
}

@Composable
private fun SortOptionMenuItem(label: String, selected: Boolean, onClick: () -> Unit) {
    DropdownMenuItem(
        text = {
            Text(
                text = label,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                color = if (selected) RxPurpleBright else MaterialTheme.colorScheme.onSurface,
            )
        },
        onClick = onClick,
    )
}

@Composable
fun ChannelListRow(
    channel: ChannelEntity,
    displayIndex: Int = 0,
    isSelected: Boolean = false,
    verifiedQualityBadge: String = "",
    showReorder: Boolean = false,
    lowRamMode: Boolean = false,
    onFocus: () -> Unit = {},
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onInfoClick: (() -> Unit)? = null,
    onMoveUp: (() -> Unit)? = null,
    onMoveDown: (() -> Unit)? = null,
) {
    val shape = RoundedCornerShape(6.dp)
    val bgBrush = if (isSelected) {
        Brush.verticalGradient(listOf(RxPurpleSelectedTop, RxPurpleSelectedBottom))
    } else {
        Brush.verticalGradient(listOf(Color(0xFF10131E), Color(0xFF0A0C14)))
    }
    val borderColor = if (isSelected) RxPurpleBright else RxSilverHairline.copy(alpha = 0.7f)
    val borderWidth = if (isSelected) 1.5.dp else 0.75.dp
    val nameColor = if (isSelected) Color.White else RxTextPrimary

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bgBrush, shape)
            .border(borderWidth, borderColor, shape)
            .onFocusChanged { if (it.isFocused) onFocus() }
            .tvFocusHighlight(6.dp)
            .clickable(onClick = onClick)
            .testTag("channel_row_${channel.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 4-Digit Padded Satellite Receiver Channel Number (e.g. 0001)
            LtrText(
                text = formatChannelNumber(channel.channelNumber, displayIndex),
                color = if (isSelected) RxPurpleBright else RxSilverBorder,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.width(36.dp),
            )

            ChannelLogo(
                logoUrl = channel.logoUrl,
                title = channel.name,
                size = 34.dp,
                lowRamMode = lowRamMode,
            )
            Spacer(modifier = Modifier.width(8.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = channel.name,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    ),
                    color = nameColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = channel.groupTitle,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = if (isSelected) RxSilverBright else RxTextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (channel.drmScheme != DrmScheme.NONE.key) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = stringResource(R.string.channels_drm_protected),
                            tint = RxPurpleBright,
                            modifier = Modifier.size(11.dp),
                        )
                    }
                    if (StalkerPortalClient.needsDynamicLink(channel.streamUrl)) {
                        ReceiverBadge(label = "MAC", containerColor = Color(0xFF1E1036), contentColor = RxPurpleBright, borderColor = RxPurpleNeon)
                    }
                }
            }

            // ONLY show HD/FHD/4K badge when verified from REAL active playback video height!
            if (verifiedQualityBadge.isNotEmpty()) {
                ReceiverBadge(
                    label = verifiedQualityBadge,
                    containerColor = RxPurpleNeon,
                    contentColor = Color.White,
                    borderColor = RxPurpleBright,
                )
                Spacer(modifier = Modifier.width(2.dp))
            }

            if (showReorder && onMoveUp != null && onMoveDown != null) {
                IconButton(onClick = onMoveUp) {
                    Icon(Icons.Filled.ArrowUpward, contentDescription = stringResource(R.string.channels_move_up), tint = RxSilverBright)
                }
                IconButton(onClick = onMoveDown) {
                    Icon(Icons.Filled.ArrowDownward, contentDescription = stringResource(R.string.channels_move_down), tint = RxSilverBright)
                }
            }
            if (onInfoClick != null && isSelected) {
                IconButton(onClick = onInfoClick) {
                    Icon(Icons.Filled.Info, contentDescription = stringResource(R.string.channels_details), tint = RxSilverBright, modifier = Modifier.size(18.dp))
                }
            }
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    imageVector = if (channel.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    contentDescription = stringResource(R.string.cd_favorite),
                    tint = if (channel.isFavorite) RxPurpleBright else RxTextMuted,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun ChannelDetailsDialog(
    channel: ChannelEntity,
    onDismiss: () -> Unit,
    onSaveDrm: (DrmScheme, String, String) -> Unit,
) {
    var drmScheme by remember { mutableStateOf(DrmScheme.fromKey(channel.drmScheme)) }
    var licenseUrl by remember { mutableStateOf(channel.drmLicenseUrl) }
    var headersText by remember {
        mutableStateOf(
            M3uParser.decodeHeadersFromJson(CredentialVault.decrypt(channel.encryptedDrmHeaders))
                .entries.joinToString("\n") { "${it.key}: ${it.value}" },
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(8.dp),
        title = { Text(channel.name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "${stringResource(R.string.channels_details)}: ${channel.groupTitle} • ${channel.contentType}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LtrText(text = UrlValidator.redactUrlForDisplay(channel.streamUrl))
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.player_drm_config),
                    style = MaterialTheme.typography.labelLarge,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DrmScheme.entries.forEach { s ->
                        FilterChip(
                            selected = drmScheme == s,
                            onClick = { drmScheme = s },
                            shape = RoundedCornerShape(6.dp),
                            label = { Text(s.key) },
                        )
                    }
                }
                if (drmScheme != DrmScheme.NONE) {
                    OutlinedTextField(
                        value = licenseUrl,
                        onValueChange = { licenseUrl = it },
                        label = { Text(stringResource(R.string.player_drm_license_url)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = headersText,
                        onValueChange = { headersText = it },
                        label = { Text(stringResource(R.string.player_drm_headers)) },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = stringResource(R.string.player_drm_notice),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSaveDrm(drmScheme, licenseUrl, headersText) }, shape = RoundedCornerShape(6.dp)) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        },
    )
}
