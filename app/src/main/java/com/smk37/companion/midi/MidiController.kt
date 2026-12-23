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
import android.os.SystemClock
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
    data class NoteOn(val channel: Int, val note: Int, val velocity: Int, val sourcePortIndex: Int = 0) : MidiEvent
    data class NoteOff(val channel: Int, val note: Int, val velocity: Int, val sourcePortIndex: Int = 0) : MidiEvent
    data class ControlChange(val channel: Int, val controller: Int, val value: Int, val sourcePortIndex: Int = 0) : MidiEvent
    data class ProgramChange(val channel: Int, val program: Int, val sourcePortIndex: Int = 0) : MidiEvent
    data class ChannelAftertouch(val channel: Int, val pressure: Int, val sourcePortIndex: Int = 0) : MidiEvent
    data class PolyAftertouch(val channel: Int, val note: Int, val pressure: Int, val sourcePortIndex: Int = 0) : MidiEvent
    data class PitchBend(val channel: Int, val value: Int, val sourcePortIndex: Int = 0) : MidiEvent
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
    private val activeOutputPorts = mutableListOf<Pair<MidiOutputPort, MidiReceiver>>()
    private var activeDeviceInfo: MidiDeviceInfo? = null
    @Volatile private var connectionEnabled: Boolean = false
    @Volatile private var connectionGeneration: Long = 0L
    @Volatile private var pendingOpenDeviceId: Int? = null

    private data class RecentMidiEvent(val portIndex: Int, val timeNanos: Long)
    private val recentMidiEvents = LinkedHashMap<String, RecentMidiEvent>()
    private val duplicateMidiWindowNanos = 12_000_000L

    /**
     * Some USB/BLE interfaces expose the same physical controls on more than one
     * Android output port. Suppress only near-simultaneous, identical messages that
     * arrive from different ports; repeated gestures on the same port remain intact.
     */
    private fun emitMidiEvent(event: MidiEvent, sourcePortIndex: Int) {
        val fingerprint = when (event) {
            is MidiEvent.NoteOn -> "ON:${event.channel}:${event.note}:${event.velocity}"
            is MidiEvent.NoteOff -> "OFF:${event.channel}:${event.note}"
            is MidiEvent.ControlChange -> "CC:${event.channel}:${event.controller}:${event.value}"
            is MidiEvent.ProgramChange -> "PC:${event.channel}:${event.program}"
            is MidiEvent.ChannelAftertouch -> "AT:${event.channel}:${event.pressure}"
            is MidiEvent.PolyAftertouch -> "PAT:${event.channel}:${event.note}:${event.pressure}"
            is MidiEvent.PitchBend -> "PB:${event.channel}:${event.value}"
        }
        val now = SystemClock.elapsedRealtimeNanos()
        val duplicate = synchronized(recentMidiEvents) {
            val previous = recentMidiEvents[fingerprint]
            val isDuplicate = previous != null && previous.portIndex != sourcePortIndex &&
                now >= previous.timeNanos && now - previous.timeNanos <= duplicateMidiWindowNanos
            recentMidiEvents[fingerprint] = RecentMidiEvent(sourcePortIndex, now)
            val iterator = recentMidiEvents.entries.iterator()
            while (iterator.hasNext()) {
                val stamp = iterator.next().value
                if (now - stamp.timeNanos > 250_000_000L) iterator.remove()
            }
            while (recentMidiEvents.size > 256) {
                val iteratorOldest = recentMidiEvents.entries.iterator()
                if (iteratorOldest.hasNext()) { iteratorOldest.next(); iteratorOldest.remove() } else break
            }
            isDuplicate
        }
        if (!duplicate) onMidiEvent(event)
    }

    private val deviceCallback = object : MidiManager.DeviceCallback() {
        override fun onDeviceAdded(device: MidiDeviceInfo) {
            refreshDevices()
            if (connectionEnabled && !_isConnected.value && looksLikeSmk37(device)) {
                connectDevice(device)
            }
        }

        override fun onDeviceRemoved(device: MidiDeviceInfo) {
            if (activeDeviceInfo?.id == device.id || pendingOpenDeviceId == device.id) {
                disconnect()
                if (connectionEnabled) mainHandler.postDelayed({ connectSmk37IfPresent() }, 220L)
            }
            refreshDevices()
        }
    }

    private fun createMidiReceiver(sourcePortIndex: Int) = object : MidiReceiver() {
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
                        dispatchChannelMessage(currentStatus, dataBytes[0], if (expectedDataCount == 2) dataBytes[1] else 0, sourcePortIndex)
                        dataIndex = 0
                    }
                }
            }
        }

        private fun dispatchChannelMessage(status: Int, d1: Int, d2: Int, sourcePortIndex: Int) {
            val msgType = status and 0xF0
            val channel = status and 0x0F
            when (msgType) {
                0x90 -> {
                    if (d2 > 0) {
                        emitMidiEvent(MidiEvent.NoteOn(channel, d1, d2, sourcePortIndex), sourcePortIndex)
                    } else {
                        emitMidiEvent(MidiEvent.NoteOff(channel, d1, 0, sourcePortIndex), sourcePortIndex)
                    }
                }
                0x80 -> emitMidiEvent(MidiEvent.NoteOff(channel, d1, d2, sourcePortIndex), sourcePortIndex)
                0xA0 -> emitMidiEvent(MidiEvent.PolyAftertouch(channel, d1, d2, sourcePortIndex), sourcePortIndex)
                0xB0 -> emitMidiEvent(MidiEvent.ControlChange(channel, d1, d2, sourcePortIndex), sourcePortIndex)
                0xC0 -> emitMidiEvent(MidiEvent.ProgramChange(channel, d1.coerceIn(0, 127), sourcePortIndex), sourcePortIndex)
                0xD0 -> emitMidiEvent(MidiEvent.ChannelAftertouch(channel, d1, sourcePortIndex), sourcePortIndex)
                0xE0 -> emitMidiEvent(MidiEvent.PitchBend(channel, ((d2 shl 7) or d1).coerceIn(0, 16383), sourcePortIndex), sourcePortIndex)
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
        val rawDevices: List<MidiDeviceInfo> = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                manager.getDevicesForTransport(MidiManager.TRANSPORT_MIDI_BYTE_STREAM).toList()
            } else {
                @Suppress("DEPRECATION")
                manager.devices.toList()
            }
        } catch (_: SecurityException) {
            _devices.value = emptyList()
            return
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
        val generation = connectionGeneration
        pendingOpenDeviceId = info.id

        manager.openDevice(info, { device ->
            if (device == null || !connectionEnabled || generation != connectionGeneration) {
                runCatching { device?.close() }
                if (generation == connectionGeneration) {
                    pendingOpenDeviceId = null
                    _isConnected.value = false
                    _connectedDeviceName.value = null
                }
                return@openDevice
            }

            pendingOpenDeviceId = null
            activeDeviceInfo = info
            activeDevice = device
            if (info.outputPortCount > 0) {
                // Each Android MIDI output port receives its own parser. This avoids
                // losing controller messages placed on a secondary SMK-37 port.
                for (portIndex in 0 until info.outputPortCount) {
                    val receiver = createMidiReceiver(portIndex)
                    val port = runCatching { device.openOutputPort(portIndex) }.getOrNull() ?: continue
                    val connected = runCatching { port.connect(receiver) }.isSuccess
                    if (connected) activeOutputPorts += port to receiver else runCatching { port.close() }
                }
            }
            if (info.inputPortCount > 0) {
                activeInputPort = device.openInputPort(0)
            }

            val label = info.properties.getString(MidiDeviceInfo.PROPERTY_PRODUCT)
                ?: info.properties.getString(MidiDeviceInfo.PROPERTY_NAME)
                ?: "SMK-37 Pro"
            val transport = if (info.type == MidiDeviceInfo.TYPE_BLUETOOTH) "BLE" else if (info.type == MidiDeviceInfo.TYPE_USB) "USB" else "MIDI"
            _connectedDeviceName.value = "$label · $transport"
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
        connectionGeneration += 1L
        pendingOpenDeviceId = null
        synchronized(recentMidiEvents) { recentMidiEvents.clear() }
        activeOutputPorts.forEach { (port, receiver) ->
            runCatching { port.disconnect(receiver) }
            runCatching { port.close() }
        }
        activeOutputPorts.clear()
        runCatching { activeInputPort?.close() }
        runCatching { activeDevice?.close() }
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
