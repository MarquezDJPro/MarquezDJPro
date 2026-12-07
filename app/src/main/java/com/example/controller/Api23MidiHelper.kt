package com.example.controller

import android.bluetooth.BluetoothDevice
import android.content.Context
import android.media.midi.MidiDevice
import android.media.midi.MidiDeviceInfo
import android.media.midi.MidiManager
import android.media.midi.MidiOutputPort
import android.media.midi.MidiReceiver
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.annotation.RequiresApi
import com.example.model.ControllerDeviceInfo
import com.example.model.ControllerTransport
import java.util.concurrent.ConcurrentHashMap

/**
 * Android MIDI (android.media.midi) implementation for API 23+ (Android 6.0+),
 * supporting both class-compliant USB MIDI and Bluetooth LE MIDI devices.
 * Isolated in a @RequiresApi(23) class so API 21-22 devices never trigger VerifyError.
 */
@RequiresApi(Build.VERSION_CODES.M)
class Api23MidiHelper(
    private val context: Context,
    private val onDevicesChanged: (List<ControllerDeviceInfo>) -> Unit,
    private val onMidiMessages: (List<ParsedMidiMessage>) -> Unit
) {
    private val midiManager: MidiManager? =
        context.getSystemService(Context.MIDI_SERVICE) as? MidiManager

    private val mainHandler = Handler(Looper.getMainLooper())
    private val openDevices = ConcurrentHashMap<Int, MidiDevice>()
    private val openOutputPorts = ConcurrentHashMap<Int, MidiOutputPort>()
    private val activeDevices = ConcurrentHashMap<Int, ControllerDeviceInfo>()

    private val deviceCallback = object : MidiManager.DeviceCallback() {
        override fun onDeviceAdded(device: MidiDeviceInfo) {
            connectMidiDevice(device)
        }

        override fun onDeviceRemoved(device: MidiDeviceInfo) {
            closeMidiDevice(device.id)
        }
    }

    fun start() {
        val mgr = midiManager ?: return
        runCatching {
            @Suppress("DEPRECATION")
            mgr.registerDeviceCallback(deviceCallback, mainHandler)
            @Suppress("DEPRECATION")
            mgr.devices.forEach { info ->
                connectMidiDevice(info)
            }
        }
    }

    fun connectBluetoothDevice(btDevice: BluetoothDevice, onStatus: (String) -> Unit) {
        val mgr = midiManager ?: run {
            onStatus("Android MIDI service is unavailable on this device.")
            return
        }
        try {
            mgr.openBluetoothDevice(btDevice, { openedDevice ->
                if (openedDevice == null) {
                    onStatus("Could not open Bluetooth MIDI device ${btDevice.name ?: btDevice.address}.")
                } else {
                    val info = openedDevice.info
                    attachOpenedDevice(info, openedDevice, isBluetooth = true)
                    onStatus("Connected Bluetooth MIDI: ${btDevice.name ?: btDevice.address}")
                }
            }, mainHandler)
        } catch (se: SecurityException) {
            onStatus("Bluetooth permission required to connect MIDI controller.")
        } catch (e: Exception) {
            onStatus("Could not connect Bluetooth MIDI: ${e.localizedMessage ?: "Device error"}")
        }
    }

    private fun connectMidiDevice(info: MidiDeviceInfo) {
        if (info.outputPortCount == 0) return // No MIDI Out from controller -> nothing to read
        val mgr = midiManager ?: return
        runCatching {
            mgr.openDevice(info, { openedDevice ->
                if (openedDevice != null) {
                    attachOpenedDevice(
                        info = info,
                        device = openedDevice,
                        isBluetooth = info.type == MidiDeviceInfo.TYPE_BLUETOOTH
                    )
                }
            }, mainHandler)
        }
    }

    private fun attachOpenedDevice(info: MidiDeviceInfo, device: MidiDevice, isBluetooth: Boolean) {
        openDevices[info.id] = device
        val outPort = runCatching { device.openOutputPort(0) }.getOrNull()
        if (outPort != null) {
            openOutputPorts[info.id] = outPort
            runCatching {
                outPort.connect(object : MidiReceiver() {
                    override fun onSend(msg: ByteArray, offset: Int, count: Int, timestamp: Long) {
                        val parsed = UsbMidiPacketParser.parseMidiStream(msg, offset, count)
                        if (parsed.isNotEmpty()) {
                            onMidiMessages(parsed)
                        }
                    }
                })
            }
        }

        val props = info.properties
        val product = props.getString(MidiDeviceInfo.PROPERTY_PRODUCT)
            ?: props.getString(MidiDeviceInfo.PROPERTY_NAME)
            ?: "MIDI Controller #${info.id}"

        activeDevices[info.id] = ControllerDeviceInfo(
            id = "midi_${info.id}",
            name = product,
            vendorId = 0,
            productId = info.id,
            transport = if (isBluetooth) ControllerTransport.ANDROID_MIDI_BLE else ControllerTransport.ANDROID_MIDI_USB,
            isConnected = true,
            hasPermission = true
        )
        notifyChanged()
    }

    private fun closeMidiDevice(deviceId: Int) {
        runCatching { openOutputPorts.remove(deviceId)?.close() }
        runCatching { openDevices.remove(deviceId)?.close() }
        activeDevices.remove(deviceId)
        notifyChanged()
    }

    private fun notifyChanged() {
        onDevicesChanged(activeDevices.values.toList())
    }

    fun stop() {
        val mgr = midiManager ?: return
        runCatching { mgr.unregisterDeviceCallback(deviceCallback) }
        openOutputPorts.values.forEach { runCatching { it.close() } }
        openDevices.values.forEach { runCatching { it.close() } }
        openOutputPorts.clear()
        openDevices.clear()
        activeDevices.clear()
    }
}
