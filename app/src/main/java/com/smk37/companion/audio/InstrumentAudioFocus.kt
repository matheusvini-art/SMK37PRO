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

/**
 * Keeps the low-latency instrument stream alive and follows USB audio hot-plug.
 * The SMK USB sink is selected explicitly when available. When it disappears,
 * the native engine is reopened with an unspecified device so Android routes
 * media to the phone/tablet's normal output instead of leaving a dead USB stream.
 */
class InstrumentAudioFocus(context: Context) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private val routeThread = HandlerThread("SMK37-AudioRoute").apply { start() }
    private val routeHandler = Handler(routeThread.looper)
    private val engine = SharedAudioEngine.instance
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
            AudioManager.AUDIOFOCUS_REQUEST_GRANTED -> scheduleRouteRefresh(forceStart = true)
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

    private fun scheduleRouteRefresh(forceStart: Boolean = false) {
        if (released) return
        routeTask?.let(routeHandler::removeCallbacks)
        val task = Runnable {
            routeTask = null
            refreshRoute(forceStart)
        }
        routeTask = task
        routeHandler.postDelayed(task, 140L)
    }

    private fun refreshRoute(forceStart: Boolean) {
        if (released) return
        val outputs = runCatching {
            audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).filter { it.isSink }
        }.getOrDefault(emptyList())
        val signature = outputs.sortedBy { it.id }.joinToString("|") {
            "${it.id}:${it.type}:${it.productName}"
        }
        val preferredId = resolveSmkUsbOutput(outputs)
        val changed = signature != lastOutputSignature || preferredId != lastPreferredDeviceId
        lastOutputSignature = signature
        lastPreferredDeviceId = preferredId
        engine.setPreferredOutputDeviceId(preferredId)
        Log.i(TAG, "Audio outputs=${outputs.joinToString { "${it.productName}#${it.id}" }}; preferred USB sink=$preferredId; fallback=Android default")

        if (forceStart || changed) {
            restartStream()
        } else {
            attemptRestore()
        }
    }

    private fun resolveSmkUsbOutput(outputs: List<AudioDeviceInfo>): Int {
        val usbTypes = setOf(
            AudioDeviceInfo.TYPE_USB_DEVICE,
            AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioDeviceInfo.TYPE_USB_ACCESSORY,
        )
        val usbSinks = outputs.filter { it.type in usbTypes }
        val namedSmk = usbSinks.firstOrNull {
            val name = it.productName?.toString().orEmpty()
            name.contains("SMK", ignoreCase = true) || name.contains("M-VAVE", ignoreCase = true) ||
                name.contains("MVAVE", ignoreCase = true)
        }
        return namedSmk?.id ?: -1
    }

    private fun restartStream() {
        if (released) return
        cancelRetry()
        retryIndex = 0
        val ok = runCatching {
            engine.allNotesOff()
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
        scheduleRouteRefresh(forceStart = false)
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
    }
}
