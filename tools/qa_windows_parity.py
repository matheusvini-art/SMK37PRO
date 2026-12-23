from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parents[1]

def read(path: str) -> str:
    file = ROOT / path
    if not file.is_file():
        raise AssertionError(f"Missing required source file: {path}")
    return file.read_text(encoding="utf-8")

header = read("windows/src/AudioEngine.h")
engine = read("windows/src/AudioEngine.cpp")
ui = read("windows/src/main.cpp")

checks = {
    "Windows audio engine has eight canonical layers": "static constexpr int LayerCount = 8;" in header,
    "Each layer owns an independent synthesizer": "std::array<std::atomic<tsf*>, LayerCount> layerSynths_" in header,
    "Each layer owns independent effect state": "std::array<LayerFxState, LayerCount> layerFx_" in header,
    "SoundFont loading clones eight synthesizers": "tsf* layerSynth = tsf_copy(synth);" in engine and "layer < LayerCount" in engine,
    "MIDI notes are distributed across all eight layers": "for (int layer = 0; layer < LayerCount; ++layer)" in engine,
    "Each layer renders through its own effect insert": "applyLayerEffects(layer, scratch.data(), frameCount);" in engine,
    "Per-layer effects expose delay, reverb, modulation and EQ": "void AudioEngine::setLayerEffects" in engine,
    "Windows mixer has both layer banks": "BANCO 1 · CAMADAS 1–4" in ui and "BANCO 2 · CAMADAS 5–8" in ui,
    "Four physical faders can target eight layers": "std::array<int, 4> gFaderLayerTargets" in ui and "void showFaderTargetMenu" in ui,
    "Physical fader learning maps CC to the selected target": "gLayerVolumes[target] = static_cast<float>(data2) / 127.0f;" in ui,
    "Eight layer insert FX controls are shown": "BtnFxLayerBase + layer" in ui and "SliderFxLayerEqHigh" in ui,
    "Per-layer mixer and FX settings persist": "void loadLayerMixerSettings" in ui and "void loadLayerFxSettings" in ui,
    "Master FX remain separate from layer insert FX": "MASTER · EQUALIZADOR" in ui and "Insert independente deste instrumento" in ui,
}

failed = [name for name, passed in checks.items() if not passed]
for name, passed in checks.items():
    print(f"{'PASS' if passed else 'FAIL'}  {name}")

if failed:
    print(f"\\n{len(failed)} Windows parity contract(s) failed.", file=sys.stderr)
    sys.exit(1)

print(f"\\nAll {len(checks)} Windows parity contracts passed.")
