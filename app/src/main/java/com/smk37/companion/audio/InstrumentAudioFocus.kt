package com.smk37.companion.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AudioOutputRoute(
    val id: Int,
    val type: Int,
    val label: String
)

/**
 * Keeps the low-latency instrument stream alive while Android handles automatic
 * USB hot-plug routing. The stream is only reopened when a user-selected output
 * actually differs from the active device, or when that manually pinned device
 * disappears. Ordinary device-list changes never interrupt the performance.
 */
class InstrumentAudioFocus(context: Context) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private val routeThread = HandlerThread("SMK37-AudioRoute").apply { start() }
    private val routeHandler = Handler(routeThread.looper)
    private val engine = SharedAudioEngine.instance
    private val routePreferences = appContext.getSharedPreferences("smk37_audio_route", Context.MODE_PRIVATE)
    @Volatile private var manualRouteType = routePreferences.getInt("device_type", -1)
    @Volatile private var manualRouteName = routePreferences.getString("device_name", null)
    private val _availableRoutes = MutableStateFlow<List<AudioOutputRoute>>(emptyList())
    val availableRoutes: StateFlow<List<AudioOutputRoute>> = _availableRoutes.asStateFlow()
    private val _selectedRoute = MutableStateFlow<AudioOutputRoute?>(null)
    val selectedRoute: StateFlow<AudioOutputRoute?> = _selectedRoute.asStateFlow()
    private val _routeStatus = MutableStateFlow("Automática · rota gerenciada pelo Android")
    val routeStatus: StateFlow<String> = _routeStatus.asStateFlow()
    private var request: AudioFocusRequest? = null
    private var retryTask: Runnable? = null
    private var routeTask: Runnable? = null
    private var retryIndex = 0
    private var lastOutputSignature: String? = null
    private var lastPreferredDeviceId: Int? = null
    @Volatile private var released = false
    private val retryDelaysMs = longArrayOf(120L, 250L, 500L, 850L, 1_300L)

    private val listener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_GAIN -> restoreAudioStream()
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                // Keep the stream open for short interruptions; the gain callback
                // below verifies the stream and reopens it only if necessary.
                Log.i(TAG, "Temporary audio focus interruption: $change")
            }
            AudioManager.AUDIOFOCUS_LOSS -> {
                runCatching { engine.allNotesOff() }
                cancelRetry()
                Log.i(TAG, "Permanent audio focus loss")
            }
        }
    }

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
            scheduleRouteRefresh()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
            scheduleRouteRefresh()
        }
    }

    init {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            runCatching { audioManager.registerAudioDeviceCallback(deviceCallback, routeHandler) }
                .onFailure { Log.e(TAG, "Unable to observe audio device changes", it) }
        }
    }

    fun request() {
        if (released) return
        cancelRetry()
        val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
            val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(audioAttributes)
                .setOnAudioFocusChangeListener(listener, mainHandler)
                .setWillPauseWhenDucked(false)
                .setAcceptsDelayedFocusGain(true)
                .build()
            request = focusRequest
            audioManager.requestAudioFocus(focusRequest)
        } else {
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(listener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN)
        }
        when (result) {
            // Reacquiring focus must not tear down a healthy stream. start() is idempotent;
            // the route signature below triggers a restart only when the physical route changed.
            AudioManager.AUDIOFOCUS_REQUEST_GRANTED -> scheduleRouteRefresh()
            AudioManager.AUDIOFOCUS_REQUEST_DELAYED -> Log.i(TAG, "Audio focus gain delayed by Android")
            else -> Log.w(TAG, "Audio focus request was not granted: $result")
        }
    }

    fun abandon() {
        cancelRetry()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            request?.let { runCatching { audioManager.abandonAudioFocusRequest(it) } }
            request = null
        } else {
            @Suppress("DEPRECATION")
            runCatching { audioManager.abandonAudioFocus(listener) }
        }
    }

    /** Unregisters Android callbacks when the activity is destroyed. */
    fun release() {
        if (released) return
        released = true
        abandon()
        routeTask?.let(routeHandler::removeCallbacks)
        routeTask = null
        retryTask?.let(routeHandler::removeCallbacks)
        retryTask = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            runCatching { audioManager.unregisterAudioDeviceCallback(deviceCallback) }
        }
        routeThread.quitSafely()
    }

    private fun scheduleRouteRefresh(immediate: Boolean = false) {
        if (released) return
        routeTask?.let(routeHandler::removeCallbacks)
        val task = Runnable {
            routeTask = null
            refreshRoute()
        }
        routeTask = task
        if (immediate) routeHandler.post(task)
        else routeHandler.postDelayed(task, ROUTE_DEBOUNCE_MS)
    }

    private fun listSelectableOutputs(): List<AudioDeviceInfo> =
        runCatching {
            audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).filter {
                it.isSink &&
                    it.type != AudioDeviceInfo.TYPE_BLUETOOTH_A2DP &&
                    it.type != AudioDeviceInfo.TYPE_BLUETOOTH_SCO
            }
        }.getOrDefault(emptyList())

    /**
     * Select a physical Android output by its device id. Passing null restores
     * automatic Android routing. The preference is stored by device type/name
     * because Android device ids are not stable across reconnection or reboot.
     */
    fun selectOutputRoute(deviceId: Int?) {
        if (released) return
        if (deviceId == null) {
            manualRouteType = -1
            manualRouteName = null
            routePreferences.edit().clear().apply()
            _routeStatus.value = "Automática · rota gerenciada pelo Android"
            _selectedRoute.value = null
            scheduleRouteRefresh(immediate = true)
            return
        }

        val selected = listSelectableOutputs().firstOrNull { it.id == deviceId } ?: run {
            _routeStatus.value = "Saída não encontrada. Atualize a lista e tente novamente."
            return
        }
        val selectedName = selected.productName?.toString().orEmpty()
        val samePreference = manualRouteType == selected.type && manualRouteName.orEmpty() == selectedName
        manualRouteType = selected.type
        manualRouteName = selectedName
        routePreferences.edit()
            .putInt("device_type", selected.type)
            .putString("device_name", manualRouteName)
            .apply()
        _routeStatus.value = "Preferida · ${routeLabel(selected)}"
        // Repeated selection of the same sink does not force a stream restart.
        if (!samePreference) scheduleRouteRefresh(immediate = true)
    }

    private fun routeLabel(device: AudioDeviceInfo): String {
        val product = device.productName?.toString()?.takeIf { it.isNotBlank() }
        val type = when (device.type) {
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Alto-falante"
            AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> "Auricular"
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> "Fone P2"
            AudioDeviceInfo.TYPE_WIRED_HEADSET -> "Headset P2"
            AudioDeviceInfo.TYPE_USB_DEVICE -> "USB"
            AudioDeviceInfo.TYPE_USB_HEADSET -> "Headset USB"
            AudioDeviceInfo.TYPE_USB_ACCESSORY -> "Acessório USB"
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> "Bluetooth A2DP"
            AudioDeviceInfo.TYPE_HDMI -> "HDMI"
            else -> "Saída de áudio"
        }
        return if (product == null) type else "$product · $type"
    }

    private fun refreshRoute() {
        if (released) return
        val outputs = listSelectableOutputs()
        val signature = outputs.sortedBy { it.id }.joinToString("|") {
            "${it.id}:${it.type}:${it.productName}"
        }
        val outputsChanged = signature != lastOutputSignature
        val routes = outputs.map { AudioOutputRoute(it.id, it.type, routeLabel(it)) }
            .sortedBy { it.label.lowercase() }
        _availableRoutes.value = routes

        val manualMatch = if (manualRouteType >= 0) outputs.firstOrNull {
            it.type == manualRouteType && it.productName?.toString().orEmpty() == manualRouteName.orEmpty()
        } else null
        _selectedRoute.value = manualMatch?.let { AudioOutputRoute(it.id, it.type, routeLabel(it)) }
        _routeStatus.value = when {
            manualMatch != null -> "Preferida · ${routeLabel(manualMatch)}"
            manualRouteType >= 0 -> "Preferida indisponível · fallback automático ativo"
            else -> "Automática · rota gerenciada pelo Android"
        }

        // Automatic mode leaves the Oboe device unspecified so Android can reroute
        // the live stream on USB insert/remove. Pin only a user-selected output.
        val previousPreferredId = lastPreferredDeviceId
        val preferredId = manualMatch?.id ?: -1
        lastOutputSignature = signature
        lastPreferredDeviceId = preferredId
        engine.setPreferredOutputDeviceId(preferredId)

        val activeOutputId = runCatching { engine.getOutputDeviceId() }
            .onFailure { Log.e(TAG, "Unable to inspect active audio output", it) }
            .getOrDefault(-1)
        val manualRouteNeedsOpen = manualMatch != null && activeOutputId != manualMatch.id
        val removedManualRouteNeedsFallback =
            manualMatch == null &&
                previousPreferredId != null &&
                previousPreferredId >= 0 &&
                activeOutputId == previousPreferredId

        Log.i(
            TAG,
            "Audio outputs=${outputs.joinToString { "${it.productName}#${it.id}" }}; " +
                "manualPreferred=$preferredId; activeOboeOutput=$activeOutputId; " +
                "outputsChanged=$outputsChanged"
        )

        when {
            manualRouteNeedsOpen || removedManualRouteNeedsFallback -> restartStream()
            else -> attemptRestore()
        }
    }

    private fun restartStream() {
        if (released) return
        cancelRetry()
        retryIndex = 0
        val ok = runCatching {
            // A route change is not a Panic command. Keep held synth voices and
            // note state alive while the output stream is reopened.
            engine.stop()
            engine.start()
        }.onFailure { Log.e(TAG, "Audio route restart failed", it) }.getOrDefault(false)
        if (ok) {
            Log.i(TAG, "Audio route ready; USB removal returns to Android default output")
        } else {
            scheduleRetry(restartBeforeStart = false)
        }
    }

    private fun restoreAudioStream() {
        scheduleRouteRefresh()
    }

    private fun attemptRestore() {
        if (released) return
        val started = runCatching { engine.start() }
            .onFailure { Log.e(TAG, "Unable to restore instrument audio", it) }
            .getOrDefault(false)
        if (started) {
            Log.i(TAG, "Instrument audio stream ready")
            cancelRetry()
        } else {
            scheduleRetry(restartBeforeStart = false)
        }
    }

    private fun scheduleRetry(restartBeforeStart: Boolean) {
        if (released || retryTask != null) return
        if (retryIndex >= retryDelaysMs.size) {
            Log.e(TAG, "Audio stream could not recover after route/focus change")
            return
        }
        val delay = retryDelaysMs[retryIndex++]
        val task = Runnable {
            retryTask = null
            if (restartBeforeStart) restartStream() else attemptRestore()
        }
        retryTask = task
        routeHandler.postDelayed(task, delay)
    }

    private fun cancelRetry() {
        retryTask?.let(routeHandler::removeCallbacks)
        retryTask = null
    }

    companion object {
        private const val TAG = "SMK37AudioRoute"
        private const val ROUTE_DEBOUNCE_MS = 60L
    }
}
