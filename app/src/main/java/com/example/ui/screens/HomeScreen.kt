package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.common.TimeFormatter
import com.example.core.database.ChannelEntity
import com.example.core.network.NetworkMonitor
import com.example.core.network.NetworkSnapshot
import com.example.core.network.NetworkTransport
import com.example.ui.components.ChannelLogo
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LtrText
import com.example.ui.components.OpenAtvDivider
import com.example.ui.components.ReceiverBadge
import com.example.ui.components.ReceiverPanel
import com.example.ui.components.SectionHeader
import com.example.ui.components.ThroughputSparkline
import com.example.ui.components.carbonFiberBackground
import com.example.ui.components.formatKurdishDayName
import com.example.ui.components.formatReceiverDate
import com.example.ui.components.tvFocusHighlight
import com.example.ui.theme.RxGreenOnline
import com.example.ui.theme.RxPurpleBright
import com.example.ui.theme.RxPurpleNeon
import com.example.ui.theme.RxPurpleSelectedBottom
import com.example.ui.theme.RxPurpleSelectedTop
import com.example.ui.theme.RxRedOffline
import com.example.ui.theme.RxSilverBorder
import com.example.ui.theme.RxSilverBright
import com.example.ui.theme.RxTextMuted
import com.example.ui.theme.RxTextPrimary
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
    playlistCount: Int,
    channelCount: Int,
    favoriteCount: Int,
    epgCount: Int,
    recentChannels: List<ChannelEntity>,
    favoriteChannels: List<ChannelEntity>,
    networkSnapshot: NetworkSnapshot,
    lowRamMode: Boolean,
    isTvMode: Boolean,
    onAddPlaylistClick: () -> Unit,
    onOpenChannel: (ChannelEntity) -> Unit,
    onNavigateMultiView: () -> Unit,
    onNavigateLocalMedia: () -> Unit,
    onNavigateFavorites: () -> Unit,
    onNavigateHistory: () -> Unit,
    onNavigateEpg: () -> Unit,
    onNavigateTv: () -> Unit,
    onNavigateBackup: () -> Unit,
    onNavigateSettings: () -> Unit,
    onNavigateChannels: () -> Unit,
) {
    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(15_000L)
        }
    }
    val clockText = TimeFormatter.formatClock(nowMs)
    val dateLine = remember(nowMs / 60_000L) { "${formatKurdishDayName(nowMs)} • ${formatReceiverDate(nowMs)}" }

    val transportLabel = when (networkSnapshot.transport) {
        NetworkTransport.WIFI -> stringResource(R.string.network_transport_wifi)
        NetworkTransport.ETHERNET -> stringResource(R.string.network_transport_ethernet)
        NetworkTransport.CELLULAR -> stringResource(R.string.network_transport_cellular)
        NetworkTransport.VPN -> stringResource(R.string.network_transport_vpn)
        NetworkTransport.OTHER -> "NET"
        NetworkTransport.NONE -> stringResource(R.string.network_transport_offline)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .carbonFiberBackground()
            .testTag("home_screen_list"),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // OpenATV / Enigma2 Flat Receiver Top Header Bar
        item {
            ReceiverPanel(
                modifier = Modifier.fillMaxWidth(),
                containerColor = MaterialTheme.colorScheme.surface,
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .background(MaterialTheme.colorScheme.background, RoundedCornerShape(4.dp))
                                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(4.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Image(
                                    painter = painterResource(R.drawable.kurdish_iptv_icon_1797855186605),
                                    contentDescription = null,
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = stringResource(R.string.home_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            LtrText(
                                text = clockText,
                                color = RxTextPrimary,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = dateLine,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = RxTextMuted,
                                maxLines = 1,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                if (lowRamMode) {
                                    ReceiverBadge(
                                        label = "FAST",
                                        containerColor = RxPurpleSelectedTop,
                                        contentColor = RxPurpleBright,
                                        borderColor = RxPurpleNeon,
                                    )
                                }
                                if (isTvMode) {
                                    ReceiverBadge(
                                        label = "TV",
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                        contentColor = RxSilverBright,
                                    )
                                }
                            }
                        }
                    }

                    OpenAtvDivider()

                    // Compact Primary Action Strip
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = if (channelCount > 0) onNavigateChannels else onAddPlaylistClick,
                            shape = RoundedCornerShape(4.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1.45f)
                                .height(44.dp)
                                .border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(4.dp))
                                .tvFocusHighlight(4.dp)
                                .testTag("home_primary_cta"),
                        ) {
                            Icon(
                                imageVector = if (channelCount > 0) Icons.Filled.PlayArrow else Icons.Filled.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (channelCount > 0) stringResource(R.string.nav_channels) else stringResource(R.string.home_add_first_playlist),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        OutlinedButton(
                            onClick = onNavigateLocalMedia,
                            shape = RoundedCornerShape(4.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .tvFocusHighlight(4.dp)
                                .testTag("home_local_media_cta"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.FolderOpen,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.home_qa_local),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        // Crisp 3-cell Receiver Counters Strip (NO EPG counter)
        item {
            ReceiverPanel(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StatCell(playlistCount.toString(), stringResource(R.string.home_stat_playlists), Modifier.weight(1f))
                    VerticalHairline()
                    StatCell(channelCount.toString(), stringResource(R.string.home_stat_channels), Modifier.weight(1f))
                    VerticalHairline()
                    StatCell(favoriteCount.toString(), stringResource(R.string.home_stat_favorites), Modifier.weight(1f))
                }
            }
        }

        // Compact Real Network Status Strip (no fake values!)
        item {
            ReceiverPanel(
                modifier = Modifier
                    .fillMaxWidth()
                    .tvFocusHighlight(4.dp)
                    .clickable(onClick = onNavigateSettings),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = if (networkSnapshot.isConnected) Icons.Filled.Wifi else Icons.Filled.WifiOff,
                        contentDescription = null,
                        tint = if (networkSnapshot.isValidated) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = transportLabel,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                            )
                            Text(
                                text = when {
                                    networkSnapshot.isValidated -> stringResource(R.string.network_status_validated)
                                    networkSnapshot.isConnected -> stringResource(R.string.network_status_connected)
                                    else -> stringResource(R.string.network_status_offline)
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (networkSnapshot.trafficStatsSupported && networkSnapshot.isConnected) {
                            LtrText(
                                text = "↓ ${NetworkMonitor.formatBytesRate(networkSnapshot.downloadKBytePerSec)}  •  ↑ ${NetworkMonitor.formatBytesRate(networkSnapshot.uploadKBytePerSec)}" +
                                    (networkSnapshot.wifiRssiDbm?.let { "  •  $it dBm" } ?: ""),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.network_unavailable),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (networkSnapshot.historyDownKBytePerSec.size >= 2) {
                        ThroughputSparkline(
                            samples = networkSnapshot.historyDownKBytePerSec,
                            modifier = Modifier
                                .width(72.dp)
                                .height(28.dp),
                        )
                    }
                }
            }
        }

        // Glossy Purple/Silver Receiver Menu Grid (no EPG item)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionHeader(title = stringResource(R.string.home_quick_actions))
                val actions = listOf(
                    QuickActionItem(stringResource(R.string.nav_channels), Icons.Outlined.LiveTv, onNavigateChannels, "qa_channels"),
                    QuickActionItem(stringResource(R.string.home_qa_multiview), Icons.Filled.GridView, onNavigateMultiView, "qa_multiview"),
                    QuickActionItem(stringResource(R.string.home_qa_local), Icons.Filled.VideoLibrary, onNavigateLocalMedia, "qa_local"),
                    QuickActionItem(stringResource(R.string.action_favorites), Icons.Filled.Favorite, onNavigateFavorites, "qa_favorites"),
                    QuickActionItem(stringResource(R.string.home_qa_history), Icons.Filled.History, onNavigateHistory, "qa_history"),
                    QuickActionItem(stringResource(R.string.home_qa_tv), Icons.Filled.Tv, onNavigateTv, "qa_tv"),
                    QuickActionItem(stringResource(R.string.home_qa_backup), Icons.Outlined.Backup, onNavigateBackup, "qa_backup"),
                    QuickActionItem(stringResource(R.string.action_settings), Icons.Filled.Settings, onNavigateSettings, "qa_settings"),
                )
                actions.chunked(4).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        rowItems.forEach { item ->
                            QuickActionTile(
                                item = item,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }

        // Empty State or Recently Watched + Favorites
        if (playlistCount == 0 && recentChannels.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.LiveTv,
                    title = stringResource(R.string.home_empty_title),
                    description = stringResource(R.string.home_empty_desc),
                    actionLabel = stringResource(R.string.home_add_first_playlist),
                    onAction = onAddPlaylistClick,
                )
            }
        }

        if (recentChannels.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionHeader(title = stringResource(R.string.home_continue_watching))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(recentChannels, key = { "rec_${it.id}" }) { ch ->
                            CompactChannelCard(
                                channel = ch,
                                lowRamMode = lowRamMode,
                                onClick = { onOpenChannel(ch) },
                            )
                        }
                    }
                }
            }
        }

        if (favoriteChannels.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionHeader(title = stringResource(R.string.home_favorites))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(favoriteChannels, key = { "fav_${it.id}" }) { ch ->
                            CompactChannelCard(
                                channel = ch,
                                lowRamMode = lowRamMode,
                                onClick = { onOpenChannel(ch) },
                            )
                        }
                    }
                }
            }
        }

        // Compact Legal / Free Footer
        item {
            ReceiverPanel(
                modifier = Modifier.fillMaxWidth(),
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.home_legal_notice),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

private data class QuickActionItem(
    val label: String,
    val icon: ImageVector,
    val onClick: () -> Unit,
    val tag: String,
)

@Composable
private fun VerticalHairline() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(34.dp)
            .background(MaterialTheme.colorScheme.outline),
    )
}

@Composable
private fun StatCell(count: String, label: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = count,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun QuickActionTile(item: QuickActionItem, modifier: Modifier = Modifier) {
    ReceiverPanel(
        modifier = modifier
            .height(84.dp)
            .tvFocusHighlight(6.dp)
            .clickable(onClick = item.onClick)
            .testTag(item.tag),
        cornerRadius = 6.dp,
        borderColor = RxSilverBorder.copy(alpha = 0.65f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = item.icon,
                contentDescription = item.label,
                tint = RxPurpleBright,
                modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = item.label,
                style = MaterialTheme.typography.labelSmall.copy(lineHeight = 14.sp, fontWeight = FontWeight.SemiBold),
                color = RxTextPrimary,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CompactChannelCard(
    channel: ChannelEntity,
    lowRamMode: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .width(120.dp)
            .clip(RoundedCornerShape(4.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(4.dp))
            .tvFocusHighlight(4.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(4.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ChannelLogo(
                logoUrl = channel.logoUrl,
                title = channel.name,
                size = 44.dp,
                lowRamMode = lowRamMode,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = channel.name,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = channel.groupTitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
