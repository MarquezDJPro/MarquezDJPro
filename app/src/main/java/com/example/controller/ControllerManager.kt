package com.example.controller

import android.app.PendingIntent
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbEndpoint
import android.hardware.usb.UsbInterface
import android.hardware.usb.UsbManager
import android.os.Build
import android.os.ParcelUuid
import com.example.model.ControllerDeviceInfo
import com.example.model.ControllerTransport
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Dual-path DJ controller manager:
 * - USB OTG Host path (android.hardware.usb) works on ALL supported versions (API 21+).
 * - Android MIDI + Bluetooth LE MIDI path (android.media.midi) active on API 23+.
 * On API 21-22, runs USB Host only and surfaces a plain-language Bluetooth MIDI notice.
 */
class ControllerManager(
    private val context: Context,
    private val scope: CoroutineScope,
    private val mappingEngine: MidiMappingEngine
) {
    companion object {
        private const val ACTION_USB_PERMISSION = "com.aistudio.vdjmobile.kxqrvz.USB_PERMISSION"
        private const val USB_SUBCLASS_MIDI_STREAMING = 3
        private val BLE_MIDI_SERVICE_UUID: UUID = UUID.fromString("03B80E5A-EDE8-4B33-A751-6CE34EC4C700")
    }

    val isBluetoothMidiSupported: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.M

    val apiCompatibilityNotice: String? = if (!isBluetoothMidiSupported) {
        "Bluetooth MIDI requires Android 6.0 (API 23) or higher. USB OTG MIDI controller mode is active."
    } else {
        null
    }

    private val usbManager: UsbManager? =
        context.getSystemService(Context.USB_SERVICE) as? UsbManager

    private val _usbDevices = MutableStateFlow<List<ControllerDeviceInfo>>(emptyList())
    private val _api23MidiDevices = MutableStateFlow<List<ControllerDeviceInfo>>(emptyList())
    private val _allControllers = MutableStateFlow<List<ControllerDeviceInfo>>(emptyList())
    val allControllers: StateFlow<List<ControllerDeviceInfo>> = _allControllers.asStateFlow()

    private val _bleScanResults = MutableStateFlow<List<BluetoothDevice>>(emptyList())
    val bleScanResults: StateFlow<List<BluetoothDevice>> = _bleScanResults.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val usbConnections = ConcurrentHashMap<String, UsbDeviceConnection>()
    private val usbReaderJobs = ConcurrentHashMap<String, Job>()

    private var api23Helper: Api23MidiHelper? = null
    private var bleScanJob: Job? = null
    private var bleCallback: ScanCallback? = null
    private var receiverRegistered = false

    private val usbReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            when (intent.action) {
                UsbManager.ACTION_USB_DEVICE_ATTACHED -> {
                    val device = getUsbDeviceExtra(intent)
                    refreshUsbDevices()
                    if (device != null && isPotentialDjOrMidiDevice(device)) {
                        requestUsbPermissionOrOpen(device)
                    }
                }
                UsbManager.ACTION_USB_DEVICE_DETACHED -> {
                    val device = getUsbDeviceExtra(intent)
                    device?.let { closeUsbDevice(it.deviceName) }
                    refreshUsbDevices()
                }
                ACTION_USB_PERMISSION -> {
                    val device = getUsbDeviceExtra(intent)
                    val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)
                    if (device != null && granted) {
                        openUsbMidiDevice(device)
                        _statusMessage.value = "USB controller ready: ${displayName(device)}"
                    } else if (device != null) {
                        _statusMessage.value = "USB permission denied for ${displayName(device)}. Tap Grant USB Access to retry."
                    }
                    refreshUsbDevices()
                }
            }
        }
    }

    fun start() {
        if (!receiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
                addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
                addAction(ACTION_USB_PERMISSION)
            }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    context.registerReceiver(usbReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
                } else {
                    @Suppress("UnspecifiedRegisterReceiverFlag")
                    context.registerReceiver(usbReceiver, filter)
                }
                receiverRegistered = true
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            runCatching {
                api23Helper = Api23MidiHelper(
                    context = context,
                    onDevicesChanged = { devices ->
                        _api23MidiDevices.value = devices
                        mergeControllerLists()
                    },
                    onMidiMessages = { messages ->
                        messages.forEach { mappingEngine.processMidiMessage(it) }
                    }
                ).also { it.start() }
            }
        }

        runCatching { refreshUsbDevices() }
    }

    fun refreshUsbDevices() {
        val mgr = usbManager ?: return
        val devices = mgr.deviceList.values.filter { isPotentialDjOrMidiDevice(it) }
        val list = devices.map { device ->
            val hasPerm = mgr.hasPermission(device)
            if (hasPerm && !usbReaderJobs.containsKey(device.deviceName)) {
                openUsbMidiDevice(device)
            }
            ControllerDeviceInfo(
                id = "usb_${device.deviceName}",
                name = displayName(device),
                vendorId = device.vendorId,
                productId = device.productId,
                transport = ControllerTransport.USB_OTG,
                isConnected = hasPerm && usbConnections.containsKey(device.deviceName),
                hasPermission = hasPerm
            )
        }
        _usbDevices.value = list
        mergeControllerLists()
    }

    fun requestUsbPermissionForAll() {
        val mgr = usbManager ?: return
        val pending = mgr.deviceList.values.firstOrNull { isPotentialDjOrMidiDevice(it) && !mgr.hasPermission(it) }
        if (pending != null) {
            requestUsbPermissionOrOpen(pending)
        } else {
            refreshUsbDevices()
        }
    }

    private fun requestUsbPermissionOrOpen(device: UsbDevice) {
        val mgr = usbManager ?: return
        if (mgr.hasPermission(device)) {
            openUsbMidiDevice(device)
            return
        }
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val explicitIntent = Intent(ACTION_USB_PERMISSION).setPackage(context.packageName)
        runCatching {
            val pi = PendingIntent.getBroadcast(context, device.deviceId, explicitIntent, flags)
            mgr.requestPermission(device, pi)
        }
    }

    private fun openUsbMidiDevice(device: UsbDevice) {
        val mgr = usbManager ?: return
        if (usbConnections.containsKey(device.deviceName)) return
        val midiPair = findMidiInEndpoint(device) ?: return
        val conn = mgr.openDevice(device) ?: return
        if (!conn.claimInterface(midiPair.first, true)) {
            conn.close()
            return
        }

        usbConnections[device.deviceName] = conn
        val endpoint = midiPair.second
        val job = scope.launch(Dispatchers.IO) {
            val buffer = ByteArray(endpoint.maxPacketSize.coerceAtLeast(64))
            while (isActive) {
                val bytesRead = conn.bulkTransfer(endpoint, buffer, buffer.size, 250)
                if (bytesRead > 0) {
                    val parsed = UsbMidiPacketParser.parseUsbMidiPackets(buffer, bytesRead)
                    parsed.forEach { mappingEngine.processMidiMessage(it) }
                }
            }
        }
        usbReaderJobs[device.deviceName] = job
        refreshUsbDevices()
    }

    private fun findMidiInEndpoint(device: UsbDevice): Pair<UsbInterface, UsbEndpoint>? {
        for (i in 0 until device.interfaceCount) {
            val intf = device.getInterface(i)
            val isMidiInterface = intf.interfaceClass == UsbConstants.USB_CLASS_AUDIO &&
                intf.interfaceSubclass == USB_SUBCLASS_MIDI_STREAMING
            val isVendorSpecific = intf.interfaceClass == UsbConstants.USB_CLASS_VENDOR_SPEC
            if (isMidiInterface || isVendorSpecific) {
                for (e in 0 until intf.endpointCount) {
                    val ep = intf.getEndpoint(e)
                    if (ep.direction == UsbConstants.USB_DIR_IN &&
                        (ep.type == UsbConstants.USB_ENDPOINT_XFER_BULK ||
                            ep.type == UsbConstants.USB_ENDPOINT_XFER_INT)
                    ) {
                        return intf to ep
                    }
                }
            }
        }
        return null
    }

    private fun closeUsbDevice(deviceName: String) {
        usbReaderJobs.remove(deviceName)?.cancel()
        usbConnections.remove(deviceName)?.close()
    }

    fun startBleMidiScan() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            _statusMessage.value = apiCompatibilityNotice
            return
        }
        val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter: BluetoothAdapter? = btManager?.adapter
        if (adapter == null || !adapter.isEnabled) {
            _statusMessage.value = "Bluetooth is turned off. Enable Bluetooth to scan for wireless MIDI controllers."
            return
        }
        val scanner = adapter.bluetoothLeScanner ?: run {
            _statusMessage.value = "Bluetooth LE scanning is unavailable on this device."
            return
        }

        _bleScanResults.value = emptyList()
        bleScanJob?.cancel()

        val filter = ScanFilter.Builder()
            .setServiceUuid(ParcelUuid(BLE_MIDI_SERVICE_UUID))
            .build()
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        val cb = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val dev = result.device ?: return
                val current = _bleScanResults.value
                if (current.none { it.address == dev.address }) {
                    _bleScanResults.value = current + dev
                }
            }

            override fun onScanFailed(errorCode: Int) {
                _statusMessage.value = "Bluetooth MIDI scan failed (code $errorCode)."
            }
        }
        bleCallback = cb

        try {
            scanner.startScan(listOf(filter), settings, cb)
            _statusMessage.value = "Scanning for Bluetooth LE MIDI controllers…"
            bleScanJob = scope.launch {
                delay(10_000L)
                stopBleMidiScan()
            }
        } catch (se: SecurityException) {
            _statusMessage.value = "Grant Bluetooth permission to scan for wireless MIDI controllers."
        }
    }

    fun stopBleMidiScan() {
        bleScanJob?.cancel()
        val cb = bleCallback ?: return
        val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        runCatching { btManager?.adapter?.bluetoothLeScanner?.stopScan(cb) }
        bleCallback = null
    }

    fun connectBleMidiDevice(device: BluetoothDevice) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            stopBleMidiScan()
            api23Helper?.connectBluetoothDevice(device) { status ->
                _statusMessage.value = status
            }
        }
    }

    private fun mergeControllerLists() {
        val combined = LinkedHashMap<String, ControllerDeviceInfo>()
        _api23MidiDevices.value.forEach { combined[it.name + it.transport.name] = it }
        _usbDevices.value.forEach { dev ->
            val key = dev.name + ControllerTransport.ANDROID_MIDI_USB.name
            if (!combined.containsKey(key)) {
                combined[dev.id] = dev
            }
        }
        _allControllers.value = combined.values.toList()
    }

    private fun isPotentialDjOrMidiDevice(device: UsbDevice): Boolean {
        for (i in 0 until device.interfaceCount) {
            val intf = device.getInterface(i)
            if (intf.interfaceClass == UsbConstants.USB_CLASS_AUDIO &&
                intf.interfaceSubclass == USB_SUBCLASS_MIDI_STREAMING
            ) {
                return true
            }
        }
        // Known DJ controller vendor IDs
        return device.vendorId in setOf(11160, 2117, 5506, 6353, 6092, 1768, 1410)
    }

    private fun displayName(device: UsbDevice): String {
        return device.productName?.takeIf { it.isNotBlank() }
            ?: "USB DJ Controller (${String.format("%04X:%04X", device.vendorId, device.productId)})"
    }

    @Suppress("DEPRECATION")
    private fun getUsbDeviceExtra(intent: Intent): UsbDevice? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(UsbManager.EXTRA_DEVICE, UsbDevice::class.java)
        } else {
            intent.getParcelableExtra(UsbManager.EXTRA_DEVICE)
        }
    }

    fun stop() {
        stopBleMidiScan()
        api23Helper?.stop()
        usbReaderJobs.values.forEach { it.cancel() }
        usbConnections.values.forEach { runCatching { it.close() } }
        usbReaderJobs.clear()
        usbConnections.clear()
        if (receiverRegistered) {
            runCatching { context.unregisterReceiver(usbReceiver) }
            receiverRegistered = false
        }
    }
}
