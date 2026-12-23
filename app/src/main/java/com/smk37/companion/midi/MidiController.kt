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
    private var preferredDeviceKey: String? = null
    private var retryAttempt = 0
    private var retryTask: Runnable? = null
    private val retryDelaysMs = longArrayOf(250L, 500L, 1_000L, 2_000L, 3_000L)

    private val _isConnecting = MutableStateFlow(false)
    val isConnecting: StateFlow<Boolean> = _isConnecting.asStateFlow()

    private val _connectionStatus = MutableStateFlow("Desconectado")
    val connectionStatus: StateFlow<String> = _connectionStatus.asStateFlow()

    private val duplicateMidiWindowNanos = 12_000_000L
    private val midiEventDeduplicator = MidiEventDeduplicator(
        duplicateWindowNanos = duplicateMidiWindowNanos
    )

    /**
     * Some USB/BLE interfaces expose the same physical control on multiple ports.
     * Pair near-simultaneous copies, but never let a suppressed copy become the
     * reference event: that used to suppress a legitimate repeat from the first port.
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
        if (midiEventDeduplicator.shouldDeliver(
                fingerprint = fingerprint,
                sourcePortIndex = sourcePortIndex,
                nowNanos = SystemClock.elapsedRealtimeNanos()
            )
        ) {
            onMidiEvent(event)
        }
    }

    private val deviceCallback = object : MidiManager.DeviceCallback() {
        override fun onDeviceAdded(device: MidiDeviceInfo) {
            refreshDevices()
            if (connectionEnabled && isExpectedDevice(device)) {
                connectDevice(device, rememberAsPreferred = false)
            }
        }

        override fun onDeviceRemoved(device: MidiDeviceInfo) {
            val wasCurrent = activeDeviceInfo?.id == device.id || pendingOpenDeviceId == device.id
            if (wasCurrent) {
                disconnectInternal(clearPreferred = false)
                _connectionStatus.value = if (connectionEnabled) {
                    "Controlador desconectado · tentando reconectar"
                } else {
                    "Desconectado"
                }
                if (connectionEnabled) scheduleReconnect()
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
        val manufacturer = info.properties.getString(MidiDeviceInfo.PROPERTY_MANUFACTURER)?.lowercase().orEmpty()
        return product.contains("smk") || name.contains("smk") ||
            product.contains("m-vave") || name.contains("mvave") || manufacturer.contains("m-vave")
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

    /** Enables/disables MIDI without starting duplicate asynchronous open requests. */
    fun setConnectionEnabled(enabled: Boolean) {
        if (connectionEnabled == enabled) {
            if (enabled && !_isConnected.value && !_isConnecting.value && retryTask == null) {
                connectPreferredOrSmk()
            }
            return
        }
        connectionEnabled = enabled
        if (enabled) {
            retryAttempt = 0
            connectPreferredOrSmk()
        } else {
            disconnectInternal(clearPreferred = false)
            _connectionStatus.value = "Conexão MIDI desativada"
            refreshDevices()
        }
    }

    fun connectFirstOrRefresh() {
        if (!connectionEnabled) return
        cancelReconnect(resetAttempts = true)
        connectPreferredOrSmk()
    }

    /** Connects to the remembered controller, or to the SMK-37 if no device was selected. */
    fun connectSmk37IfPresent() {
        if (!connectionEnabled) return
        connectPreferredOrSmk()
    }

    fun connectById(deviceId: Int) {
        if (!connectionEnabled) return
        val info = getRawDevices().firstOrNull { it.id == deviceId }
        if (info == null) {
            _connectionStatus.value = "Dispositivo MIDI não encontrado. Atualize a lista."
            refreshDevices()
            return
        }
        connectDevice(info, rememberAsPreferred = true)
    }

    private fun getRawDevices(): List<MidiDeviceInfo> {
        val manager = midiManager ?: return emptyList()
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                manager.getDevicesForTransport(MidiManager.TRANSPORT_MIDI_BYTE_STREAM).toList()
            } else {
                @Suppress("DEPRECATION")
                manager.devices.toList()
            }
        }.onFailure {
            _connectionStatus.value = "O Android não conseguiu listar os dispositivos MIDI"
        }.getOrDefault(emptyList())
    }

    private fun deviceIdentity(info: MidiDeviceInfo): String {
        val properties = info.properties
        return listOf(
            info.type.toString(),
            properties.getString(MidiDeviceInfo.PROPERTY_MANUFACTURER).orEmpty(),
            properties.getString(MidiDeviceInfo.PROPERTY_PRODUCT).orEmpty(),
            properties.getString(MidiDeviceInfo.PROPERTY_NAME).orEmpty()
        ).joinToString("|") { it.trim().lowercase() }
    }

    private fun isExpectedDevice(info: MidiDeviceInfo): Boolean {
        val preferred = preferredDeviceKey
        return if (preferred != null) {
            deviceIdentity(info) == preferred || looksLikeSmk37(info)
        } else {
            looksLikeSmk37(info)
        }
    }

    private fun connectPreferredOrSmk() {
        if (!connectionEnabled || _isConnected.value || _isConnecting.value) return
        refreshDevices()
        val devices = getRawDevices()
        val preferred = preferredDeviceKey?.let { key -> devices.firstOrNull { deviceIdentity(it) == key } }
        val target = preferred ?: devices.firstOrNull { looksLikeSmk37(it) }
        if (target == null) {
            _isConnecting.value = false
            _connectionStatus.value = if (preferredDeviceKey == null) {
                "Aguardando SMK-37 por USB ou Bluetooth"
            } else {
                "Controlador salvo não encontrado · conecte-o novamente"
            }
            return
        }
        connectDevice(target, rememberAsPreferred = false)
    }

    private fun connectDevice(info: MidiDeviceInfo, rememberAsPreferred: Boolean) {
        if (!connectionEnabled) return
        if (_isConnected.value && activeDeviceInfo?.id == info.id) return
        if (_isConnecting.value && pendingOpenDeviceId == info.id) return

        if (rememberAsPreferred) preferredDeviceKey = deviceIdentity(info)
        cancelReconnect(resetAttempts = true)
        if (activeDevice != null || pendingOpenDeviceId != null) {
            disconnectInternal(clearPreferred = false)
        }

        val manager = midiManager ?: run {
            _connectionStatus.value = "Serviço MIDI indisponível neste Android"
            return
        }
        val generation = connectionGeneration
        pendingOpenDeviceId = info.id
        _isConnecting.value = true
        _connectionStatus.value = "Conectando ao controlador…"

        try {
            manager.openDevice(info, { device ->
                if (!connectionEnabled || generation != connectionGeneration) {
                    runCatching { device?.close() }
                    return@openDevice
                }

                if (device == null) {
                    pendingOpenDeviceId = null
                    _isConnecting.value = false
                    _connectionStatus.value = "O Android não conseguiu abrir o controlador"
                    scheduleReconnect()
                    return@openDevice
                }

                val openedPorts = mutableListOf<Pair<MidiOutputPort, MidiReceiver>>()
                for (portIndex in 0 until info.outputPortCount) {
                    val receiver = createMidiReceiver(portIndex)
                    val port = runCatching { device.openOutputPort(portIndex) }.getOrNull() ?: continue
                    if (runCatching { port.connect(receiver) }.isSuccess) {
                        openedPorts += port to receiver
                    } else {
                        runCatching { port.close() }
                    }
                }

                if (openedPorts.isEmpty()) {
                    runCatching { device.close() }
                    pendingOpenDeviceId = null
                    _isConnecting.value = false
                    _connectionStatus.value = "Controlador abriu sem porta MIDI de saída"
                    scheduleReconnect()
                    return@openDevice
                }

                val inputPort = if (info.inputPortCount > 0) {
                    runCatching { device.openInputPort(0) }.getOrNull()
                } else {
                    null
                }

                pendingOpenDeviceId = null
                activeDeviceInfo = info
                activeDevice = device
                activeOutputPorts.addAll(openedPorts)
                activeInputPort = inputPort

                val label = info.properties.getString(MidiDeviceInfo.PROPERTY_PRODUCT)
                    ?: info.properties.getString(MidiDeviceInfo.PROPERTY_NAME)
                    ?: "Controlador MIDI"
                val transport = when (info.type) {
                    MidiDeviceInfo.TYPE_BLUETOOTH -> "BLE"
                    MidiDeviceInfo.TYPE_USB -> "USB"
                    else -> "MIDI"
                }
                _connectedDeviceName.value = "$label · $transport"
                _isConnecting.value = false
                _isConnected.value = true
                _connectionStatus.value = "Conectado · $label"
                retryAttempt = 0
            }, mainHandler)
        } catch (error: Exception) {
            pendingOpenDeviceId = null
            _isConnecting.value = false
            _connectionStatus.value = "Falha ao iniciar MIDI: ${error.message ?: "erro do Android"}"
            scheduleReconnect()
        }
    }

    private fun scheduleReconnect() {
        if (!connectionEnabled || retryTask != null || _isConnected.value || _isConnecting.value) return
        if (retryAttempt >= retryDelaysMs.size) {
            _connectionStatus.value = "Sem conexão · toque para tentar novamente"
            return
        }
        val delayMs = retryDelaysMs[retryAttempt++]
        _connectionStatus.value = "Reconectando… tentativa $retryAttempt"
        val task = Runnable {
            retryTask = null
            if (connectionEnabled && !_isConnected.value && !_isConnecting.value) {
                connectPreferredOrSmk()
            }
        }
        retryTask = task
        mainHandler.postDelayed(task, delayMs)
    }

    private fun cancelReconnect(resetAttempts: Boolean) {
        retryTask?.let(mainHandler::removeCallbacks)
        retryTask = null
        if (resetAttempts) retryAttempt = 0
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
        disconnectInternal(clearPreferred = false)
        _connectionStatus.value = if (connectionEnabled) "Desconectado" else "Conexão MIDI desativada"
    }

    private fun disconnectInternal(clearPreferred: Boolean) {
        connectionGeneration += 1L
        cancelReconnect(resetAttempts = true)
        pendingOpenDeviceId = null
        midiEventDeduplicator.clear()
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
        if (clearPreferred) preferredDeviceKey = null
        _isConnecting.value = false
        _isConnected.value = false
        _connectedDeviceName.value = null
    }

    fun release() {
        connectionEnabled = false
        disconnectInternal(clearPreferred = true)
        midiManager?.let { manager -> runCatching { manager.unregisterDeviceCallback(deviceCallback) } }
        _connectionStatus.value = "Desconectado"
    }
}
