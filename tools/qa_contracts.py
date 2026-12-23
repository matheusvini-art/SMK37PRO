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

    def test_default_eight_performance_layers(self):
        model = read("data/PresetModels.kt")
        self.assertRegex(model, r"layerPrograms:\s*List<Int>\s*=\s*listOf\(-1,\s*89,\s*4,\s*33,\s*48,\s*52,\s*19,\s*90\)")
        self.assertRegex(model, r"layerVolumes:\s*List<Float>\s*=\s*listOf\(0\.85f,\s*0f,\s*0f,\s*0f,\s*0f,\s*0f,\s*0f,\s*0f\)")
        self.assertIn("fun setFaderLayerTarget", read("ui/MainViewModel.kt"))

    def test_fader_assignment_is_unique_and_bounded(self):
        vm = read("ui/MainViewModel.kt")
        store = read("data/PresetDataStore.kt")
        self.assertIn("faderIndex !in 0..3 || targetLayer !in 0 until PerformanceLayerCatalog.LAYER_COUNT", vm)
        self.assertIn("val displacedFader = targets.indexOf(targetLayer)", vm)
        self.assertIn("val claimed = mutableSetOf<String>()", store)
        self.assertIn("val uniqueGlobals = globals.map", store)

    def test_midi_learn_tracks_port_channel_and_controller(self):
        vm = read("ui/MainViewModel.kt")
        self.assertIn('val ccBinding = "CC:${event.sourcePortIndex}:${event.channel}:${event.controller}"', vm)
        self.assertIn("lastMidiInputMessage", vm)
        self.assertIn("duplicateMidiWindowNanos = 12_000_000L", read("midi/MidiController.kt"))
        self.assertIn("MidiEventDeduplicator", read("midi/MidiController.kt"))

    def test_preset_storage_is_backward_tolerant_and_persistent(self):
        store = read("data/PresetDataStore.kt")
        self.assertIn("ignoreUnknownKeys = true", store)
        self.assertIn("json.decodeFromString<List<CompanionPreset>>(raw)", store)
        self.assertIn("json.encodeToString(presets)", store)
        self.assertIn('stringPreferencesKey("presets_json")', store)

    def test_midi_connection_is_idempotent_and_recovers(self):
        midi = read("midi/MidiController.kt")
        self.assertIn("pendingOpenDeviceId == info.id", midi)
        self.assertIn("private fun scheduleReconnect()", midi)
        self.assertIn("outputPortCount", midi)
        self.assertIn("openedPorts.isEmpty()", midi)
        self.assertIn("private fun deviceIdentity(info: MidiDeviceInfo)", midi)
        self.assertNotIn("?: rawDevices.firstOrNull()", midi)
        dedup = read("midi/MidiEventDeduplicator.kt")
        self.assertIn("previous!!.sourcePorts.add(sourcePortIndex)", dedup)
        self.assertIn("midiEventDeduplicator.clear()", midi)

    def test_shared_audio_focus_is_single_and_does_not_restart_on_resume(self):
        focus = read("audio/InstrumentAudioFocus.kt")
        main = (ROOT / "app/src/main/java/com/smk37/companion/MainActivity.kt").read_text(encoding="utf-8")
        studio = (ROOT / "app/src/main/java/com/smk37/companion/StudioRecorderActivity.kt").read_text(encoding="utf-8")
        self.assertIn("scheduleRouteRefresh(forceStart = false)", focus)
        self.assertIn("SharedInstrumentAudioFocus.get(this)", main)
        self.assertIn("SharedInstrumentAudioFocus.get(this)", studio)
        self.assertIn("private var current: InstrumentAudioFocus?", read("audio/SharedInstrumentAudioFocus.kt"))

    def test_usb_audio_recovery_contract_exists(self):
        audio = read("audio/InstrumentAudioFocus.kt")
        vm = read("ui/MainViewModel.kt")
        self.assertIn("registerAudioDeviceCallback", audio)
        self.assertIn("resolveSmkUsbOutput", audio)
        self.assertIn("fun restartAudioEngine()", vm)
        self.assertIn("audioEngine.allNotesOff()", vm)

    def test_app_performance_model_and_processor(self):
        model = read("data/PresetModels.kt")
        processor = read("performance/PerformanceNoteProcessor.kt")
        self.assertIn("data class SequencerPattern", model)
        self.assertIn("fun defaultEight()", model)
        self.assertIn("List(64) { List(16) { 0 } }", model)
        for field in (
            "arpeggiatorEnabled", "arpeggiatorMode", "arpeggiatorDivision",
            "arpeggiatorOctaves", "arpeggiatorSwing", "arpeggiatorHold",
            "noteRepeatEnabled", "scaleEnabled", "scaleRoot", "scaleType",
            "chordType", "sequencerPatterns"
        ):
            self.assertIn(field, model)
        for method in ("quantize(", "chordNotes(", "arpeggioSequence(", "stepDurationMs("):
            self.assertIn(method, processor)

    def test_diagnostics_history_hardware_probes_and_export(self):
        vm = read("ui/MainViewModel.kt")
        state = vm[vm.index("data class MainUiState"):vm.index("class MainViewModel")]
        stage = read("ui/StageScreen.kt")
        activity = (ROOT / "app/src/main/java/com/smk37/companion/MainActivity.kt").read_text(encoding="utf-8")
        diagnostics = read("ui/components/DiagnosticsSection.kt")
        midi = read("midi/MidiController.kt")
        self.assertIn("val midiEventLog: List<String>", state)
        self.assertIn("private fun recordMidiEvent(event: MidiEvent)", vm)
        self.assertIn("event.sourcePortIndex", vm)
        self.assertIn("duplicateMidiWindowNanos", midi)
        self.assertIn("fun testAudioOutput()", vm)
        self.assertIn("fun testLedOutput()", vm)
        self.assertIn("fun buildDiagnosticsReport()", vm)
        self.assertIn("DiagnosticsSection(", stage)
        self.assertIn("onExportDiagnostics: () -> Unit", stage)
        self.assertIn("val diagnosticsExportLauncher", activity)
        self.assertIn("onExportDiagnostics = {", activity)
        self.assertIn("EXPORTAR RELATÓRIO DE DIAGNÓSTICO", diagnostics)
        self.assertIn("TESTE DOS FADERS", diagnostics)
        self.assertIn("audioOutputRoutes", diagnostics)
        self.assertIn("Automática · SMK USB / Android", diagnostics)
        self.assertIn("fun selectOutputRoute(deviceId: Int?)", read("audio/InstrumentAudioFocus.kt"))
        self.assertIn("manualRouteType", read("audio/InstrumentAudioFocus.kt"))
        self.assertIn("onSelectAudioRoute = audioFocus::selectOutputRoute", activity)

    def test_layer_mixer_controls_are_persisted_and_reach_native_audio(self):
        model = read("data/PresetModels.kt")
        vm = read("ui/MainViewModel.kt")
        native_api = read("audio/NativeAudioEngine.kt")
        engine_h = (ROOT / "app/src/main/cpp/AudioEngine.h").read_text(encoding="utf-8")
        engine_cpp = (ROOT / "app/src/main/cpp/AudioEngine.cpp").read_text(encoding="utf-8")
        jni = (ROOT / "app/src/main/cpp/native-lib.cpp").read_text(encoding="utf-8")
        mixer = read("ui/components/FaderLayerMixerSection.kt")
        for field in ("layerPans", "layerMutes", "layerSolos"):
            self.assertIn(field, model)
            self.assertIn(field, vm)
        for method in ("setLayerPan", "setLayerMute", "setLayerSolo", "setLayerMixerVolume"):
            self.assertIn("fun " + method, vm)
        for method in ("nativeSetLayerPan", "nativeSetLayerMute", "nativeSetLayerSolo"):
            self.assertIn(method, native_api)
            self.assertIn(method, jni)
        self.assertIn("setLayerPan", engine_h)
        self.assertIn("setLayerMute", engine_h)
        self.assertIn("setLayerSolo", engine_h)
        self.assertIn("tsf_channel_set_pan", engine_cpp)
        self.assertIn("effectiveLayerVolume", engine_cpp)
        self.assertIn("mLayerAppliedVolumes", engine_cpp)
        for control in ("onLayerVolumeChange", "onLayerPanChange", "onLayerMuteChange", "onLayerSoloChange"):
            self.assertIn(control, mixer)

    def test_performance_controls_are_wired_end_to_end(self):
        vm = read("ui/MainViewModel.kt")
        stage = read("ui/StageScreen.kt")
        activity = read("../MainActivity.kt") if (SRC.parent / "MainActivity.kt").exists() else (ROOT / "app/src/main/java/com/smk37/companion/MainActivity.kt").read_text(encoding="utf-8")
        ui = read("ui/components/PerformanceToolsSection.kt")
        for method in (
            "setArpeggiatorEnabled", "setArpeggiatorMode", "setArpeggiatorDivision",
            "setArpeggiatorOctaves", "setArpeggiatorSwing", "setArpeggiatorHold",
            "setNoteRepeatEnabled", "setScaleEnabled", "setScaleRoot",
            "setScaleType", "setChordType", "toggleSequencerPlayback",
            "toggleSequencerStep", "copySequencerPatternToNext", "movePresetInSetlist"
        ):
            self.assertIn("fun " + method, vm)
        self.assertIn("PerformanceToolsSection(", stage)
        self.assertIn("ShowModeSection(", stage)
        self.assertIn("onArpeggiatorEnabled = viewModel::setArpeggiatorEnabled", activity)
        self.assertIn("onToggleSequencerPlayback = viewModel::toggleSequencerPlayback", activity)
        self.assertIn("onCopySequencerPattern = viewModel::copySequencerPatternToNext", activity)
        self.assertIn("TAP TEMPO", ui)
        self.assertIn("triggerSequencerPad", vm)
        self.assertIn("onMovePresetInSetlist = viewModel::movePresetInSetlist", activity)
        self.assertNotIn("\\x24", ui)

if __name__ == "__main__":
    result = unittest.main(verbosity=2, exit=False)
    raise SystemExit(0 if result.result.wasSuccessful() else 1)
