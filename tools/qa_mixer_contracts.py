from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
JAVA = ROOT / "app/src/main/java/com/smk37/companion"

def source(path):
    file = JAVA / path
    if not file.exists():
        raise AssertionError(f"Missing required source: {file}")
    return file.read_text(encoding="utf-8")

class LayerMixerContracts(unittest.TestCase):
    def test_preset_schema_persists_all_layer_controls(self):
        model = source("data/PresetModels.kt")
        for field in ("layerPans", "layerMutes", "layerSolos"):
            self.assertIn(field, model)

    def test_viewmodel_restores_and_saves_all_layer_controls(self):
        vm = source("ui/MainViewModel.kt")
        for method in ("setLayerMixerVolume", "setLayerPan", "setLayerMute", "setLayerSolo", "scheduleLayerMixPersistence"):
            self.assertIn("fun " + method, vm)
        for field in ("faderPans", "faderMutes", "faderSolos"):
            self.assertIn(field, vm)
        for method in ("fun setLayerPan(", "fun setLayerMute(", "fun setLayerSolo("):
            self.assertIn(method, vm)

    def test_compose_controls_are_wired_to_viewmodel(self):
        stage = source("ui/StageScreen.kt")
        mixer = source("ui/components/FaderLayerMixerSection.kt")
        activity = (ROOT / "app/src/main/java/com/smk37/companion/MainActivity.kt").read_text(encoding="utf-8")
        for control in ("onLayerVolumeChange", "onLayerPanChange", "onLayerMuteChange", "onLayerSoloChange"):
            self.assertIn(control, stage)
            self.assertIn(control, mixer)
            self.assertIn("viewModel::" + {
                "onLayerVolumeChange":"setLayerMixerVolume",
                "onLayerPanChange":"setLayerPan",
                "onLayerMuteChange":"setLayerMute",
                "onLayerSoloChange":"setLayerSolo"
            }[control], activity)

    def test_jni_and_native_audio_engine_have_matching_mixer_api(self):
        kotlin = source("audio/NativeAudioEngine.kt")
        jni = (ROOT / "app/src/main/cpp/native-lib.cpp").read_text(encoding="utf-8")
        header = (ROOT / "app/src/main/cpp/AudioEngine.h").read_text(encoding="utf-8")
        cpp = (ROOT / "app/src/main/cpp/AudioEngine.cpp").read_text(encoding="utf-8")
        for name in ("nativeSetLayerPan", "nativeSetLayerMute", "nativeSetLayerSolo"):
            self.assertIn(name, kotlin)
            self.assertIn(name, jni)
        for name in ("setLayerPan", "setLayerMute", "setLayerSolo"):
            self.assertIn(name, header)
            self.assertIn(name, cpp)
        self.assertIn("tsf_channel_set_pan", cpp)
        self.assertIn("effectiveLayerVolume", cpp)
        self.assertIn("mLayerAppliedVolumes", cpp)

    def test_mixer_policy_has_deterministic_mute_solo_and_pan(self):
        rules = source("data/LayerMixerRules.kt")
        self.assertIn("fun normalizePan", rules)
        self.assertIn("fun effectiveVolume", rules)
        self.assertIn("muted || (anySolo && !solo)", rules)
        self.assertIn("mLayerMuted", (ROOT / "app/src/main/cpp/AudioEngine.cpp").read_text(encoding="utf-8"))

    def test_eight_layer_fader_targets(self):
        catalog = source("data/PerformanceLayerCatalog.kt")
        mixer = source("ui/components/FaderLayerMixerSection.kt")
        assignment = source("data/FaderLayerAssignments.kt")
        self.assertIn("LAYER_COUNT = 8", catalog)
        self.assertIn("ATMOSFERA", mixer)
        self.assertIn("selectedBank: Int", mixer)
        self.assertIn("targetLayer !in 0 until LAYER_COUNT", assignment)

    def test_insert_fx_are_independent_and_saved_per_instrument(self):
        model = source("data/PresetModels.kt")
        vm = source("ui/MainViewModel.kt")
        native = source("audio/NativeAudioEngine.kt")
        stage = source("ui/StageScreen.kt")
        main = (ROOT / "app/src/main/java/com/smk37/companion/MainActivity.kt").read_text(encoding="utf-8")
        header = (ROOT / "app/src/main/cpp/AudioEngine.h").read_text(encoding="utf-8")
        cpp = (ROOT / "app/src/main/cpp/AudioEngine.cpp").read_text(encoding="utf-8")
        jni = (ROOT / "app/src/main/cpp/native-lib.cpp").read_text(encoding="utf-8")
        self.assertIn("data class LayerFxPreset", model)
        self.assertIn("layerEffects: List<LayerFxPreset>", model)
        self.assertIn("fun setLayerEffects(", vm)
        self.assertIn("preset.layerEffects.getOrNull(layer)", vm)
        self.assertIn("fun setLayerEffects(", native)
        self.assertIn("nativeSetLayerEffects", jni)
        self.assertIn("void setLayerEffects(", header)
        self.assertIn("void AudioEngine::renderLayerEffects", cpp)
        self.assertIn("renderLayerEffects(layer", cpp)
        self.assertIn("tsf_copy(mTsf)", cpp)
        self.assertIn("LayerEffectsSection(", stage)
        self.assertIn("onLayerEffectsChange = viewModel::setLayerEffects", main)

    def test_mixer_exposes_learn_actions_for_physical_faders_and_knobs(self):
        stage = source("ui/StageScreen.kt")
        faders = source("ui/components/FaderLayerMixerSection.kt")
        knobs = source("ui/components/GlobalKnobControlSection.kt")
        self.assertIn("showFaderLearnControls = true", stage)
        self.assertIn("GlobalKnobControlSection(", stage)
        self.assertIn("onLearn = onLearnGlobalControl", stage)
        self.assertIn("showControllerSections || showFaderLearnControls", faders)
        self.assertIn('"APRENDER"', faders)
        self.assertIn("APRENDER K", knobs)
        self.assertIn("onClear(index)", knobs)

    def test_pads_have_a_dedicated_workspace_without_removing_grid(self):
        navigation = source("ui/WorkspaceNavigation.kt")
        stage = source("ui/StageScreen.kt")
        self.assertIn('PADS("Pads"', navigation)
        self.assertIn("WorkspaceSection.PADS ->", stage)
        self.assertIn("DrumPadGrid(", stage)
        self.assertIn("PadKitLibrarySection(", stage)

    def test_midi_sustain_pitch_bend_and_aftertouch_reach_audio_engine(self):
        vm = source("ui/MainViewModel.kt")
        native = source("audio/NativeAudioEngine.kt")
        cpp = (ROOT / "app/src/main/cpp/AudioEngine.cpp").read_text(encoding="utf-8")
        header = (ROOT / "app/src/main/cpp/AudioEngine.h").read_text(encoding="utf-8")
        jni = (ROOT / "app/src/main/cpp/native-lib.cpp").read_text(encoding="utf-8")
        self.assertIn("event.controller == 64", vm)
        self.assertIn("audioEngine.controlChange(event.channel, 64, event.value)", vm)
        self.assertIn("audioEngine.controlChange(event.channel, 11, event.pressure)", vm)
        self.assertIn("audioEngine.setPitchBend(event.value)", vm)
        self.assertIn("fun setPitchBend(value14: Int)", native)
        self.assertIn("nativeSetPitchBend", jni)
        self.assertIn("void setPitchBend(int value14)", header)
        self.assertIn("tsf_channel_set_pitchwheel(synth, 0, pitchWheel)", cpp)
        self.assertIn("tsf_channel_set_pitchrange(synth, 0, 2.0f)", cpp)
        self.assertIn("controller == 11", cpp)

    def test_soundfont_input_avoids_duplicate_whole_file_byte_arrays(self):
        native = source("audio/NativeAudioEngine.kt")
        self.assertIn("loadSoundFontStreamed(context, input)", native)
        self.assertIn("64 * 1024", native)
        self.assertIn("MAX_SOUNDFONT_BYTES", native)
        self.assertIn("nativeLoadSoundFontPath(nativeHandle, tempFile.absolutePath)", native)

    def test_midi_control_fixes_and_soundfont_stream_load_are_wired(self):
        vm = source("ui/MainViewModel.kt")
        native = source("audio/NativeAudioEngine.kt")
        cpp = (ROOT / "app/src/main/cpp/AudioEngine.cpp").read_text(encoding="utf-8")
        header = (ROOT / "app/src/main/cpp/AudioEngine.h").read_text(encoding="utf-8")
        jni = (ROOT / "app/src/main/cpp/native-lib.cpp").read_text(encoding="utf-8")
        self.assertIn("event.controller == 64", vm)
        self.assertIn("audioEngine.controlChange(event.channel, 64, event.value)", vm)
        self.assertIn("audioEngine.controlChange(event.channel, 11, event.pressure)", vm)
        self.assertIn("audioEngine.setPitchBend(event.value)", vm)
        self.assertIn("nativeSetPitchBend", native)
        self.assertIn("nativeSetPitchBend", jni)
        self.assertIn("void setPitchBend(int value14)", header)
        self.assertIn("tsf_channel_set_pitchwheel(synth, 0, pitchWheel)", cpp)
        self.assertIn("tsf_channel_set_pitchrange(synth, 0, 2.0f)", cpp)
        self.assertIn("loadSoundFontStreamed(context, input)", native)
        self.assertIn("nativeLoadSoundFontPath(nativeHandle, tempFile.absolutePath)", native)

    def test_per_pad_insert_fx_are_saved_and_processed_on_isolated_buses(self):
        model = source("data/PresetModels.kt")
        vm = source("ui/MainViewModel.kt")
        native = source("audio/NativeAudioEngine.kt")
        stage = source("ui/StageScreen.kt")
        activity = (ROOT / "app/src/main/java/com/smk37/companion/MainActivity.kt").read_text(encoding="utf-8")
        header = (ROOT / "app/src/main/cpp/AudioEngine.h").read_text(encoding="utf-8")
        cpp = (ROOT / "app/src/main/cpp/AudioEngine.cpp").read_text(encoding="utf-8")
        jni = (ROOT / "app/src/main/cpp/native-lib.cpp").read_text(encoding="utf-8")
        component = source("ui/components/PadEffectsSection.kt")
        self.assertIn("data class PadFxPreset", model)
        self.assertIn("effects: PadFxPreset = PadFxPreset()", model)
        self.assertIn("fun setPadEffects(", vm)
        self.assertIn("audioEngine.setPadEffects(", vm)
        self.assertIn("nativeSetPadEffects", native)
        self.assertIn("nativeSetPadEffects", jni)
        self.assertIn("void setPadEffects(", header)
        self.assertIn("std::array<LayerFxState, NUM_PADS> mPadFx", header)
        self.assertIn("void AudioEngine::renderPadEffects", cpp)
        self.assertIn("renderPadEffects(padIndex, scratch.data(), numFrames)", cpp)
        self.assertIn("mPadRenderBuffers[padIndex]", cpp)
        self.assertIn("FX POR PAD", stage)
        self.assertIn("PadEffectsSection(", stage)
        self.assertIn("onPadEffectsChange = viewModel::setPadEffects", activity)
        self.assertIn("Cada pad WAV", component)
        self.assertIn("barramento exclusivo deste pad", component)

if __name__ == "__main__":
    unittest.main(verbosity=2)
