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

    def test_pads_have_a_dedicated_workspace_without_removing_grid(self):
        navigation = source("ui/WorkspaceNavigation.kt")
        stage = source("ui/StageScreen.kt")
        self.assertIn('PADS("Pads"', navigation)
        self.assertIn("WorkspaceSection.PADS ->", stage)
        self.assertIn("DrumPadGrid(", stage)
        self.assertIn("PadKitLibrarySection(", stage)

if __name__ == "__main__":
    unittest.main(verbosity=2)
