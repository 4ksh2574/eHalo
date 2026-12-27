package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.HaloApplication
import com.example.ble.BleUiSnapshot
import com.example.data.local.ActivityRecordEntity
import com.example.data.local.CustomWatchFaceEntity
import com.example.data.local.HaloPreferencesState
import com.example.data.local.PairedDeviceEntity
import com.example.data.local.SyncLogEntity
import com.example.data.local.TelemetryRecordEntity
import com.example.domain.WatchFaceCategory
import com.example.ui.theme.ThemeMode
import com.example.update.GitHubReleaseChecker
import com.example.update.UpdateCheckResult
import com.example.update.UpdateNotificationHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

class HaloViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = (application as HaloApplication).container.repository

    val bleState: StateFlow<BleUiSnapshot> = repository.bleState

    val preferences: StateFlow<HaloPreferencesState> = repository.preferencesState.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HaloPreferencesState(),
    )

    val pairedDevices: StateFlow<List<PairedDeviceEntity>> = repository.pairedDevices.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val heartRateHistory: StateFlow<List<TelemetryRecordEntity>> = repository.heartRateHistory.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val spo2History: StateFlow<List<TelemetryRecordEntity>> = repository.spo2History.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val batteryHistory: StateFlow<List<TelemetryRecordEntity>> = repository.batteryHistory.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val activityHistory: StateFlow<List<ActivityRecordEntity>> = repository.activityHistory.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val customWatchFaces: StateFlow<List<CustomWatchFaceEntity>> = repository.customWatchFaces.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val syncLogs: StateFlow<List<SyncLogEntity>> = repository.syncLogs.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    private val _selectedCategory = MutableStateFlow(WatchFaceCategory.ALL)
    val selectedCategory: StateFlow<WatchFaceCategory> = _selectedCategory.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _updateCheckResult = MutableStateFlow<UpdateCheckResult>(UpdateCheckResult.Idle)
    val updateCheckResult: StateFlow<UpdateCheckResult> = _updateCheckResult.asStateFlow()

    init {
        viewModelScope.launch {
            val prefs = repository.preferencesState.first()
            if (prefs.autoCheckUpdates && prefs.githubRepo.isNotBlank()) {
                checkForUpdates(repoOverride = prefs.githubRepo, notifyUserOnMatch = true)
            }
        }
    }

    fun refreshBluetoothState() = repository.refreshBluetoothState()
    fun startScan() = repository.startScan()
    fun stopScan() = repository.stopScan()
    fun connect(address: String, fallbackName: String? = null) = repository.connect(address, fallbackName)
    fun disconnect() = repository.disconnect()
    fun syncNow() = repository.syncNow()

    fun syncTimeToWatch() {
        repository.syncCurrentTime { _, message ->
            _feedbackMessage.value = message
        }
    }

    fun readCharacteristic(serviceUuid: UUID, charUuid: UUID) =
        repository.readCharacteristic(serviceUuid, charUuid)

    fun toggleNotify(serviceUuid: UUID, charUuid: UUID, currentlySubscribed: Boolean) =
        repository.toggleNotify(serviceUuid, charUuid, currentlySubscribed)

    fun buildGattReportText(): String = repository.buildGattReportText()

    fun setSelectedCategory(category: WatchFaceCategory) {
        _selectedCategory.value = category
    }

    fun selectWatchFace(faceId: String) {
        viewModelScope.launch { repository.selectWatchFace(faceId) }
    }

    fun addCustomPhotoWatchFace(name: String, imageUri: String, accentHex: String = "#2DD4BF") {
        viewModelScope.launch {
            val id = "custom_${System.currentTimeMillis()}"
            repository.saveCustomWatchFace(
                CustomWatchFaceEntity(
                    id = id,
                    name = name.ifBlank { "Custom Dial" },
                    category = WatchFaceCategory.CUSTOM.name,
                    imageUri = imageUri,
                    accentHex = accentHex,
                    clockStyle = "PHOTO_MINIMAL",
                ),
            )
            repository.selectWatchFace(id)
            _feedbackMessage.value = "Saved to local gallery. Watch upload awaits verified Halo protocol."
        }
    }

    fun addLocalBinPackage(fileName: String, fileUri: String, sizeBytes: Long?) {
        viewModelScope.launch {
            val id = "bin_${System.currentTimeMillis()}"
            repository.saveCustomWatchFace(
                CustomWatchFaceEntity(
                    id = id,
                    name = fileName.removeSuffix(".bin").ifBlank { "Imported Watch Face" },
                    category = WatchFaceCategory.CUSTOM.name,
                    binFileUri = fileUri,
                    binFileName = fileName,
                    binFileSizeBytes = sizeBytes,
                    clockStyle = "BIN_PACKAGE",
                ),
            )
            repository.selectWatchFace(id)
            _feedbackMessage.value = "Queued .bin locally. Firmware transfer is blocked until protocol is verified."
        }
    }

    fun deleteCustomWatchFace(id: String) {
        viewModelScope.launch { repository.deleteCustomWatchFace(id) }
    }

    fun removePairedDevice(address: String) {
        viewModelScope.launch { repository.removePairedDevice(address) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.setThemeMode(mode) }
    }

    fun setAutoReconnect(enabled: Boolean) {
        viewModelScope.launch { repository.setAutoReconnect(enabled) }
    }

    fun setNotifyDisconnect(enabled: Boolean) {
        viewModelScope.launch { repository.setNotifyDisconnect(enabled) }
    }

    fun setNotifySyncStatus(enabled: Boolean) {
        viewModelScope.launch { repository.setNotifySyncStatus(enabled) }
    }

    fun setNotifyCallPref(enabled: Boolean) {
        viewModelScope.launch { repository.setNotifyCallPref(enabled) }
    }

    fun setNotifyMessagePref(enabled: Boolean) {
        viewModelScope.launch { repository.setNotifyMessagePref(enabled) }
    }

    fun setStepGoal(goal: Int) {
        viewModelScope.launch { repository.setStepGoal(goal) }
    }

    fun setGithubRepo(repo: String) {
        viewModelScope.launch {
            repository.setGithubRepo(repo)
            _feedbackMessage.value = if (repo.isBlank()) {
                "Cleared GitHub update source."
            } else {
                "Saved GitHub source: ${repo.trim()}"
            }
        }
    }

    fun setAutoCheckUpdates(enabled: Boolean) {
        viewModelScope.launch { repository.setAutoCheckUpdates(enabled) }
    }

    fun dismissUpdateBanner(tag: String) {
        viewModelScope.launch { repository.setDismissedReleaseTag(tag) }
    }

    fun checkForUpdates(
        repoOverride: String? = null,
        notifyUserOnMatch: Boolean = true,
    ) {
        viewModelScope.launch {
            val repo = (repoOverride ?: preferences.value.githubRepo).trim()
            if (repo.isEmpty()) {
                _updateCheckResult.value = UpdateCheckResult.NotConfigured
                return@launch
            }
            _updateCheckResult.value = UpdateCheckResult.Checking
            val result = GitHubReleaseChecker.checkLatestRelease(
                repoSlug = repo,
                installedVersionName = BuildConfig.VERSION_NAME,
            )
            _updateCheckResult.value = result
            if (result is UpdateCheckResult.UpdateAvailable && notifyUserOnMatch) {
                UpdateNotificationHelper.showUpdateNotification(getApplication(), result.release)
            }
        }
    }

    fun clearLocalHistory() {
        viewModelScope.launch {
            repository.clearLocalHistory()
            _feedbackMessage.value = "Cleared locally stored telemetry and sync logs."
        }
    }

    fun postFeedback(message: String) {
        _feedbackMessage.value = message
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }
}
