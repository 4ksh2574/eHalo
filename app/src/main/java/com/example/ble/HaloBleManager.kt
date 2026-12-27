package com.example.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothStatusCodes
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

sealed interface BleEvent {
    data class DeviceConnected(
        val address: String,
        val name: String,
        val confidence: HaloMatchConfidence,
        val info: DeviceInfoSnapshot,
        val hasVendorService: Boolean,
    ) : BleEvent

    data class TelemetryReceived(
        val deviceAddress: String,
        val metricType: String,
        val value: Double,
        val unit: String,
        val sourceCharacteristic: String,
        val timestamp: Long,
    ) : BleEvent

    data class SyncEvent(
        val deviceAddress: String,
        val eventType: String,
        val summary: String,
        val isSuccess: Boolean,
    ) : BleEvent
}

class HaloBleManager(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val bluetoothManager =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter?
        get() = bluetoothManager?.adapter

    private val _state = MutableStateFlow(
        BleUiSnapshot(
            isBluetoothSupported = bluetoothAdapter != null,
            isBluetoothEnabled = bluetoothAdapter?.isEnabled == true,
        ),
    )
    val state: StateFlow<BleUiSnapshot> = _state.asStateFlow()

    private val _events = MutableSharedFlow<BleEvent>(extraBufferCapacity = 32)
    val events: SharedFlow<BleEvent> = _events.asSharedFlow()

    private var activeGatt: BluetoothGatt? = null
    private var lastDeviceAddress: String? = null
    private var lastDeviceName: String = "Watch"
    private var lastDeviceConfidence: HaloMatchConfidence = HaloMatchConfidence.OTHER_DEVICE
    private var userInitiatedDisconnect = false
    private var autoReconnectEnabled = true
    private var reconnectAttempt = 0
    private var scanJob: Job? = null
    private var connectTimeoutJob: Job? = null
    private var reconnectJob: Job? = null

    private val gattOpMutex = Mutex()
    private var pendingReadDeferred: CompletableDeferred<ByteArray?>? = null
    private var pendingReadCharUuid: UUID? = null
    private var pendingWriteDeferred: CompletableDeferred<Boolean>? = null
    private var pendingDescriptorDeferred: CompletableDeferred<Boolean>? = null

    private val discoveredMap = LinkedHashMap<String, DiscoveredBleDevice>()

    private val bluetoothStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent?.action != BluetoothAdapter.ACTION_STATE_CHANGED) return
            val btState = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
            val enabled = btState == BluetoothAdapter.STATE_ON
            _state.update { it.copy(isBluetoothEnabled = enabled) }
            if (!enabled) {
                stopScan()
                closeGattInternal(resetState = false)
                _state.update {
                    it.copy(
                        connectionState = ConnectionState.Disconnected,
                        isScanning = false,
                        isSyncing = false,
                        statusBannerMessage = "Bluetooth is turned off.",
                    )
                }
            } else {
                _state.update { it.copy(statusBannerMessage = null) }
            }
        }
    }

    init {
        val filter = IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(bluetoothStateReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            context.registerReceiver(bluetoothStateReceiver, filter)
        }
    }

    fun setAutoReconnectEnabled(enabled: Boolean) {
        autoReconnectEnabled = enabled
        if (!enabled) {
            reconnectJob?.cancel()
            reconnectJob = null
        }
    }

    fun refreshAdapterState() {
        val adapter = bluetoothAdapter
        _state.update {
            it.copy(
                isBluetoothSupported = adapter != null,
                isBluetoothEnabled = adapter?.isEnabled == true,
            )
        }
    }

    @SuppressLint("MissingPermission")
    fun startScan(timeoutMs: Long = SCAN_TIMEOUT_MS) {
        refreshAdapterState()
        val adapter = bluetoothAdapter
        if (adapter == null) {
            _state.update {
                it.copy(
                    connectionState = ConnectionState.Error("This device does not support Bluetooth LE."),
                    statusBannerMessage = "Bluetooth LE hardware unavailable.",
                )
            }
            return
        }
        if (!adapter.isEnabled) {
            _state.update { it.copy(statusBannerMessage = "Enable Bluetooth to scan for nearby watches.") }
            return
        }
        if (!BlePermissions.hasScanPermission(context)) {
            _state.update { it.copy(statusBannerMessage = "Grant Nearby Devices permission to scan.") }
            return
        }
        val scanner = adapter.bluetoothLeScanner
        if (scanner == null) {
            _state.update { it.copy(statusBannerMessage = "BLE scanner is temporarily unavailable.") }
            return
        }
        if (_state.value.isScanning) return

        discoveredMap.clear()
        // Surface already-bonded BLE devices as starting points without assuming they are Halo
        runCatching {
            adapter.bondedDevices?.forEach { bonded ->
                val name = bonded.name?.takeIf { it.isNotBlank() } ?: "Unnamed Bonded Device"
                val (confidence, reason) = NoiseHaloClassifier.classify(deviceName = name)
                discoveredMap[bonded.address] = DiscoveredBleDevice(
                    address = bonded.address,
                    name = name,
                    rssi = 0,
                    confidence = confidence,
                    matchReason = "$reason (Paired in Android)",
                )
            }
        }

        _state.update {
            it.copy(
                isScanning = true,
                connectionState = if (it.connectionState is ConnectionState.Connected) {
                    it.connectionState
                } else {
                    ConnectionState.Scanning
                },
                discoveredDevices = sortedDevices(),
                statusBannerMessage = null,
            )
        }

        // Unfiltered scan is intentional: NoiseFit Halo does not reliably advertise
        // its 128-bit custom service UUID in the initial advertising packet.
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        runCatching {
            scanner.startScan(null, settings, scanCallback)
        }.onFailure { err ->
            _state.update {
                it.copy(
                    isScanning = false,
                    connectionState = ConnectionState.Error(
                        err.message ?: "Failed to start BLE scan.",
                    ),
                )
            }
            return
        }

        scanJob?.cancel()
        scanJob = scope.launch {
            delay(timeoutMs)
            stopScan()
        }
    }

    @SuppressLint("MissingPermission")
    fun stopScan() {
        scanJob?.cancel()
        scanJob = null
        if (BlePermissions.hasScanPermission(context)) {
            runCatching { bluetoothAdapter?.bluetoothLeScanner?.stopScan(scanCallback) }
        }
        _state.update { current ->
            current.copy(
                isScanning = false,
                connectionState = if (current.connectionState is ConnectionState.Scanning) {
                    ConnectionState.Disconnected
                } else {
                    current.connectionState
                },
            )
        }
    }

    private val scanCallback = object : ScanCallback() {
        @SuppressLint("MissingPermission")
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            if (!BlePermissions.hasConnectPermission(context)) return
            val device = result.device ?: return
            val advertisedName = result.scanRecord?.deviceName?.takeIf { it.isNotBlank() }
                ?: runCatching { device.name }.getOrNull()?.takeIf { it.isNotBlank() }
                ?: discoveredMap[device.address]?.name
                ?: "Unnamed BLE Device"

            val serviceUuids = result.scanRecord?.serviceUuids?.mapNotNull { it.uuid }.orEmpty()
            val hasRealtekVendorData = result.scanRecord?.manufacturerSpecificData?.let { sparse ->
                var found = false
                for (i in 0 until sparse.size()) {
                    // Realtek Semiconductor Bluetooth SIG Company Identifier = 0x005D
                    if (sparse.keyAt(i) == 0x005D) {
                        found = true
                        break
                    }
                }
                found
            } ?: false

            val (confidence, reason) = NoiseHaloClassifier.classify(
                deviceName = advertisedName,
                advertisedServices = serviceUuids,
                hasManufacturerRealtek = hasRealtekVendorData,
            )

            discoveredMap[device.address] = DiscoveredBleDevice(
                address = device.address,
                name = advertisedName,
                rssi = result.rssi,
                confidence = confidence,
                matchReason = reason,
                advertisedServices = serviceUuids,
                lastSeenAt = System.currentTimeMillis(),
            )

            _state.update { it.copy(discoveredDevices = sortedDevices()) }
        }

        override fun onScanFailed(errorCode: Int) {
            _state.update {
                it.copy(
                    isScanning = false,
                    connectionState = ConnectionState.Error("BLE scan failed (code $errorCode)."),
                )
            }
        }
    }

    private fun sortedDevices(): List<DiscoveredBleDevice> =
        discoveredMap.values.sortedWith(
            compareBy<DiscoveredBleDevice> { it.confidence.ordinal }
                .thenByDescending { it.rssi == 0 }
                .thenByDescending { it.rssi },
        )

    @SuppressLint("MissingPermission")
    fun connect(address: String, fallbackName: String? = null) {
        refreshAdapterState()
        val adapter = bluetoothAdapter ?: return
        if (!adapter.isEnabled) {
            _state.update { it.copy(statusBannerMessage = "Enable Bluetooth before connecting.") }
            return
        }
        if (!BlePermissions.hasConnectPermission(context)) {
            _state.update { it.copy(statusBannerMessage = "Grant Nearby Devices permission to connect.") }
            return
        }

        stopScan()
        reconnectJob?.cancel()
        userInitiatedDisconnect = false
        reconnectAttempt = 0

        val device = runCatching { adapter.getRemoteDevice(address) }.getOrNull()
        if (device == null) {
            _state.update {
                it.copy(connectionState = ConnectionState.Error("Invalid Bluetooth device address."))
            }
            return
        }

        val resolvedName = discoveredMap[address]?.name
            ?: fallbackName
            ?: runCatching { device.name }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: "Smartwatch"
        val (confidence, _) = NoiseHaloClassifier.classify(resolvedName)

        lastDeviceAddress = address
        lastDeviceName = resolvedName
        lastDeviceConfidence = confidence

        closeGattInternal(resetState = false)
        _state.update {
            it.copy(
                connectionState = ConnectionState.Connecting(resolvedName, address),
                gattServices = emptyList(),
                capabilities = ProtocolCapabilityMatrix(),
                statusBannerMessage = null,
            )
        }

        activeGatt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            device.connectGatt(context, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
        } else {
            device.connectGatt(context, false, gattCallback)
        }

        connectTimeoutJob?.cancel()
        connectTimeoutJob = scope.launch {
            delay(CONNECT_TIMEOUT_MS)
            val stateNow = _state.value.connectionState
            if (stateNow is ConnectionState.Connecting || stateNow is ConnectionState.DiscoveringServices) {
                closeGattInternal(resetState = false)
                _state.update {
                    it.copy(
                        connectionState = ConnectionState.Error(
                            "Connection timed out. Ensure the watch is awake and nearby.",
                        ),
                    )
                }
                emitSyncEvent(address, "TIMEOUT", "Connection timed out after 15s", false)
            }
        }
    }

    fun disconnect() {
        userInitiatedDisconnect = true
        reconnectJob?.cancel()
        connectTimeoutJob?.cancel()
        closeGattInternal(resetState = true)
    }

    @SuppressLint("MissingPermission")
    private fun closeGattInternal(resetState: Boolean) {
        connectTimeoutJob?.cancel()
        pendingReadDeferred?.cancel()
        pendingWriteDeferred?.cancel()
        pendingDescriptorDeferred?.cancel()
        val gatt = activeGatt
        activeGatt = null
        if (gatt != null && BlePermissions.hasConnectPermission(context)) {
            runCatching { gatt.disconnect() }
            runCatching { gatt.close() }
        }
        if (resetState) {
            _state.update {
                it.copy(
                    connectionState = ConnectionState.Disconnected,
                    isSyncing = false,
                    gattServices = emptyList(),
                    capabilities = ProtocolCapabilityMatrix(),
                )
            }
        }
    }

    private fun scheduleReconnectIfAllowed() {
        if (userInitiatedDisconnect || !autoReconnectEnabled) return
        val address = lastDeviceAddress ?: return
        if (reconnectAttempt >= MAX_RECONNECT_ATTEMPTS) {
            _state.update {
                it.copy(
                    connectionState = ConnectionState.Error(
                        "Disconnected. Auto-reconnect paused after $MAX_RECONNECT_ATTEMPTS attempts.",
                    ),
                )
            }
            return
        }
        reconnectAttempt += 1
        val attempt = reconnectAttempt
        val delayMs = (2000L shl (attempt - 1)).coerceAtMost(16_000L)
        _state.update {
            it.copy(
                connectionState = ConnectionState.Reconnecting(lastDeviceName, address, attempt),
            )
        }
        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            delay(delayMs)
            if (!userInitiatedDisconnect && _state.value.isBluetoothEnabled) {
                connect(address, lastDeviceName)
            }
        }
    }

    private val gattCallback = object : BluetoothGattCallback() {
        @SuppressLint("MissingPermission")
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            val address = gatt.device.address
            if (status != BluetoothGatt.GATT_SUCCESS) {
                closeGattInternal(resetState = false)
                if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                    emitSyncEvent(address, "DISCONNECT", "GATT disconnected (status $status)", false)
                    scheduleReconnectIfAllowed()
                }
                return
            }

            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> {
                    reconnectAttempt = 0
                    _state.update {
                        it.copy(
                            connectionState = ConnectionState.DiscoveringServices(lastDeviceName, address),
                        )
                    }
                    if (BlePermissions.hasConnectPermission(context)) {
                        scope.launch {
                            delay(350) // Allow watch radio to settle before service discovery
                            runCatching { gatt.discoverServices() }
                        }
                    }
                }

                BluetoothProfile.STATE_DISCONNECTED -> {
                    closeGattInternal(resetState = false)
                    emitSyncEvent(address, "DISCONNECT", "Watch disconnected", true)
                    if (userInitiatedDisconnect) {
                        _state.update { it.copy(connectionState = ConnectionState.Disconnected) }
                    } else {
                        scheduleReconnectIfAllowed()
                    }
                }
            }
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            connectTimeoutJob?.cancel()
            val address = gatt.device.address
            if (status != BluetoothGatt.GATT_SUCCESS) {
                _state.update {
                    it.copy(
                        connectionState = ConnectionState.Error("Service discovery failed (status $status)."),
                    )
                }
                emitSyncEvent(address, "DISCOVERY", "Service discovery failed ($status)", false)
                return
            }

            val parsedServices = gatt.services.map { svc ->
                val chars = svc.characteristics.map { ch ->
                    val props = ch.properties
                    val labels = buildList {
                        if (props and BluetoothGattCharacteristic.PROPERTY_READ != 0) add("READ")
                        if (props and BluetoothGattCharacteristic.PROPERTY_WRITE != 0) add("WRITE")
                        if (props and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE != 0) add("WRITE_NR")
                        if (props and BluetoothGattCharacteristic.PROPERTY_NOTIFY != 0) add("NOTIFY")
                        if (props and BluetoothGattCharacteristic.PROPERTY_INDICATE != 0) add("INDICATE")
                    }
                    GattCharacteristicInfo(
                        serviceUuid = svc.uuid,
                        uuid = ch.uuid,
                        name = GattUuidRegistry.characteristicName(ch.uuid),
                        tier = GattUuidRegistry.classifyUuid(ch.uuid),
                        properties = labels,
                        isReadable = (props and BluetoothGattCharacteristic.PROPERTY_READ) != 0,
                        isWritable = (props and (
                            BluetoothGattCharacteristic.PROPERTY_WRITE or
                                BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE
                            )) != 0,
                        isNotifiable = (props and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0,
                        isIndicating = (props and BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0,
                    )
                }
                GattServiceInfo(
                    uuid = svc.uuid,
                    name = GattUuidRegistry.serviceName(svc.uuid),
                    tier = GattUuidRegistry.classifyUuid(svc.uuid),
                    characteristics = chars,
                )
            }

            val capabilities = evaluateCapabilities(parsedServices)
            _state.update {
                it.copy(
                    connectionState = ConnectionState.Connected(
                        deviceName = lastDeviceName,
                        address = address,
                        connectedAt = System.currentTimeMillis(),
                    ),
                    gattServices = parsedServices,
                    capabilities = capabilities,
                    deviceInfo = it.deviceInfo.copy(deviceName = lastDeviceName),
                )
            }

            emitSyncEvent(
                address,
                "CONNECTED",
                "Discovered ${parsedServices.size} GATT services (${capabilities.countStandard()} standard SIG)",
                true,
            )

            scope.launch {
                syncSupportedData()
            }
        }

        // API 33+ callback
        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
            status: Int,
        ) {
            handleCharacteristicRead(gatt, characteristic.service.uuid, characteristic.uuid, value, status)
        }

        // API 24-32 callback
        @Suppress("DEPRECATION")
        @Deprecated("Deprecated in API 33")
        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int,
        ) {
            handleCharacteristicRead(
                gatt,
                characteristic.service.uuid,
                characteristic.uuid,
                characteristic.value ?: ByteArray(0),
                status,
            )
        }

        // API 33+ callback
        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
        ) {
            handleCharacteristicChanged(gatt.device.address, characteristic.service.uuid, characteristic.uuid, value)
        }

        // API 24-32 callback
        @Suppress("DEPRECATION")
        @Deprecated("Deprecated in API 33")
        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
        ) {
            handleCharacteristicChanged(
                gatt.device.address,
                characteristic.service.uuid,
                characteristic.uuid,
                characteristic.value ?: ByteArray(0),
            )
        }

        override fun onCharacteristicWrite(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int,
        ) {
            pendingWriteDeferred?.complete(status == BluetoothGatt.GATT_SUCCESS)
        }

        override fun onDescriptorWrite(
            gatt: BluetoothGatt,
            descriptor: BluetoothGattDescriptor,
            status: Int,
        ) {
            pendingDescriptorDeferred?.complete(status == BluetoothGatt.GATT_SUCCESS)
        }
    }

    private fun handleCharacteristicRead(
        gatt: BluetoothGatt,
        serviceUuid: UUID,
        charUuid: UUID,
        bytes: ByteArray,
        status: Int,
    ) {
        if (pendingReadCharUuid == charUuid) {
            pendingReadDeferred?.complete(if (status == BluetoothGatt.GATT_SUCCESS) bytes else null)
        }
        if (status == BluetoothGatt.GATT_SUCCESS) {
            applyCharacteristicValue(gatt.device.address, serviceUuid, charUuid, bytes, persistTelemetry = true)
        }
    }

    private fun handleCharacteristicChanged(
        address: String,
        serviceUuid: UUID,
        charUuid: UUID,
        bytes: ByteArray,
    ) {
        applyCharacteristicValue(address, serviceUuid, charUuid, bytes, persistTelemetry = true)
    }

    private fun applyCharacteristicValue(
        address: String,
        serviceUuid: UUID,
        charUuid: UUID,
        bytes: ByteArray,
        persistTelemetry: Boolean,
    ) {
        val now = System.currentTimeMillis()
        val hex = BlePayloadParsers.toHexString(bytes)
        val decoded = BlePayloadParsers.decodeKnownCharacteristic(charUuid, bytes)

        _state.update { snapshot ->
            val updatedServices = snapshot.gattServices.map { svc ->
                if (svc.uuid != serviceUuid) svc else svc.copy(
                    characteristics = svc.characteristics.map { ch ->
                        if (ch.uuid != charUuid) ch else ch.copy(
                            lastRawHex = hex,
                            lastDecodedValue = decoded,
                            lastUpdatedAt = now,
                        )
                    },
                )
            }

            var info = snapshot.deviceInfo
            when (charUuid) {
                GattUuidRegistry.CHAR_DEVICE_NAME ->
                    BlePayloadParsers.parseUtf8String(bytes)?.let { info = info.copy(deviceName = it) }
                GattUuidRegistry.CHAR_MANUFACTURER_NAME ->
                    BlePayloadParsers.parseUtf8String(bytes)?.let { info = info.copy(manufacturer = it) }
                GattUuidRegistry.CHAR_MODEL_NUMBER ->
                    BlePayloadParsers.parseUtf8String(bytes)?.let { info = info.copy(modelNumber = it) }
                GattUuidRegistry.CHAR_SERIAL_NUMBER ->
                    BlePayloadParsers.parseUtf8String(bytes)?.let { info = info.copy(serialNumber = it) }
                GattUuidRegistry.CHAR_FIRMWARE_REV ->
                    BlePayloadParsers.parseUtf8String(bytes)?.let { info = info.copy(firmwareRevision = it) }
                GattUuidRegistry.CHAR_HARDWARE_REV ->
                    BlePayloadParsers.parseUtf8String(bytes)?.let { info = info.copy(hardwareRevision = it) }
                GattUuidRegistry.CHAR_SOFTWARE_REV ->
                    BlePayloadParsers.parseUtf8String(bytes)?.let { info = info.copy(softwareRevision = it) }
                GattUuidRegistry.CHAR_BATTERY_LEVEL ->
                    BlePayloadParsers.parseBatteryLevel(bytes)?.let { level ->
                        info = info.copy(batteryLevel = level, batteryUpdatedAt = now)
                        if (persistTelemetry) {
                            scope.launch {
                                _events.emit(
                                    BleEvent.TelemetryReceived(
                                        deviceAddress = address,
                                        metricType = "BATTERY",
                                        value = level.toDouble(),
                                        unit = "%",
                                        sourceCharacteristic = charUuid.toString(),
                                        timestamp = now,
                                    ),
                                )
                            }
                        }
                    }
                GattUuidRegistry.CHAR_HEART_RATE_MEASUREMENT ->
                    BlePayloadParsers.parseHeartRateMeasurement(bytes)?.let { hr ->
                        info = info.copy(
                            latestHeartRateBpm = hr.bpm,
                            heartRateContactDetected = hr.sensorContactDetected,
                            heartRateUpdatedAt = now,
                        )
                        if (persistTelemetry) {
                            scope.launch {
                                _events.emit(
                                    BleEvent.TelemetryReceived(
                                        deviceAddress = address,
                                        metricType = "HEART_RATE",
                                        value = hr.bpm.toDouble(),
                                        unit = "bpm",
                                        sourceCharacteristic = charUuid.toString(),
                                        timestamp = now,
                                    ),
                                )
                            }
                        }
                    }
                GattUuidRegistry.CHAR_PLX_SPOT_CHECK,
                GattUuidRegistry.CHAR_PLX_CONTINUOUS,
                -> BlePayloadParsers.parsePulseOximeter(bytes)?.let { plx ->
                    info = info.copy(latestSpO2Percent = plx.spO2Percent, spO2UpdatedAt = now)
                    if (persistTelemetry) {
                        scope.launch {
                            _events.emit(
                                BleEvent.TelemetryReceived(
                                    deviceAddress = address,
                                    metricType = "SPO2",
                                    value = plx.spO2Percent.toDouble(),
                                    unit = "%",
                                    sourceCharacteristic = charUuid.toString(),
                                    timestamp = now,
                                ),
                            )
                        }
                    }
                }
            }

            snapshot.copy(gattServices = updatedServices, deviceInfo = info)
        }
    }

    /**
     * Reads all standard Bluetooth SIG characteristics exposed by the connected watch
     * and subscribes to Battery / Heart Rate / SpO2 notifications if supported.
     * Never writes to unverified vendor characteristics.
     */
    fun syncSupportedData() {
        val gatt = activeGatt ?: return
        val address = gatt.device.address
        if (_state.value.isSyncing) return // Prevent duplicate concurrent syncs

        scope.launch {
            _state.update { it.copy(isSyncing = true) }
            val readableTargets = listOf(
                GattUuidRegistry.SERVICE_GENERIC_ACCESS to GattUuidRegistry.CHAR_DEVICE_NAME,
                GattUuidRegistry.SERVICE_BATTERY to GattUuidRegistry.CHAR_BATTERY_LEVEL,
                GattUuidRegistry.SERVICE_DEVICE_INFO to GattUuidRegistry.CHAR_MANUFACTURER_NAME,
                GattUuidRegistry.SERVICE_DEVICE_INFO to GattUuidRegistry.CHAR_MODEL_NUMBER,
                GattUuidRegistry.SERVICE_DEVICE_INFO to GattUuidRegistry.CHAR_SERIAL_NUMBER,
                GattUuidRegistry.SERVICE_DEVICE_INFO to GattUuidRegistry.CHAR_FIRMWARE_REV,
                GattUuidRegistry.SERVICE_DEVICE_INFO to GattUuidRegistry.CHAR_HARDWARE_REV,
                GattUuidRegistry.SERVICE_DEVICE_INFO to GattUuidRegistry.CHAR_SOFTWARE_REV,
                GattUuidRegistry.SERVICE_CURRENT_TIME to GattUuidRegistry.CHAR_CURRENT_TIME,
            )

            var readCount = 0
            readableTargets.forEach { (svc, ch) ->
                val result = readCharacteristicSuspend(svc, ch)
                if (result != null) readCount += 1
            }

            val notifyTargets = listOf(
                GattUuidRegistry.SERVICE_BATTERY to GattUuidRegistry.CHAR_BATTERY_LEVEL,
                GattUuidRegistry.SERVICE_HEART_RATE to GattUuidRegistry.CHAR_HEART_RATE_MEASUREMENT,
                GattUuidRegistry.SERVICE_PULSE_OXIMETER to GattUuidRegistry.CHAR_PLX_CONTINUOUS,
                GattUuidRegistry.SERVICE_PULSE_OXIMETER to GattUuidRegistry.CHAR_PLX_SPOT_CHECK,
            )

            var notifyCount = 0
            notifyTargets.forEach { (svc, ch) ->
                if (setCharacteristicNotificationSuspend(svc, ch, enable = true)) {
                    notifyCount += 1
                }
            }

            val syncTime = System.currentTimeMillis()
            val snapshot = _state.value
            _state.update { it.copy(isSyncing = false, lastSyncTimestamp = syncTime) }

            _events.emit(
                BleEvent.DeviceConnected(
                    address = address,
                    name = snapshot.deviceInfo.deviceName ?: lastDeviceName,
                    confidence = lastDeviceConfidence,
                    info = snapshot.deviceInfo,
                    hasVendorService = snapshot.capabilities.hasReportedHaloVendorService,
                ),
            )
            emitSyncEvent(
                address,
                "SYNC",
                "Read $readCount standard values; subscribed to $notifyCount streams",
                true,
            )
        }
    }

    /**
     * Writes standard Bluetooth SIG Current Time (0x1805 / 0x2A2B) ONLY if the watch exposes it
     * as writable. Returns false with a clear message if unsupported.
     */
    fun syncCurrentTimeToWatch(onResult: (Boolean, String) -> Unit) {
        val capabilities = _state.value.capabilities
        if (_state.value.connectionState !is ConnectionState.Connected) {
            onResult(false, "Connect to a watch first.")
            return
        }
        if (!capabilities.hasCurrentTimeServiceWritable) {
            onResult(
                false,
                "This watch does not expose a writable standard Current Time Service (0x1805).",
            )
            return
        }
        val payload = BlePayloadParsers.encodeCurrentTime()
        scope.launch {
            val ok = writeCharacteristicSuspend(
                serviceUuid = GattUuidRegistry.SERVICE_CURRENT_TIME,
                charUuid = GattUuidRegistry.CHAR_CURRENT_TIME,
                value = payload,
            )
            val address = lastDeviceAddress.orEmpty()
            if (ok) {
                emitSyncEvent(address, "TIME_SYNC", "Synced phone time via standard CTS 0x1805", true)
                onResult(true, "Watch time synchronized via standard Current Time Service.")
            } else {
                emitSyncEvent(address, "TIME_SYNC", "Watch rejected Current Time write", false)
                onResult(false, "Watch rejected the Current Time write request.")
            }
        }
    }

    fun readCharacteristic(serviceUuid: UUID, charUuid: UUID) {
        scope.launch {
            readCharacteristicSuspend(serviceUuid, charUuid)
        }
    }

    fun toggleNotify(serviceUuid: UUID, charUuid: UUID, currentlySubscribed: Boolean) {
        scope.launch {
            setCharacteristicNotificationSuspend(serviceUuid, charUuid, enable = !currentlySubscribed)
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun readCharacteristicSuspend(serviceUuid: UUID, charUuid: UUID): ByteArray? =
        gattOpMutex.withLock {
            val gatt = activeGatt ?: return@withLock null
            if (!BlePermissions.hasConnectPermission(context)) return@withLock null
            val characteristic = gatt.getService(serviceUuid)?.getCharacteristic(charUuid)
                ?: return@withLock null
            if (characteristic.properties and BluetoothGattCharacteristic.PROPERTY_READ == 0) {
                return@withLock null
            }
            val deferred = CompletableDeferred<ByteArray?>()
            pendingReadCharUuid = charUuid
            pendingReadDeferred = deferred
            val initiated = runCatching { gatt.readCharacteristic(characteristic) }.getOrDefault(false)
            if (!initiated) {
                pendingReadDeferred = null
                return@withLock null
            }
            val result = withTimeoutOrNull(OPERATION_TIMEOUT_MS) { deferred.await() }
            pendingReadDeferred = null
            pendingReadCharUuid = null
            result
        }

    @SuppressLint("MissingPermission")
    private suspend fun writeCharacteristicSuspend(
        serviceUuid: UUID,
        charUuid: UUID,
        value: ByteArray,
    ): Boolean = gattOpMutex.withLock {
        val gatt = activeGatt ?: return@withLock false
        if (!BlePermissions.hasConnectPermission(context)) return@withLock false
        val characteristic = gatt.getService(serviceUuid)?.getCharacteristic(charUuid)
            ?: return@withLock false
        val deferred = CompletableDeferred<Boolean>()
        pendingWriteDeferred = deferred
        val initiated = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            gatt.writeCharacteristic(
                characteristic,
                value,
                BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT,
            ) == BluetoothStatusCodes.SUCCESS
        } else {
            @Suppress("DEPRECATION")
            characteristic.value = value
            @Suppress("DEPRECATION")
            characteristic.writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
            @Suppress("DEPRECATION")
            gatt.writeCharacteristic(characteristic)
        }
        if (!initiated) {
            pendingWriteDeferred = null
            return@withLock false
        }
        val result = withTimeoutOrNull(OPERATION_TIMEOUT_MS) { deferred.await() } ?: false
        pendingWriteDeferred = null
        result
    }

    @SuppressLint("MissingPermission")
    private suspend fun setCharacteristicNotificationSuspend(
        serviceUuid: UUID,
        charUuid: UUID,
        enable: Boolean,
    ): Boolean = gattOpMutex.withLock {
        val gatt = activeGatt ?: return@withLock false
        if (!BlePermissions.hasConnectPermission(context)) return@withLock false
        val characteristic = gatt.getService(serviceUuid)?.getCharacteristic(charUuid)
            ?: return@withLock false
        val props = characteristic.properties
        val isNotify = (props and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0
        val isIndicate = (props and BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0
        if (!isNotify && !isIndicate) return@withLock false

        runCatching { gatt.setCharacteristicNotification(characteristic, enable) }
        val descriptor = characteristic.getDescriptor(GattUuidRegistry.CCCD_DESCRIPTOR)
            ?: return@withLock false

        val descriptorValue = when {
            !enable -> BluetoothGattDescriptor.DISABLE_NOTIFICATION_VALUE
            isIndicate -> BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
            else -> BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
        }

        val deferred = CompletableDeferred<Boolean>()
        pendingDescriptorDeferred = deferred
        val initiated = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            gatt.writeDescriptor(descriptor, descriptorValue) == BluetoothStatusCodes.SUCCESS
        } else {
            @Suppress("DEPRECATION")
            descriptor.value = descriptorValue
            @Suppress("DEPRECATION")
            gatt.writeDescriptor(descriptor)
        }
        if (!initiated) {
            pendingDescriptorDeferred = null
            return@withLock false
        }
        val ok = withTimeoutOrNull(OPERATION_TIMEOUT_MS) { deferred.await() } ?: false
        pendingDescriptorDeferred = null
        if (ok) {
            _state.update { snapshot ->
                snapshot.copy(
                    gattServices = snapshot.gattServices.map { svc ->
                        if (svc.uuid != serviceUuid) svc else svc.copy(
                            characteristics = svc.characteristics.map { ch ->
                                if (ch.uuid != charUuid) ch else ch.copy(isSubscribed = enable)
                            },
                        )
                    },
                )
            }
        }
        ok
    }

    private fun evaluateCapabilities(services: List<GattServiceInfo>): ProtocolCapabilityMatrix {
        val svcMap = services.associateBy { it.uuid }
        val ctsChar = svcMap[GattUuidRegistry.SERVICE_CURRENT_TIME]
            ?.characteristics
            ?.firstOrNull { it.uuid == GattUuidRegistry.CHAR_CURRENT_TIME }

        return ProtocolCapabilityMatrix(
            hasBatteryService = svcMap.containsKey(GattUuidRegistry.SERVICE_BATTERY),
            hasDeviceInfoService = svcMap.containsKey(GattUuidRegistry.SERVICE_DEVICE_INFO),
            hasHeartRateService = svcMap.containsKey(GattUuidRegistry.SERVICE_HEART_RATE),
            hasPulseOximeterService = svcMap.containsKey(GattUuidRegistry.SERVICE_PULSE_OXIMETER),
            hasCurrentTimeServiceWritable = ctsChar?.isWritable == true,
            hasImmediateAlertService = svcMap.containsKey(GattUuidRegistry.SERVICE_IMMEDIATE_ALERT),
            hasReportedHaloVendorService = svcMap.containsKey(GattUuidRegistry.SERVICE_HALO_REPORTED_VENDOR),
            // Kept strictly false until NoiseFit Halo proprietary binary transfer & sync opcodes
            // are verified against live watch firmware / HCI captures.
            hasVerifiedWatchFaceTransfer = false,
            hasVerifiedStepsProtocol = false,
            hasVerifiedSleepProtocol = false,
        )
    }

    private fun ProtocolCapabilityMatrix.countStandard(): Int = listOf(
        hasBatteryService,
        hasDeviceInfoService,
        hasHeartRateService,
        hasPulseOximeterService,
        hasCurrentTimeServiceWritable,
        hasImmediateAlertService,
    ).count { it }

    fun buildGattReportText(): String {
        val snapshot = _state.value
        return buildString {
            appendLine("=== Halo Companion GATT Protocol Report ===")
            appendLine("Device: ${snapshot.deviceInfo.deviceName ?: "Not connected"}")
            appendLine("Address: ${(snapshot.connectionState as? ConnectionState.Connected)?.address ?: "N/A"}")
            appendLine("Manufacturer: ${snapshot.deviceInfo.manufacturer ?: "Not exposed"}")
            appendLine("Model: ${snapshot.deviceInfo.modelNumber ?: "Not exposed"}")
            appendLine("Firmware: ${snapshot.deviceInfo.firmwareRevision ?: "Not exposed"}")
            appendLine("Hardware: ${snapshot.deviceInfo.hardwareRevision ?: "Not exposed"}")
            appendLine("Battery: ${snapshot.deviceInfo.batteryLevel?.let { "$it%" } ?: "Not exposed"}")
            appendLine("Services discovered: ${snapshot.gattServices.size}")
            appendLine()
            snapshot.gattServices.forEach { svc ->
                appendLine("[${svc.tier.name}] ${svc.name} (${svc.uuid})")
                svc.characteristics.forEach { ch ->
                    appendLine("  - ${ch.name} (${ch.uuid}) props=${ch.properties.joinToString(",")}")
                    ch.lastDecodedValue?.let { appendLine("    Decoded: $it") }
                    ch.lastRawHex?.let { appendLine("    Raw Hex: $it") }
                }
            }
            if (snapshot.gattServices.isEmpty()) {
                appendLine("(No GATT services discovered yet. Connect to your NoiseFit Halo first.)")
            }
        }
    }

    private fun emitSyncEvent(address: String, type: String, summary: String, success: Boolean) {
        scope.launch {
            _events.emit(
                BleEvent.SyncEvent(
                    deviceAddress = address,
                    eventType = type,
                    summary = summary,
                    isSuccess = success,
                ),
            )
        }
    }

    companion object {
        private const val SCAN_TIMEOUT_MS = 15_000L
        private const val CONNECT_TIMEOUT_MS = 15_000L
        private const val OPERATION_TIMEOUT_MS = 5_000L
        private const val MAX_RECONNECT_ATTEMPTS = 4
    }
}
