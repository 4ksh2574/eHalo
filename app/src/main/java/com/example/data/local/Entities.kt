package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "paired_devices")
data class PairedDeviceEntity(
    @PrimaryKey val address: String,
    val name: String,
    val confidence: String,
    val lastConnectedAt: Long = 0L,
    val lastSyncedAt: Long = 0L,
    val manufacturer: String? = null,
    val modelNumber: String? = null,
    val serialNumber: String? = null,
    val firmwareRevision: String? = null,
    val hardwareRevision: String? = null,
    val softwareRevision: String? = null,
    val batteryLevel: Int? = null,
    val hasVendorService: Boolean = false,
)

@Entity(tableName = "telemetry_records")
data class TelemetryRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val deviceAddress: String,
    val metricType: String, // "HEART_RATE", "SPO2", "BATTERY"
    val value: Double,
    val unit: String,
    val sourceCharacteristic: String,
    val recordedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "activity_records")
data class ActivityRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val deviceAddress: String,
    val dateKey: String, // yyyy-MM-dd
    val steps: Int? = null,
    val distanceMeters: Double? = null,
    val caloriesKcal: Int? = null,
    val source: String,
    val recordedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "custom_watch_faces")
data class CustomWatchFaceEntity(
    @PrimaryKey val id: String,
    val name: String,
    val category: String,
    val imageUri: String? = null,
    val binFileUri: String? = null,
    val binFileSizeBytes: Long? = null,
    val binFileName: String? = null,
    val showSecondsTick: Boolean = true,
    val accentHex: String = "#2DD4BF",
    val clockStyle: String = "ANALOG_MINIMAL",
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "sync_logs")
data class SyncLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val deviceAddress: String,
    val eventType: String,
    val summary: String,
    val isSuccess: Boolean,
    val createdAt: Long = System.currentTimeMillis(),
)
