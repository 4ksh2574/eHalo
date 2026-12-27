package com.example

import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ble.BlePermissions
import com.example.ui.HaloViewModel
import com.example.ui.components.HaloBottomNavigationBar
import com.example.ui.components.HaloDestination
import com.example.ui.components.HaloNavigationRail
import com.example.ui.screens.ActivityScreen
import com.example.ui.screens.DeviceScreen
import com.example.ui.screens.HealthScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.WatchFacesScreen
import com.example.ui.theme.HaloCompanionTheme
import com.example.ui.theme.ThemeMode
import com.example.update.GitHubReleaseInfo

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: HaloViewModel = viewModel()
            val preferences by viewModel.preferences.collectAsStateWithLifecycle()
            val useDarkTheme = when (preferences.themeMode) {
                ThemeMode.AMOLED_DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }
            HaloCompanionTheme(darkTheme = useDarkTheme) {
                HaloCompanionApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
fun HaloCompanionApp(viewModel: HaloViewModel) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val bleState by viewModel.bleState.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val pairedDevices by viewModel.pairedDevices.collectAsStateWithLifecycle()
    val heartRateHistory by viewModel.heartRateHistory.collectAsStateWithLifecycle()
    val spo2History by viewModel.spo2History.collectAsStateWithLifecycle()
    val batteryHistory by viewModel.batteryHistory.collectAsStateWithLifecycle()
    val activityHistory by viewModel.activityHistory.collectAsStateWithLifecycle()
    val customFaces by viewModel.customWatchFaces.collectAsStateWithLifecycle()
    val syncLogs by viewModel.syncLogs.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val feedbackMessage by viewModel.feedbackMessage.collectAsStateWithLifecycle()
    val updateCheckResult by viewModel.updateCheckResult.collectAsStateWithLifecycle()

    var hasBlePermissions by remember { mutableStateOf(BlePermissions.hasBlePermissions(context)) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasBlePermissions = BlePermissions.hasBlePermissions(context)
                viewModel.refreshBluetoothState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val blePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        hasBlePermissions = BlePermissions.hasBlePermissions(context)
        if (hasBlePermissions) {
            viewModel.refreshBluetoothState()
        } else if (results.values.any { !it }) {
            viewModel.postFeedback("Bluetooth permissions denied. Enable Nearby Devices in system settings to scan.")
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { /* Optional permission — handled gracefully */ }

    val enableBluetoothLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) {
        viewModel.refreshBluetoothState()
    }

    LaunchedEffect(feedbackMessage) {
        val msg = feedbackMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearFeedback()
    }

    val requestBlePermissions: () -> Unit = {
        blePermissionLauncher.launch(BlePermissions.requiredScanConnectPermissions())
    }
    val requestNotificationPermission: () -> Unit = {
        BlePermissions.optionalNotificationPermission()?.let {
            notificationPermissionLauncher.launch(it)
        }
    }
    val enableBluetooth: () -> Unit = {
        runCatching {
            enableBluetoothLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
        }.onFailure {
            viewModel.postFeedback("Unable to open Bluetooth settings automatically.")
        }
    }
    val exportGattReport: () -> Unit = {
        val report = viewModel.buildGattReportText()
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Halo Companion GATT Report")
            putExtra(Intent.EXTRA_TEXT, report)
        }
        runCatching {
            context.startActivity(Intent.createChooser(sendIntent, "Export GATT Protocol Report"))
        }
    }
    val openReleaseDownload: (GitHubReleaseInfo) -> Unit = { release ->
        val url = release.apkDownloadUrl ?: release.releasePageUrl
        if (url.isNotBlank()) {
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            }.onFailure {
                viewModel.postFeedback("Unable to open release link in browser.")
            }
        } else {
            viewModel.postFeedback("No download URL found for ${release.tagName}.")
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: HaloDestination.HOME.route

    val navigateTo: (HaloDestination) -> Unit = { dest ->
        if (currentRoute != dest.route) {
            navController.navigate(dest.route) {
                popUpTo(HaloDestination.HOME.route) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    HaloBottomNavigationBar(
                        currentRoute = currentRoute,
                        onNavigate = navigateTo,
                    )
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                verticalAlignment = Alignment.Top,
            ) {
                if (useRail) {
                    HaloNavigationRail(
                        currentRoute = currentRoute,
                        onNavigate = navigateTo,
                    )
                }
                NavHost(
                    navController = navController,
                    startDestination = HaloDestination.HOME.route,
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(max = 760.dp),
                ) {
                    composable(HaloDestination.HOME.route) {
                        HomeScreen(
                            bleState = bleState,
                            hasBlePermissions = hasBlePermissions,
                            lastPairedDevice = pairedDevices.firstOrNull(),
                            updateCheckResult = updateCheckResult,
                            dismissedReleaseTag = preferences.dismissedReleaseTag,
                            onDownloadUpdate = openReleaseDownload,
                            onDismissUpdate = viewModel::dismissUpdateBanner,
                            onRequestPermissions = requestBlePermissions,
                            onEnableBluetooth = enableBluetooth,
                            onOpenDeviceScanner = { navigateTo(HaloDestination.DEVICE) },
                            onSyncNow = viewModel::syncNow,
                            onOpenWatchFaces = { navigateTo(HaloDestination.FACES) },
                            onOpenHealth = { navigateTo(HaloDestination.HEALTH) },
                            onOpenActivity = { navigateTo(HaloDestination.ACTIVITY) },
                            onOpenDeviceSettings = { navigateTo(HaloDestination.DEVICE) },
                        )
                    }
                    composable(HaloDestination.FACES.route) {
                        WatchFacesScreen(
                            bleState = bleState,
                            selectedCategory = selectedCategory,
                            selectedFaceId = preferences.selectedWatchFaceId,
                            customFaces = customFaces,
                            onSelectCategory = viewModel::setSelectedCategory,
                            onSelectFace = viewModel::selectWatchFace,
                            onAddCustomPhotoFace = viewModel::addCustomPhotoWatchFace,
                            onAddBinPackage = viewModel::addLocalBinPackage,
                            onDeleteCustomFace = viewModel::deleteCustomWatchFace,
                        )
                    }
                    composable(HaloDestination.ACTIVITY.route) {
                        ActivityScreen(
                            stepGoal = preferences.stepGoal,
                            activityHistory = activityHistory,
                            batteryHistory = batteryHistory,
                            syncLogs = syncLogs,
                            onUpdateStepGoal = viewModel::setStepGoal,
                        )
                    }
                    composable(HaloDestination.HEALTH.route) {
                        HealthScreen(
                            bleState = bleState,
                            heartRateHistory = heartRateHistory,
                            spo2History = spo2History,
                        )
                    }
                    composable(HaloDestination.DEVICE.route) {
                        DeviceScreen(
                            bleState = bleState,
                            preferences = preferences,
                            pairedDevices = pairedDevices,
                            updateCheckResult = updateCheckResult,
                            hasBlePermissions = hasBlePermissions,
                            onRequestPermissions = requestBlePermissions,
                            onRequestNotificationPermission = requestNotificationPermission,
                            onEnableBluetooth = enableBluetooth,
                            onStartScan = viewModel::startScan,
                            onStopScan = viewModel::stopScan,
                            onConnect = viewModel::connect,
                            onDisconnect = viewModel::disconnect,
                            onSyncNow = viewModel::syncNow,
                            onSyncTime = viewModel::syncTimeToWatch,
                            onReadCharacteristic = viewModel::readCharacteristic,
                            onToggleNotify = viewModel::toggleNotify,
                            onExportGattReport = exportGattReport,
                            onRemovePairedDevice = viewModel::removePairedDevice,
                            onSetThemeMode = viewModel::setThemeMode,
                            onSetAutoReconnect = viewModel::setAutoReconnect,
                            onSetNotifyDisconnect = viewModel::setNotifyDisconnect,
                            onSetNotifySyncStatus = viewModel::setNotifySyncStatus,
                            onSetNotifyCallPref = viewModel::setNotifyCallPref,
                            onSetNotifyMessagePref = viewModel::setNotifyMessagePref,
                            onClearLocalHistory = viewModel::clearLocalHistory,
                            onSaveGithubRepo = viewModel::setGithubRepo,
                            onSetAutoCheckUpdates = viewModel::setAutoCheckUpdates,
                            onCheckForUpdates = { repo ->
                                viewModel.checkForUpdates(repoOverride = repo, notifyUserOnMatch = true)
                            },
                            onDownloadUpdate = openReleaseDownload,
                        )
                    }
                }
            }
        }
    }
}
