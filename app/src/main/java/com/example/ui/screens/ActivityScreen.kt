package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DirectionsRun
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.ActivityRecordEntity
import com.example.data.local.SyncLogEntity
import com.example.data.local.TelemetryRecordEntity
import com.example.ui.components.EmptyMetricPlaceholder
import com.example.ui.components.HaloCard
import com.example.ui.components.HaloRingGauge
import com.example.ui.components.StatusBadge
import com.example.ui.components.formatTimestampExact
import com.example.ui.theme.HaloAmberWarning
import com.example.ui.theme.HaloMintSecondary
import com.example.ui.theme.HaloTealPrimary

@Composable
fun ActivityScreen(
    stepGoal: Int,
    activityHistory: List<ActivityRecordEntity>,
    batteryHistory: List<TelemetryRecordEntity>,
    syncLogs: List<SyncLogEntity>,
    onUpdateStepGoal: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedTab by remember { mutableStateOf("Today") }
    val latestActivity = activityHistory.firstOrNull()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Activity",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "Verified watch records stored locally in Room",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Today", "History", "Workouts").forEach { tab ->
                    FilterChip(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        label = { Text(tab) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("activity_tab_${tab.lowercase()}"),
                    )
                }
            }
        }

        when (selectedTab) {
            "Today" -> {
                item {
                    HaloCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            val stepsProgress = latestActivity?.steps?.let {
                                (it.toFloat() / stepGoal.coerceAtLeast(1)).coerceIn(0f, 1f)
                            }
                            HaloRingGauge(
                                progress = stepsProgress,
                                centerText = latestActivity?.steps?.toString() ?: "—",
                                subLabel = "OF $stepGoal",
                                accentColor = HaloTealPrimary,
                                size = 144.dp,
                            )
                            StatusBadge(
                                text = if (latestActivity?.steps != null) "Synced" else "Unsupported / Pending Protocol",
                                color = if (latestActivity?.steps != null) HaloMintSecondary else HaloAmberWarning,
                            )
                            Text(
                                text = "NoiseFit Halo stores steps, distance, and calories behind an undocumented Realtek vendor protocol. This app will never simulate or estimate counts.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        HaloCard(modifier = Modifier.weight(1f)) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Route,
                                    contentDescription = "Distance",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Text("Distance", style = MaterialTheme.typography.labelMedium)
                                Text(
                                    text = latestActivity?.distanceMeters?.let { "%.2f km".format(it / 1000.0) } ?: "—",
                                    style = MaterialTheme.typography.titleLarge,
                                )
                                Text(
                                    text = "Not exposed",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        HaloCard(modifier = Modifier.weight(1f)) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.LocalFireDepartment,
                                    contentDescription = "Calories",
                                    tint = HaloAmberWarning,
                                )
                                Text("Calories", style = MaterialTheme.typography.labelMedium)
                                Text(
                                    text = latestActivity?.caloriesKcal?.let { "$it kcal" } ?: "—",
                                    style = MaterialTheme.typography.titleLarge,
                                )
                                Text(
                                    text = "Not exposed",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                // Editable local daily target (persisted in DataStore)
                item {
                    HaloCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column {
                                Text(
                                    text = "Local Step Goal",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "$stepGoal steps / day",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { onUpdateStepGoal(stepGoal - 500) },
                                    modifier = Modifier.testTag("step_goal_decrease"),
                                ) {
                                    Icon(Icons.Rounded.Remove, contentDescription = "Decrease step goal")
                                }
                                IconButton(
                                    onClick = { onUpdateStepGoal(stepGoal + 500) },
                                    modifier = Modifier.testTag("step_goal_increase"),
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = "Increase step goal")
                                }
                            }
                        }
                    }
                }
            }

            "History" -> {
                if (batteryHistory.isEmpty() && syncLogs.isEmpty()) {
                    item {
                        EmptyMetricPlaceholder(
                            icon = Icons.Rounded.Sync,
                            title = "No Sync History Yet",
                            reason = "Connect to your NoiseFit Halo to record real GATT sync events and battery readings with timestamps.",
                            badgeText = "Local log empty",
                        )
                    }
                } else {
                    if (batteryHistory.isNotEmpty()) {
                        item {
                            Text(
                                text = "Recorded Battery Readings (0x2A19)",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                        }
                        items(batteryHistory.take(10), key = { "bat_${it.id}" }) { record ->
                            HaloCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            Icons.Rounded.BatteryChargingFull,
                                            contentDescription = null,
                                            tint = HaloMintSecondary,
                                        )
                                        Column {
                                            Text(
                                                "${record.value.toInt()}%",
                                                style = MaterialTheme.typography.titleMedium,
                                            )
                                            Text(
                                                formatTimestampExact(record.recordedAt),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    StatusBadge("SIG 0x2A19", HaloMintSecondary)
                                }
                            }
                        }
                    }

                    if (syncLogs.isNotEmpty()) {
                        item {
                            Text(
                                text = "BLE Sync Event Log",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                        }
                        items(syncLogs.take(20), key = { "log_${it.id}" }) { log ->
                            HaloCard(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            log.eventType,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (log.isSuccess) HaloTealPrimary else HaloAmberWarning,
                                        )
                                        Text(
                                            formatTimestampExact(log.createdAt),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Text(
                                        log.summary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            "Workouts" -> {
                item {
                    EmptyMetricPlaceholder(
                        icon = Icons.Outlined.DirectionsRun,
                        title = "Workouts Not Available Yet",
                        reason = "Retrieving stored workout sessions from the NoiseFit Halo requires verified proprietary command packets over its custom BLE service.",
                        badgeText = "Protocol Unverified",
                    )
                }
            }
        }
    }
}
