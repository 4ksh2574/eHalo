package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.BluetoothSearching
import androidx.compose.material.icons.outlined.DirectionsWalk
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.ble.BleUiSnapshot
import com.example.ble.ConnectionState
import com.example.data.local.PairedDeviceEntity
import com.example.domain.WatchFaceCatalog
import com.example.ui.components.ActionBannerCard
import com.example.ui.components.BluetoothDisabledBanner
import com.example.ui.components.CircularFaceArtwork
import com.example.ui.components.ConnectionStatusPill
import com.example.ui.components.HaloCard
import com.example.ui.components.HaloRingGauge
import com.example.ui.components.MinimalHaloDialCanvas
import com.example.ui.components.StatusBadge
import com.example.ui.components.formatTimestampShort
import com.example.ui.theme.HaloAmberWarning
import com.example.ui.theme.HaloCoralHeart
import com.example.ui.theme.HaloCyanSpO2
import com.example.ui.theme.HaloMintSecondary
import com.example.ui.theme.HaloTealPrimary
import com.example.update.GitHubReleaseInfo
import com.example.update.UpdateCheckResult

@Composable
fun HomeScreen(
    bleState: BleUiSnapshot,
    hasBlePermissions: Boolean,
    lastPairedDevice: PairedDeviceEntity?,
    updateCheckResult: UpdateCheckResult,
    dismissedReleaseTag: String?,
    onDownloadUpdate: (GitHubReleaseInfo) -> Unit,
    onDismissUpdate: (String) -> Unit,
    onRequestPermissions: () -> Unit,
    onEnableBluetooth: () -> Unit,
    onOpenDeviceScanner: () -> Unit,
    onSyncNow: () -> Unit,
    onOpenWatchFaces: () -> Unit,
    onOpenHealth: () -> Unit,
    onOpenActivity: () -> Unit,
    onOpenDeviceSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isConnected = bleState.connectionState is ConnectionState.Connected
    val watchTitle = bleState.deviceInfo.deviceName
        ?: (bleState.connectionState as? ConnectionState.Connected)?.deviceName
        ?: lastPairedDevice?.name
        ?: "NoiseFit Halo"
    val batteryLevel = bleState.deviceInfo.batteryLevel
        ?: if (isConnected) null else lastPairedDevice?.batteryLevel

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Halo Companion",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Independent · Local-only BLE",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                ConnectionStatusPill(connectionState = bleState.connectionState)
            }
        }

        // GitHub Release Update Notification Banner
        val availableRelease = (updateCheckResult as? UpdateCheckResult.UpdateAvailable)?.release
        if (availableRelease != null && availableRelease.tagName != dismissedReleaseTag) {
            item {
                HaloCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = HaloMintSecondary.copy(alpha = 0.6f),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(HaloMintSecondary.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NewReleases,
                                    contentDescription = "Update available",
                                    tint = HaloMintSecondary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Update Available · ${availableRelease.tagName}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = availableRelease.apkFileName ?: "GitHub Release APK ready",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = HaloMintSecondary,
                                )
                            }
                        }
                        if (availableRelease.changelog.isNotBlank()) {
                            Text(
                                text = availableRelease.changelog.lines().take(3).joinToString(" "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = { onDownloadUpdate(availableRelease) },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = HaloMintSecondary,
                                    contentColor = Color(0xFF001F1A),
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("home_download_update_button"),
                            ) {
                                Text("Download Update", fontWeight = FontWeight.SemiBold)
                            }
                            TextButton(
                                onClick = { onDismissUpdate(availableRelease.tagName) },
                                modifier = Modifier.testTag("home_dismiss_update_button"),
                            ) {
                                Text("Later")
                            }
                        }
                    }
                }
            }
        }

        // Permission or Bluetooth state banners
        if (!hasBlePermissions) {
            item {
                ActionBannerCard(
                    icon = Icons.Outlined.BluetoothSearching,
                    title = "Nearby Devices Permission",
                    body = "Allow Bluetooth access so Halo Companion can scan for your NoiseFit Halo and read standard GATT services. No location tracking or cloud uploads.",
                    buttonLabel = "Allow Permissions",
                    onAction = onRequestPermissions,
                    testTag = "grant_ble_permissions_button",
                )
            }
        } else if (bleState.isBluetoothSupported && !bleState.isBluetoothEnabled) {
            item {
                BluetoothDisabledBanner(onEnableClick = onEnableBluetooth)
            }
        }

        // Hero Watch Card with studio macro artwork
        item {
            HaloCard(
                containerColor = Color.Black,
                borderColor = if (isConnected) {
                    HaloTealPrimary.copy(alpha = 0.55f)
                } else {
                    MaterialTheme.colorScheme.outline
                },
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 10f),
                ) {
                    val previewPainter = if (LocalInspectionMode.current) {
                        painterResource(R.drawable.img_halo_watch_hero)
                    } else {
                        null
                    }
                    AsyncImage(
                        model = R.drawable.img_halo_watch_hero,
                        contentDescription = "NoiseFit Halo smartwatch",
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = 0.92f),
                                        Color.Black.copy(alpha = 0.52f),
                                        Color.Transparent,
                                    ),
                                ),
                            ),
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = watchTitle,
                                style = MaterialTheme.typography.headlineSmall,
                                color = Color.White,
                            )
                            Text(
                                text = when {
                                    isConnected -> "Last sync · ${formatTimestampShort(bleState.lastSyncTimestamp)}"
                                    lastPairedDevice != null -> "Saved · Last seen ${formatTimestampShort(lastPairedDevice.lastConnectedAt)}"
                                    else -> "Not paired yet"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFA7BDBA),
                            )
                            if (batteryLevel != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.BatteryChargingFull,
                                        contentDescription = "Battery",
                                        tint = HaloMintSecondary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = if (isConnected) "$batteryLevel%" else "$batteryLevel% (cached)",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = HaloMintSecondary,
                                    )
                                }
                            } else {
                                Text(
                                    text = "Battery: —",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF7D9390),
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (isConnected) {
                                Button(
                                    onClick = onSyncNow,
                                    enabled = !bleState.isSyncing,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = HaloTealPrimary,
                                        contentColor = Color(0xFF001F1A),
                                    ),
                                    modifier = Modifier.testTag("home_sync_button"),
                                ) {
                                    if (bleState.isSyncing) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = Color(0xFF001F1A),
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.Sync,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (bleState.isSyncing) "Syncing…" else "Sync Now")
                                }
                            } else {
                                Button(
                                    onClick = onOpenDeviceScanner,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = HaloTealPrimary,
                                        contentColor = Color(0xFF001F1A),
                                    ),
                                    modifier = Modifier.testTag("home_connect_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.BluetoothSearching,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Find Watch")
                                }
                            }
                            OutlinedButton(
                                onClick = onOpenDeviceSettings,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                modifier = Modifier.testTag("home_device_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Watch,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Device")
                            }
                        }
                    }
                }
            }
        }

        // Daily Activity Summary Card
        item {
            HaloCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenActivity)
                    .testTag("home_activity_card"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    HaloRingGauge(
                        progress = null,
                        centerText = "—",
                        subLabel = "STEPS",
                        accentColor = HaloTealPrimary,
                        size = 86.dp,
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Daily Activity",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = "Open Activity",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = "No verified step count synced yet. Proprietary NoiseFit Halo activity opcodes are pending confirmation.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        StatusBadge(
                            text = "Protocol Pending",
                            color = HaloAmberWarning,
                            icon = Icons.Outlined.DirectionsWalk,
                        )
                    }
                }
            }
        }

        // Live / Standard SIG Health Vitals Grid
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                HaloCard(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onOpenHealth)
                        .testTag("home_hr_card"),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(HaloCoralHeart.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Favorite,
                                    contentDescription = "Heart Rate",
                                    tint = HaloCoralHeart,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            Text(
                                text = "Heart Rate",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Text(
                            text = bleState.deviceInfo.latestHeartRateBpm?.let { "$it bpm" } ?: "—",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = when {
                                bleState.deviceInfo.heartRateUpdatedAt != null ->
                                    formatTimestampShort(bleState.deviceInfo.heartRateUpdatedAt)
                                bleState.capabilities.hasHeartRateService -> "Listening (0x180D)"
                                else -> "Not exposed yet"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                HaloCard(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onOpenHealth)
                        .testTag("home_spo2_card"),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(HaloCyanSpO2.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Bedtime,
                                    contentDescription = "SpO2",
                                    tint = HaloCyanSpO2,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            Text(
                                text = "SpO2",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Text(
                            text = bleState.deviceInfo.latestSpO2Percent?.let { "$it%" } ?: "—",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = when {
                                bleState.deviceInfo.spO2UpdatedAt != null ->
                                    formatTimestampShort(bleState.deviceInfo.spO2UpdatedAt)
                                bleState.capabilities.hasPulseOximeterService -> "Listening (0x1822)"
                                else -> "Not exposed yet"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // Quick Watch Face Strip
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Watch Faces",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Open Gallery",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onOpenWatchFaces)
                            .padding(horizontal = 10.dp, vertical = 14.dp)
                            .testTag("home_open_gallery_button"),
                    )
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(WatchFaceCatalog.builtInFaces) { face ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(18.dp))
                                .clickable(onClick = onOpenWatchFaces)
                                .padding(4.dp),
                        ) {
                            if (face.isBuiltInCanvas) {
                                MinimalHaloDialCanvas(
                                    accentColor = HaloTealPrimary,
                                    modifier = Modifier.size(84.dp),
                                )
                            } else {
                                CircularFaceArtwork(
                                    model = face.previewRes,
                                    previewResId = face.previewRes,
                                    contentDescription = face.name,
                                    modifier = Modifier.size(84.dp),
                                )
                            }
                            Text(
                                text = face.name,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }

        // Privacy Guarantee Footer
        item {
            HaloCard(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Shield,
                        contentDescription = null,
                        tint = HaloMintSecondary,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = "100% local & free. No account, no cloud sync, no subscription, and no fabricated readings.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}
