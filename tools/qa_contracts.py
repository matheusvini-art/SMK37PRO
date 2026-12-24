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
        native = read("audio/NativeAudioEngine.kt")
        vm = read("ui/MainViewModel.kt")
        header = (ROOT / "app/src/main/cpp/AudioEngine.h").read_text(encoding="utf-8")
        cpp = (ROOT / "app/src/main/cpp/AudioEngine.cpp").read_text(encoding="utf-8")
        jni = (ROOT / "app/src/main/cpp/native-lib.cpp").read_text(encoding="utf-8")
        self.assertIn("registerAudioDeviceCallback", audio)
        self.assertIn("val preferredId = manualMatch?.id ?: -1", audio)
        self.assertIn("engine.getOutputDeviceId()", audio)
        self.assertIn("manualRouteNeedsOpen || removedManualRouteNeedsFallback", audio)
        self.assertNotIn("resolveSmkUsbOutput", audio)
        restart = audio[audio.index("private fun restartStream()"):audio.index("private fun restoreAudioStream()")]
        self.assertNotIn("engine.allNotesOff()", restart)
        self.assertIn("fun getOutputDeviceId(): Int", native)
        self.assertIn("nativeGetOutputDeviceId", jni)
        self.assertIn("int32_t getOutputDeviceId()", header)
        self.assertIn("mShouldRun", header)
        self.assertIn("bool AudioEngine::startLocked()", cpp)
        self.assertIn("Ignoring stale Oboe recovery callback", cpp)
        self.assertIn("onErrorBeforeClose", cpp)
        self.assertIn("fun restartAudioEngine()", vm)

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
        self.assertIn("void AudioEngine::renderLayerEffects", cpp)
        self.assertIn("renderLayerEffects(layer", cpp)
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
        self.assertIn('listOf("FX POR CAMADA", "FX POR PAD", "FX MASTER")', stage)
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
        self.assertIn("shadowElevation = 10.dp", navigation)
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
        self.assertIn('val labels = listOf("Áudio", "MIDI", "Dados")', stage)
        self.assertIn("WorkspaceSection.AJUSTES ->", stage)

    def test_mobile_professional_polish_preserves_functionality_and_improves_touch_ui(self):
        navigation = read("ui/WorkspaceNavigation.kt")
        stage = read("ui/StageScreen.kt")
        top_bar = read("ui/components/TopConnectionBar.kt")
        synth = read("ui/components/SynthSection.kt")
        effects = read("ui/components/EffectsSection.kt")
        pads = read("ui/components/DrumPadGrid.kt")
        tokens = read("ui/theme/DesignTokens.kt")
        self.assertIn("heightIn(min = 56.dp)", navigation)
        self.assertIn("fontSize = 10.sp", navigation)
        self.assertIn("SMK37 STUDIO  /  ", stage)
        self.assertIn("RoundedCornerShape(18.dp)", top_bar)
        self.assertIn("MIDI PERFORMANCE SYSTEM", top_bar)
        self.assertIn("Icons.Default.Search", synth)
        self.assertIn("Icons.Default.Close", synth)
        self.assertIn("OutlinedTextFieldDefaults.colors", synth)
        self.assertIn("6 MÓDULOS", effects)
        self.assertIn("RoundedCornerShape(20.dp)", pads)
        self.assertIn("NavigationTouchTarget = 56.dp", tokens)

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


    def test_foreground_media_service_keeps_audio_session_available_in_background(self):
        manifest = (ROOT / "app/src/main/AndroidManifest.xml").read_text(encoding="utf-8")
        service = read("audio/AudioPlaybackService.kt")
        focus = read("audio/InstrumentAudioFocus.kt")
        main = (ROOT / "app/src/main/java/com/smk37/companion/MainActivity.kt").read_text(encoding="utf-8")
        studio = (ROOT / "app/src/main/java/com/smk37/companion/StudioRecorderActivity.kt").read_text(encoding="utf-8")
        self.assertIn("FOREGROUND_SERVICE_MEDIA_PLAYBACK", manifest)
        self.assertIn('android:foregroundServiceType="mediaPlayback"', manifest)
        self.assertIn("startForeground(NOTIFICATION_ID", service)
        self.assertIn("PARTIAL_WAKE_LOCK", service)
        self.assertIn("startForegroundService(intent)", focus)
        self.assertNotIn("instrumentAudioFocus.abandon()", main)
        self.assertNotIn("instrumentAudioFocus.abandon()", studio)

    def test_live_audio_route_is_available_from_persistent_header(self):
        top = read("ui/components/TopConnectionBar.kt")
        focus = read("audio/InstrumentAudioFocus.kt")
        main = (ROOT / "app/src/main/java/com/smk37/companion/MainActivity.kt").read_text(encoding="utf-8")
        self.assertIn("SAÍDA DE ÁUDIO", top)
        self.assertIn("onSelectAudioRoute", top)
        self.assertIn("onTestAudioOutput", top)
        self.assertIn("audioRouteStatus", top)
        self.assertIn("audioOutputRoutes = audioOutputRoutes", main)
        self.assertIn("engine.getOutputDeviceId()", focus)
        self.assertIn("Bluetooth A2DP", focus)
        self.assertIn("pode ter atraso", focus)

    def test_release_candidate_includes_32_bit_arm_and_r8_version_increment(self):
        gradle = (ROOT / "app/build.gradle.kts").read_text(encoding="utf-8")
        self.assertIn('abiFilters += listOf("armeabi-v7a", "arm64-v8a", "x86_64")', gradle)
        self.assertIn('versionCode = 49', gradle)
        self.assertIn('versionName = "4.1.9"', gradle)
        self.assertIn("isDebuggable = false", gradle)
        self.assertIn("isMinifyEnabled = true", gradle)
        cpp = (ROOT / "app/src/main/cpp/AudioEngine.cpp").read_text(encoding="utf-8")
        self.assertIn("#define LOGW(", cpp)

if __name__ == "__main__":
    result = unittest.main(verbosity=2, exit=False)
    raise SystemExit(0 if result.result.wasSuccessful() else 1)
