package com.example.ui.screens

import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.core.common.DeviceCapabilities
import com.example.core.database.ChannelEntity
import com.example.core.datastore.UserPreferences
import com.example.core.network.M3uParser
import com.example.core.player.PlayerEngine
import com.example.core.security.CredentialVault
import com.example.domain.model.ContentType
import com.example.domain.model.DrmScheme
import com.example.domain.model.PlaybackRequest
import com.example.ui.components.carbonFiberBackground

@OptIn(UnstableApi::class)
@Composable
fun MultiViewScreen(
    channels: List<ChannelEntity>,
    prefs: UserPreferences,
    capabilities: DeviceCapabilities,
    onLayoutCountChanged: (Int) -> Unit,
    onOpenFullscreen: (ChannelEntity) -> Unit,
    onBack: () -> Unit,
) {
    val maxAllowed = capabilities.maxSafeMultiViewStreams.coerceIn(1, 4)
    var slotCount by remember { mutableIntStateOf(prefs.multiViewLayoutCount.coerceIn(1, maxAllowed)) }
    var activeAudioSlot by remember { mutableIntStateOf(0) }
    val slotChannels = remember { mutableStateListOf<ChannelEntity?>(null, null, null, null) }
    var pickerSlotIndex by remember { mutableStateOf<Int?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .carbonFiberBackground()
            .padding(horizontal = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                }
                Text(stringResource(R.string.multiview_title), style = MaterialTheme.typography.titleLarge)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(1, 2, 3, 4).forEach { count ->
                    val enabled = count <= maxAllowed
                    FilterChip(
                        selected = slotCount == count,
                        enabled = enabled,
                        onClick = {
                            slotCount = count
                            onLayoutCountChanged(count)
                            if (activeAudioSlot >= count) activeAudioSlot = 0
                        },
                        label = { Text("$count") },
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(4.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(4.dp)),
        ) {
            Text(
                text = stringResource(R.string.multiview_device_limit, maxAllowed, capabilities.totalRamMb),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }

        // Dynamic grid of active slots
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val activeIndices = (0 until slotCount).toList()
            val rows = when (slotCount) {
                1 -> listOf(activeIndices)
                2 -> listOf(listOf(0), listOf(1))
                3 -> listOf(listOf(0, 1), listOf(2))
                else -> listOf(listOf(0, 1), listOf(2, 3))
            }
            rows.forEach { rowSlots ->
                Row(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    rowSlots.forEach { idx ->
                        MultiViewSlotPane(
                            channel = slotChannels[idx],
                            isAudioActive = activeAudioSlot == idx,
                            prefs = prefs,
                            modifier = Modifier.weight(1f).fillMaxSize(),
                            onSelectChannel = { pickerSlotIndex = idx },
                            onActivateAudio = { activeAudioSlot = idx },
                            onFullscreen = { slotChannels[idx]?.let(onOpenFullscreen) },
                            onClearSlot = { slotChannels[idx] = null },
                        )
                    }
                }
            }
        }
    }

    pickerSlotIndex?.let { idx ->
        AlertDialog(
            onDismissRequest = { pickerSlotIndex = null },
            title = { Text(stringResource(R.string.multiview_select_channel)) },
            text = {
                LazyColumn(modifier = Modifier.height(320.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(channels.filter { it.contentType == ContentType.LIVE.key }, key = { it.id }) { ch ->
                        TextButton(
                            onClick = {
                                slotChannels[idx] = ch
                                pickerSlotIndex = null
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "${ch.name} (${ch.groupTitle})",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { pickerSlotIndex = null }) { Text(stringResource(R.string.action_close)) }
            },
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun MultiViewSlotPane(
    channel: ChannelEntity?,
    isAudioActive: Boolean,
    prefs: UserPreferences,
    modifier: Modifier,
    onSelectChannel: () -> Unit,
    onActivateAudio: () -> Unit,
    onFullscreen: () -> Unit,
    onClearSlot: () -> Unit,
) {
    val context = LocalContext.current
    val borderColor = if (isAudioActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(Color.Black)
            .border(if (isAudioActive) 2.dp else 1.dp, borderColor, RoundedCornerShape(4.dp))
            .clickable {
                if (channel == null) onSelectChannel() else onActivateAudio()
            },
    ) {
        if (channel == null) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(30.dp))
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.multiview_select_channel),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.8f),
                )
            }
        } else {
            val player = remember(channel.id) {
                PlayerEngine.createExoPlayer(context, prefs, lowMemoryMode = true)
            }

            LaunchedEffect(channel.streamUrl) {
                val headers = M3uParser.decodeHeadersFromJson(CredentialVault.decrypt(channel.encryptedDrmHeaders))
                val req = PlaybackRequest(
                    channelId = channel.id,
                    title = channel.name,
                    streamUrl = channel.streamUrl,
                    drmScheme = DrmScheme.fromKey(channel.drmScheme),
                    drmLicenseUrl = channel.drmLicenseUrl,
                    drmHeaders = headers,
                )
                PlayerEngine.prepareMedia(context, player, req, prefs)
            }

            LaunchedEffect(isAudioActive, player) {
                player.volume = if (isAudioActive) 1f else 0f
            }

            DisposableEffect(player) {
                onDispose { player.release() }
            }

            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        this.player = player
                    }
                },
                update = { view -> view.player = player },
                modifier = Modifier.fillMaxSize(),
            )

            // Overlay header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0x99000000))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
                    .align(Alignment.TopCenter),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = channel.name,
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Row {
                    IconButton(onClick = onActivateAudio) {
                        Icon(
                            imageVector = if (isAudioActive) Icons.Filled.VolumeUp else Icons.Filled.VolumeOff,
                            contentDescription = stringResource(R.string.multiview_audio_active),
                            tint = if (isAudioActive) MaterialTheme.colorScheme.primary else Color.White,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    IconButton(onClick = onFullscreen) {
                        Icon(Icons.Filled.Fullscreen, contentDescription = stringResource(R.string.player_fullscreen), tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = onClearSlot) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.action_close), tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}
