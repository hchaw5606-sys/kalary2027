package com.example.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.common.TimeFormatter
import com.example.core.common.UrlValidator
import com.example.core.database.PlaylistEntity
import com.example.core.network.StalkerPortalClient
import com.example.ui.OperationStatus
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LtrText
import com.example.ui.components.ReceiverBadge
import com.example.ui.components.ReceiverPanel
import com.example.ui.components.carbonFiberBackground
import com.example.ui.components.tvFocusHighlight
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.launch

private enum class AddSourceTab { M3U_URL, M3U_FILE, XTREAM, STALKER_MAC }

@Composable
fun PlaylistsScreen(
    playlists: List<PlaylistEntity>,
    opStatus: OperationStatus,
    onAddM3uUrl: (String, String) -> Unit,
    onAddM3uFile: (String, Uri) -> Unit,
    onAddXtream: (String, String, String, String) -> Unit,
    onAddStalkerMac: (String, String, String) -> Unit,
    onCancelImport: () -> Unit,
    onRefresh: (PlaylistEntity) -> Unit,
    onToggleEnabled: (PlaylistEntity) -> Unit,
    onEdit: (PlaylistEntity, String, String) -> Unit,
    onDelete: (PlaylistEntity) -> Unit,
    onExportM3u: suspend (Long) -> String,
    openAddDialogInitially: Boolean = false,
    onAddDialogConsumed: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showAddDialog by remember { mutableStateOf(openAddDialogInitially) }
    var editingPlaylist by remember { mutableStateOf<PlaylistEntity?>(null) }
    var deletingPlaylist by remember { mutableStateOf<PlaylistEntity?>(null) }
    var pendingExportId by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(openAddDialogInitially) {
        if (openAddDialogInitially) {
            showAddDialog = true
            onAddDialogConsumed()
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("audio/x-mpegurl"),
    ) { uri ->
        val id = pendingExportId
        pendingExportId = null
        if (uri != null && id != null) {
            scope.launch {
                runCatching {
                    val content = onExportM3u(id)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(content.toByteArray(Charsets.UTF_8))
                    }
                }
            }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                shape = RoundedCornerShape(4.dp),
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier
                    .tvFocusHighlight(4.dp)
                    .testTag("add_playlist_fab"),
            ) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.playlist_add_title))
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .carbonFiberBackground()
                .padding(padding)
                .padding(horizontal = 16.dp),
        ) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.playlists_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(10.dp))

            if (opStatus.isBusy) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = opStatus.progressMessage.ifBlank { stringResource(R.string.playlist_status_loading) },
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        TextButton(onClick = onCancelImport) {
                            Text(stringResource(R.string.action_cancel))
                        }
                    }
                }
            }

            if (playlists.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.AutoMirrored.Outlined.PlaylistAdd,
                    title = stringResource(R.string.home_empty_title),
                    description = stringResource(R.string.home_empty_desc),
                    actionLabel = stringResource(R.string.home_add_first_playlist),
                    onAction = { showAddDialog = true },
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 88.dp),
                ) {
                    items(playlists, key = { it.id }) { pl ->
                        PlaylistCard(
                            playlist = pl,
                            onRefresh = { onRefresh(pl) },
                            onToggleEnabled = { onToggleEnabled(pl) },
                            onEdit = { editingPlaylist = pl },
                            onDelete = { deletingPlaylist = pl },
                            onExport = {
                                pendingExportId = pl.id
                                runCatching { exportLauncher.launch("${pl.name.replace(" ", "_")}.m3u") }
                            },
                        )
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddPlaylistDialog(
            onDismiss = { showAddDialog = false },
            onAddM3uUrl = { name, url ->
                showAddDialog = false
                onAddM3uUrl(name, url)
            },
            onAddM3uFile = { name, uri ->
                showAddDialog = false
                onAddM3uFile(name, uri)
            },
            onAddXtream = { name, server, user, pass ->
                showAddDialog = false
                onAddXtream(name, server, user, pass)
            },
            onAddStalkerMac = { name, portalUrl, mac ->
                showAddDialog = false
                onAddStalkerMac(name, portalUrl, mac)
            },
        )
    }

    editingPlaylist?.let { target ->
        EditPlaylistDialog(
            playlist = target,
            onDismiss = { editingPlaylist = null },
            onSave = { name, url ->
                onEdit(target, name, url)
                editingPlaylist = null
            },
        )
    }

    deletingPlaylist?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingPlaylist = null },
            title = { Text(stringResource(R.string.action_delete)) },
            text = { Text(stringResource(R.string.playlist_delete_confirm)) },
            confirmButton = {
                Button(
                    onClick = {
                        onDelete(target)
                        deletingPlaylist = null
                    },
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingPlaylist = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun PlaylistCard(
    playlist: PlaylistEntity,
    onRefresh: () -> Unit,
    onToggleEnabled: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onExport: () -> Unit,
) {
    ReceiverPanel(
        modifier = Modifier
            .fillMaxWidth()
            .tvFocusHighlight(4.dp),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = playlist.name,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ReceiverBadge(
                            label = playlist.sourceType,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            borderColor = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = stringResource(R.string.playlist_channel_count, playlist.channelCount),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Switch(
                    checked = playlist.isEnabled,
                    onCheckedChange = { onToggleEnabled() },
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            if (playlist.sourceUrl.isNotBlank()) {
                LtrText(
                    text = if (playlist.sourceType == "M3U_FILE") {
                        playlist.sourceUrl.substringAfterLast('/')
                    } else {
                        UrlValidator.redactUrlForDisplay(playlist.sourceUrl)
                    },
                )
            }
            if (playlist.sourceType == "STALKER_MAC" && playlist.username.isNotBlank()) {
                LtrText(text = "MAC: ${playlist.username}")
            }
            Text(
                text = if (playlist.lastRefreshedAt > 0L) {
                    stringResource(R.string.playlist_last_sync, TimeFormatter.formatDateTime(playlist.lastRefreshedAt))
                } else {
                    stringResource(R.string.playlist_never_synced)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (!playlist.lastError.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = playlist.lastError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.action_refresh))
                }
                IconButton(onClick = onExport) {
                    Icon(Icons.Filled.FileDownload, contentDescription = stringResource(R.string.action_export))
                }
                IconButton(onClick = onEdit) {
                    Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.action_edit))
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = stringResource(R.string.action_delete),
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}

@Composable
private fun AddPlaylistDialog(
    onDismiss: () -> Unit,
    onAddM3uUrl: (String, String) -> Unit,
    onAddM3uFile: (String, Uri) -> Unit,
    onAddXtream: (String, String, String, String) -> Unit,
    onAddStalkerMac: (String, String, String) -> Unit,
) {
    val context = LocalContext.current
    var tab by remember { mutableStateOf(AddSourceTab.M3U_URL) }
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var server by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var macAddress by remember { mutableStateOf("00:1A:79:") }
    var showPassword by remember { mutableStateOf(false) }
    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var selectedFileName by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    val errEmptyName = stringResource(R.string.playlist_error_empty_name)
    val errInvalidUrl = stringResource(R.string.playlist_error_invalid_url)
    val errMissingCreds = stringResource(R.string.playlist_error_missing_credentials)
    val errNoFile = stringResource(R.string.playlist_error_no_file)
    val errInvalidMac = stringResource(R.string.playlist_error_invalid_mac)

    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            selectedUri = uri
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            var displayName = uri.lastPathSegment ?: "playlist.m3u"
            runCatching {
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) displayName = cursor.getString(idx) ?: displayName
                    }
                }
            }
            selectedFileName = displayName
            if (name.isBlank()) name = displayName.substringBeforeLast('.')
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.playlist_add_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FilterChip(
                        selected = tab == AddSourceTab.M3U_URL,
                        onClick = { tab = AddSourceTab.M3U_URL; validationError = null },
                        label = { Text("M3U URL") },
                    )
                    FilterChip(
                        selected = tab == AddSourceTab.M3U_FILE,
                        onClick = { tab = AddSourceTab.M3U_FILE; validationError = null },
                        label = { Text(stringResource(R.string.playlist_tab_file)) },
                    )
                    FilterChip(
                        selected = tab == AddSourceTab.XTREAM,
                        onClick = { tab = AddSourceTab.XTREAM; validationError = null },
                        label = { Text("Xtream") },
                    )
                    FilterChip(
                        selected = tab == AddSourceTab.STALKER_MAC,
                        onClick = { tab = AddSourceTab.STALKER_MAC; validationError = null },
                        label = { Text("MAC") },
                    )
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; validationError = null },
                    label = { Text(stringResource(R.string.playlist_name_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("playlist_name_input"),
                )

                when (tab) {
                    AddSourceTab.M3U_URL -> {
                        OutlinedTextField(
                            value = url,
                            onValueChange = { url = it; validationError = null },
                            label = { Text(stringResource(R.string.playlist_url_label)) },
                            placeholder = { LtrText("https://example.com/list.m3u8") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("playlist_url_input"),
                        )
                    }
                    AddSourceTab.M3U_FILE -> {
                        OutlinedButton(
                            onClick = {
                                runCatching { filePicker.launch(arrayOf("*/*")) }
                                    .onFailure { validationError = errNoFile }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Outlined.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.playlist_pick_file))
                        }
                        if (selectedFileName.isNotBlank()) {
                            Text(
                                text = stringResource(R.string.playlist_selected_file, selectedFileName),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                    AddSourceTab.XTREAM -> {
                        OutlinedTextField(
                            value = server,
                            onValueChange = { server = it; validationError = null },
                            label = { Text(stringResource(R.string.playlist_server_label)) },
                            placeholder = { LtrText("http://server.example:8080") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = username,
                            onValueChange = { username = it; validationError = null },
                            label = { Text(stringResource(R.string.playlist_username_label)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it; validationError = null },
                            label = { Text(stringResource(R.string.playlist_password_label)) },
                            singleLine = true,
                            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showPassword = !showPassword }) {
                                    Icon(
                                        imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                        contentDescription = null,
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    AddSourceTab.STALKER_MAC -> {
                        OutlinedTextField(
                            value = server,
                            onValueChange = { server = it; validationError = null },
                            label = { Text(stringResource(R.string.playlist_portal_url_label)) },
                            placeholder = { LtrText("http://portal.example:8080/c/") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("mac_portal_url_input"),
                        )
                        OutlinedTextField(
                            value = macAddress,
                            onValueChange = { input ->
                                val cleaned = input.uppercase().filter { it.isDigit() || it in 'A'..'F' || it == ':' || it == '-' }
                                macAddress = cleaned.take(17)
                                validationError = null
                            },
                            label = { Text(stringResource(R.string.playlist_mac_label)) },
                            placeholder = { LtrText("00:1A:79:12:34:56") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("mac_address_input"),
                        )
                    }
                }

                validationError?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        name.isBlank() -> validationError = errEmptyName
                        tab == AddSourceTab.M3U_URL -> {
                            if (!UrlValidator.isValidHttpUrl(url)) validationError = errInvalidUrl
                            else onAddM3uUrl(name, url)
                        }
                        tab == AddSourceTab.M3U_FILE -> {
                            val u = selectedUri
                            if (u == null) validationError = errNoFile
                            else onAddM3uFile(name, u)
                        }
                        tab == AddSourceTab.XTREAM -> {
                            when {
                                !UrlValidator.isValidHttpUrl(server) -> validationError = errInvalidUrl
                                username.isBlank() || password.isBlank() -> validationError = errMissingCreds
                                else -> onAddXtream(name, server, username, password)
                            }
                        }
                        tab == AddSourceTab.STALKER_MAC -> {
                            val normalizedMac = StalkerPortalClient.normalizeMac(macAddress)
                            when {
                                !UrlValidator.isValidHttpUrl(server) -> validationError = errInvalidUrl
                                !StalkerPortalClient.isValidMac(normalizedMac) -> validationError = errInvalidMac
                                else -> onAddStalkerMac(name, server, normalizedMac)
                            }
                        }
                    }
                },
                modifier = Modifier.testTag("playlist_save_btn"),
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun EditPlaylistDialog(
    playlist: PlaylistEntity,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
) {
    var name by remember { mutableStateOf(playlist.name) }
    var url by remember { mutableStateOf(playlist.sourceUrl) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.action_edit)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.playlist_name_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (playlist.sourceType != "M3U_FILE") {
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        label = { Text(stringResource(R.string.playlist_url_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(name, url) }) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
