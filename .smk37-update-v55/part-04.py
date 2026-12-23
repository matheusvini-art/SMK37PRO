s = replace_once(s,
'''                    } else {
                        audioEngine.noteOff(event.channel, event.note)
                        if (event.channel != state.padMidiChannel - 1) {
                            _uiState.update { it.copy(activeNotes = it.activeNotes - event.note) }
                        }
                    }
''',
'''                    } else {
                        audioEngine.noteOff(event.channel, event.note)
                        if (event.channel == state.padMidiChannel - 1) {
                            val padIdx = Smk37RgbProtocol.padIndexForMidiNote(event.note, state.padBaseNote)
                            if (padIdx in 0 until Smk37RgbProtocol.PAD_COUNT) {
                                val mode = state.activePreset.pads.firstOrNull { it.padIndex == padIdx }?.playbackMode ?: "ONE_SHOT"
                                if (mode == "HOLD" || state.activePreset.padKitId == "chromatic_pad") releasePadFeedback(padIdx)
                            }
                        } else {
                            _uiState.update { it.copy(activeNotes = it.activeNotes - event.note) }
                        }
                    }
''', 'MainViewModel MIDI pad note off visuals')
# Replace old single-pad timer + simple physical flash with per-pad synchronized state.
s = replace_once(s,
'''    private fun flashPhysicalPad(padIndex: Int) {
        val accent = accentForPad(padIndex, RgbLightingMode.TOUCH_REACTIVE)
        enqueuePadColorComponent(padIndex, accent.component, accent.highlightValue)
        viewModelScope.launch {
            delay(420L)
            val restored = accentForPad(padIndex, RgbLightingMode.TOUCH_REACTIVE)
            enqueuePadColorComponent(padIndex, restored.component, restored.originalValue)
        }
    }
''',
'''    private fun flashPhysicalPad(padIndex: Int, hold: Boolean = false) {
        val state = _uiState.value
        if (!state.isMidiConnected || !state.rgbModeIsTouchReactive()) return
        physicalPadFlashJobs.remove(padIndex)?.cancel()
        val accent = accentForPad(padIndex, RgbLightingMode.TOUCH_REACTIVE)
        enqueuePadColorComponent(padIndex, accent.component, accent.highlightValue)
        if (hold) {
            heldPhysicalPadFlashes.add(padIndex)
            return
        }
        heldPhysicalPadFlashes.remove(padIndex)
        physicalPadFlashJobs[padIndex] = viewModelScope.launch {
            delay(420L)
            physicalPadFlashJobs.remove(padIndex)
            if (padIndex !in heldPhysicalPadFlashes) restorePhysicalPad(padIndex)
        }
    }

    private fun restorePhysicalPad(padIndex: Int) {
        if (!_uiState.value.isMidiConnected || !_uiState.value.rgbModeIsTouchReactive()) return
        val restored = accentForPad(padIndex, RgbLightingMode.TOUCH_REACTIVE)
        enqueuePadColorComponent(padIndex, restored.component, restored.originalValue)
    }

    private fun releasePhysicalPad(padIndex: Int) {
        physicalPadFlashJobs.remove(padIndex)?.cancel()
        if (heldPhysicalPadFlashes.remove(padIndex)) restorePhysicalPad(padIndex)
    }

    private fun releasePadFeedback(padIndex: Int) {
        padFlashJobs.remove(padIndex)?.cancel()
        heldPadFlashes.remove(padIndex)
        loopingPadFlashes.remove(padIndex)
        _uiState.update { state ->
            val active = state.activePadFlashes - padIndex
            state.copy(activePadFlashes = active, lastTriggeredPad = active.lastOrNull())
        }
        releasePhysicalPad(padIndex)
    }
''', 'physical pad flash helper')
s = replace_once(s,
'''    private fun flashPadVisual(padIndex: Int) {
        padFlashJob?.cancel()
        _uiState.update { it.copy(lastTriggeredPad = padIndex) }
        padFlashJob = viewModelScope.launch {
            delay(180L)
            _uiState.update { it.copy(lastTriggeredPad = null) }
        }
    }
''',
'''    private fun flashPadVisual(padIndex: Int, hold: Boolean = false) {
        if (padIndex !in 0 until Smk37RgbProtocol.PAD_COUNT) return
        padFlashJobs.remove(padIndex)?.cancel()
        if (hold) heldPadFlashes.add(padIndex) else heldPadFlashes.remove(padIndex)
        _uiState.update { state ->
            val active = state.activePadFlashes + padIndex
            state.copy(activePadFlashes = active, lastTriggeredPad = padIndex)
        }
        if (!hold) {
            padFlashJobs[padIndex] = viewModelScope.launch {
                delay(420L)
                padFlashJobs.remove(padIndex)
                if (padIndex !in heldPadFlashes) {
                    _uiState.update { state ->
                        val active = state.activePadFlashes - padIndex
                        state.copy(activePadFlashes = active, lastTriggeredPad = active.lastOrNull())
                    }
                }
            }
        }
    }
''', 'per-pad visual timer')
s = s.replace('padFlashJob?.cancel()', 'padFlashJobs.values.forEach { it.cancel() }\n        physicalPadFlashJobs.values.forEach { it.cancel() }')
put(p, s)

# 4) UI reflects all simultaneous active pads; never collapse the state to one flash.
p, s = read('app/src/main/java/com/smk37/companion/ui/StageScreen.kt')
s = replace_once(s, '                                    lastTriggeredPad = uiState.lastTriggeredPad,\n',
                 '                                    lastTriggeredPad = uiState.lastTriggeredPad,\n                                    activePadFlashes = uiState.activePadFlashes,\n',
                 'StageScreen active pad pass-through')
put(p, s)

p, s = read('app/src/main/java/com/smk37/companion/ui/components/DrumPadGrid.kt')
s = replace_once(s, '    lastTriggeredPad: Int?,\n    animatedPadIndex: Int?,\n',
                 '    lastTriggeredPad: Int?,\n    activePadFlashes: Set<Int> = emptySet(),\n    animatedPadIndex: Int?,\n',
                 'DrumPadGrid active pad parameter')
s = replace_once(s, '                        val isFlashing = lastTriggeredPad == padIndex\n',
                 '                        val isFlashing = padIndex in activePadFlashes || lastTriggeredPad == padIndex\n',
                 'DrumPadGrid simultaneous active pads')
put(p, s)

# 5) K binding labels show channel + source port to make Learn diagnostics explicit.
p, s = read('app/src/main/java/com/smk37/companion/ui/components/GlobalKnobControlSection.kt')
s = replace_once(s,
'''                        it.startsWith("CC:") -> "CC ${it.substringAfter(':')}"
''',
'''                        it.startsWith("CC:") -> {
                            val parts = it.split(':')
                            when (parts.size) {
                                3 -> "CC ${parts[2]} · CH ${(parts[1].toIntOrNull() ?: -1) + 1}"
                                4 -> "CC ${parts[3]} · CH ${(parts[2].toIntOrNull() ?: -1) + 1} · P${(parts[1].toIntOrNull() ?: -1) + 1}"
                                else -> "CC ${parts.getOrNull(1) ?: "?"}"
                            }
                        }
''', 'GlobalKnobControlSection scoped binding label')
put(p, s)

# 6) Startup sound is enabled by default for new installs. A user's explicit saved
# preference remains respected.
p, s = read('app/src/main/java/com/smk37/companion/data/PresetDataStore.kt')
# Previous replacement changed the two default-flow/backup locations; ensure both defaults are true.
s = s.replace('startupSoundEnabled = prefs[KEY_STARTUP_SOUND_ENABLED] ?: false',
              'startupSoundEnabled = prefs[KEY_STARTUP_SOUND_ENABLED] ?: true')
put(p, s)

print('SMK37 v55 source transformations applied successfully')
