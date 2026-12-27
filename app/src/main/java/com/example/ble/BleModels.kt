package com.example.ble

import java.util.UUID

enum class HaloMatchConfidence(val label: String) {
    LIKELY_HALO("Likely NoiseFit Halo"),
    POSSIBLE_WEARABLE("Possible Wearable"),
    OTHER_DEVICE("Other BLE Device"),
}

data class DiscoveredBleDevice(
    val address: String,
    val name: String,
    val rssi: Int,
    val confidence: HaloMatchConfidence,
    val matchReason: String,
    val advertisedServices: List<UUID> = emptyList(),
    val lastSeenAt: Long = System.currentTimeMillis(),
)

sealed interface ConnectionState {
    data object Disconnected : ConnectionState
    data object Scanning : ConnectionState
    data class Connecting(val deviceName: String, val address: String) : ConnectionState
    data class DiscoveringServices(val deviceName: String, val address: String) : ConnectionState
    data class Connected(val deviceName: String, val address: String, val connectedAt: Long) : ConnectionState
    data class Reconnecting(val deviceName: String, val address: String, val attempt: Int) : ConnectionState
    data class Error(val message: String, val recoverable: Boolean = true) : ConnectionState
}

data class GattCharacteristicInfo(
    val serviceUuid: UUID,
    val uuid: UUID,
    val name: String,
    val tier: ProtocolTier,
    val properties: List<String>,
    val isReadable: Boolean,
    val isWritable: Boolean,
    val isNotifiable: Boolean,
    val isIndicating: Boolean,
    val isSubscribed: Boolean = false,
    val lastRawHex: String? = null,
    val lastDecodedValue: String? = null,
    val lastUpdatedAt: Long? = null,
)

data class GattServiceInfo(
    val uuid: UUID,
    val name: String,
    val tier: ProtocolTier,
    val characteristics: List<GattCharacteristicInfo>,
)

data class DeviceInfoSnapshot(
    val deviceName: String? = null,
    val manufacturer: String? = null,
    val modelNumber: String? = null,
    val serialNumber: String? = null,
    val firmwareRevision: String? = null,
    val hardwareRevision: String? = null,
    val softwareRevision: String? = null,
    val batteryLevel: Int? = null,
    val batteryUpdatedAt: Long? = null,
    val latestHeartRateBpm: Int? = null,
    val heartRateContactDetected: Boolean? = null,
    val heartRateUpdatedAt: Long? = null,
    val latestSpO2Percent: Int? = null,
    val spO2UpdatedAt: Long? = null,
)

data class ProtocolCapabilityMatrix(
    val hasBatteryService: Boolean = false,
    val hasDeviceInfoService: Boolean = false,
    val hasHeartRateService: Boolean = false,
    val hasPulseOximeterService: Boolean = false,
    val hasCurrentTimeServiceWritable: Boolean = false,
    val hasImmediateAlertService: Boolean = false,
    val hasReportedHaloVendorService: Boolean = false,
    val hasVerifiedWatchFaceTransfer: Boolean = false,
    val hasVerifiedStepsProtocol: Boolean = false,
    val hasVerifiedSleepProtocol: Boolean = false,
)

data class BleUiSnapshot(
    val isBluetoothSupported: Boolean = true,
    val isBluetoothEnabled: Boolean = false,
    val connectionState: ConnectionState = ConnectionState.Disconnected,
    val isScanning: Boolean = false,
    val isSyncing: Boolean = false,
    val discoveredDevices: List<DiscoveredBleDevice> = emptyList(),
    val gattServices: List<GattServiceInfo> = emptyList(),
    val deviceInfo: DeviceInfoSnapshot = DeviceInfoSnapshot(),
    val capabilities: ProtocolCapabilityMatrix = ProtocolCapabilityMatrix(),
    val lastSyncTimestamp: Long? = null,
    val statusBannerMessage: String? = null,
)
