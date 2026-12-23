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
'''
put(p, new_focus)

p, s = read('app/src/main/java/com/smk37/companion/MainActivity.kt')
s = replace_once(s, '    override fun onPause() {\n        instrumentAudioFocus.abandon()\n        super.onPause()\n    }\n',
'''    override fun onPause() {
        instrumentAudioFocus.abandon()
        super.onPause()
    }

    override fun onDestroy() {
        instrumentAudioFocus.release()
        super.onDestroy()
    }
''', 'MainActivity focus cleanup')
put(p, s)

# 3) MIDI Learn: K1-K8 save and match the full source-port/channel/CC signature.
p, s = read('app/src/main/java/com/smk37/companion/data/PresetDataStore.kt')
s = s.replace('prefs[KEY_STARTUP_SOUND_ENABLED] ?: false', 'prefs[KEY_STARTUP_SOUND_ENABLED] ?: true')
s = replace_once(s,
'''                raw.startsWith("CC:") -> raw.substringAfter(':').toIntOrNull()
                    ?.takeIf { it in 0..119 }?.let { "CC:$it" }
''',
'''                raw.startsWith("CC:") -> normalizeGlobalBinding(raw)
''', 'PresetDataStore global CC flow')
s = replace_once(s,
'''            raw.startsWith("CC:") -> raw.substringAfter(':').toIntOrNull()
                ?.takeIf { it in 0..119 }?.let { "CC:$it" }
''',
'''            raw.startsWith("CC:") -> {
                val parts = raw.split(':')
                when (parts.size) {
                    2 -> parts[1].toIntOrNull()?.takeIf { it in 0..119 }?.let { "CC:$it" }
                    3 -> {
                        val channel = parts[1].toIntOrNull()
                        val controller = parts[2].toIntOrNull()
                        if (channel != null && channel in 0..15 && controller != null && controller in 0..119)
                            "CC:$channel:$controller" else null
                    }
                    4 -> {
                        val port = parts[1].toIntOrNull()
                        val channel = parts[2].toIntOrNull()
                        val controller = parts[3].toIntOrNull()
                        if (port != null && port in 0..255 && channel != null && channel in 0..15 &&
                            controller != null && controller in 0..119) "CC:$port:$channel:$controller" else null
                    }
                    else -> null
                }
            }
''', 'PresetDataStore scoped CC normalization')
put(p, s)

p, s = read('app/src/main/java/com/smk37/companion/ui/MainViewModel.kt')
s = replace_once(s, '    val lastTriggeredPad: Int? = null,\n',
                 '    val lastTriggeredPad: Int? = null,\n    val activePadFlashes: Set<Int> = emptySet(),\n', 'MainUiState active pad set')
s = replace_once(s, '    private var padFlashJob: Job? = null\n',
'''    private val padFlashJobs = mutableMapOf<Int, Job>()
    private val heldPadFlashes = mutableSetOf<Int>()
    private val loopingPadFlashes = mutableSetOf<Int>()
    private val physicalPadFlashJobs = mutableMapOf<Int, Job>()
    private val heldPhysicalPadFlashes = mutableSetOf<Int>()
''', 'MainViewModel pad job state')
# Rewrite local pad press/release helpers without changing sample playback semantics.
s = replace_once(s,
'''    fun releasePad(padIndex: Int) {
        if (padIndex !in 0 until Smk37RgbProtocol.PAD_COUNT) return
        val state = _uiState.value
        val pad = state.activePreset.pads.firstOrNull { it.padIndex == padIndex } ?: return
        if (pad.playbackMode == "HOLD") {
            val note = Smk37RgbProtocol.midiNoteForPad(padIndex, state.padBaseNote)
            audioEngine.noteOff(state.padMidiChannel - 1, note)
        }
    }
''',
'''    fun releasePad(padIndex: Int) {
        if (padIndex !in 0 until Smk37RgbProtocol.PAD_COUNT) return
        val state = _uiState.value
        val pad = state.activePreset.pads.firstOrNull { it.padIndex == padIndex } ?: return
        // Chromatic pads and LOOP pads intentionally latch until the next tap.
        if (state.activePreset.padKitId != "chromatic_pad" && pad.playbackMode == "HOLD") {
            val note = Smk37RgbProtocol.midiNoteForPad(padIndex, state.padBaseNote)
            audioEngine.noteOff(state.padMidiChannel - 1, note)
            releasePadFeedback(padIndex)
        }
    }
''', 'releasePad hold behavior')
s = replace_once(s,
'''    fun panicStop() {
        audioEngine.allNotesOff()
        latchedChromaticPads.clear()
        _uiState.update { it.copy(activeNotes = emptySet(), statusMessage = "Pânico executado · todas as notas foram interrompidas") }
    }
''',
'''    fun panicStop() {
        audioEngine.allNotesOff()
        latchedChromaticPads.clear()
        loopingPadFlashes.toList().forEach(::releasePadFeedback)
        heldPadFlashes.toList().forEach(::releasePadFeedback)
        _uiState.update { it.copy(activeNotes = emptySet(), statusMessage = "Pânico executado · todas as notas foram interrompidas") }
    }
''', 'panic pad feedback cleanup')
