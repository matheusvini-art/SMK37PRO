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

    def test_default_four_performance_layers(self):
        model = read("data/PresetModels.kt")
        self.assertRegex(model, r"layerPrograms:\s*List<Int>\s*=\s*listOf\(-1,\s*89,\s*4,\s*33\)")
        self.assertRegex(model, r"layerVolumes:\s*List<Float>\s*=\s*listOf\(0\.85f,\s*0f,\s*0f,\s*0f\)")
        self.assertIn("fun setFaderLayerTarget", read("ui/MainViewModel.kt"))

    def test_fader_assignment_is_unique_and_bounded(self):
        vm = read("ui/MainViewModel.kt")
        store = read("data/PresetDataStore.kt")
        self.assertIn("faderIndex !in 0..3 || targetLayer !in 0..3", vm)
        self.assertIn("val displacedFader = targets.indexOf(targetLayer)", vm)
        self.assertIn("val claimed = mutableSetOf<String>()", store)
        self.assertIn("val uniqueGlobals = globals.map", store)

    def test_midi_learn_tracks_port_channel_and_controller(self):
        vm = read("ui/MainViewModel.kt")
        self.assertIn('val ccBinding = "CC:${event.sourcePortIndex}:${event.channel}:${event.controller}"', vm)
        self.assertIn("lastMidiInputMessage", vm)
        self.assertIn("duplicateMidiWindowNanos = 12_000_000L", read("midi/MidiController.kt"))

    def test_preset_storage_is_backward_tolerant_and_persistent(self):
        store = read("data/PresetDataStore.kt")
        self.assertIn("ignoreUnknownKeys = true", store)
        self.assertIn("json.decodeFromString<List<CompanionPreset>>(raw)", store)
        self.assertIn("json.encodeToString(presets)", store)
        self.assertIn('stringPreferencesKey("presets_json")', store)

    def test_usb_audio_recovery_contract_exists(self):
        audio = read("audio/InstrumentAudioFocus.kt")
        vm = read("ui/MainViewModel.kt")
        self.assertIn("registerAudioDeviceCallback", audio)
        self.assertIn("resolveSmkUsbOutput", audio)
        self.assertIn("fun restartAudioEngine()", vm)
        self.assertIn("audioEngine.allNotesOff()", vm)

if __name__ == "__main__":
    result = unittest.main(verbosity=2, exit=False)
    raise SystemExit(0 if result.result.wasSuccessful() else 1)
