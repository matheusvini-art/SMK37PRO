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
s = replace_once(s,
'''    fun triggerPad(padIndex: Int, velocity: Int = 115) {
        if (padIndex !in 0 until Smk37RgbProtocol.PAD_COUNT) return
        val state = _uiState.value
        val channel = state.padMidiChannel - 1
        val note = Smk37RgbProtocol.midiNoteForPad(padIndex, state.padBaseNote)
        if (state.activePreset.padKitId == "chromatic_pad") {
            if (latchedChromaticPads.remove(padIndex)) {
                audioEngine.noteOff(channel, note)
            } else {
                audioEngine.noteOn(channel, note, velocity)
                latchedChromaticPads.add(padIndex)
            }
        } else {
            audioEngine.noteOn(channel, note, velocity)
        }
        flashPadVisual(padIndex)

        if (state.rgbModeIsTouchReactive() && state.isMidiConnected) {
            flashPhysicalPad(padIndex)
        }
    }
''',
'''    fun triggerPad(padIndex: Int, velocity: Int = 115) {
        if (padIndex !in 0 until Smk37RgbProtocol.PAD_COUNT) return
        val state = _uiState.value
        val channel = state.padMidiChannel - 1
        val note = Smk37RgbProtocol.midiNoteForPad(padIndex, state.padBaseNote)
        val pad = state.activePreset.pads.firstOrNull { it.padIndex == padIndex }
        val playbackMode = pad?.playbackMode ?: "ONE_SHOT"
        val chromatic = state.activePreset.padKitId == "chromatic_pad"
        if (chromatic) {
            if (latchedChromaticPads.remove(padIndex)) {
                audioEngine.noteOff(channel, note)
                releasePadFeedback(padIndex)
                return
            } else {
                audioEngine.noteOn(channel, note, velocity)
                latchedChromaticPads.add(padIndex)
                flashPadVisual(padIndex, hold = true)
                if (state.rgbModeIsTouchReactive() && state.isMidiConnected) flashPhysicalPad(padIndex, hold = true)
                return
            }
        }

        audioEngine.noteOn(channel, note, velocity)
        if (playbackMode == "LOOP") {
            if (loopingPadFlashes.remove(padIndex)) {
                releasePadFeedback(padIndex)
            } else {
                loopingPadFlashes.add(padIndex)
                flashPadVisual(padIndex, hold = true)
                if (state.rgbModeIsTouchReactive() && state.isMidiConnected) flashPhysicalPad(padIndex, hold = true)
            }
        } else {
            val hold = playbackMode == "HOLD"
            flashPadVisual(padIndex, hold = hold)
            if (state.rgbModeIsTouchReactive() && state.isMidiConnected) flashPhysicalPad(padIndex, hold = hold)
        }
    }
''', 'triggerPad hold/loop activity')
# Make CC learn explicitly port/channel-aware; split K Learn from the existing fader Learn path.
s = replace_once(s, '                val ccBinding = "CC:${event.controller}"\n',
                 '                val ccBinding = "CC:${event.channel}:${event.controller}"\n                val legacyCcBinding = "CC:${event.controller}"\n',
                 'scoped CC binding')
s = replace_once(s,
'''                // A physical control currently in Learn mode owns the next CC even when
                // the controller number is also the conventional MOD wheel CC 1.
                if (current.learningFaderIndex != null || current.learningGlobalControlIndex != null) {
                    val faders = current.faderCcNumbers.map { if (it == event.controller) null else it }.toMutableList()
                    val globals = current.globalMidiBindings.map { if (it == ccBinding) null else it }.toMutableList()
                    if (current.learningFaderIndex != null) {
                        val index = current.learningFaderIndex
                        if (index in faders.indices) faders[index] = event.controller
                    } else {
                        val index = current.learningGlobalControlIndex
                        if (index != null && index in globals.indices) globals[index] = ccBinding
                    }
                    val conflictsWithMod = event.controller == current.modulationCcNumber
                    _uiState.update {
                        it.copy(
                            faderCcNumbers = faders,
                            globalMidiBindings = globals,
                            learningFaderIndex = null,
                            learningGlobalControlIndex = null,
                            modulationEnabled = if (conflictsWithMod) false else it.modulationEnabled,
                            modulationValue = if (conflictsWithMod) 0 else it.modulationValue,
                            lastMidiInputMessage = "CC ${event.controller} · CH ${event.channel + 1} · $portLabel",
                            statusMessage = if (current.learningFaderIndex != null) "Fader vinculado ao CC ${event.controller}." else "Knob vinculado ao CC ${event.controller}."
                        )
                    }
                    viewModelScope.launch {
                        dataStore.saveControlMidiMappings(faders, globals)
                        if (conflictsWithMod) dataStore.saveModulationEnabled(false)
                    }
                    return
                }

                // Existing learned assignments win over the default MOD mapping.
                val faderIndex = current.faderCcNumbers.indexOf(event.controller)
                val globalIndex = current.globalMidiBindings.indexOf(ccBinding)
                if (faderIndex >= 0 || globalIndex >= 0) {
                    _uiState.update { it.copy(lastMidiInputMessage = "CC ${event.controller} · CH ${event.channel + 1} · $portLabel") }
                    handleAssignableControl(
                        binding = ccBinding,
                        rawValue = event.value,
                        ccNumber = event.controller,
                        midiChannel = event.channel,
                        displayName = "CC ${event.controller}"
                    )
                    return
                }
''',
'''                // K1-K8 learn the exact hardware source. The SMK can expose
                // mirrored ports or reuse a CC number on another channel; a plain
                // CC-only binding made those knobs ambiguous and could route them
                // into a fader instead.
                val learningKnob = current.learningGlobalControlIndex
                if (learningKnob != null) {
                    val globals = current.globalMidiBindings.toMutableList().also { while (it.size < 8) it.add(null) }
                    globals.indices.forEach { index ->
                        if (index != learningKnob && globals[index] == ccBinding) globals[index] = null
                    }
                    globals[learningKnob] = ccBinding
                    _uiState.update {
                        it.copy(
                            globalMidiBindings = globals,
                            learningGlobalControlIndex = null,
                            lastMidiInputMessage = "K${learningKnob + 1} · CC ${event.controller} · CH ${event.channel + 1} · $portLabel",
                            statusMessage = "K${learningKnob + 1} vinculado ao CC ${event.controller} · CH ${event.channel + 1} · ${portLabel.lowercase()}."
                        )
                    }
                    viewModelScope.launch { dataStore.saveControlMidiMappings(current.faderCcNumbers, globals) }
                    applyGlobalControlValue(learningKnob, event.value)
                    return
                }

                // Faders keep their proven CC-based mapping. A fader Learn must
                // not erase a K assignment made on a different port/channel.
                val learningFader = current.learningFaderIndex
                if (learningFader != null) {
                    val faders = current.faderCcNumbers.toMutableList().also { while (it.size < 4) it.add(null) }
                    val globals = current.globalMidiBindings.toMutableList().also { while (it.size < 8) it.add(null) }
                    faders.indices.forEach { index -> if (index != learningFader && faders[index] == event.controller) faders[index] = null }
                    if (learningFader in faders.indices) faders[learningFader] = event.controller
                    globals.indices.forEach { index -> if (globals[index] == legacyCcBinding) globals[index] = null }
                    _uiState.update {
                        it.copy(
                            faderCcNumbers = faders,
                            globalMidiBindings = globals,
                            learningFaderIndex = null,
                            testingFaderIndex = null,
                            lastMidiInputMessage = "Fader ${learningFader + 1} · CC ${event.controller} · CH ${event.channel + 1} · $portLabel",
                            statusMessage = "Fader ${learningFader + 1} vinculado ao CC ${event.controller}."
                        )
                    }
                    viewModelScope.launch { dataStore.saveControlMidiMappings(faders, globals) }
                    setPerformanceLayerVolume(current.faderLayerTargets.getOrNull(learningFader) ?: learningFader, event.value)
                    return
                }

                // Exact K binding takes precedence over a legacy CC-only entry or
                // a fader that happens to use the same controller number.
                val globalIndex = current.globalMidiBindings.indexOf(ccBinding)
                    .takeIf { it >= 0 } ?: current.globalMidiBindings.indexOf(legacyCcBinding).takeIf { it >= 0 }
                if (globalIndex != null) {
                    _uiState.update { it.copy(lastMidiInputMessage = "K${globalIndex + 1} · CC ${event.controller} · CH ${event.channel + 1} · $portLabel") }
                    applyGlobalControlValue(globalIndex, event.value)
                    return
                }

                val faderIndex = current.faderCcNumbers.indexOf(event.controller)
                if (faderIndex >= 0) {
                    _uiState.update { it.copy(lastMidiInputMessage = "Fader ${faderIndex + 1} · CC ${event.controller} · CH ${event.channel + 1} · $portLabel") }
                    setPerformanceLayerVolume(current.faderLayerTargets.getOrNull(faderIndex) ?: faderIndex, event.value)
                    return
                }
''', 'MainViewModel ControlChange learn/dispatch')
# MIDI pad note visuals: independent multi-pad activity, HOLD and LOOP state, physical RGB pulse.
s = replace_once(s,
'''                    else -> {
                        audioEngine.noteOn(event.channel, event.note, event.velocity)
                        if (event.channel == state.padMidiChannel - 1) {
                            val padIdx = Smk37RgbProtocol.padIndexForMidiNote(event.note, state.padBaseNote)
                            if (padIdx in 0 until Smk37RgbProtocol.PAD_COUNT) {
                                flashPadVisual(padIdx)
                                if (state.rgbModeIsTouchReactive() && state.isMidiConnected) flashPhysicalPad(padIdx)
                            }
                        } else {
                            _uiState.update { it.copy(activeNotes = it.activeNotes + event.note) }
                        }
                    }
''',
'''                    else -> {
                        audioEngine.noteOn(event.channel, event.note, event.velocity)
                        if (event.channel == state.padMidiChannel - 1) {
                            val padIdx = Smk37RgbProtocol.padIndexForMidiNote(event.note, state.padBaseNote)
                            if (padIdx in 0 until Smk37RgbProtocol.PAD_COUNT) {
                                val pad = state.activePreset.pads.firstOrNull { it.padIndex == padIdx }
                                val mode = pad?.playbackMode ?: "ONE_SHOT"
                                if (mode == "LOOP") {
                                    if (loopingPadFlashes.remove(padIdx)) releasePadFeedback(padIdx)
                                    else {
                                        loopingPadFlashes.add(padIdx)
                                        flashPadVisual(padIdx, hold = true)
                                        if (state.rgbModeIsTouchReactive() && state.isMidiConnected) flashPhysicalPad(padIdx, hold = true)
                                    }
                                } else {
                                    val hold = mode == "HOLD" || state.activePreset.padKitId == "chromatic_pad"
                                    flashPadVisual(padIdx, hold = hold)
                                    if (state.rgbModeIsTouchReactive() && state.isMidiConnected) flashPhysicalPad(padIdx, hold = hold)
                                }
                            }
                        } else {
                            _uiState.update { it.copy(activeNotes = it.activeNotes + event.note) }
                        }
                    }
''', 'MainViewModel MIDI pad note on visuals')
