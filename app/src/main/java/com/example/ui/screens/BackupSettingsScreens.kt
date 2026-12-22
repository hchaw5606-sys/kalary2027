package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import com.example.R
import com.example.core.common.DeviceCapabilities
import com.example.core.datastore.BufferProfile
import com.example.core.datastore.OrientationMode
import com.example.core.datastore.UserPreferences
import com.example.core.network.NetworkMonitor
import com.example.core.network.NetworkSnapshot
import com.example.core.network.NetworkTransport
import com.example.ui.components.LtrText
import com.example.ui.components.OpenAtvDivider
import com.example.ui.components.ReceiverPanel
import com.example.ui.components.SectionHeader
import com.example.ui.components.ThroughputSparkline
import com.example.ui.components.carbonFiberBackground
import com.example.ui.components.tvFocusHighlight
import com.example.ui.theme.AccentOption
import com.example.ui.theme.KurdishFontOption
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.launch

@Composable
fun MoreHubScreen(
    onNavigateMultiView: () -> Unit,
    onNavigateLocalMedia: () -> Unit,
    onNavigateFavorites: () -> Unit,
    onNavigateHistory: () -> Unit,
    onNavigateTv: () -> Unit,
    onNavigateBackup: () -> Unit,
    onNavigateSettings: () -> Unit,
    onOpenSleepTimer: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .carbonFiberBackground(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            SectionHeader(title = stringResource(R.string.receiver_menu))
            Spacer(modifier = Modifier.height(6.dp))
        }
        item { MoreRow(Icons.Filled.GridView, stringResource(R.string.action_multiview), onNavigateMultiView) }
        item { MoreRow(Icons.Filled.VideoLibrary, stringResource(R.string.action_local_media), onNavigateLocalMedia) }
        item { MoreRow(Icons.Filled.Favorite, stringResource(R.string.action_favorites), onNavigateFavorites) }
        item { MoreRow(Icons.Filled.History, stringResource(R.string.action_history), onNavigateHistory) }
        item { MoreRow(Icons.Filled.Bedtime, stringResource(R.string.action_sleep_timer), onOpenSleepTimer) }
        item { MoreRow(Icons.Filled.Tv, stringResource(R.string.action_tv_mode), onNavigateTv) }
        item { MoreRow(Icons.Filled.Backup, stringResource(R.string.action_backup), onNavigateBackup) }
        item { MoreRow(Icons.Filled.Settings, stringResource(R.string.action_settings), onNavigateSettings) }
    }
}

@Composable
private fun MoreRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    ReceiverPanel(
        modifier = Modifier
            .fillMaxWidth()
            .tvFocusHighlight(4.dp)
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.width(12.dp))
            Text(label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun BackupScreen(
    onGenerateBackup: suspend (Boolean, String?) -> String,
    onRestoreBackup: (String, String?) -> Unit,
    onPostMessage: (String, Boolean) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var includeHistory by remember { mutableStateOf(true) }
    var encryptCredentials by remember { mutableStateOf(false) }
    var password by remember { mutableStateOf("") }
    var pendingRestoreJson by remember { mutableStateOf<String?>(null) }
    var restorePassword by remember { mutableStateOf("") }

    val exportedMsg = stringResource(R.string.backup_success_export)
    val invalidMsg = stringResource(R.string.backup_error_invalid)

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val json = onGenerateBackup(
                        includeHistory,
                        if (encryptCredentials && password.isNotBlank()) password else null,
                    )
                    context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                }.onSuccess {
                    onPostMessage(exportedMsg, false)
                }.onFailure { err ->
                    onPostMessage(err.message ?: invalidMsg, true)
                }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            }.onSuccess { json ->
                if (!json.isNullOrBlank()) pendingRestoreJson = json
            }.onFailure {
                onPostMessage(invalidMsg, true)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .carbonFiberBackground()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
            }
            Text(stringResource(R.string.backup_title), style = MaterialTheme.typography.headlineMedium)
        }

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.backup_export_desc), style = MaterialTheme.typography.bodyMedium)
                Text(
                    text = stringResource(R.string.backup_no_plaintext_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.backup_include_history))
                    Switch(checked = includeHistory, onCheckedChange = { includeHistory = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.backup_encrypt_creds), modifier = Modifier.weight(1f))
                    Switch(checked = encryptCredentials, onCheckedChange = { encryptCredentials = it })
                }
                if (encryptCredentials) {
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text(stringResource(R.string.backup_password_hint)) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Button(
                    onClick = { runCatching { exportLauncher.launch("kurdish_iptv_backup.kibak") }.onFailure { onPostMessage(invalidMsg, true) } },
                    enabled = !encryptCredentials || password.length >= 4,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Filled.Backup, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.backup_export_btn))
                }
                OutlinedButton(
                    onClick = { runCatching { importLauncher.launch(arrayOf("*/*")) }.onFailure { onPostMessage(invalidMsg, true) } },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Filled.Restore, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.backup_import_btn))
                }
            }
        }
    }

    pendingRestoreJson?.let { json ->
        val needsPassword = json.contains("\"encryptedCredentials\"")
        AlertDialog(
            onDismissRequest = { pendingRestoreJson = null },
            title = { Text(stringResource(R.string.backup_import_btn)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.backup_restore_confirm))
                    if (needsPassword) {
                        OutlinedTextField(
                            value = restorePassword,
                            onValueChange = { restorePassword = it },
                            label = { Text(stringResource(R.string.backup_password_hint)) },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onRestoreBackup(json, restorePassword.ifBlank { null })
                    pendingRestoreJson = null
                    restorePassword = ""
                }) {
                    Text(stringResource(R.string.action_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestoreJson = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
fun SettingsScreen(
    prefs: UserPreferences,
    capabilities: DeviceCapabilities,
    networkSnapshot: NetworkSnapshot = NetworkSnapshot(),
    measuredLatencyMs: Int? = null,
    isTestingLatency: Boolean = false,
    latencyTestAttempted: Boolean = false,
    onTestLatency: () -> Unit = {},
    onLanguageChange: (String) -> Unit,
    onThemeChange: (ThemeMode) -> Unit,
    onAccentChange: (AccentOption) -> Unit,
    onFontChange: (KurdishFontOption) -> Unit,
    onOrientationChange: (OrientationMode) -> Unit = {},
    onHwDecoderChange: (Boolean) -> Unit,
    onBufferChange: (BufferProfile) -> Unit,
    onAutoReconnectChange: (Boolean) -> Unit,
    onKeepScreenOnChange: (Boolean) -> Unit,
    onSubtitleSizeChange: (Float) -> Unit,
    onAudioDelayChange: (Int) -> Unit,
    onSubtitleDelayChange: (Int) -> Unit,
    onTimeoutChange: (Int) -> Unit,
    onUserAgentChange: (String) -> Unit,
    onLowRamChange: (Boolean) -> Unit,
    onAutoRefreshChange: (Int) -> Unit,
    onClearCache: () -> Unit,
    onNavigateBackup: () -> Unit,
    onBack: () -> Unit,
) {
    var uaDraft by remember(prefs.customUserAgent) { mutableStateOf(prefs.customUserAgent) }
    var cacheClearedMsg by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .carbonFiberBackground()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .testTag("settings_screen"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
            }
            Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineMedium)
        }

        // General & Language
        SettingsCard(title = stringResource(R.string.settings_cat_general)) {
            Text(stringResource(R.string.settings_language), style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = prefs.languageCode == "ku",
                    onClick = { onLanguageChange("ku") },
                    label = { Text(stringResource(R.string.settings_lang_ku)) },
                )
                FilterChip(
                    selected = prefs.languageCode == "en",
                    onClick = { onLanguageChange("en") },
                    label = { Text(stringResource(R.string.settings_lang_en)) },
                )
            }
        }

        // Appearance
        SettingsCard(title = stringResource(R.string.settings_cat_appearance)) {
            Text(stringResource(R.string.settings_theme_mode), style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FilterChip(
                    selected = prefs.themeMode == ThemeMode.RECEIVER,
                    onClick = { onThemeChange(ThemeMode.RECEIVER) },
                    shape = RoundedCornerShape(4.dp),
                    label = { Text(stringResource(R.string.settings_theme_receiver)) },
                )
                FilterChip(
                    selected = prefs.themeMode == ThemeMode.DARK,
                    onClick = { onThemeChange(ThemeMode.DARK) },
                    shape = RoundedCornerShape(4.dp),
                    label = { Text(stringResource(R.string.settings_theme_dark)) },
                )
                FilterChip(
                    selected = prefs.themeMode == ThemeMode.AMOLED,
                    onClick = { onThemeChange(ThemeMode.AMOLED) },
                    shape = RoundedCornerShape(4.dp),
                    label = { Text(stringResource(R.string.settings_theme_amoled)) },
                )
                FilterChip(
                    selected = prefs.themeMode == ThemeMode.LIGHT,
                    onClick = { onThemeChange(ThemeMode.LIGHT) },
                    shape = RoundedCornerShape(4.dp),
                    label = { Text(stringResource(R.string.settings_theme_light)) },
                )
            }
            Text(stringResource(R.string.settings_orientation), style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = prefs.orientationMode == OrientationMode.AUTO,
                    onClick = { onOrientationChange(OrientationMode.AUTO) },
                    shape = RoundedCornerShape(4.dp),
                    label = { Text(stringResource(R.string.settings_orientation_auto)) },
                )
                FilterChip(
                    selected = prefs.orientationMode == OrientationMode.PORTRAIT,
                    onClick = { onOrientationChange(OrientationMode.PORTRAIT) },
                    shape = RoundedCornerShape(4.dp),
                    label = { Text(stringResource(R.string.settings_orientation_portrait)) },
                )
                FilterChip(
                    selected = prefs.orientationMode == OrientationMode.LANDSCAPE,
                    onClick = { onOrientationChange(OrientationMode.LANDSCAPE) },
                    shape = RoundedCornerShape(4.dp),
                    label = { Text(stringResource(R.string.settings_orientation_landscape)) },
                )
            }
            Text(stringResource(R.string.settings_accent), style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = prefs.accent == AccentOption.BLUE, onClick = { onAccentChange(AccentOption.BLUE) }, shape = RoundedCornerShape(4.dp), label = { Text(stringResource(R.string.settings_accent_blue)) })
                FilterChip(selected = prefs.accent == AccentOption.PURPLE, onClick = { onAccentChange(AccentOption.PURPLE) }, shape = RoundedCornerShape(4.dp), label = { Text(stringResource(R.string.settings_accent_purple)) })
                FilterChip(selected = prefs.accent == AccentOption.RED, onClick = { onAccentChange(AccentOption.RED) }, shape = RoundedCornerShape(4.dp), label = { Text(stringResource(R.string.settings_accent_red)) })
                FilterChip(selected = prefs.accent == AccentOption.GREEN, onClick = { onAccentChange(AccentOption.GREEN) }, shape = RoundedCornerShape(4.dp), label = { Text(stringResource(R.string.settings_accent_green)) })
            }
            Text(stringResource(R.string.settings_font), style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FilterChip(selected = prefs.fontOption == KurdishFontOption.AMIRI_NASKH, onClick = { onFontChange(KurdishFontOption.AMIRI_NASKH) }, shape = RoundedCornerShape(4.dp), label = { Text(stringResource(R.string.settings_font_amiri)) })
                FilterChip(selected = prefs.fontOption == KurdishFontOption.NOTO_NASKH, onClick = { onFontChange(KurdishFontOption.NOTO_NASKH) }, shape = RoundedCornerShape(4.dp), label = { Text(stringResource(R.string.settings_font_naskh)) })
                FilterChip(selected = prefs.fontOption == KurdishFontOption.NOTO_SANS, onClick = { onFontChange(KurdishFontOption.NOTO_SANS) }, shape = RoundedCornerShape(4.dp), label = { Text(stringResource(R.string.settings_font_sans)) })
            }
            ReceiverPanel(
                modifier = Modifier.fillMaxWidth(),
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
            ) {
                Text(
                    text = stringResource(R.string.settings_font_preview),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                )
            }
        }

        // Real Network Monitor Card (zero fake values!)
        SettingsCard(title = stringResource(R.string.network_info_title)) {
            val unavailable = stringResource(R.string.network_unavailable)
            val transportStr = when (networkSnapshot.transport) {
                NetworkTransport.WIFI -> stringResource(R.string.network_transport_wifi)
                NetworkTransport.ETHERNET -> stringResource(R.string.network_transport_ethernet)
                NetworkTransport.CELLULAR -> stringResource(R.string.network_transport_cellular)
                NetworkTransport.VPN -> stringResource(R.string.network_transport_vpn)
                NetworkTransport.OTHER -> "NET"
                NetworkTransport.NONE -> stringResource(R.string.network_transport_offline)
            }
            val statusStr = when {
                networkSnapshot.isValidated -> stringResource(R.string.network_status_validated)
                networkSnapshot.isConnected -> stringResource(R.string.network_status_connected)
                else -> stringResource(R.string.network_status_offline)
            }
            NetworkInfoRow(transportStr, statusStr)
            NetworkInfoRow(
                stringResource(R.string.network_download_speed),
                if (networkSnapshot.trafficStatsSupported && networkSnapshot.isConnected) NetworkMonitor.formatBytesRate(networkSnapshot.downloadKBytePerSec) else unavailable,
            )
            NetworkInfoRow(
                stringResource(R.string.network_upload_speed),
                if (networkSnapshot.trafficStatsSupported && networkSnapshot.isConnected) NetworkMonitor.formatBytesRate(networkSnapshot.uploadKBytePerSec) else unavailable,
            )
            NetworkInfoRow(
                stringResource(R.string.network_wifi_rssi),
                networkSnapshot.wifiRssiDbm?.let { "$it dBm" } ?: unavailable,
            )
            NetworkInfoRow(
                stringResource(R.string.network_link_speed),
                networkSnapshot.linkDownstreamKbps?.let { NetworkMonitor.formatBitrateKbps(it) } ?: unavailable,
            )
            NetworkInfoRow(
                stringResource(R.string.network_latency),
                when {
                    isTestingLatency -> stringResource(R.string.network_latency_testing)
                    measuredLatencyMs != null -> "$measuredLatencyMs ms"
                    latencyTestAttempted -> unavailable
                    else -> "-"
                },
            )
            if (networkSnapshot.historyDownKBytePerSec.size >= 2) {
                Text(stringResource(R.string.network_graph_title), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                ThroughputSparkline(
                    samples = networkSnapshot.historyDownKBytePerSec,
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                )
            }
            OutlinedButton(
                onClick = onTestLatency,
                enabled = !isTestingLatency && networkSnapshot.isConnected,
                shape = RoundedCornerShape(4.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (isTestingLatency) stringResource(R.string.network_latency_testing) else stringResource(R.string.network_latency_test_btn))
            }
            Text(
                text = stringResource(R.string.network_latency_note),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Player & Decoder
        SettingsCard(title = stringResource(R.string.settings_cat_player)) {
            ToggleSettingRow(stringResource(R.string.settings_hw_decoder), prefs.hardwareDecoder, onHwDecoderChange)
            ToggleSettingRow(stringResource(R.string.settings_auto_reconnect), prefs.autoReconnect, onAutoReconnectChange)
            ToggleSettingRow(stringResource(R.string.settings_keep_screen_on), prefs.keepScreenOn, onKeepScreenOnChange)
            Text(stringResource(R.string.settings_buffer_profile), style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = prefs.bufferProfile == BufferProfile.LOW_RAM, onClick = { onBufferChange(BufferProfile.LOW_RAM) }, label = { Text(stringResource(R.string.receiver_buffer_low)) })
                FilterChip(selected = prefs.bufferProfile == BufferProfile.BALANCED, onClick = { onBufferChange(BufferProfile.BALANCED) }, label = { Text(stringResource(R.string.receiver_buffer_balanced)) })
                FilterChip(selected = prefs.bufferProfile == BufferProfile.HIGH, onClick = { onBufferChange(BufferProfile.HIGH) }, label = { Text(stringResource(R.string.receiver_buffer_high)) })
            }
        }

        // Subtitles & Audio
        SettingsCard(title = stringResource(R.string.settings_cat_subtitles)) {
            Text("${stringResource(R.string.settings_subtitle_size)}: ${prefs.subtitleSizeSp.toInt()}sp", style = MaterialTheme.typography.bodySmall)
            Slider(value = prefs.subtitleSizeSp, onValueChange = onSubtitleSizeChange, valueRange = 12f..32f)
            Text("${stringResource(R.string.settings_audio_delay)}: ${prefs.audioDelayMs} ms", style = MaterialTheme.typography.bodySmall)
            Slider(value = prefs.audioDelayMs.toFloat(), onValueChange = { onAudioDelayChange(it.toInt()) }, valueRange = -1000f..1000f)
            Text("${stringResource(R.string.settings_subtitle_delay)}: ${prefs.subtitleDelayMs} ms", style = MaterialTheme.typography.bodySmall)
            Slider(value = prefs.subtitleDelayMs.toFloat(), onValueChange = { onSubtitleDelayChange(it.toInt()) }, valueRange = -2000f..2000f)
        }

        // Network & Playlist refresh
        SettingsCard(title = stringResource(R.string.settings_cat_streaming)) {
            Text("${stringResource(R.string.settings_timeout)}: ${prefs.networkTimeoutSec}s", style = MaterialTheme.typography.bodySmall)
            Slider(value = prefs.networkTimeoutSec.toFloat(), onValueChange = { onTimeoutChange(it.toInt()) }, valueRange = 5f..60f)
            Text("${stringResource(R.string.settings_auto_refresh)}: ${prefs.autoRefreshHours}h", style = MaterialTheme.typography.bodySmall)
            Slider(value = prefs.autoRefreshHours.toFloat(), onValueChange = { onAutoRefreshChange(it.toInt()) }, valueRange = 0f..48f)
            OutlinedTextField(
                value = uaDraft,
                onValueChange = { uaDraft = it },
                label = { Text(stringResource(R.string.settings_user_agent)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedButton(onClick = { onUserAgentChange(uaDraft) }) {
                Text(stringResource(R.string.action_save))
            }
        }

        // Storage & Cache (Low-RAM)
        SettingsCard(title = stringResource(R.string.settings_cat_storage)) {
            ToggleSettingRow(stringResource(R.string.settings_low_ram_mode), prefs.lowRamMode, onLowRamChange)
            Text(
                text = stringResource(R.string.settings_ram_info, capabilities.totalRamMb, capabilities.maxSafeMultiViewStreams),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(onClick = { onClearCache(); cacheClearedMsg = true }) {
                Text(stringResource(R.string.settings_clear_cache))
            }
            if (cacheClearedMsg) {
                Text(stringResource(R.string.settings_cache_cleared), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
            OutlinedButton(onClick = onNavigateBackup) {
                Text(stringResource(R.string.action_backup))
            }
        }

        // About & DRM Capabilities
        SettingsCard(title = stringResource(R.string.settings_cat_about)) {
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            Text(stringResource(R.string.settings_about_desc), style = MaterialTheme.typography.bodySmall)
            Text(stringResource(R.string.settings_about_free), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            Text(stringResource(R.string.settings_version, "1.0.0"), style = MaterialTheme.typography.bodySmall)
            Spacer(modifier = Modifier.height(4.dp))
            Text(stringResource(R.string.settings_device_drm), style = MaterialTheme.typography.labelLarge)
            val drmInfo = remember { com.example.core.common.DeviceCapabilityChecker.inspectDrm() }
            val yesLabel = stringResource(R.string.settings_yes)
            val noLabel = stringResource(R.string.settings_no)
            Text(
                text = "Widevine: ${if (drmInfo.widevineSupported) drmInfo.widevineSecurityLevel else noLabel} • ClearKey: ${if (drmInfo.clearKeySupported) yesLabel else noLabel}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun NetworkInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        LtrText(value, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable () -> Unit) {
    ReceiverPanel(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionHeader(title = title)
            content()
        }
    }
}

@Composable
private fun ToggleSettingRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
