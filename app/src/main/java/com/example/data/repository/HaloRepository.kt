package com.example.data.repository

import com.example.ble.BleEvent
import com.example.ble.BleUiSnapshot
import com.example.ble.HaloBleManager
import com.example.data.local.ActivityRecordEntity
import com.example.data.local.CustomWatchFaceEntity
import com.example.data.local.HaloDao
import com.example.data.local.HaloPreferencesState
import com.example.data.local.PairedDeviceEntity
import com.example.data.local.SyncLogEntity
import com.example.data.local.TelemetryRecordEntity
import com.example.data.local.UserPreferences
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.util.UUID

class HaloRepository(
    private val dao: HaloDao,
    private val preferences: UserPreferences,
    private val bleManager: HaloBleManager,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val bleState: StateFlow<BleUiSnapshot> = bleManager.state
    val preferencesState: Flow<HaloPreferencesState> = preferences.state
    val pairedDevices: Flow<List<PairedDeviceEntity>> = dao.observePairedDevices()
    val heartRateHistory: Flow<List<TelemetryRecordEntity>> = dao.observeTelemetryByType("HEART_RATE")
    val spo2History: Flow<List<TelemetryRecordEntity>> = dao.observeTelemetryByType("SPO2")
    val batteryHistory: Flow<List<TelemetryRecordEntity>> = dao.observeTelemetryByType("BATTERY")
    val activityHistory: Flow<List<ActivityRecordEntity>> = dao.observeActivityRecords()
    val customWatchFaces: Flow<List<CustomWatchFaceEntity>> = dao.observeCustomWatchFaces()
    val syncLogs: Flow<List<SyncLogEntity>> = dao.observeSyncLogs()

    init {
        scope.launch {
            preferences.state.collect { prefs ->
                bleManager.setAutoReconnectEnabled(prefs.autoReconnect)
            }
        }
        scope.launch {
            bleManager.events.collect { event ->
                when (event) {
                    is BleEvent.DeviceConnected -> {
                        val existing = dao.getPairedDevice(event.address)
                        dao.upsertPairedDevice(
                            PairedDeviceEntity(
                                address = event.address,
                                name = event.name,
                                confidence = event.confidence.label,
                                lastConnectedAt = System.currentTimeMillis(),
                                lastSyncedAt = System.currentTimeMillis(),
                                manufacturer = event.info.manufacturer ?: existing?.manufacturer,
                                modelNumber = event.info.modelNumber ?: existing?.modelNumber,
                                serialNumber = event.info.serialNumber ?: existing?.serialNumber,
                                firmwareRevision = event.info.firmwareRevision ?: existing?.firmwareRevision,
                                hardwareRevision = event.info.hardwareRevision ?: existing?.hardwareRevision,
                                softwareRevision = event.info.softwareRevision ?: existing?.softwareRevision,
                                batteryLevel = event.info.batteryLevel ?: existing?.batteryLevel,
                                hasVendorService = event.hasVendorService,
                            ),
                        )
                        preferences.setLastDeviceAddress(event.address)
                    }

                    is BleEvent.TelemetryReceived -> {
                        dao.insertTelemetry(
                            TelemetryRecordEntity(
                                deviceAddress = event.deviceAddress,
                                metricType = event.metricType,
                                value = event.value,
                                unit = event.unit,
                                sourceCharacteristic = event.sourceCharacteristic,
                                recordedAt = event.timestamp,
                            ),
                        )
                    }

                    is BleEvent.SyncEvent -> {
                        dao.insertSyncLog(
                            SyncLogEntity(
                                deviceAddress = event.deviceAddress,
                                eventType = event.eventType,
                                summary = event.summary,
                                isSuccess = event.isSuccess,
                            ),
                        )
                    }
                }
            }
        }
    }

    fun refreshBluetoothState() = bleManager.refreshAdapterState()
    fun startScan() = bleManager.startScan()
    fun stopScan() = bleManager.stopScan()
    fun connect(address: String, fallbackName: String? = null) = bleManager.connect(address, fallbackName)
    fun disconnect() = bleManager.disconnect()
    fun syncNow() = bleManager.syncSupportedData()
    fun syncCurrentTime(onResult: (Boolean, String) -> Unit) = bleManager.syncCurrentTimeToWatch(onResult)
    fun readCharacteristic(serviceUuid: UUID, charUuid: UUID) = bleManager.readCharacteristic(serviceUuid, charUuid)
    fun toggleNotify(serviceUuid: UUID, charUuid: UUID, currentlySubscribed: Boolean) =
        bleManager.toggleNotify(serviceUuid, charUuid, currentlySubscribed)
    fun buildGattReportText(): String = bleManager.buildGattReportText()

    suspend fun removePairedDevice(address: String) {
        dao.deletePairedDevice(address)
    }

    suspend fun saveCustomWatchFace(face: CustomWatchFaceEntity) {
        dao.upsertCustomWatchFace(face)
    }

    suspend fun deleteCustomWatchFace(id: String) {
        dao.deleteCustomWatchFace(id)
    }

    suspend fun selectWatchFace(id: String) {
        preferences.setSelectedWatchFaceId(id)
    }

    suspend fun setThemeMode(mode: ThemeMode) = preferences.setThemeMode(mode)
    suspend fun setAutoReconnect(enabled: Boolean) = preferences.setAutoReconnect(enabled)
    suspend fun setNotifyDisconnect(enabled: Boolean) = preferences.setNotifyDisconnect(enabled)
    suspend fun setNotifySyncStatus(enabled: Boolean) = preferences.setNotifySyncStatus(enabled)
    suspend fun setNotifyCallPref(enabled: Boolean) = preferences.setNotifyCallPreference(enabled)
    suspend fun setNotifyMessagePref(enabled: Boolean) = preferences.setNotifyMessagePreference(enabled)
    suspend fun setStepGoal(goal: Int) = preferences.setStepGoal(goal)
    suspend fun setGithubRepo(repo: String) = preferences.setGithubRepo(repo)
    suspend fun setAutoCheckUpdates(enabled: Boolean) = preferences.setAutoCheckUpdates(enabled)
    suspend fun setDismissedReleaseTag(tag: String?) = preferences.setDismissedReleaseTag(tag)
    suspend fun clearLocalHistory() {
        dao.clearTelemetry()
        dao.clearSyncLogs()
    }
}
