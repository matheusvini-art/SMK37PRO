package com.smk37.companion.midi

import android.content.Context
import android.media.midi.MidiDevice
import android.media.midi.MidiDeviceInfo
import android.media.midi.MidiInputPort
import android.media.midi.MidiOutputPort
import android.media.midi.MidiManager
import android.media.midi.MidiReceiver
import android.os.Build
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class MidiDeviceUi(
    val id: Int,
    val name: String,
    val transportType: String,
    val hasInputPort: Boolean,
    val hasOutputPort: Boolean
)

sealed interface MidiEvent {
    data class NoteOn(val channel: Int, val note: Int, val velocity: Int) : MidiEvent
    data class NoteOff(val channel: Int, val note: Int, val velocity: Int) : MidiEvent
    data class ControlChange(val channel: Int, val controller: Int, val value: Int) : MidiEvent
    data class ChannelAftertouch(val channel: Int, val pressure: Int) : MidiEvent
    data class PolyAftertouch(val channel: Int, val note: Int, val pressure: Int) : MidiEvent
    data class PitchBend(val channel: Int, val value: Int) : MidiEvent
}

class MidiController(
    private val context: Context,
    private val onMidiEvent: (MidiEvent) -> Unit
) {
    private val midiManager: MidiManager? =
        context.getSystemService(Context.MIDI_SERVICE) as? MidiManager

    private val mainHandler = Handler(Looper.getMainLooper())

    private val _devices = MutableStateFlow<List<MidiDeviceUi>>(emptyList())
    val devices: StateFlow<List<MidiDeviceUi>> = _devices.asStateFlow()

    private val _connectedDeviceName = MutableStateFlow<String?>(null)
    val connectedDeviceName: StateFlow<String?> = _connectedDeviceName.asStateFlow()

    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    private var activeDevice: MidiDevice? = null
    private var activeInputPort: MidiInputPort? = null
    private var activeOutputPort: MidiOutputPort? = null
    private var activeDeviceInfo: MidiDeviceInfo? = null
    @Volatile private var connectionEnabled: Boolean = false

    private val deviceCallback = object : MidiManager.DeviceCallback() {
        override fun onDeviceAdded(device: MidiDeviceInfo) {
            refreshDevices()
            if (connectionEnabled && !_isConnected.value && looksLikeSmk37(device)) {
                connectDevice(device)
            }
        }

        override fun onDeviceRemoved(device: MidiDeviceInfo) {
            if (activeDeviceInfo?.id == device.id) {
                disconnect()
            }
            refreshDevices()
        }
    }

    private val midiReceiver = object : MidiReceiver() {
        private var currentStatus = 0
        private val dataBytes = IntArray(2)
        private var dataIndex = 0
        private var expectedDataCount = 0

        override fun onSend(msg: ByteArray, offset: Int, count: Int, timestamp: Long) {
            val end = (offset + count).coerceAtMost(msg.size)
            for (i in offset until end) {
                val b = msg[i].toInt() and 0xFF
                if (b >= 0xF8) {
                    // System real-time message: ignore for channel parser
                    continue
                }
                if (b >= 0x80) {
                    if (b < 0xF0) {
                        currentStatus = b
                        dataIndex = 0
                        val msgType = b and 0xF0
                        expectedDataCount = when (msgType) {
                            0xC0, 0xD0 -> 1
                            else -> 2
                        }
                    } else {
                        currentStatus = 0
                        dataIndex = 0
                        expectedDataCount = 0
                    }
                } else if (currentStatus != 0 && expectedDataCount > 0) {
                    dataBytes[dataIndex++] = b
                    if (dataIndex == expectedDataCount) {
                        dispatchChannelMessage(currentStatus, dataBytes[0], if (expectedDataCount == 2) dataBytes[1] else 0)
                        dataIndex = 0
                    }
                }
            }
        }

        private fun dispatchChannelMessage(status: Int, d1: Int, d2: Int) {
            val msgType = status and 0xF0
            val channel = status and 0x0F
            when (msgType) {
                0x90 -> {
                    if (d2 > 0) {
                        onMidiEvent(MidiEvent.NoteOn(channel, d1, d2))
                    } else {
                        onMidiEvent(MidiEvent.NoteOff(channel, d1, 0))
                    }
                }
                0x80 -> onMidiEvent(MidiEvent.NoteOff(channel, d1, d2))
                0xA0 -> onMidiEvent(MidiEvent.PolyAftertouch(channel, d1, d2))
                0xB0 -> onMidiEvent(MidiEvent.ControlChange(channel, d1, d2))
                0xD0 -> onMidiEvent(MidiEvent.ChannelAftertouch(channel, d1))
                0xE0 -> onMidiEvent(MidiEvent.PitchBend(channel, ((d2 shl 7) or d1).coerceIn(0, 16383)))
            }
        }
    }

    init {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            midiManager?.registerDeviceCallback(
                MidiManager.TRANSPORT_MIDI_BYTE_STREAM,
                { cmd -> mainHandler.post(cmd) },
                deviceCallback
            )
        } else {
            @Suppress("DEPRECATION")
            midiManager?.registerDeviceCallback(deviceCallback, mainHandler)
        }
        refreshDevices()
    }

    private fun looksLikeSmk37(info: MidiDeviceInfo): Boolean {
        val product = info.properties.getString(MidiDeviceInfo.PROPERTY_PRODUCT)?.lowercase().orEmpty()
        val name = info.properties.getString(MidiDeviceInfo.PROPERTY_NAME)?.lowercase().orEmpty()
        return product.contains("smk") || name.contains("smk") || product.contains("m-vave") || name.contains("mvave")
    }

    fun refreshDevices() {
        val manager = midiManager ?: return
        val rawDevices: List<MidiDeviceInfo> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            manager.getDevicesForTransport(MidiManager.TRANSPORT_MIDI_BYTE_STREAM).toList()
        } else {
            @Suppress("DEPRECATION")
            manager.devices.toList()
        }

        val mapped = rawDevices.map { info ->
            val propName = info.properties.getString(MidiDeviceInfo.PROPERTY_NAME)
                ?: info.properties.getString(MidiDeviceInfo.PROPERTY_PRODUCT)
                ?: "MIDI Device #${info.id}"
            val transport = when (info.type) {
                MidiDeviceInfo.TYPE_USB -> "USB"
                MidiDeviceInfo.TYPE_BLUETOOTH -> "BLE"
                else -> "MIDI"
            }
            MidiDeviceUi(
                id = info.id,
                name = propName,
                transportType = transport,
                hasInputPort = info.inputPortCount > 0,
                hasOutputPort = info.outputPortCount > 0
            )
        }
        _devices.value = mapped
    }

    /** Explicitly enables or disables the app's USB/Bluetooth MIDI session. */
    fun setConnectionEnabled(enabled: Boolean) {
        if (connectionEnabled == enabled) {
            if (enabled && !_isConnected.value) connectSmk37IfPresent()
            return
        }
        connectionEnabled = enabled
        if (enabled) {
            connectSmk37IfPresent()
        } else {
            disconnect()
            refreshDevices()
        }
    }

    fun connectFirstOrRefresh() {
        refreshDevices()
        if (!connectionEnabled) return
        val manager = midiManager ?: return
        val rawDevices: List<MidiDeviceInfo> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            manager.getDevicesForTransport(MidiManager.TRANSPORT_MIDI_BYTE_STREAM).toList()
        } else {
            @Suppress("DEPRECATION")
            manager.devices.toList()
        }
        val target = rawDevices.firstOrNull { looksLikeSmk37(it) } ?: rawDevices.firstOrNull()
        if (target != null) {
            connectDevice(target)
        }
    }

    /** Connect only to the SMK-37 when the app starts; never grab an unrelated MIDI controller. */
    fun connectSmk37IfPresent() {
        refreshDevices()
        if (!connectionEnabled) return
        val manager = midiManager ?: return
        val rawDevices = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                manager.getDevicesForTransport(MidiManager.TRANSPORT_MIDI_BYTE_STREAM).toList()
            } else {
                @Suppress("DEPRECATION")
                manager.devices.toList()
            }
        } catch (_: SecurityException) {
            refreshDevices()
            return
        }
        rawDevices.firstOrNull { looksLikeSmk37(it) }?.let { connectDevice(it) }
    }

    fun connectById(deviceId: Int) {
        if (!connectionEnabled) return
        val manager = midiManager ?: return
        val rawDevices: List<MidiDeviceInfo> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            manager.getDevicesForTransport(MidiManager.TRANSPORT_MIDI_BYTE_STREAM).toList()
        } else {
            @Suppress("DEPRECATION")
            manager.devices.toList()
        }
        rawDevices.firstOrNull { it.id == deviceId }?.let { connectDevice(it) }
    }

    private fun connectDevice(info: MidiDeviceInfo) {
        if (!connectionEnabled) return
        val manager = midiManager ?: return
        disconnect()

        manager.openDevice(info, { device ->
            if (device == null || !connectionEnabled) {
                runCatching { device?.close() }
                _isConnected.value = false
                _connectedDeviceName.value = null
                return@openDevice
            }

            activeDeviceInfo = info
            activeDevice = device
            if (info.outputPortCount > 0) {
                activeOutputPort = device.openOutputPort(0)?.also { port ->
                    runCatching { port.connect(midiReceiver) }
                }
            }
            if (info.inputPortCount > 0) {
                activeInputPort = device.openInputPort(0)
            }

            val label = info.properties.getString(MidiDeviceInfo.PROPERTY_PRODUCT)
                ?: info.properties.getString(MidiDeviceInfo.PROPERTY_NAME)
                ?: "SMK-37 Pro"
            _connectedDeviceName.value = label
            _isConnected.value = true
        }, mainHandler)
    }

    fun sendMidiBytes(bytes: ByteArray): Boolean {
        if (bytes.isEmpty()) return false
        val port = activeInputPort ?: return false
        return runCatching {
            port.send(bytes, 0, bytes.size)
            true
        }.getOrDefault(false)
    }

    fun disconnect() {
        runCatching { activeOutputPort?.disconnect(midiReceiver) }
        runCatching { activeOutputPort?.close() }
        runCatching { activeInputPort?.close() }
        runCatching { activeDevice?.close() }
        activeOutputPort = null
        activeInputPort = null
        activeDevice = null
        activeDeviceInfo = null
        _isConnected.value = false
        _connectedDeviceName.value = null
    }

    fun release() {
        disconnect()
        midiManager?.unregisterDeviceCallback(deviceCallback)
    }
}
