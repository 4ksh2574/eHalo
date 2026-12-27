package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.ble.BleUiSnapshot
import com.example.ble.ConnectionState
import com.example.ble.GattUuidRegistry
import com.example.ble.HaloMatchConfidence
import com.example.data.local.HaloPreferencesState
import com.example.data.local.PairedDeviceEntity
import com.example.ui.components.ActionBannerCard
import com.example.ui.components.BluetoothDisabledBanner
import com.example.ui.components.ConnectionStatusPill
import com.example.ui.components.HaloCard
import com.example.ui.components.ProtocolTierBadge
import com.example.ui.components.StatusBadge
import com.example.ui.components.formatTimestampShort
import com.example.ui.theme.HaloAmberWarning
import com.example.ui.theme.HaloCoralHeart
import com.example.ui.theme.HaloMintSecondary
import com.example.ui.theme.HaloTealPrimary
import com.example.ui.theme.ThemeMode
import com.example.update.GitHubReleaseInfo
import com.example.update.UpdateCheckResult
import java.util.UUID

@Composable
fun DeviceScreen(
    bleState: BleUiSnapshot,
    preferences: HaloPreferencesState,
    pairedDevices: List<PairedDeviceEntity>,
    updateCheckResult: UpdateCheckResult,
    hasBlePermissions: Boolean,
    onRequestPermissions: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onEnableBluetooth: () -> Unit,
    onStartScan: () -> Unit,
    onStopScan: () -> Unit,
    onConnect: (address: String, name: String) -> Unit,
    onDisconnect: () -> Unit,
    onSyncNow: () -> Unit,
    onSyncTime: () -> Unit,
    onReadCharacteristic: (UUID, UUID) -> Unit,
    onToggleNotify: (UUID, UUID, Boolean) -> Unit,
    onExportGattReport: () -> Unit,
    onRemovePairedDevice: (String) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetAutoReconnect: (Boolean) -> Unit,
    onSetNotifyDisconnect: (Boolean) -> Unit,
    onSetNotifySyncStatus: (Boolean) -> Unit,
    onSetNotifyCallPref: (Boolean) -> Unit,
    onSetNotifyMessagePref: (Boolean) -> Unit,
    onClearLocalHistory: () -> Unit,
    onSaveGithubRepo: (String) -> Unit,
    onSetAutoCheckUpdates: (Boolean) -> Unit,
    onCheckForUpdates: (String) -> Unit,
    onDownloadUpdate: (GitHubReleaseInfo) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isConnected = bleState.connectionState is ConnectionState.Connected
    var expandedServiceUuid by remember { mutableStateOf<UUID?>(null) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Device",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Real BLE scanner, settings & GATT inspector",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                ConnectionStatusPill(connectionState = bleState.connectionState)
            }
        }

        if (!hasBlePermissions) {
            item {
                ActionBannerCard(
                    icon = Icons.Rounded.BluetoothSearching,
                    title = "Grant Nearby Devices",
                    body = "Android requires Bluetooth permissions to discover and connect to your NoiseFit Halo smartwatch.",
                    buttonLabel = "Allow Permissions",
                    onAction = onRequestPermissions,
                    testTag = "device_grant_permissions",
                )
            }
        } else if (bleState.isBluetoothSupported && !bleState.isBluetoothEnabled) {
            item {
                BluetoothDisabledBanner(onEnableClick = onEnableBluetooth)
            }
        }

        // Error or status banner
        val statusMessage = (bleState.connectionState as? ConnectionState.Error)?.message
            ?: bleState.statusBannerMessage
        if (statusMessage != null) {
            item {
                HaloCard(borderColor = HaloCoralHeart.copy(alpha = 0.5f)) {
                    Text(
                        text = statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = HaloCoralHeart,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            }
        }

        // Scanner Controls Card
        item {
            HaloCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (bleState.isScanning) {
                            OutlinedButton(
                                onClick = onStopScan,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("stop_scan_button"),
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Stop Scan")
                            }
                        } else {
                            Button(
                                onClick = onStartScan,
                                enabled = hasBlePermissions && bleState.isBluetoothEnabled,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = HaloTealPrimary,
                                    contentColor = Color(0xFF001F1A),
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("start_scan_button"),
                            ) {
                                Icon(Icons.Rounded.BluetoothSearching, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Scan for Watch", fontWeight = FontWeight.SemiBold)
                            }
                        }
                        if (isConnected) {
                            OutlinedButton(
                                onClick = onDisconnect,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.testTag("disconnect_button"),
                            ) {
                                Text("Disconnect")
                            }
                        }
                    }

                    Text(
                        text = "Scanner performs an unfiltered BLE scan because NoiseFit Halo does not reliably broadcast its custom 128-bit UUID in advertising packets.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Discovered BLE Devices
        if (bleState.discoveredDevices.isNotEmpty()) {
            item {
                Text(
                    text = "Nearby BLE Devices (${bleState.discoveredDevices.size})",
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            items(bleState.discoveredDevices, key = { it.address }) { dev ->
                val accent = when (dev.confidence) {
                    HaloMatchConfidence.LIKELY_HALO -> HaloMintSecondary
                    HaloMatchConfidence.POSSIBLE_WEARABLE -> HaloTealPrimary
                    HaloMatchConfidence.OTHER_DEVICE -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                HaloCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = if (dev.confidence == HaloMatchConfidence.LIKELY_HALO) {
                        HaloMintSecondary.copy(alpha = 0.6f)
                    } else {
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                    },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(accent.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Watch,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(dev.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = dev.address,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            StatusBadge(text = dev.confidence.label, color = accent)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SignalCellularAlt,
                                    contentDescription = "Signal",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(12.dp),
                                )
                                Text(
                                    text = if (dev.rssi == 0) "Bonded · ${dev.matchReason}" else "${dev.rssi} dBm · ${dev.matchReason}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Button(
                            onClick = { onConnect(dev.address, dev.name) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("connect_${dev.address}"),
                        ) { Text("Pair") }
                    }
                }
            }
        }

        // Connected Watch Information & Supported Actions
        item {
            HaloCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Watch Information",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    InfoRow("Name", bleState.deviceInfo.deviceName ?: "Not connected")
                    InfoRow("Manufacturer", bleState.deviceInfo.manufacturer ?: "Not exposed")
                    InfoRow("Model", bleState.deviceInfo.modelNumber ?: "Not exposed")
                    InfoRow("Firmware", bleState.deviceInfo.firmwareRevision ?: "Not exposed")
                    InfoRow("Hardware", bleState.deviceInfo.hardwareRevision ?: "Not exposed")
                    InfoRow(
                        "Battery",
                        bleState.deviceInfo.batteryLevel?.let { "$it%" } ?: "Not exposed",
                    )
                    InfoRow("Last Sync", formatTimestampShort(bleState.lastSyncTimestamp))

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = onSyncNow,
                            enabled = isConnected && !bleState.isSyncing,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("device_sync_button"),
                        ) {
                            Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Sync Data")
                        }
                        OutlinedButton(
                            onClick = onSyncTime,
                            enabled = isConnected,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("device_sync_time_button"),
                        ) {
                            Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Sync Time")
                        }
                    }
                    if (isConnected && !bleState.capabilities.hasCurrentTimeServiceWritable) {
                        Text(
                            text = "Note: Standard writable Current Time Service (0x1805) was not detected on this watch.",
                            style = MaterialTheme.typography.bodySmall,
                            color = HaloAmberWarning,
                        )
                    }
                }
            }
        }

        // Saved / Previously Connected Watches
        if (pairedDevices.isNotEmpty()) {
            item {
                Text(
                    text = "Saved Watches",
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            items(pairedDevices, key = { "saved_${it.address}" }) { saved ->
                HaloCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(saved.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "${saved.address} · ${saved.confidence}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Row {
                            TextButton(onClick = { onConnect(saved.address, saved.name) }) {
                                Text("Connect")
                            }
                            TextButton(onClick = { onRemovePairedDevice(saved.address) }) {
                                Text("Forget", color = HaloCoralHeart)
                            }
                        }
                    }
                }
            }
        }

        // GATT Protocol Inspector (Real discovered services)
        item {
            HaloCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "GATT Protocol Inspector",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = "${bleState.gattServices.size} services discovered live",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(
                            onClick = onExportGattReport,
                            modifier = Modifier.testTag("export_gatt_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Share,
                                contentDescription = "Export GATT report",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }

                    if (bleState.gattServices.isEmpty()) {
                        Text(
                            text = "Connect to your NoiseFit Halo to inspect its real GATT services, characteristics, and raw hex payloads. You can export the report locally to verify firmware capabilities.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        bleState.gattServices.forEach { svc ->
                            val isExpanded = expandedServiceUuid == svc.uuid
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                    .clickable {
                                        expandedServiceUuid = if (isExpanded) null else svc.uuid
                                    }
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(svc.name, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            GattUuidRegistry.shortLabel(svc.uuid),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        ProtocolTierBadge(svc.tier)
                                        Icon(
                                            imageVector = if (isExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                            contentDescription = if (isExpanded) "Collapse" else "Expand",
                                        )
                                    }
                                }

                                AnimatedVisibility(visible = isExpanded) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        HorizontalDivider()
                                        svc.characteristics.forEach { ch ->
                                            Column(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            ch.name,
                                                            style = MaterialTheme.typography.labelLarge,
                                                        )
                                                        Text(
                                                            "${GattUuidRegistry.shortLabel(ch.uuid)} · ${ch.properties.joinToString("/")}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        )
                                                    }
                                                    Row {
                                                        if (ch.isReadable) {
                                                            IconButton(
                                                                onClick = { onReadCharacteristic(svc.uuid, ch.uuid) },
                                                            ) {
                                                                Icon(
                                                                    imageVector = Icons.Rounded.Refresh,
                                                                    contentDescription = "Read characteristic",
                                                                    tint = HaloTealPrimary,
                                                                    modifier = Modifier.size(18.dp),
                                                                )
                                                            }
                                                        }
                                                        if (ch.isNotifiable || ch.isIndicating) {
                                                            IconButton(
                                                                onClick = {
                                                                    onToggleNotify(svc.uuid, ch.uuid, ch.isSubscribed)
                                                                },
                                                            ) {
                                                                Icon(
                                                                    imageVector = if (ch.isSubscribed) {
                                                                        Icons.Rounded.NotificationsActive
                                                                    } else {
                                                                        Icons.Rounded.NotificationsNone
                                                                    },
                                                                    contentDescription = "Toggle notifications",
                                                                    tint = if (ch.isSubscribed) {
                                                                        HaloMintSecondary
                                                                    } else {
                                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                                    },
                                                                    modifier = Modifier.size(18.dp),
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                                ch.lastDecodedValue?.let {
                                                    Text(
                                                        "Value: $it",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = HaloMintSecondary,
                                                    )
                                                }
                                                ch.lastRawHex?.let {
                                                    Text(
                                                        "Hex: $it",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Theme & Preferences Card
        item {
            HaloCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("Appearance", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            ThemeMode.AMOLED_DARK to "AMOLED Dark",
                            ThemeMode.LIGHT to "Light",
                            ThemeMode.SYSTEM to "System",
                        ).forEach { (mode, label) ->
                            FilterChip(
                                selected = preferences.themeMode == mode,
                                onClick = { onSetThemeMode(mode) },
                                label = { Text(label) },
                                modifier = Modifier.testTag("theme_${mode.name.lowercase()}"),
                            )
                        }
                    }

                    HorizontalDivider()
                    Text("Connection & Local Alerts", style = MaterialTheme.typography.titleMedium)

                    ToggleRow(
                        title = "Auto-reconnect",
                        subtitle = "Bounded backoff (up to 4 retries) on unexpected disconnect",
                        checked = preferences.autoReconnect,
                        onCheckedChange = onSetAutoReconnect,
                    )
                    ToggleRow(
                        title = "Disconnect alerts",
                        subtitle = "Local phone notification preference",
                        checked = preferences.notifyDisconnect,
                        onCheckedChange = {
                            if (it) onRequestNotificationPermission()
                            onSetNotifyDisconnect(it)
                        },
                    )
                    ToggleRow(
                        title = "Sync status alerts",
                        subtitle = "Local notification after GATT sync finishes",
                        checked = preferences.notifySyncStatus,
                        onCheckedChange = {
                            if (it) onRequestNotificationPermission()
                            onSetNotifySyncStatus(it)
                        },
                    )
                    ToggleRow(
                        title = "Watch call alert preference",
                        subtitle = "Saved locally — awaits Halo notification opcode",
                        checked = preferences.notifyCallAlertsPreference,
                        onCheckedChange = onSetNotifyCallPref,
                    )
                    ToggleRow(
                        title = "Watch message alert preference",
                        subtitle = "Saved locally — awaits Halo notification opcode",
                        checked = preferences.notifyMessageAlertsPreference,
                        onCheckedChange = onSetNotifyMessagePref,
                    )

                    HorizontalDivider()
                    OutlinedButton(
                        onClick = onClearLocalHistory,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("clear_history_button"),
                    ) {
                        Icon(Icons.Outlined.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Clear Local Telemetry History")
                    }
                }
            }
        }

        // App Version & GitHub Releases Update Card
        item {
            var repoInput by remember(preferences.githubRepo) {
                mutableStateOf(preferences.githubRepo)
            }
            HaloCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SystemUpdate,
                                contentDescription = null,
                                tint = HaloTealPrimary,
                            )
                            Text("App Version & Updates", style = MaterialTheme.typography.titleMedium)
                        }
                        StatusBadge(
                            text = "v${BuildConfig.VERSION_NAME}",
                            color = HaloTealPrimary,
                        )
                    }

                    InfoRow("Installed Version", "v${BuildConfig.VERSION_NAME} (code ${BuildConfig.VERSION_CODE})")
                    InfoRow(
                        "Update Source",
                        preferences.githubRepo.ifBlank { "Not configured" },
                    )

                    OutlinedTextField(
                        value = repoInput,
                        onValueChange = { repoInput = it },
                        label = { Text("GitHub Repository (owner/repo)") },
                        placeholder = { Text("username/noisefit-halo-companion") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("github_repo_input"),
                    )

                    ToggleRow(
                        title = "Auto-check GitHub Releases",
                        subtitle = "Checks public releases on launch (zero health data sent)",
                        checked = preferences.autoCheckUpdates,
                        onCheckedChange = {
                            if (it) onRequestNotificationPermission()
                            onSetAutoCheckUpdates(it)
                        },
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = { onSaveGithubRepo(repoInput) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("save_github_repo_button"),
                        ) {
                            Text("Save Source")
                        }
                        Button(
                            onClick = {
                                onSaveGithubRepo(repoInput)
                                onCheckForUpdates(repoInput)
                            },
                            enabled = updateCheckResult !is UpdateCheckResult.Checking,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = HaloTealPrimary,
                                contentColor = Color(0xFF001F1A),
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("check_updates_button"),
                        ) {
                            Text(
                                text = if (updateCheckResult is UpdateCheckResult.Checking) "Checking…" else "Check Updates",
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }

                    when (updateCheckResult) {
                        is UpdateCheckResult.UpToDate -> {
                            Text(
                                text = "Up to date (installed v${updateCheckResult.currentVersion}${updateCheckResult.latestTag?.let { " · latest $it" }.orEmpty()}).",
                                style = MaterialTheme.typography.bodySmall,
                                color = HaloMintSecondary,
                            )
                        }
                        is UpdateCheckResult.UpdateAvailable -> {
                            val rel = updateCheckResult.release
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "Newer release ${rel.tagName} available on GitHub.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = HaloMintSecondary,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Button(
                                    onClick = { onDownloadUpdate(rel) },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = HaloMintSecondary,
                                        contentColor = Color(0xFF001F1A),
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("device_download_update_button"),
                                ) {
                                    Text("Download ${rel.apkFileName ?: "Release APK"}")
                                }
                            }
                        }
                        is UpdateCheckResult.NotConfigured -> {
                            Text(
                                text = "Enter your GitHub owner/repo above or build via the GitHub Release workflow to auto-configure.",
                                style = MaterialTheme.typography.bodySmall,
                                color = HaloAmberWarning,
                            )
                        }
                        is UpdateCheckResult.Error -> {
                            Text(
                                text = updateCheckResult.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = HaloCoralHeart,
                            )
                        }
                        UpdateCheckResult.Idle, UpdateCheckResult.Checking -> Unit
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(6.dp)) }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
