package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.common.TimeFormatter
import com.example.core.database.ChannelEntity
import com.example.core.database.WatchHistoryEntity
import com.example.ui.components.ChannelLogo
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.OpenAtvDivider
import com.example.ui.components.ReceiverPanel
import com.example.ui.components.carbonFiberBackground
import com.example.ui.components.tvFocusHighlight

@Composable
fun FavoritesScreen(
    favorites: List<ChannelEntity>,
    lowRamMode: Boolean,
    onOpenChannel: (ChannelEntity) -> Unit,
    onToggleFavorite: (ChannelEntity) -> Unit,
    onBack: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .carbonFiberBackground()
            .padding(horizontal = 16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
            }
            Text(stringResource(R.string.favorites_title), style = MaterialTheme.typography.headlineMedium)
        }

        if (favorites.isEmpty()) {
            EmptyStateCard(
                icon = Icons.Outlined.FavoriteBorder,
                title = stringResource(R.string.favorites_title),
                description = stringResource(R.string.favorites_empty),
            )
        } else {
            ReceiverPanel(modifier = Modifier.fillMaxWidth().weight(1f)) {
                LazyColumn(contentPadding = PaddingValues(bottom = 12.dp)) {
                    items(favorites, key = { it.id }) { ch ->
                        ChannelListRow(
                            channel = ch,
                            lowRamMode = lowRamMode,
                            onClick = { onOpenChannel(ch) },
                            onToggleFavorite = { onToggleFavorite(ch) },
                        )
                        OpenAtvDivider()
                    }
                }
            }
        }
    }
}

@Composable
fun HistoryScreen(
    history: List<WatchHistoryEntity>,
    lowRamMode: Boolean,
    onPlayItem: (WatchHistoryEntity) -> Unit,
    onClearHistory: () -> Unit,
    onBack: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .carbonFiberBackground()
            .padding(horizontal = 16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                }
                Text(stringResource(R.string.history_title), style = MaterialTheme.typography.headlineMedium)
            }
            if (history.isNotEmpty()) {
                IconButton(onClick = onClearHistory) {
                    Icon(Icons.Filled.DeleteSweep, contentDescription = stringResource(R.string.history_clear))
                }
            }
        }

        if (history.isEmpty()) {
            EmptyStateCard(
                icon = Icons.Outlined.History,
                title = stringResource(R.string.history_title),
                description = stringResource(R.string.history_empty),
            )
        } else {
            ReceiverPanel(modifier = Modifier.fillMaxWidth().weight(1f)) {
                LazyColumn(contentPadding = PaddingValues(bottom = 12.dp)) {
                    items(history, key = { it.id }) { item ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .tvFocusHighlight(2.dp)
                                .clickable { onPlayItem(item) },
                            shape = RoundedCornerShape(0.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ChannelLogo(logoUrl = item.logoUrl, title = item.title, size = 40.dp, lowRamMode = lowRamMode)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        text = "${item.groupTitle} • ${TimeFormatter.formatDateTime(item.watchedAt)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        OpenAtvDivider()
                    }
                }
            }
        }
    }
}
