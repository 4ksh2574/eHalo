package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Air
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.example.ble.BleUiSnapshot
import com.example.data.local.TelemetryRecordEntity
import com.example.ui.components.EmptyMetricPlaceholder
import com.example.ui.components.HaloCard
import com.example.ui.components.StatusBadge
import com.example.ui.components.formatTimestampExact
import com.example.ui.components.formatTimestampShort
import com.example.ui.theme.HaloAmberWarning
import com.example.ui.theme.HaloCoralHeart
import com.example.ui.theme.HaloCyanSpO2
import com.example.ui.theme.HaloMintSecondary
import com.example.ui.theme.HaloVioletSleep

@Composable
fun HealthScreen(
    bleState: BleUiSnapshot,
    heartRateHistory: List<TelemetryRecordEntity>,
    spo2History: List<TelemetryRecordEntity>,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Health",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "Only verified sensor readings are displayed — zero estimates",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Heart Rate Card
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
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(HaloCoralHeart.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Favorite,
                                    contentDescription = "Heart Rate",
                                    tint = HaloCoralHeart,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Column {
                                Text("Heart Rate", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "SIG Service 0x180D / 0x2A37",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        StatusBadge(
                            text = if (bleState.capabilities.hasHeartRateService) "Supported" else "Not Exposed",
                            color = if (bleState.capabilities.hasHeartRateService) HaloMintSecondary else HaloAmberWarning,
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = bleState.deviceInfo.latestHeartRateBpm?.toString() ?: "—",
                            style = MaterialTheme.typography.displayMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "bpm",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 6.dp),
                        )
                    }

                    Text(
                        text = when {
                            bleState.deviceInfo.heartRateUpdatedAt != null ->
                                "Last reading · ${formatTimestampShort(bleState.deviceInfo.heartRateUpdatedAt)}"
                            bleState.capabilities.hasHeartRateService ->
                                "Subscribed to Heart Rate Measurement notifications. Waiting for watch transmission."
                            else ->
                                "Connect your watch to check if its firmware broadcasts standard Heart Rate Service (0x180D)."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // SpO2 Card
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
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(HaloCyanSpO2.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Air,
                                    contentDescription = "Blood Oxygen SpO2",
                                    tint = HaloCyanSpO2,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Column {
                                Text("Blood Oxygen (SpO2)", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "SIG Service 0x1822 (PLX)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        StatusBadge(
                            text = if (bleState.capabilities.hasPulseOximeterService) "Supported" else "Not Exposed",
                            color = if (bleState.capabilities.hasPulseOximeterService) HaloMintSecondary else HaloAmberWarning,
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = bleState.deviceInfo.latestSpO2Percent?.toString() ?: "—",
                            style = MaterialTheme.typography.displayMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "%",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 6.dp),
                        )
                    }

                    Text(
                        text = when {
                            bleState.deviceInfo.spO2UpdatedAt != null ->
                                "Last reading · ${formatTimestampShort(bleState.deviceInfo.spO2UpdatedAt)}"
                            bleState.capabilities.hasPulseOximeterService ->
                                "Waiting for a standard Pulse Oximeter notification from the watch."
                            else ->
                                "Most NoiseFit Halo firmware exposes SpO2 only over its proprietary vendor channel, not standard 0x1822."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Sleep Tracking Card (honestly marked pending)
        item {
            EmptyMetricPlaceholder(
                icon = Icons.Outlined.Bedtime,
                title = "Sleep Duration & Stages",
                reason = "Sleep history packets from the NoiseFit Halo use an undocumented proprietary binary format. Export your GATT report from the Device tab to help verify firmware support.",
                badgeText = "Protocol Pending",
            )
        }

        // Stored Heart Rate / SpO2 Readings
        if (heartRateHistory.isNotEmpty() || spo2History.isNotEmpty()) {
            item {
                Text(
                    text = "Recorded Telemetry History",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
            items((heartRateHistory + spo2History).sortedByDescending { it.recordedAt }.take(30)) { rec ->
                HaloCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = "${rec.value.toInt()} ${rec.unit}",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (rec.metricType == "HEART_RATE") HaloCoralHeart else HaloCyanSpO2,
                            )
                            Text(
                                text = formatTimestampExact(rec.recordedAt),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        StatusBadge(
                            text = if (rec.metricType == "HEART_RATE") "HR 0x2A37" else "SpO2 PLX",
                            color = if (rec.metricType == "HEART_RATE") HaloCoralHeart else HaloVioletSleep,
                        )
                    }
                }
            }
        } else {
            item {
                EmptyMetricPlaceholder(
                    icon = Icons.Outlined.FavoriteBorder,
                    title = "No Sensor Readings Recorded",
                    reason = "Real Heart Rate and SpO2 readings received over standard Bluetooth GATT notifications will automatically be saved here with timestamps.",
                    badgeText = "Room DB ready",
                )
            }
        }
    }
}
