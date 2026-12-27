package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.BuildConfig
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.haloPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "halo_companion_prefs",
)

data class HaloPreferencesState(
    val themeMode: ThemeMode = ThemeMode.AMOLED_DARK,
    val autoReconnect: Boolean = true,
    val lastDeviceAddress: String? = null,
    val notifyDisconnect: Boolean = true,
    val notifySyncStatus: Boolean = false,
    val notifyCallAlertsPreference: Boolean = false,
    val notifyMessageAlertsPreference: Boolean = false,
    val stepGoal: Int = 8000,
    val selectedWatchFaceId: String = "obsidian_chrono",
    val githubRepo: String = BuildConfig.GITHUB_REPO,
    val autoCheckUpdates: Boolean = true,
    val dismissedReleaseTag: String? = null,
)

class UserPreferences(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val AUTO_RECONNECT = booleanPreferencesKey("auto_reconnect")
        val LAST_DEVICE_ADDRESS = stringPreferencesKey("last_device_address")
        val NOTIFY_DISCONNECT = booleanPreferencesKey("notify_disconnect")
        val NOTIFY_SYNC_STATUS = booleanPreferencesKey("notify_sync_status")
        val NOTIFY_CALL_PREF = booleanPreferencesKey("notify_call_pref")
        val NOTIFY_MESSAGE_PREF = booleanPreferencesKey("notify_message_pref")
        val STEP_GOAL = intPreferencesKey("step_goal")
        val SELECTED_FACE_ID = stringPreferencesKey("selected_face_id")
        val GITHUB_REPO = stringPreferencesKey("github_repo")
        val AUTO_CHECK_UPDATES = booleanPreferencesKey("auto_check_updates")
        val DISMISSED_RELEASE_TAG = stringPreferencesKey("dismissed_release_tag")
    }

    val state: Flow<HaloPreferencesState> = context.haloPrefsDataStore.data.map { prefs ->
        val themeRaw = prefs[Keys.THEME_MODE] ?: ThemeMode.AMOLED_DARK.name
        val themeMode = runCatching { ThemeMode.valueOf(themeRaw) }.getOrDefault(ThemeMode.AMOLED_DARK)
        val savedRepo = prefs[Keys.GITHUB_REPO]?.trim()
        HaloPreferencesState(
            themeMode = themeMode,
            autoReconnect = prefs[Keys.AUTO_RECONNECT] ?: true,
            lastDeviceAddress = prefs[Keys.LAST_DEVICE_ADDRESS],
            notifyDisconnect = prefs[Keys.NOTIFY_DISCONNECT] ?: true,
            notifySyncStatus = prefs[Keys.NOTIFY_SYNC_STATUS] ?: false,
            notifyCallAlertsPreference = prefs[Keys.NOTIFY_CALL_PREF] ?: false,
            notifyMessageAlertsPreference = prefs[Keys.NOTIFY_MESSAGE_PREF] ?: false,
            stepGoal = prefs[Keys.STEP_GOAL] ?: 8000,
            selectedWatchFaceId = prefs[Keys.SELECTED_FACE_ID] ?: "obsidian_chrono",
            githubRepo = savedRepo?.takeIf { it.isNotEmpty() } ?: BuildConfig.GITHUB_REPO,
            autoCheckUpdates = prefs[Keys.AUTO_CHECK_UPDATES] ?: true,
            dismissedReleaseTag = prefs[Keys.DISMISSED_RELEASE_TAG],
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.haloPrefsDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAutoReconnect(enabled: Boolean) {
        context.haloPrefsDataStore.edit { it[Keys.AUTO_RECONNECT] = enabled }
    }

    suspend fun setLastDeviceAddress(address: String?) {
        context.haloPrefsDataStore.edit {
            if (address == null) it.remove(Keys.LAST_DEVICE_ADDRESS) else it[Keys.LAST_DEVICE_ADDRESS] = address
        }
    }

    suspend fun setNotifyDisconnect(enabled: Boolean) {
        context.haloPrefsDataStore.edit { it[Keys.NOTIFY_DISCONNECT] = enabled }
    }

    suspend fun setNotifySyncStatus(enabled: Boolean) {
        context.haloPrefsDataStore.edit { it[Keys.NOTIFY_SYNC_STATUS] = enabled }
    }

    suspend fun setNotifyCallPreference(enabled: Boolean) {
        context.haloPrefsDataStore.edit { it[Keys.NOTIFY_CALL_PREF] = enabled }
    }

    suspend fun setNotifyMessagePreference(enabled: Boolean) {
        context.haloPrefsDataStore.edit { it[Keys.NOTIFY_MESSAGE_PREF] = enabled }
    }

    suspend fun setStepGoal(goal: Int) {
        context.haloPrefsDataStore.edit { it[Keys.STEP_GOAL] = goal.coerceIn(1000, 50000) }
    }

    suspend fun setSelectedWatchFaceId(faceId: String) {
        context.haloPrefsDataStore.edit { it[Keys.SELECTED_FACE_ID] = faceId }
    }

    suspend fun setGithubRepo(repo: String) {
        context.haloPrefsDataStore.edit {
            val cleaned = repo.trim()
            if (cleaned.isEmpty()) it.remove(Keys.GITHUB_REPO) else it[Keys.GITHUB_REPO] = cleaned
        }
    }

    suspend fun setAutoCheckUpdates(enabled: Boolean) {
        context.haloPrefsDataStore.edit { it[Keys.AUTO_CHECK_UPDATES] = enabled }
    }

    suspend fun setDismissedReleaseTag(tag: String?) {
        context.haloPrefsDataStore.edit {
            if (tag == null) it.remove(Keys.DISMISSED_RELEASE_TAG) else it[Keys.DISMISSED_RELEASE_TAG] = tag
        }
    }
}
