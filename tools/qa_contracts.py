from pathlib import Path
import re
import unittest

ROOT = Path(__file__).resolve().parents[1]
SRC = ROOT / "app/src/main/java/com/smk37/companion"


def read(relative):
    path = SRC / relative
    if not path.exists():
        raise AssertionError(f"Required source file is missing: {path}")
    return path.read_text(encoding="utf-8")


class Smk37SourceContracts(unittest.TestCase):
    def test_sixteen_pad_model_and_hardware_contract(self):
        model = read("data/PresetModels.kt")
        rgb = read("midi/Smk37RgbProtocol.kt")
        self.assertIn("return List(16)", model)
        self.assertRegex(rgb, r"const val PAD_COUNT\s*=\s*16")
        self.assertIn("require(padIndex in 0 until PAD_COUNT)", rgb)

    def test_eight_performance_layers_and_both_fader_banks(self):
        model = read("data/PresetModels.kt")
        vm = read("ui/MainViewModel.kt")
        catalog = read("data/PerformanceLayerCatalog.kt")
        self.assertRegex(
            model,
            r"layerPrograms:\s*List<Int>\s*=\s*listOf\(-1,\s*89,\s*4,\s*33,\s*48,\s*52,\s*19,\s*90\)",
        )
        self.assertIn("LAYER_COUNT = 8", catalog)
        self.assertRegex(
            model,
            r"layerVolumes:\s*List<Float>\s*=\s*listOf\(0\.85f,\s*0f,\s*0f,\s*0f,\s*0f,\s*0f,\s*0f,\s*0f\)",
        )
        self.assertIn("fun setFaderLayerTarget", vm)
        self.assertIn("fun setFaderLayerBank", vm)
        self.assertIn("val targets = List(4) { index -> index + (bank * 4) }", vm)
        self.assertIn('Banco de faders 1–4 ativado', vm)
        self.assertIn('Banco de faders 5–8 ativado', vm)

    def test_fader_assignment_is_unique_and_bounded(self):
        vm = read("ui/MainViewModel.kt")
        store = read("data/PresetDataStore.kt")
        assignment = read("data/FaderLayerAssignments.kt")
        self.assertIn(
            "faderIndex !in 0..3 || targetLayer !in 0 until PerformanceLayerCatalog.LAYER_COUNT",
            vm,
        )
        self.assertIn("FaderLayerAssignments.assign", vm)
        self.assertIn("val displacedFader = targets.indexOf(targetLayer)", assignment)
        self.assertIn("val claimed = mutableSetOf<String>()", store)
        self.assertIn("val uniqueGlobals = globals.map", store)

    def test_midi_learn_tracks_port_channel_and_controller(self):
        vm = read("ui/MainViewModel.kt")
        midi = read("midi/MidiController.kt")
        self.assertIn(
            'val ccBinding = "CC:${event.sourcePortIndex}:${event.channel}:${event.controller}"',
            vm,
        )
        self.assertIn("lastMidiInputMessage", vm)
        self.assertIn("duplicateMidiWindowNanos = 12_000_000L", midi)
        self.assertIn("MidiEventDeduplicator", midi)

    def test_sustain_cc64_is_forwarded_to_the_instrument_engine(self):
        vm = read("ui/MainViewModel.kt")
        routing = read("midi/MidiPerformanceRouting.kt")
        native = (ROOT / "app/src/main/cpp/AudioEngine.cpp").read_text(encoding="utf-8")
        self.assertIn("SUSTAIN_CC = 64", routing)
        self.assertIn("MidiPerformanceRouting.shouldForwardControlChange(event.controller)", vm)
        self.assertIn(
            "audioEngine.controlChange(event.channel, event.controller, event.value)",
            vm,
        )
        self.assertIn("tsf_channel_midi_control", native)

    def test_14_bit_pitch_bend_reaches_the_audio_callback(self):
        vm = read("ui/MainViewModel.kt")
        routing = read("midi/MidiPerformanceRouting.kt")
        wrapper = read("audio/NativeAudioEngine.kt")
        header = (ROOT / "app/src/main/cpp/AudioEngine.h").read_text(encoding="utf-8")
        native = (ROOT / "app/src/main/cpp/AudioEngine.cpp").read_text(encoding="utf-8")
        jni = (ROOT / "app/src/main/cpp/native-lib.cpp").read_text(encoding="utf-8")
        self.assertIn("audioEngine.setPitchBend(pitchBend)", vm)
        self.assertIn("audioEngine.setPitchBend(StudioFeatureLogic.combinedPitchBend(8192", vm)
        self.assertIn("value.coerceIn(0, 16_383)", routing)
        self.assertIn("nativeSetPitchBend(nativeHandle, value.coerceIn(0, 16_383))", wrapper)
        self.assertIn("void setPitchBend(int value)", header)
        self.assertIn("mPitchBendValue{8192}", header)
        self.assertIn("engine->setPitchBend(value)", jni)
        self.assertIn("mPitchBendValue.load(std::memory_order_acquire)", native)
        self.assertIn("tsf_channel_set_pitchwheel(synth, 0, pitchWheel)", native)
        self.assertIn("tsf_channel_set_pitchrange(synth, 0, 2.0f)", native)
        self.assertIn("kVibratoWheelDepth = 819.1f", native)

    def test_preset_storage_is_backward_tolerant_and_persistent(self):
        store = read("data/PresetDataStore.kt")
        self.assertIn("ignoreUnknownKeys = true", store)
        self.assertIn("json.decodeFromString<List<CompanionPreset>>(raw)", store)
        self.assertIn(
            "json.encodeToString(presets.map(PresetLayerMigration::normalize))",
            store,
        )
        self.assertIn('stringPreferencesKey("presets_json")', store)

    def test_usb_audio_recovery_contract_exists(self):
        audio = read("audio/InstrumentAudioFocus.kt")
        vm = read("ui/MainViewModel.kt")
        self.assertIn("registerAudioDeviceCallback", audio)
        self.assertIn("resolveSmkUsbOutput", audio)
        self.assertIn("fun restartAudioEngine()", vm)
        self.assertIn("audioEngine.allNotesOff()", vm)

    def test_independent_effects_are_saved_and_rendered_per_instrument(self):
        model = read("data/PresetModels.kt")
        vm = read("ui/MainViewModel.kt")
        native = read("audio/NativeAudioEngine.kt")
        stage = read("ui/StageScreen.kt")
        main = (ROOT / "app/src/main/java/com/smk37/companion/MainActivity.kt").read_text(encoding="utf-8")
        cpp_root = ROOT / "app/src/main/cpp"
        header = (cpp_root / "AudioEngine.h").read_text(encoding="utf-8")
        cpp = (cpp_root / "AudioEngine.cpp").read_text(encoding="utf-8")
        jni = (cpp_root / "native-lib.cpp").read_text(encoding="utf-8")
        self.assertIn("data class LayerFxPreset", model)
        self.assertIn("layerEffects: List<LayerFxPreset>", model)
        self.assertIn("fun setLayerEffects(", vm)
        self.assertIn("preset.layerEffects.getOrNull(layer)", vm)
        self.assertIn("fun setLayerEffects(", native)
        self.assertIn("nativeSetLayerEffects", jni)
        self.assertIn("void setLayerEffects(", header)
        self.assertIn("void AudioEngine::renderInsertEffects", cpp)
        self.assertIn("renderInsertEffects(mLayerFx[layer]", cpp)
        self.assertIn("renderPadVoices(mPadRenderBuffers, numFrames)", cpp)
        self.assertIn("renderInsertEffects(fx, padBuffer.data(), numFrames)", cpp)
        self.assertIn("void setPadEffects(", header)
        self.assertIn("nativeSetPadEffects", native)
        self.assertIn("nativeSetPadEffects", jni)
        self.assertIn("std::array<tsf*, NUM_PADS> mPadTsfs", header)
        self.assertIn("void AudioEngine::rebuildPadSynthsLocked()", cpp)
        self.assertIn("tsf_channel_note_on(padSynth, channel, drumNote, velFloat)", cpp)
        self.assertIn("tsf_channel_note_off(padSynth, channel, drumNote)", cpp)
        self.assertIn("tsf_render_float(mPadTsfs[pad], padBuffer.data(), numFrames, 1)", cpp)
        self.assertIn("tsf_copy(mTsf)", cpp)
        self.assertIn("LayerEffectsSection(", stage)
        self.assertIn("onLayerEffectsChange = viewModel::setLayerEffects", main)

    def test_drum_pads_have_their_own_workspace_and_keep_all_16_pads(self):
        navigation = read("ui/WorkspaceNavigation.kt")
        stage = read("ui/StageScreen.kt")
        grid = read("ui/components/DrumPadGrid.kt")
        self.assertIn('PADS("Pads"', navigation)
        self.assertIn("WorkspaceSection.PADS ->", stage)
        self.assertIn("DrumPadGrid(", stage)
        self.assertIn("PadKitLibrarySection(", stage)
        self.assertIn("fun DrumPadGrid(", grid)

    def test_mixer_and_effects_have_distinct_workspace_destinations(self):
        stage = read("ui/StageScreen.kt")
        navigation = read("ui/WorkspaceNavigation.kt")
        effects = read("ui/components/LayerEffectsSection.kt")
        self.assertIn("WorkspaceSection.MIXER_E_FX ->", stage)
        self.assertIn("WorkspaceSection.EFEITOS ->", stage)
        self.assertIn('EFEITOS("Efeitos", "FX", Icons.Default.Tune)', navigation)
        self.assertIn("effectsWorkspaceTab", stage)
        self.assertIn('listOf("FX POR CAMADA", "FX MASTER")', stage)
        self.assertIn("when (effectsWorkspaceTab)", stage)
        self.assertIn("FaderLayerMixerSection(", stage)
        for group in ("DELAY", "SPACE", "MOTION", "TONE"):
            self.assertIn("LayerFxGroup." + group, effects)
        self.assertIn("rememberSaveable", effects)
        self.assertIn("horizontalScroll", effects)

    def test_system_and_sound_workspaces_are_separated_and_persistent(self):
        stage = read("ui/StageScreen.kt")
        navigation = read("ui/WorkspaceNavigation.kt")
        synth = read("ui/components/SynthSection.kt")
        effects = read("ui/components/EffectsSection.kt")
        self.assertIn("private fun SystemSettingsTabs", stage)
        self.assertIn("systemWorkspaceTab", stage)
        for section in ("CONEXÃO E ÁUDIO", "CONTROLADORES MIDI", "DADOS E LICENÇAS"):
            self.assertIn(section, stage)
        for section in ("Áudio", "MIDI", "Dados"):
            self.assertIn(section, stage)
        self.assertIn("RGB(\"RGB\"", navigation)
        self.assertIn("fun WorkspaceNavigationBar(", navigation)
        self.assertIn("fun WorkspaceNavigationRail(", navigation)
        self.assertIn('shortLabel: String', navigation)
        self.assertIn("Modifier.weight(1f)", navigation)
        self.assertIn("shadowElevation = 8.dp", navigation)
        self.assertIn("Surface(", navigation)
        self.assertIn("when (soundWorkspaceTab)", synth)
        self.assertIn('listOf("Biblioteca", "Packs", "Teclado")', synth)
        self.assertIn("rememberSaveable", synth)
        self.assertIn("rememberSaveable", effects)
        self.assertIn("horizontalScroll", effects)

    def test_mixer_uses_adaptive_one_two_or_four_column_fader_layout(self):
        mixer = read("ui/components/FaderLayerMixerSection.kt")
        self.assertIn("val columns = when", mixer)
        self.assertIn("maxWidth < 560.dp -> 1", mixer)
        self.assertIn("maxWidth < 1040.dp -> 2", mixer)
        self.assertIn("else -> 4", mixer)

    def test_palco_pads_and_rgb_use_focused_subworkspaces(self):
        stage = read("ui/StageScreen.kt")
        rgb = read("ui/RgbControlScreen.kt")
        self.assertIn("stageWorkspaceTab", stage)
        self.assertIn('listOf("APRESENTAÇÃO", "FERRAMENTAS")', stage)
        self.assertIn("padWorkspaceTab", stage)
        self.assertIn('listOf("MATRIZ DE PERFORMANCE", "KITS E SAMPLES")', stage)
        self.assertIn("rgbWorkspaceTab", rgb)
        self.assertIn('listOf("EFEITOS E ANIMAÇÕES", "CORES DOS PADS")', rgb)
        self.assertIn('if (rgbWorkspaceTab == 0)', rgb)
        self.assertIn('if (rgbWorkspaceTab == 1)', rgb)
        self.assertIn("selectedEffectGroupName", rgb)
        self.assertIn("rememberSaveable", rgb)
        self.assertIn("import androidx.compose.foundation.horizontalScroll", rgb)
        self.assertIn("import androidx.compose.foundation.rememberScrollState", rgb)
        self.assertIn("for (row in 0 until 4)", rgb)
        self.assertIn("for (col in 0 until 4)", rgb)

    def test_mobile_first_shared_workspace_map_is_canonical(self):
        navigation = read("ui/WorkspaceNavigation.kt")
        stage = read("ui/StageScreen.kt")
        self.assertIn('TOCAR("Palco"', navigation)
        self.assertIn('SONS("Timbres"', navigation)
        self.assertIn('PADS("Pads"', navigation)
        self.assertIn('MIXER_E_FX("Mixer"', navigation)
        self.assertIn('EFEITOS("Efeitos"', navigation)
        self.assertIn('RGB("RGB"', navigation)
        self.assertIn('AJUSTES("Sistema"', navigation)
        self.assertIn("WorkspaceSection.RGB ->", stage)
        self.assertIn('val labels = listOf("Áudio", "MIDI", "Dados", "Estúdio")', stage)
        self.assertIn("WorkspaceSection.AJUSTES ->", stage)

    def test_studio_preferences_are_wired_to_live_midi_paths(self):
        vm = read("ui/MainViewModel.kt")
        stage = read("ui/StageScreen.kt")
        prefs = read("ui/components/StudioPreferencesSection.kt")
        self.assertIn("dataStore.studioPreferencesFlow", vm)
        self.assertIn("setPhysicalFaderVolume", vm)
        self.assertIn("applyConfiguredPedal", vm)
        self.assertIn("calibratedVelocity", vm)
        self.assertIn("combinedPitchBend", vm)
        self.assertIn("studioPreferences.energySaver", vm)
        self.assertIn("StudioPreferencesSection", stage)
        self.assertIn("CHECKLIST PRÉ-SHOW", prefs)
        self.assertIn("AJUDA OFFLINE", prefs)

    def test_preset_undo_redo_history_is_bounded_and_connected(self):
        vm = read("ui/MainViewModel.kt")
        stage = read("ui/StageScreen.kt")
        editor = (SRC / "ui/components/SongEditorSection.kt").read_text(encoding="utf-8")
        self.assertIn("presetUndo", vm)
        self.assertIn("presetRedo", vm)
        self.assertIn("if (presetUndo.size >= 30)", vm)
        self.assertIn("fun undoPresetChange()", vm)
        self.assertIn("fun redoPresetChange()", vm)
        self.assertIn("onUndoPreset = viewModel::undoPresetChange", (ROOT / "app/src/main/java/com/smk37/companion/MainActivity.kt").read_text(encoding="utf-8"))
        self.assertIn("onClick = onUndo", editor)
        self.assertIn("onClick = onRedo", editor)

    def test_effect_scene_transitions_are_interpolated_and_cancellable(self):
        vm = read("ui/MainViewModel.kt")
        self.assertIn("private var sceneTransitionJob: Job? = null", vm)
        self.assertIn("sceneTransitionJob?.cancel()", vm)
        self.assertIn("val steps = 16", vm)
        self.assertIn("StudioFeatureLogic.interpolate(from.delayMix, scenePreset.delayMix, t)", vm)
        self.assertIn("lastAudibleScenePreset = frame", vm)

    def test_low_battery_warning_uses_android_battery_broadcast(self):
        activity = (ROOT / "app/src/main/java/com/smk37/companion/MainActivity.kt").read_text(encoding="utf-8")
        self.assertIn("Intent.ACTION_BATTERY_CHANGED", activity)
        self.assertIn("BatteryManager.EXTRA_LEVEL", activity)
        self.assertIn("phoneBatteryPercent in 0..15", activity)
        self.assertIn("!phoneBatteryCharging", activity)

    def test_song_editor_chord_detection_and_rhythm_training_are_connected(self):
        vm = read("ui/MainViewModel.kt")
        stage = read("ui/StageScreen.kt")
        self.assertIn("fun updateSongPreset", vm)
        self.assertIn("transposeSemitones", vm)
        self.assertIn("updateDetectedChord", vm)
        self.assertIn("recognizeChord", vm)
        self.assertIn("fun registerRhythmTap", vm)
        self.assertIn("rhythmAssessment", vm)
        self.assertIn("SongEditorSection", stage)
        self.assertIn("RhythmTrainingSection", stage)
        self.assertIn("detectedChordLabel", stage)

    def test_phone_tablet_layout_breakpoints_are_present(self):
        stage = read("ui/StageScreen.kt")
        self.assertIn("BoxWithConstraints", stage)
        self.assertIn("maxWidth", stage)
        self.assertIn("maxHeight", stage)


    def test_studio_redesign_replaces_legacy_dashboard_layout(self):
        stage = read("ui/StageScreen.kt")
        top_bar = read("ui/components/TopConnectionBar.kt")
        synth = read("ui/components/SynthSection.kt")
        mixer = read("ui/components/FaderLayerMixerSection.kt")
        self.assertIn("HomeMetric(", stage)
        self.assertIn("CENA DE PERFORMANCE", stage)
        self.assertIn("STUDIO  /  ", stage)
        self.assertIn("SMK37 STUDIO", top_bar)
        self.assertIn("CATÁLOGO DE INSTRUMENTOS", synth)
        self.assertIn("Camadas 1–4", mixer)

    def test_compose_workspace_helpers_are_top_level_and_well_typed(self):
        rgb = read("ui/RgbControlScreen.kt")
        navigation = read("ui/WorkspaceNavigation.kt")
        synth = read("ui/components/SynthSection.kt")
        self.assertIn("import androidx.compose.ui.text.font.FontWeight", rgb)
        self.assertIn("\n}\n\n@Composable\nprivate fun RgbHardwarePreview(", rgb)
        self.assertIn("import androidx.compose.ui.unit.sp", navigation)
        self.assertIn("letterSpacing = 1.2.sp", navigation)
        self.assertIn("\n}\n\nprivate fun presetMatchesCategory(", synth)


    def test_aftertouch_reaches_channel_and_individual_pad_audio_paths(self):
        vm = read("ui/MainViewModel.kt")
        routing = read("midi/MidiPerformanceRouting.kt")
        wrapper = read("audio/NativeAudioEngine.kt")
        header = (ROOT / "app/src/main/cpp/AudioEngine.h").read_text(encoding="utf-8")
        native = (ROOT / "app/src/main/cpp/AudioEngine.cpp").read_text(encoding="utf-8")
        jni = (ROOT / "app/src/main/cpp/native-lib.cpp").read_text(encoding="utf-8")
        self.assertIn("audioEngine.setChannelAftertouch(event.channel, event.pressure)", vm)
        self.assertIn("MidiPerformanceRouting.padIndexForNote(event.channel, event.note)", vm)
        self.assertIn("audioEngine.setPadAftertouch(padIndex, event.pressure)", vm)
        self.assertIn("fun padIndexForNote(", routing)
        self.assertIn("fun setChannelAftertouch(channel: Int, pressure: Int)", wrapper)
        self.assertIn("fun setPadAftertouch(padIndex: Int, pressure: Int)", wrapper)
        self.assertIn("fun resetAftertouch()", wrapper)
        self.assertIn("void setChannelAftertouch(int channel, int pressure)", header)
        self.assertIn("void setPadAftertouch(int padIndex, int pressure)", header)
        self.assertIn("mChannelAftertouchValue.load", native)
        self.assertIn("mPadChannelAftertouchValue", header)
        self.assertIn("if (channel == mPadMidiChannel.load", native)
        self.assertIn("scratch[sample] * channelAftertouchGain", native)
        self.assertIn("mPadAftertouchValues[voice.padIndex].load", native)
        self.assertIn("std::max(polyPressure, channelPressure)", native)
        self.assertIn("* aftertouchGain", native)
        self.assertIn("engine->setChannelAftertouch(channel, pressure)", jni)
        self.assertIn("engine->setPadAftertouch(padIndex, pressure)", jni)
        self.assertIn("engine->resetAftertouch()", jni)
        self.assertIn("audioEngine.resetAftertouch()", vm)


    def test_realtime_callback_has_no_mutexes_and_drains_midi_commands(self):
        native = (ROOT / "app/src/main/cpp/AudioEngine.cpp").read_text(encoding="utf-8")
        start = native.index("oboe::DataCallbackResult AudioEngine::onAudioReady(")
        end = native.index("void AudioEngine::onErrorAfterClose(", start)
        callback = native[start:end]
        pad_start = native.index("void AudioEngine::renderPadVoices(")
        pad_end = native.index("namespace {", pad_start)
        pad_renderer = native[pad_start:pad_end]

        self.assertIn("processAudioCommands();", callback)
        self.assertIn("mAudioMutationRequested.load", callback)
        self.assertIn("mAudioCallbackActive.store(true", callback)
        self.assertIn("mAudioCallbackActive.store(false", callback)
        self.assertNotIn("mSynthMutex", callback)
        self.assertNotIn("mPadMutex", callback)
        self.assertNotIn("std::lock_guard", callback)
        self.assertNotIn("std::lock_guard", pad_renderer)
        self.assertNotIn("mPadMutex", pad_renderer)

    def test_midi_mutations_are_enqueued_and_resource_swaps_pause_callback(self):
        native = (ROOT / "app/src/main/cpp/AudioEngine.cpp").read_text(encoding="utf-8")
        header = (ROOT / "app/src/main/cpp/AudioEngine.h").read_text(encoding="utf-8")
        queue = (ROOT / "app/src/main/cpp/RealtimeCommandQueue.h").read_text(encoding="utf-8")

        def function_body(signature, next_signature):
            begin = native.index(signature)
            end = native.index(next_signature, begin + len(signature))
            return native[begin:end]

        for body in (
            function_body("void AudioEngine::noteOn(", "void AudioEngine::noteOff("),
            function_body("void AudioEngine::noteOff(", "void AudioEngine::processNoteOn("),
            function_body("void AudioEngine::controlChange(", "void AudioEngine::allNotesOff("),
            function_body("void AudioEngine::allNotesOff(", "void AudioEngine::setPitchBend("),
        ):
            self.assertIn("enqueueAudioCommand", body)
            self.assertNotIn("tsf_channel_", body)
            self.assertNotIn("std::lock_guard", body)

        for signature, next_signature in (
            ("bool AudioEngine::loadSoundFontFromPath(", "bool AudioEngine::loadSoundFontFromBytes("),
            ("bool AudioEngine::loadSoundFontFromBytes(", "int AudioEngine::getPresetCount()"),
            ("bool AudioEngine::loadPadWavFromPath(", "bool AudioEngine::loadPadWavFromBytes("),
            ("bool AudioEngine::loadPadWavFromBytes(", "bool AudioEngine::loadBuiltinPadKit("),
            ("bool AudioEngine::setLayerProgram(", "void AudioEngine::setLayerOctaveShift("),
        ):
            self.assertIn("AudioMutationGuard mutation", function_body(signature, next_signature))

        self.assertIn("RealtimeCommandQueue<AudioCommand, 2048>", header)
        self.assertIn("bool tryPush(", queue)
        self.assertIn("bool tryPop(", queue)
        self.assertNotIn("std::mutex", queue)
        self.assertNotIn("new ", queue)





if __name__ == "__main__":
    result = unittest.main(verbosity=2, exit=False)
    raise SystemExit(0 if result.result.wasSuccessful() else 1)
