#include <windows.h>
#include <windowsx.h>
#include <commdlg.h>
#include <mmsystem.h>
#include <gdiplus.h>

#include <algorithm>
#include <array>
#include <cmath>
#include <cwchar>
#include <cwctype>
#include <memory>
#include <random>
#include <set>
#include <string>
#include <vector>

#include "AudioEngine.h"
#include "MidiInput.h"
#include "MidiOutput.h"

#pragma comment(lib, "gdiplus.lib")

namespace {
using Gdiplus::Color;
using Gdiplus::Graphics;
using Gdiplus::GraphicsPath;
using Gdiplus::PointF;
using Gdiplus::RectF;
using Gdiplus::SolidBrush;
using Gdiplus::Pen;
using Gdiplus::Font;
using Gdiplus::FontFamily;
using Gdiplus::StringFormat;

constexpr wchar_t WindowClass[] = L"SMK37CompanionWindows";
constexpr UINT_PTR StatusTimer = 7001;
constexpr UINT_PTR PadTimerBase = 7200;
constexpr UINT_PTR RgbAnimationTimer = 7401;
constexpr UINT_PTR RgbTouchTimerBase = 7600;
constexpr UINT MidiUiEventMessage = WM_APP + 37;
constexpr int BtnRgbModeSelect = 455;
constexpr int RgbModeCommandBase = 9000;
constexpr int RgbModeCount = 60;

constexpr int BtnMidi = 1;
constexpr int BtnAudio = 2;
constexpr int BtnPreset = 3;
constexpr int BtnFavorite = 4;
constexpr int BtnTestAudio = 5;
constexpr int BtnPanicStop = 7;
constexpr int BtnLoadSf2 = 6;
constexpr int BtnTabStage = 8;
constexpr int BtnTabSystem = 15;
constexpr int BtnTabMixer = 10;
constexpr int BtnTabTimbres = 11;
constexpr int BtnTabEffects = 12;
constexpr int BtnTabPads = 13;
constexpr int BtnTabRgb = 14;
constexpr int BtnRgbPadBase = 400;
constexpr int BtnRgbModeBase = 430;
constexpr int BtnRgbPaletteBase = 440;
constexpr int BtnRgbCustom = 450;
constexpr int BtnRgbApplyAll = 451;
constexpr int BtnRgbSend = 452;
constexpr int BtnRgbConnect = 453;
constexpr int BtnStartupSound = 454;
constexpr int BtnStageDefault = 20;
constexpr int BtnLiveBeat = 21;
constexpr int BtnPadBase = 100;
constexpr int BtnLayerProgramBase = 200;
constexpr int BtnLayerOctMinusBase = 220;
constexpr int BtnLayerOctPlusBase = 230;
constexpr int BtnMasterOctMinus = 240;
constexpr int BtnLayerMidiLearnBase = 260;
constexpr int BtnLayerBankOne = 270;
constexpr int BtnLayerBankTwo = 271;
constexpr int BtnFaderTargetBase = 550;
constexpr int BtnFxLayerBase = 560;
constexpr int BtnFxMaster = 568;
constexpr int BtnLayerMuteBase = 570;
constexpr int BtnLayerSoloBase = 580;
constexpr int BtnDrumKitSelect = 470;
constexpr int BtnImportPadWav = 471;
constexpr int BtnPresetTabLibrary = 620;
constexpr int BtnPresetTabPacks = 621;
constexpr int BtnPresetTabKeyboard = 622;
constexpr int BtnPresetCategory = 623;
constexpr int BtnPresetFavoriteFilter = 624;
constexpr int BtnPresetFavoriteToggle = 625;
constexpr int BtnPresetPack = 626;
constexpr int PresetSearchControlId = 627;
constexpr int PresetCategoryMenuBase = 13200;
constexpr int PresetPackMenuBase = 13220;
constexpr int PresetMenuCommandBase = 7000;
constexpr int BtnMasterOctPlus = 241;

enum class Section { Stage, Timbres, Pads, Mixer, Effects, Rgb, System };
enum class RgbMode {
    Static, TouchReactive, Wave, Rainbow, BpmPulse, ChaseForward, ChaseReverse,
    DoubleChase, DualBounce, CenterOut, CenterIn, TopRow, BottomRow, ColumnScan,
    Snake, Zigzag, Orbit, OrbitReverse, Comet, RowAlternate, ColumnAlternate,
    Checkerboard, Corners, Diagonal, Cross, Edges, InsideOut, OutsideIn, Starfield,
    GlowTrail, Ripple, Sparkle, RandomSpark, Meteor, Waterfall, Fire, Heartbeat,
    AlternateStrobe, DiagonalStrobe, DrumRoll, BpmDouble, BpmHalf, BlackoutChase,
    BlackoutBounce, BlackoutSnake, BlackoutOrbit, BlackoutDouble, BlackoutSpark,
    BlackoutRandom, BlackoutHeartbeat, Nightfall, HeartStencil, HeartDuotone,
    HeartPulseColor, CodeRain, CodeBinary, DualColorWave, GoldBlueChecker,
    WhiteScanner, MatrixCode
};

struct RgbModeItem {
    RgbMode mode;
    const wchar_t* label;
    const wchar_t* group;
    bool usesFullBlackouts;
    bool usesColorFrames;
};

const RgbModeItem RgbModeItems[RgbModeCount] = {
    {RgbMode::Static, L"Estático", L"BASIC", false, false},
    {RgbMode::TouchReactive, L"Reativo ao Toque", L"BASIC", false, false},
    {RgbMode::Wave, L"Onda", L"MOVEMENT", false, false},
    {RgbMode::Rainbow, L"Arco-íris", L"ATMOSPHERE", false, false},
    {RgbMode::BpmPulse, L"Pulso BPM", L"RHYTHM", false, false},
    {RgbMode::ChaseForward, L"Perseguição", L"MOVEMENT", false, false},
    {RgbMode::ChaseReverse, L"Perseguição reversa", L"MOVEMENT", false, false},
    {RgbMode::DoubleChase, L"Perseguição dupla", L"MOVEMENT", false, false},
    {RgbMode::DualBounce, L"Dois rebotes", L"MOVEMENT", false, false},
    {RgbMode::CenterOut, L"Centro para fora", L"MOVEMENT", false, false},
    {RgbMode::CenterIn, L"Bordas para o centro", L"MOVEMENT", false, false},
    {RgbMode::TopRow, L"Fileira superior", L"MOVEMENT", false, false},
    {RgbMode::BottomRow, L"Fileira inferior", L"MOVEMENT", false, false},
    {RgbMode::ColumnScan, L"Varredura vertical", L"MOVEMENT", false, false},
    {RgbMode::Snake, L"Cobrinha", L"MOVEMENT", false, false},
    {RgbMode::Zigzag, L"Zigue-zague", L"MOVEMENT", false, false},
    {RgbMode::Orbit, L"Órbita", L"MOVEMENT", false, false},
    {RgbMode::OrbitReverse, L"Órbita reversa", L"MOVEMENT", false, false},
    {RgbMode::Comet, L"Cometa", L"MOVEMENT", false, false},
    {RgbMode::RowAlternate, L"Fileiras alternadas", L"PATTERNS", false, false},
    {RgbMode::ColumnAlternate, L"Colunas alternadas", L"PATTERNS", false, false},
    {RgbMode::Checkerboard, L"Tabuleiro", L"PATTERNS", false, false},
    {RgbMode::Corners, L"Quatro cantos", L"PATTERNS", false, false},
    {RgbMode::Diagonal, L"Diagonal", L"PATTERNS", false, false},
    {RgbMode::Cross, L"Cruz", L"PATTERNS", false, false},
    {RgbMode::Edges, L"Moldura", L"PATTERNS", false, false},
    {RgbMode::InsideOut, L"Explosão", L"PATTERNS", false, false},
    {RgbMode::OutsideIn, L"Implosão", L"PATTERNS", false, false},
    {RgbMode::Starfield, L"Céu estrelado", L"PATTERNS", false, false},
    {RgbMode::GlowTrail, L"Rastro luminoso", L"PATTERNS", false, false},
    {RgbMode::Ripple, L"Ondas circulares", L"PATTERNS", false, false},
    {RgbMode::Sparkle, L"Brilhos", L"ATMOSPHERE", false, false},
    {RgbMode::RandomSpark, L"Faíscas aleatórias", L"ATMOSPHERE", false, false},
    {RgbMode::Meteor, L"Meteoro", L"ATMOSPHERE", false, false},
    {RgbMode::Waterfall, L"Cachoeira", L"ATMOSPHERE", false, false},
    {RgbMode::Fire, L"Chamas", L"ATMOSPHERE", false, false},
    {RgbMode::Heartbeat, L"Batimento", L"RHYTHM", false, false},
    {RgbMode::AlternateStrobe, L"Flash alternado", L"RHYTHM", false, false},
    {RgbMode::DiagonalStrobe, L"Flash diagonal", L"RHYTHM", false, false},
    {RgbMode::DrumRoll, L"Rufar", L"RHYTHM", false, false},
    {RgbMode::BpmDouble, L"Pulso BPM rápido", L"RHYTHM", false, false},
    {RgbMode::BpmHalf, L"Pulso BPM lento", L"RHYTHM", false, false},
    {RgbMode::BlackoutChase, L"Perseguição apagada", L"BLACKOUT", true, false},
    {RgbMode::BlackoutBounce, L"Apagão vai e volta", L"BLACKOUT", true, false},
    {RgbMode::BlackoutSnake, L"Cobrinha no escuro", L"BLACKOUT", true, false},
    {RgbMode::BlackoutOrbit, L"Órbita apagada", L"BLACKOUT", true, false},
    {RgbMode::BlackoutDouble, L"Apagão duplo", L"BLACKOUT", true, false},
    {RgbMode::BlackoutSpark, L"Faísca escura", L"BLACKOUT", true, false},
    {RgbMode::BlackoutRandom, L"Apagões aleatórios", L"BLACKOUT", true, false},
    {RgbMode::BlackoutHeartbeat, L"Batimento no escuro", L"BLACKOUT", true, false},
    {RgbMode::Nightfall, L"Anoitecer e amanhecer", L"BLACKOUT", true, false},
    {RgbMode::HeartStencil, L"Coração branco", L"FIGURES", true, true},
    {RgbMode::HeartDuotone, L"Coração amarelo/azul", L"FIGURES", true, true},
    {RgbMode::HeartPulseColor, L"Coração pulsante", L"FIGURES", true, true},
    {RgbMode::CodeRain, L"Chuva de código", L"FIGURES", true, true},
    {RgbMode::CodeBinary, L"Código binário", L"FIGURES", true, true},
    {RgbMode::DualColorWave, L"Onda branco/azul", L"FIGURES", true, true},
    {RgbMode::GoldBlueChecker, L"Tabuleiro amarelo/azul", L"FIGURES", true, true},
    {RgbMode::WhiteScanner, L"Ponto branco no escuro", L"FIGURES", true, true},
    {RgbMode::MatrixCode, L"Matriz azul/branca", L"FIGURES", true, true}
};
enum SliderId {
    SliderMaster = 1,
    SliderLayer0 = 10,
    SliderLayer1,
    SliderLayer2,
    SliderLayer3,
    SliderLayerPan0 = 14,
    SliderLayerPan1,
    SliderLayerPan2,
    SliderLayerPan3,
    SliderEqLow = 30,
    SliderEqMid,
    SliderEqHigh,
    SliderDelayMix,
    SliderDelayFeedback,
    SliderDelayTime,
    SliderReverbMix,
    SliderReverbSize,
    SliderReverbDamping,
    SliderChorusMix,
    SliderChorusRate,
    SliderDrive,
    SliderStereoWidth,
    SliderRgbBpm = 50,
    SliderFxLayerDelayMix = 60,
    SliderFxLayerDelayFeedback,
    SliderFxLayerDelayTime,
    SliderFxLayerReverbMix,
    SliderFxLayerReverbSize,
    SliderFxLayerReverbDamping,
    SliderFxLayerChorusMix,
    SliderFxLayerChorusRate,
    SliderFxLayerDrive,
    SliderFxLayerStereoWidth,
    SliderFxLayerEqLow,
    SliderFxLayerEqMid,
    SliderFxLayerEqHigh
};

struct ButtonHit {
    int id;
    RectF rect;
};

struct SliderHit {
    int id;
    RectF track;
    float minimum;
    float maximum;
};

struct Layout {
    int width = 1360;
    int height = 920;
    RectF header;
    RectF hero;
    RectF quick;
    RectF tabs;
    RectF body;
    RectF keyboard;
    RectF midiButton;
    RectF audioButton;
    RectF presetButton;
    RectF favoriteButton;
    RectF testButton;
    RectF panicButton;
};

std::unique_ptr<AudioEngine> gAudio;
std::unique_ptr<MidiInput> gMidi;
std::unique_ptr<MidiOutput> gMidiOut;
std::unique_ptr<Gdiplus::Image> gBanner;
ULONG_PTR gGdiPlusToken = 0;
HFONT gSmallFont = nullptr;
float gUiScale = 1.0f;
Section gSection = Section::Stage;
Layout gLayout;
std::vector<ButtonHit> gButtonHits;
std::vector<SliderHit> gSliderHits;

float gMasterVolume = 0.80f;
std::array<float, 8> gLayerVolumes{0.85f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f};
std::array<float, 8> gLayerPans{0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f};
std::array<bool, 8> gLayerMutes{};
std::array<bool, 8> gLayerSolos{};
std::array<int, 8> gLayerPrograms{-1, 89, 4, 33, 48, 52, 19, 90};
std::array<int, 8> gLayerOctaves{0, 0, 0, 0, 0, 0, 0, 0};
std::array<int, 4> gFaderLayerTargets{0, 1, 2, 3};
int gSelectedMixerBank = 0;
struct LayerFxControls { float delayMix=0.0f, delayFeedback=0.28f, delayTime=360.0f; float reverbMix=0.0f, reverbSize=0.55f, reverbDamping=0.45f; float chorusMix=0.0f, chorusRate=0.65f, drive=0.0f, stereoWidth=1.0f; float eqLow=0.0f, eqMid=0.0f, eqHigh=0.0f; };
std::array<LayerFxControls, 8> gLayerFx{};
int gSelectedFxLayer = 0;
bool gFxMasterTab = false;
int gMasterOctave = 0;
int gSelectedPreset = 0;
int gPresetWorkspaceTab = 0; // 0 Biblioteca, 1 Packs, 2 Teclado
int gPresetCategoryIndex = 0;
int gPresetPackIndex = 0;
bool gPresetFavoritesOnly = false;
std::wstring gPresetSearchQuery;
std::set<int> gFavoritePresetIndices;
HWND gPresetSearchEdit = nullptr;
HBRUSH gPresetSearchBrush = nullptr;
RectF gPresetSearchRect;
bool gPresetSearchControlVisible = false;
int gSelectedPad = 0;
bool gFavorite = false;
bool gDragging = false;
int gDraggingSlider = -1;
int gHeldVirtualNote = -1;
int gSelectedMidiInput = -1;
std::array<RgbColor, 16> gPadColors{{
    {90,174,255}, {67,213,216}, {255,98,138}, {255,195,107},
    {171,140,255}, {67,212,154}, {255,139,92}, {113,199,242},
    {90,174,255}, {67,213,216}, {255,98,138}, {255,195,107},
    {171,140,255}, {67,212,154}, {255,139,92}, {113,199,242}
}};
int gRgbSelectedPad = 0;
RgbMode gRgbMode = RgbMode::Static;
int gRgbBpm = 120;
int gRgbFrame = 0;
int gRgbLastLitPad = -1;
int gRgbLastComponent = -1;
int gRgbLastOriginalValue = 0;
std::vector<std::set<int>> gRgbPadFrames;
std::vector<std::array<RgbColor, 16>> gRgbColorFrames;
std::array<bool, 16> gRgbActivePads{};
std::array<RgbColor, 16> gRgbDisplayedColors{};
std::array<int, 16> gRgbTouchComponents{};
std::array<int, 16> gRgbTouchOriginals{};
bool gStartupSoundEnabled = true;
std::wstring gActivePresetName = L"Stage Default";
std::wstring gSoundFontName = L"GeneralUser GS";
std::array<int, 4> gFaderMidiCc{-1, -1, -1, -1};
int gMidiLearnFader = -1;
int gSelectedDrumKit = 6;
bool gCustomPadPackLoaded = false;
bool gCustomPadPackActive = false;
std::wstring gCustomPadPackDirectory;
std::wstring gCustomPadPackName;
struct DrumKitInfo { const wchar_t* name; int nativeKitId; int sampleBank; };
const std::array<DrumKitInfo, 23> DrumKitCatalog{{
    {L"SoundFont GM", 0, -1}, {L"Worship FX", 1, -1}, {L"Trap 808", 2, -1},
    {L"Stage Drums Pro", 4, -1}, {L"Chromatic Pads", 5, -1}, {L"Booms & Transitions Pro", 6, 4},
    {L"Worship Atmos", 3, 3}, {L"Jazz Session", 7, -1}, {L"Brush Kit", 8, -1},
    {L"Room Studio", 9, -1}, {L"Power Rock", 10, -1}, {L"Electronic Kit", 11, -1},
    {L"808 / 909", 12, -1}, {L"Dance Floor", 13, -1}, {L"Orchestral Percussion", 14, -1},
    {L"SFX Percussion", 15, -1}, {L"Latin Percussion", 16, -1}, {L"Standard Studio 2", 17, -1},
    {L"Virtuosity Jazz — Live", 7, 0}, {L"Urban 808 — CC0", 12, 1},
    {L"House Core — CC0", 13, 2}, {L"Worship · Morada WAV Pack", 6, -1},
    {L"Estações · Dunamis WAVs", 3, -1}
}};

std::wstring drumPadLabel(int kitIndex, int padIndex) {
    if (gCustomPadPackActive && padIndex >= 0 && padIndex < 16) {
        const std::wstring number = padIndex + 1 < 10 ? L"0" + std::to_wstring(padIndex + 1) : std::to_wstring(padIndex + 1);
        return L"WAV · PAD " + number;
    }
    static constexpr const wchar_t* gm[16] = {L"KICK",L"RIM",L"SNARE",L"CLAP",L"SNARE 2",L"LOW TOM",L"CLOSED HAT",L"FLOOR TOM",L"PEDAL HAT",L"TOM 2",L"OPEN HAT",L"MID TOM",L"MID TOM 2",L"CRASH",L"HIGH TOM",L"RIDE"};
    static constexpr const wchar_t* worship[16] = {L"KICK WARM",L"KICK DEEP",L"SNARE WIDE",L"CLAP ARENA",L"FLOOR TOM",L"HIGH TOM",L"RIM CLICK",L"CRASH WASH",L"OPEN HAT",L"SHAKER",L"TAMBORIM",L"CHIME",L"IMPACT",L"REVERSE",L"WHOOSH",L"SNARE ROLL"};
    static constexpr const wchar_t* trap[16] = {L"808 SHORT",L"808 LONG",L"KICK PUNCH",L"SNARE TRAP",L"CLAP",L"RIMSHOT",L"CLOSED HAT",L"OPEN HAT",L"PERC CLICK",L"COWBELL",L"SHAKER",L"HAT ROLL",L"SUB DROP",L"CRASH",L"LASER FX",L"PERC FILL"};
    static constexpr const wchar_t* stage[16] = {L"KICK 1",L"KICK DEEP",L"SNARE DRY",L"SNARE ROOM",L"CLAP",L"RIMSHOT",L"CLOSED HAT",L"OPEN HAT",L"LOW TOM",L"HIGH TOM",L"CRASH",L"RIDE",L"SUB HIT",L"TOM FILL",L"REV CRASH",L"SNARE ROLL"};
    static constexpr const wchar_t* booms[16] = {L"CINEMA BOOM",L"SUB DROP",L"ARENA IMPACT",L"HALL CLAP",L"THUNDER",L"LONG RISER",L"REVERSE HIT",L"AIR SWELL",L"LOW IMPACT",L"SHIMMER",L"EAGLE CALL",L"WIDE CRASH",L"DEEP IMPACT",L"BUILD ROLL",L"WHOOSH",L"IMPACT TAIL"};
    static constexpr const wchar_t* atmos[16] = {L"CINEMA BOOM",L"DEEP BOOM",L"ARENA IMPACT",L"WIDE IMPACT",L"HALL CLAP",L"THUNDER",L"RISER UP",L"REVERSE HIT",L"AIR SWELL",L"SHIMMER",L"EAGLE CALL",L"EAGLE ECHO",L"LOW IMPACT",L"SUB IMPACT",L"WIDE CRASH",L"BUILD ROLL"};
    static constexpr const wchar_t* urban[16] = {L"808 SUB",L"808 DEEP",L"KICK PUNCH",L"KICK TIGHT",L"SNARE BODY",L"SNAP",L"CLAP DRY",L"CLAP WIDE",L"CLOSED HAT",L"HAT CRUNCH",L"OPEN HAT",L"OPEN HAT 2",L"BLIP",L"SHAKER",L"CRASH",L"SUB FX"};
    static constexpr const wchar_t* house[16] = {L"KICK PUNCH",L"KICK DEEP",L"KICK SUB",L"KICK TIGHT",L"SNARE BODY",L"CLAP 1",L"CLAP 2",L"CLOSED HAT",L"OPEN HAT",L"CRASH",L"RIDE",L"SHAKER",L"BLIP",L"TICK",L"TOM LOW",L"TOM HIGH"};
    static constexpr const wchar_t* chromatic[16] = {L"C",L"C#",L"D",L"D#",L"E",L"F",L"F#",L"G",L"G#",L"A",L"A#",L"B",L"C +1",L"C# +1",L"D +1",L"D# +1"};
    if (padIndex < 0 || padIndex >= 16) return L"PAD";
    const wchar_t* label = gm[padIndex];
    switch (kitIndex) {
    case 1: label = worship[padIndex]; break; case 2: label = trap[padIndex]; break;
    case 3: label = stage[padIndex]; break; case 4: label = chromatic[padIndex]; break;
    case 5: label = booms[padIndex]; break; case 6: label = atmos[padIndex]; break;
    case 18: case 7: case 8: case 9: case 10: case 11: case 12: case 13: case 14: case 15: case 16: case 17: label = gm[padIndex]; break;
    case 19: label = urban[padIndex]; break; case 20: label = house[padIndex]; break;
    default: label = gm[padIndex]; break;
    }
    return label;
}

std::wstring layerProgramName(int layer) {
    if (layer < 0 || layer >= 8) return L"Instrumento";
    const int p = gLayerPrograms[layer];
    if (layer == 0 && p < 0) return L"Preset principal · SoundFont";
    switch (p) {
    case 0: return L"Piano acústico · Grand"; case 1: return L"Piano acústico · Bright";
    case 2: return L"Piano elétrico · Grand"; case 3: return L"Piano Honky-Tonk";
    case 4: return L"Piano elétrico · Rhodes"; case 5: return L"Piano elétrico · DX";
    case 6: return L"Cravo"; case 7: return L"Clavinet";
    case 32: return L"Baixo acústico"; case 33: return L"Baixo elétrico";
    case 34: return L"Baixo palhetado"; case 35: return L"Baixo fretless";
    case 36: return L"Baixo slap 1"; case 37: return L"Baixo slap 2";
    case 38: return L"Synth bass 1"; case 39: return L"Synth bass 2";
    case 80: return L"Lead square"; case 81: return L"Lead saw"; case 83: return L"Lead chiff";
    case 44: return L"Tremolo Strings"; case 45: return L"Pizzicato Strings";
    case 48: return L"String Ensemble 1"; case 49: return L"String Ensemble 2";
    case 50: return L"Synth Strings 1"; case 51: return L"Synth Strings 2";
    case 52: return L"Choir Aahs"; case 53: return L"Voice Oohs";
    case 54: return L"Synth Voice"; case 55: return L"Orchestra Hit";
    case 16: return L"Drawbar Organ"; case 17: return L"Percussive Organ";
    case 18: return L"Rock Organ"; case 19: return L"Church Organ";
    case 20: return L"Reed Organ"; case 21: return L"Accordion";
    case 22: return L"Harmonica"; case 23: return L"Bandoneon";
    case 88: return L"Pad New Age"; case 89: return L"Pad Warm"; case 90: return L"Pad Polysynth";
    case 91: return L"Pad Choir"; case 92: return L"Pad Bowed"; case 93: return L"Pad Metallic";
    case 94: return L"Pad Halo"; case 95: return L"Pad Sweep";
    case 96: return L"FX Rain"; case 97: return L"FX Soundtrack"; case 98: return L"FX Crystal";
    case 99: return L"FX Atmosphere"; case 100: return L"FX Brightness"; case 101: return L"FX Goblins";
    case 102: return L"FX Echoes"; case 103: return L"FX Sci-Fi";
    default: return L"GM · Programa " + std::to_wstring(std::max(0, p));
    }
}

std::wstring gStatusMessage = L"Inicializando áudio e MIDI...";

float gEqLow = 0.0f;
float gEqMid = 0.0f;
float gEqHigh = 0.0f;
float gDelayMix = 0.0f;
float gDelayFeedback = 0.28f;
float gDelayTime = 360.0f;
float gReverbMix = 0.0f;
float gReverbSize = 0.55f;
float gReverbDamping = 0.45f;
float gChorusMix = 0.0f;
float gChorusRate = 0.65f;
float gDrive = 0.0f;
float gStereoWidth = 1.0f;

// SMK37 Studio — exact shared tokens from the Android design system.
const Color C_BG(255, 8, 11, 16);              // Android DeepBlack
const Color C_HEADER(255, 16, 23, 33);          // Android GraphiteSurface
const Color C_SURFACE(255, 16, 23, 33);         // Android GraphiteSurface
const Color C_CARD(255, 23, 31, 43);            // Android GraphiteCard
const Color C_CARD_ALT(255, 32, 45, 58);        // Android MutedSurface
const Color C_BORDER(255, 40, 53, 69);          // Android GraphiteBorder
const Color C_WHITE(255, 244, 246, 248);        // Android PureWhite
const Color C_GRAY(255, 152, 166, 183);         // Android SoftGray
const Color C_AMBER(255, 226, 182, 111);        // Android LimeAccent
const Color C_AMBER_DARK(255, 23, 19, 10);      // Android LimeDarkText
const Color C_CYAN(255, 98, 216, 210);          // Android CyanAccent
const Color C_CORAL(255, 255, 113, 133);        // Android CoralAlert
const Color C_GREEN(255, 92, 214, 163);         // Android MidiOnline
const Color C_TEAL(255, 98, 216, 210);          // Android CyanAccent

std::wstring appDirectory() {
    wchar_t path[MAX_PATH]{};
    const DWORD size = GetModuleFileNameW(nullptr, path, MAX_PATH);
    if (size == 0 || size >= MAX_PATH) return L".";
    std::wstring value(path, size);
    const size_t slash = value.find_last_of(L"\\/");
    return slash == std::wstring::npos ? L"." : value.substr(0, slash);
}

void loadBanner() {
    const std::wstring path = appDirectory() + L"\\assets\\smk37-studio.jpg";
    auto img = std::make_unique<Gdiplus::Image>(path.c_str(), FALSE);
    if (img && img->GetLastStatus() == Gdiplus::Ok) gBanner = std::move(img);
}

void addButton(int id, const RectF& r) {
    gButtonHits.push_back({id, r});
}

void fillRound(Graphics& g, const RectF& r, const Color& fill,
               const Color& border = C_BORDER, float radius = 12.0f, float borderWidth = 1.0f) {
    GraphicsPath path;
    const float d = radius * 2.0f;
    path.AddArc(r.X, r.Y, d, d, 180.0f, 90.0f);
    path.AddArc(r.X + r.Width - d, r.Y, d, d, 270.0f, 90.0f);
    path.AddArc(r.X + r.Width - d, r.Y + r.Height - d, d, d, 0.0f, 90.0f);
    path.AddArc(r.X, r.Y + r.Height - d, d, d, 90.0f, 90.0f);
    path.CloseFigure();
    SolidBrush brush(fill);
    g.FillPath(&brush, &path);
    if (borderWidth > 0.0f) {
        Pen pen(border, borderWidth);
        g.DrawPath(&pen, &path);
    }
}

void drawText(Graphics& g, const std::wstring& text, float x, float y,
              float size, const Color& color, bool bold = false,
              Gdiplus::StringAlignment align = Gdiplus::StringAlignmentNear) {
    FontFamily family(L"Segoe UI");
    Font font(&family, size, bold ? Gdiplus::FontStyleBold : Gdiplus::FontStyleRegular,
              Gdiplus::UnitPixel);
    SolidBrush brush(color);
    StringFormat format;
    format.SetAlignment(align);
    format.SetLineAlignment(Gdiplus::StringAlignmentCenter);
    RectF rect;
    if (align == Gdiplus::StringAlignmentCenter) {
        Gdiplus::RectF measured;
        g.MeasureString(text.c_str(), -1, &font, PointF(0.0f, 0.0f), &measured);
        const float textWidth = std::max(12.0f, measured.Width + 8.0f);
        rect = RectF(x - textWidth * 0.5f, y, textWidth, size + 12.0f);
        format.SetAlignment(Gdiplus::StringAlignmentNear);
    } else if (align == Gdiplus::StringAlignmentFar) {
        const float textWidth = 520.0f;
        rect = RectF(x - textWidth, y, textWidth, size + 12.0f);
    } else {
        rect = RectF(x, y, 1200.0f, size + 12.0f);
    }
    g.DrawString(text.c_str(), -1, &font, rect, &format, &brush);
}

void drawTextBox(Graphics& g, const std::wstring& text, const RectF& bounds,
                  float size, const Color& color, bool bold = false,
                  Gdiplus::StringAlignment align = Gdiplus::StringAlignmentCenter) {
    FontFamily family(L"Segoe UI");
    Font font(&family, size, bold ? Gdiplus::FontStyleBold : Gdiplus::FontStyleRegular,
              Gdiplus::UnitPixel);
    SolidBrush brush(color);
    StringFormat format;
    format.SetAlignment(align);
    format.SetLineAlignment(Gdiplus::StringAlignmentCenter);
    format.SetTrimming(Gdiplus::StringTrimmingEllipsisCharacter);
    format.SetFormatFlags(Gdiplus::StringFormatFlagsNoWrap);
    g.DrawString(text.c_str(), -1, &font, bounds, &format, &brush);
}

void drawButton(Graphics& g, int id, const RectF& r, const std::wstring& label,
                bool selected = false, bool accent = false, float fontSize = 13.0f) {
    const Color fill = selected ? C_AMBER : (accent ? C_AMBER_DARK : C_CARD_ALT);
    const Color border = selected ? C_AMBER : (accent ? C_AMBER : C_BORDER);
    fillRound(g, r, fill, border, 8.0f, selected ? 1.4f : 0.8f);
    drawTextBox(g, label, RectF(r.X + 7.0f, r.Y + 2.0f, r.Width - 14.0f, r.Height - 4.0f),
                fontSize, selected ? C_BG : (accent ? C_AMBER : C_WHITE), true);
    addButton(id, r);
}

void drawPill(Graphics& g, const RectF& r, const std::wstring& label,
              const Color& fill, const Color& textColor) {
    fillRound(g, r, fill, fill, r.Height * 0.5f, 0.0f);
    drawTextBox(g, label, RectF(r.X + 5.0f, r.Y + 1.0f, r.Width - 10.0f, r.Height - 2.0f),
                11.0f, textColor, true);
}

void drawCard(Graphics& g, const RectF& r, const std::wstring& title,
              const std::wstring& subtitle = L"") {
    fillRound(g, r, C_SURFACE, C_BORDER, 13.0f, 0.8f);
    if (!title.empty()) drawText(g, title, r.X + 18.0f, r.Y + 17.0f, 13.0f, C_WHITE, true);
    if (!subtitle.empty()) drawText(g, subtitle, r.X + 18.0f, r.Y + 39.0f, 10.5f, C_GRAY);
}

std::wstring percentText(float value) {
    return std::to_wstring(static_cast<int>(std::round(value * 100.0f))) + L"%";
}

void drawSlider(Graphics& g, int id, float x, float y, float width,
                float minValue, float maxValue, float value,
                const std::wstring& label, const std::wstring& rightText = L"") {
    drawText(g, label, x, y, 12.0f, C_GRAY, true);
    if (!rightText.empty())
        drawText(g, rightText, x + width - 8.0f, y, 12.0f, C_WHITE, true,
                 Gdiplus::StringAlignmentFar);

    RectF track(x, y + 26.0f, width, 6.0f);
    fillRound(g, track, C_BORDER, C_BORDER, 3.0f, 0.0f);
    const float normalized = std::clamp((value - minValue) / (maxValue - minValue), 0.0f, 1.0f);
    RectF filled(x, y + 26.0f, std::max(3.0f, width * normalized), 6.0f);
    fillRound(g, filled, C_AMBER, C_AMBER, 3.0f, 0.0f);
    const float knobX = x + width * normalized;
    SolidBrush glow(Color(52, 242, 185, 104));
    SolidBrush knob(C_WHITE);
    g.FillEllipse(&glow, knobX - 11.0f, y + 18.0f, 22.0f, 22.0f);
    g.FillEllipse(&knob, knobX - 5.0f, y + 24.0f, 10.0f, 10.0f);
    // Larger invisible hit area makes fine adjustment easier without changing the audio path.
    gSliderHits.push_back({id, RectF(x - 8.0f, y + 6.0f, width + 16.0f, 44.0f), minValue, maxValue});
}

void drawLogo(Graphics& g) {
    RectF mark(24.0f, 15.0f, 46.0f, 46.0f);
    fillRound(g, mark, C_AMBER, C_AMBER, 11.0f, 0.0f);
    Pen dark(Color(255, 22, 13, 43), 2.0f);
    g.DrawLine(&dark, 33.0f, 26.0f, 33.0f, 49.0f);
    g.DrawLine(&dark, 41.0f, 26.0f, 41.0f, 49.0f);
    g.DrawLine(&dark, 49.0f, 26.0f, 49.0f, 49.0f);
    g.DrawLine(&dark, 57.0f, 26.0f, 57.0f, 49.0f);
    g.DrawLine(&dark, 30.0f, 42.0f, 60.0f, 42.0f);
}

std::wstring currentMidiStatus() {
    if (!gMidi) return L"MIDI indisponível";
    if (gMidi->connected()) return L"MIDI conectado · " + gMidi->connectedName();
    if (!gMidi->lastError().empty()) return L"MIDI · " + gMidi->lastError();
    return L"Aguardando controlador MIDI";
}

std::wstring currentAudioStatus() {
    if (!gAudio) return L"Áudio indisponível";
    return gAudio->status();
}

void drawHero(Graphics& g, const Layout& l) {
    fillRound(g, l.hero, C_CARD, C_BORDER, 16.0f, 1.0f);

    if (gBanner) {
        const int imageWidth = 360;
        RectF imageRect(l.hero.X + l.hero.Width - imageWidth - 1.0f,
                        l.hero.Y + 1.0f, imageWidth, l.hero.Height - 2.0f);
        Gdiplus::GraphicsState state = g.Save();
        GraphicsPath clip;
        clip.AddRectangle(imageRect);
        g.SetClip(&clip);
        g.DrawImage(gBanner.get(), imageRect);
        SolidBrush shade(Color(150, 12, 14, 22));
        g.FillRectangle(&shade, imageRect);
        g.Restore(state);
    }

    drawPill(g, RectF(l.hero.X + 22.0f, l.hero.Y + 15.0f, 142.0f, 22.0f),
             L"PALCO · AO VIVO", C_AMBER_DARK, C_AMBER);
    drawText(g, L"SMK37 COMPANION PRO", l.hero.X + 22.0f, l.hero.Y + 46.0f,
             24.0f, C_WHITE, true);
    drawText(g, L"Seu módulo de som, mixer e pads em um só lugar.",
             l.hero.X + 22.0f, l.hero.Y + 80.0f, 13.0f, C_GRAY);
    drawPill(g, RectF(l.hero.X + l.hero.Width - 345.0f, l.hero.Y + 16.0f, 145.0f, 24.0f),
             gMidi && gMidi->connected() ? L"MIDI CONECTADO" : L"MIDI DESCONECTADO",
             gMidi && gMidi->connected() ? Color(255, 24, 61, 48) : Color(255, 58, 33, 43),
             gMidi && gMidi->connected() ? C_GREEN : C_CORAL);
    drawPill(g, RectF(l.hero.X + l.hero.Width - 190.0f, l.hero.Y + 16.0f, 164.0f, 24.0f),
             L"ÁUDIO USB · 48 kHz", Color(255, 18, 46, 60), C_CYAN);
    drawButton(g, BtnTestAudio,
               RectF(l.hero.X + l.hero.Width - 188.0f, l.hero.Y + 58.0f, 164.0f, 36.0f),
               L"TESTAR ÁUDIO", false, true, 11.0f);
}

void drawHeader(Graphics& g, const Layout& l) {
    SolidBrush bg(C_HEADER);
    g.FillRectangle(&bg, 0, 0, l.width, 74);
    drawLogo(g);
    drawText(g, L"SMK37 STUDIO", 82.0f, 17.0f, 18.0f, C_WHITE, true);
    drawText(g, L"ESTAÇÃO DE PERFORMANCE", 83.0f, 42.0f, 9.0f, C_GRAY, true);

    drawButton(g, BtnMidi, l.midiButton,
        gMidi && gMidi->connected() ? L"MIDI · CONECTADO" : L"CONECTAR MIDI",
        false, gMidi && gMidi->connected(), 10.0f);
    drawButton(g, BtnPreset, l.presetButton, L"CENA ATIVA · " + gActivePresetName, false, false, 10.0f);
    drawButton(g, BtnFavorite, l.favoriteButton, gFavorite ? L"★" : L"☆",
        gFavorite, false, 18.0f);
}

void drawSidebar(Graphics& g, const Layout& l) {
    SolidBrush rail(C_HEADER);
    g.FillRectangle(&rail, 0.0f, 72.0f, 206.0f, static_cast<float>(l.height - 96));
    Pen separator(C_BORDER, 1.0f);
    g.DrawLine(&separator, 205.0f, 72.0f, 205.0f, static_cast<float>(l.height - 24));

    drawText(g, L"WORKSPACE", l.tabs.X + 12.0f, l.tabs.Y + 14.0f, 9.5f, C_GRAY, true);
    const std::array<std::wstring, 7> labels{L"Palco", L"Timbres", L"Pads", L"Mixer", L"Efeitos", L"RGB", L"Sistema"};
    const std::array<std::wstring, 7> details{
        L"Cena e performance", L"Instrumentos e teclado", L"Matriz 4 × 4 e kits",
        L"Camadas e faders", L"Delay, reverb e EQ", L"Cores e animações",
        L"Conexão e preferências"
    };
    const std::array<Section, 7> sections{Section::Stage, Section::Timbres, Section::Pads, Section::Mixer, Section::Effects, Section::Rgb, Section::System};
    const std::array<int, 7> ids{BtnTabStage, BtnTabTimbres, BtnTabPads, BtnTabMixer, BtnTabEffects, BtnTabRgb, BtnTabSystem};
    for (int i = 0; i < 7; ++i) {
        const float y = l.tabs.Y + 34.0f + i * 62.0f;
        const bool selected = gSection == sections[i];
        RectF item(l.tabs.X + 4.0f, y, l.tabs.Width - 8.0f, 54.0f);
        if (selected) {
            fillRound(g, item, C_CARD_ALT, C_BORDER, 9.0f, 0.7f);
            fillRound(g, RectF(item.X + 1.0f, item.Y + 9.0f, 3.0f, item.Height - 18.0f),
                      C_AMBER, C_AMBER, 1.5f, 0.0f);
        }
        drawText(g, L"0" + std::to_wstring(i + 1), item.X + 13.0f, item.Y + 10.0f,
                 9.0f, selected ? C_AMBER : C_GRAY, true);
        drawText(g, labels[i], item.X + 40.0f, item.Y + 8.0f,
                 12.0f, selected ? C_WHITE : C_GRAY, true);
        drawText(g, details[i], item.X + 40.0f, item.Y + 30.0f,
                 9.0f, C_GRAY, false);
        addButton(ids[i], item);
    }

    const float hintY = l.tabs.Y + l.tabs.Height - 91.0f;
    Pen divider(C_BORDER, 1.0f);
    g.DrawLine(&divider, l.tabs.X + 8.0f, hintY - 14.0f, l.tabs.X + l.tabs.Width - 8.0f, hintY - 14.0f);
    drawText(g, L"FLUXO DE TRABALHO", l.tabs.X + 12.0f, hintY + 1.0f, 9.0f, C_AMBER, true);
    std::wstring hint = L"Selecione uma área para começar.";
    switch (gSection) {
    case Section::Stage: hint = L"Escolha a cena e abra os módulos usados na apresentação."; break;
    case Section::Timbres: hint = L"Explore sons e toque diretamente pelo teclado virtual."; break;
    case Section::Pads: hint = L"Dispare efeitos de abertura, transição e ambiência."; break;
    case Section::Mixer: hint = L"Ajuste cada camada sem perder o controle da mixagem."; break;
    case Section::Effects: hint = L"Crie profundidade e movimento com os processadores."; break;
    case Section::Rgb: hint = L"Personalize a resposta visual do controlador."; break;
    case Section::System: hint = L"Consulte áudio, MIDI e as preferências do aplicativo."; break;
    }
    drawTextBox(g, hint, RectF(l.tabs.X + 12.0f, hintY + 20.0f, l.tabs.Width - 24.0f, 54.0f),
                10.0f, C_GRAY, false, Gdiplus::StringAlignmentNear);
}

void drawQuickAccess(Graphics& g, const Layout& l) {
    std::wstring title = L"Palco";
    std::wstring subtitle = L"Cena ativa, estado do instrumento e acesso rápido à performance.";
    switch (gSection) {
    case Section::Stage: break;
    case Section::Timbres:
        title = L"Timbres";
        subtitle = L"Biblioteca, camadas e teclado virtual de 37 teclas.";
        break;
    case Section::Pads:
        title = L"Pads";
        subtitle = L"Matriz 4 × 4, kits e samples personalizados.";
        break;
    case Section::Mixer:
        title = L"Mixer";
        subtitle = L"Camadas, níveis e aprendizado dos controles físicos.";
        break;
    case Section::Effects:
        title = L"Efeitos";
        subtitle = L"Cenas, processamento por camada e efeitos master.";
        break;
    case Section::Rgb:
        title = L"RGB";
        subtitle = L"Animações e cores para os 16 LEDs físicos.";
        break;
    case Section::System:
        title = L"Sistema";
        subtitle = L"Conexão, áudio, MIDI e preferências do aplicativo.";
        break;
    }
    drawText(g, title, l.quick.X + 2.0f, l.quick.Y + 2.0f, 19.0f, C_WHITE, true);
    drawText(g, subtitle, l.quick.X + 3.0f, l.quick.Y + 29.0f, 10.5f, C_GRAY, false);

    // Scene shortcuts live only on Palco, matching the mobile performance home.
    if (gSection == Section::Stage) {
        const float right = l.quick.X + l.quick.Width;
        drawButton(g, BtnStageDefault, RectF(right - 318.0f, l.quick.Y + 5.0f, 150.0f, 38.0f),
                   L"PADRÃO DE PALCO", gActivePresetName == L"Stage Default", false, 9.5f);
        drawButton(g, BtnLiveBeat, RectF(right - 158.0f, l.quick.Y + 5.0f, 154.0f, 38.0f),
                   L"PIANO + SYNTH", gActivePresetName == L"Live Beat & Synth", false, 9.5f);
    }
}

void drawVirtualKeyboard(Graphics& g, const RectF& keyboard) {
    gLayout.keyboard = keyboard;
    const int whiteKeys = 22;
    const float keyW = keyboard.Width / static_cast<float>(whiteKeys);
    const float y0 = keyboard.Y;
    constexpr int whiteSemitones[7] = {0, 2, 4, 5, 7, 9, 11};
    for (int i = 0; i < whiteKeys; ++i) {
        const int note = 48 + (i / 7) * 12 + whiteSemitones[i % 7];
        RectF key(keyboard.X + i * keyW, y0, keyW - 1.0f, keyboard.Height);
        const Color fill = gHeldVirtualNote == note
            ? Color(255, 255, 232, 192)
            : Color(255, 244, 246, 247);
        fillRound(g, key, fill, Color(255, 83, 99, 110), 4.0f, 0.8f);
    }
    constexpr int beforeWhite[5] = {0, 1, 3, 4, 5};
    constexpr int semitones[5] = {1, 3, 6, 8, 10};
    for (int octave = 0; octave < 3; ++octave) {
        for (int k = 0; k < 5; ++k) {
            const float center = keyboard.X + (octave * 7 + beforeWhite[k] + 1) * keyW;
            const int note = 48 + octave * 12 + semitones[k];
            const bool pressed = gHeldVirtualNote == note;
            RectF key(center - keyW * 0.27f, y0, keyW * 0.54f, keyboard.Height * 0.58f);
            fillRound(g, key, pressed ? C_AMBER : Color(255, 12, 18, 24), C_BORDER, 4.0f, 0.8f);
        }
    }
}

void drawStagePage(Graphics& g, const Layout& l) {
    const float gap = 14.0f;
    const float mainW = l.body.Width * 0.60f;
    const float quickX = l.body.X + mainW + gap;
    const float quickW = l.body.Width - mainW - gap;
    const float topH = std::min(220.0f, l.body.Height * 0.42f);

    RectF scene(l.body.X, l.body.Y, mainW, topH);
    RectF quick(quickX, l.body.Y, quickW, topH);
    drawCard(g, scene, L"CENA DE PERFORMANCE", L"Resumo do instrumento e estado da sessão");
    drawCard(g, quick, L"ACESSO RÁPIDO", L"Os mesmos módulos da experiência mobile");

    std::wstring timbre = gAudio ? gAudio->presetName(gSelectedPreset) : L"";
    if (timbre.empty()) timbre = L"Acoustic Grand Piano";
    drawText(g, L"SOM PRINCIPAL", scene.X + 20.0f, scene.Y + 54.0f, 10.0f, C_AMBER, true);
    drawTextBox(g, timbre, RectF(scene.X + 20.0f, scene.Y + 72.0f, mainW - 40.0f, 30.0f),
                17.0f, C_WHITE, true, Gdiplus::StringAlignmentNear);
    drawText(g, L"CENA ATIVA", scene.X + 20.0f, scene.Y + 111.0f, 9.0f, C_GRAY, true);
    drawTextBox(g, gActivePresetName, RectF(scene.X + 20.0f, scene.Y + 128.0f, mainW - 40.0f, 19.0f),
                11.0f, C_WHITE, true, Gdiplus::StringAlignmentNear);

    const float metricY = scene.Y + topH - 28.0f;
    const float metricW = (mainW - 52.0f) / 3.0f;
    drawPill(g, RectF(scene.X + 20.0f, metricY, metricW, 25.0f), L"37 TECLAS", C_CARD_ALT, C_CYAN);
    drawPill(g, RectF(scene.X + 26.0f + metricW, metricY, metricW, 25.0f), L"16 PADS", C_CARD_ALT, C_AMBER);
    drawPill(g, RectF(scene.X + 32.0f + metricW * 2.0f, metricY, metricW, 25.0f),
             L"8 CAMADAS", C_CARD_ALT, C_GREEN);

    const float btnGap = 10.0f;
    const float btnW = (quickW - 48.0f - btnGap) / 2.0f;
    const float btnY = quick.Y + 66.0f;
    drawButton(g, BtnTabTimbres, RectF(quick.X + 18.0f, btnY, btnW, 40.0f), L"TIMBRES", false, false, 9.5f);
    drawButton(g, BtnTabPads, RectF(quick.X + 28.0f + btnW, btnY, btnW, 40.0f), L"DRUM PADS", false, false, 9.5f);
    drawButton(g, BtnTabMixer, RectF(quick.X + 18.0f, btnY + 50.0f, btnW, 40.0f), L"MIXER", false, false, 9.5f);
    drawButton(g, BtnTabEffects, RectF(quick.X + 28.0f + btnW, btnY + 50.0f, btnW, 40.0f), L"EFEITOS", false, false, 9.5f);

    const float controlsY = l.body.Y + topH + gap;
    const float controlsH = std::min(112.0f, std::max(96.0f, l.body.Height * 0.22f));
    RectF controls(l.body.X, controlsY, l.body.Width, controlsH);
    drawCard(g, controls, L"CONTROLES DE PERFORMANCE", L"Volume geral, conexão e transporte");
    drawSlider(g, SliderMaster, controls.X + 22.0f, controls.Y + 68.0f,
               std::max(240.0f, controls.Width - 440.0f), 0.0f, 1.0f, gMasterVolume,
               L"VOLUME GERAL", percentText(gMasterVolume));
    drawPill(g, RectF(controls.X + controls.Width - 410.0f, controls.Y + 68.0f, 126.0f, 26.0f),
             gMidi && gMidi->connected() ? L"MIDI CONECTADO" : L"MIDI OFFLINE",
             gMidi && gMidi->connected() ? Color(255, 24, 61, 48) : Color(255, 58, 33, 43),
             gMidi && gMidi->connected() ? C_GREEN : C_CORAL);
    drawButton(g, BtnTestAudio, RectF(controls.X + controls.Width - 270.0f, controls.Y + 64.0f, 122.0f, 34.0f),
               L"TESTAR ÁUDIO", false, true, 9.0f);
    drawButton(g, BtnPanicStop, RectF(controls.X + controls.Width - 136.0f, controls.Y + 64.0f, 122.0f, 34.0f),
               L"PARAR TUDO", false, false, 9.0f);

    const float keyboardY = controls.Y + controlsH + gap;
    const float keyboardCardH = std::max(100.0f, l.body.Y + l.body.Height - keyboardY);
    RectF keyboardCard(l.body.X, keyboardY, l.body.Width, keyboardCardH);
    drawCard(g, keyboardCard, L"TECLADO VIRTUAL · 37 TECLAS", L"Toque ou arraste pelas teclas para testar o timbre selecionado");
    const float keyboardHeight = std::max(60.0f, std::min(220.0f, keyboardCardH - 72.0f));
    RectF keyboard(keyboardCard.X + 18.0f, keyboardCard.Y + 60.0f,
                   keyboardCard.Width - 36.0f, keyboardHeight);
    drawVirtualKeyboard(g, keyboard);
}

void drawSystemPage(Graphics& g, const Layout& l) {
    const float gap = 12.0f;
    const float cardW = (l.body.Width - gap) * 0.5f;
    const float cardH = (l.body.Height - gap) * 0.5f;
    RectF audio(l.body.X, l.body.Y, cardW, cardH);
    RectF midi(l.body.X + cardW + gap, l.body.Y, cardW, cardH);
    RectF data(l.body.X, l.body.Y + cardH + gap, l.body.Width, cardH);

    drawCard(g, audio, L"CONEXÃO E ÁUDIO", L"Estado dos dispositivos e saída de som");
    drawText(g, L"ENTRADA MIDI", audio.X + 20.0f, audio.Y + 70.0f, 9.5f, C_GRAY, true);
    drawTextBox(g, currentMidiStatus(), RectF(audio.X + 20.0f, audio.Y + 88.0f, cardW - 40.0f, 27.0f),
                10.5f, gMidi && gMidi->connected() ? C_GREEN : C_CORAL, true, Gdiplus::StringAlignmentNear);
    drawText(g, L"SAÍDA DE ÁUDIO", audio.X + 20.0f, audio.Y + 120.0f, 9.5f, C_GRAY, true);
    drawTextBox(g, currentAudioStatus(), RectF(audio.X + 20.0f, audio.Y + 138.0f, cardW - 40.0f, 18.0f),
                9.5f, C_WHITE, false, Gdiplus::StringAlignmentNear);
    drawButton(g, BtnAudio, RectF(audio.X + 20.0f, audio.Y + cardH - 47.0f, (cardW - 48.0f) * 0.5f, 34.0f),
               L"SELECIONAR SAÍDA", false, false, 8.8f);
    drawButton(g, BtnTestAudio, RectF(audio.X + 28.0f + (cardW - 48.0f) * 0.5f, audio.Y + cardH - 47.0f, (cardW - 48.0f) * 0.5f, 34.0f),
               L"TESTAR ÁUDIO", false, true, 9.0f);

    drawCard(g, midi, L"CONTROLADORES MIDI", L"Mapeamento dos controles físicos");
    drawTextBox(g, L"Faders e aprendizado por camada ficam no Mixer. O estado da conexão MIDI permanece na barra superior.",
                RectF(midi.X + 20.0f, midi.Y + 78.0f, cardW - 40.0f, 58.0f),
                10.5f, C_GRAY, false, Gdiplus::StringAlignmentNear);
    drawButton(g, BtnTabMixer, RectF(midi.X + 20.0f, midi.Y + cardH - 47.0f, cardW - 40.0f, 34.0f),
               L"ABRIR MIXER E MIDI LEARN", false, false, 9.0f);

    drawCard(g, data, L"DADOS E PREFERÊNCIAS", L"Configurações locais deste computador");
    drawTextBox(g, L"Preferências de kit, RGB, som de abertura e vínculos de fader são mantidas no arquivo SMK37Pro.ini. Backup/importação completa e gravação Studio ainda não estão disponíveis no Windows.",
                RectF(data.X + 20.0f, data.Y + 78.0f, data.Width - 40.0f, std::max(70.0f, cardH - 126.0f)),
                10.5f, C_GRAY, false, Gdiplus::StringAlignmentNear);
    drawText(g, L"Áreas equivalentes: Palco · Timbres · Pads · Mixer · Efeitos · RGB · Sistema",
             data.X + 20.0f, data.Y + cardH - 28.0f, 9.0f, C_AMBER, true);
}

void drawPadPage(Graphics& g, const Layout& l) {
    const float bodyH = l.body.Height;
    const float leftW = l.body.Width * 0.64f;
    RectF gridCard(l.body.X, l.body.Y, leftW - 9.0f, bodyH);
    RectF infoCard(l.body.X + leftW + 9.0f, l.body.Y, l.body.Width - leftW - 9.0f, bodyH);
    drawCard(g, gridCard, L"PADS DE PERFORMANCE", L"16 disparos · matriz 4 × 4 · resposta imediata");
    drawCard(g, infoCard, L"BIBLIOTECA DE SONS", L"Kits, samples e efeitos de palco");

    const float gridX = gridCard.X + 20.0f;
    const float gridY = gridCard.Y + 72.0f;
    const float gapX = 10.0f;
    const float gapY = 10.0f;
    const float padW = (gridCard.Width - 52.0f - gapX * 3.0f) / 4.0f;
    const float padH = std::min(94.0f, (gridCard.Height - 108.0f - gapY * 3.0f) / 4.0f);

    for (int i = 0; i < 16; ++i) {
        const int row = i / 4;
        const int col = i % 4;
        RectF pad(gridX + col * (padW + gapX), gridY + row * (padH + gapY), padW, padH);
        const bool selected = (i == gSelectedPad);
        const auto& padRgb = gPadColors[static_cast<size_t>(i)];
        const Color padAccent(255, padRgb.r, padRgb.g, padRgb.b);
        const Color padTint(selected ? 62 : 24, padRgb.r, padRgb.g, padRgb.b);
        fillRound(g, pad, selected ? padTint : Color(255, 17, 25, 34),
                  selected ? padAccent : Color(110, padRgb.r, padRgb.g, padRgb.b),
                  11.0f, selected ? 1.8f : 1.0f);
        fillRound(g, RectF(pad.X + 1.0f, pad.Y + 9.0f, 4.0f, pad.Height - 18.0f),
                  padAccent, padAccent, 2.0f, 0.0f);
        drawText(g, L"0" + std::to_wstring(i + 1), pad.X + 14.0f, pad.Y + 9.0f,
                 9.5f, padAccent, true);
        drawTextBox(g, drumPadLabel(gSelectedDrumKit, i),
                    RectF(pad.X + 10.0f, pad.Y + pad.Height / 2.0f - 14.0f,
                          pad.Width - 20.0f, 26.0f), 11.0f, C_WHITE, true);
        drawText(g, L"MIDI " + std::to_wstring(36 + i) + L" · CH 10",
                 pad.X + pad.Width / 2.0f, pad.Y + pad.Height - 19.0f, 8.5f,
                 selected ? padAccent : C_GRAY, false, Gdiplus::StringAlignmentCenter);
        addButton(BtnPadBase + i, pad);
    }

    const float rx = infoCard.X + 20.0f;
    const float rw = infoCard.Width - 40.0f;
    const std::wstring activeKit = gCustomPadPackActive ? (L"Meu Pack WAV · " + gCustomPadPackName) :
        (gSelectedDrumKit >= 0 && gSelectedDrumKit < static_cast<int>(DrumKitCatalog.size())
            ? DrumKitCatalog[static_cast<size_t>(gSelectedDrumKit)].name : L"Worship Atmos");
    drawText(g, L"BANCO ATIVO", rx, infoCard.Y + 76.0f, 9.5f, C_GRAY, true);
    drawButton(g, BtnDrumKitSelect,
        RectF(rx, infoCard.Y + 96.0f, rw, 42.0f), activeKit + L"  ▾", true, false, 10.5f);
    drawTextBox(g, gCustomPadPackActive ? L"Pack próprio · 16 arquivos WAV carregados" : L"2 coleções dedicadas a efeitos de worship",
        RectF(rx, infoCard.Y + 142.0f, rw, 22.0f), 9.5f, C_GRAY, false, Gdiplus::StringAlignmentNear);

    drawText(g, L"EFEITO SELECIONADO", rx, infoCard.Y + 190.0f, 9.5f, C_GRAY, true);
    drawText(g, L"0" + std::to_wstring(gSelectedPad + 1), rx, infoCard.Y + 218.0f,
             11.0f, C_AMBER, true);
    drawTextBox(g, drumPadLabel(gSelectedDrumKit, gSelectedPad),
                RectF(rx, infoCard.Y + 240.0f, rw, 38.0f), 17.0f, C_WHITE, true,
                Gdiplus::StringAlignmentNear);
    drawTextBox(g, gCustomPadPackActive
        ? L"Cada arquivo pad01.wav até pad16.wav é carregado no pad correspondente. Toque para testar a resposta do kit."
        : L"Toque no pad para disparar o efeito. O pad físico e a matriz virtual usam o mesmo mapeamento MIDI.",
        RectF(rx, infoCard.Y + 286.0f, rw, 62.0f), 10.0f, C_GRAY, false,
        Gdiplus::StringAlignmentNear);
    drawButton(g, BtnImportPadWav, RectF(rx, infoCard.Y + 350.0f, rw, 32.0f),
        gCustomPadPackLoaded ? L"SUBSTITUIR PACK WAV" : L"IMPORTAR PACK WAV · 16 PADS",
        false, gCustomPadPackLoaded, 9.0f);

    const float statusY = infoCard.Y + bodyH - 94.0f;
    fillRound(g, RectF(rx, statusY, rw, 74.0f), C_CARD, C_BORDER, 9.0f, 0.8f);
    drawText(g, L"CONTROLADOR", rx + 12.0f, statusY + 12.0f, 9.0f, C_GRAY, true);
    drawTextBox(g, gMidi && gMidi->connected() ? gMidi->connectedName() : L"Aguardando SMK-37",
                RectF(rx + 12.0f, statusY + 27.0f, rw - 24.0f, 18.0f), 10.5f,
                gMidi && gMidi->connected() ? C_GREEN : C_CORAL, true,
                Gdiplus::StringAlignmentNear);
    const auto count = gMidi ? gMidi->messagesReceived() : 0;
    drawText(g, L"Mensagens MIDI: " + std::to_wstring(count),
             rx + 12.0f, statusY + 51.0f, 9.0f, C_GRAY);
}

void drawMixerPage(Graphics& g, const Layout& l) {
    const float top = l.body.Y + 2.0f;
    const float bankW = 158.0f;
    drawButton(g, BtnLayerBankOne, RectF(l.body.X, top, bankW, 34.0f),
               L"BANCO 1 · CAMADAS 1–4", gSelectedMixerBank == 0, false, 9.0f);
    drawButton(g, BtnLayerBankTwo, RectF(l.body.X + bankW + 8.0f, top, bankW, 34.0f),
               L"BANCO 2 · CAMADAS 5–8", gSelectedMixerBank == 1, false, 9.0f);
    drawSlider(g, SliderMaster, l.body.X + bankW * 2.0f + 40.0f, top + 10.0f,
               std::max(180.0f, l.body.Width - bankW * 2.0f - 60.0f),
               0.0f, 1.0f, gMasterVolume, L"MASTER", percentText(gMasterVolume));
    const float contentTop = top + 46.0f;
    const float gap = 12.0f;
    const float cardW = (l.body.Width - gap * 3.0f) / 4.0f;
    const float cardH = l.body.Height - 54.0f;
    static constexpr const wchar_t* names[8] = {
        L"PIANO ACÚSTICO", L"SYNTH / PAD", L"PIANO ELÉTRICO", L"BAIXO",
        L"CORDAS", L"CORAL", L"ÓRGÃO", L"ATMOSFERA"
    };
    for (int slot = 0; slot < 4; ++slot) {
        const int layer = std::clamp(gFaderLayerTargets[slot], 0, 7);
        RectF card(l.body.X + slot * (cardW + gap), contentTop, cardW, cardH);
        drawCard(g, card, L"CAMADA " + std::to_wstring(layer + 1), names[layer]);
        drawButton(g, BtnFaderTargetBase + slot,
                   RectF(card.X + 14.0f, card.Y + 62.0f, card.Width - 28.0f, 28.0f),
                   L"FADER " + std::to_wstring(slot + 1) + L" → CAMADA " + std::to_wstring(layer + 1),
                   false, false, 9.0f);
        drawText(g, L"INSTRUMENTO", card.X + 16.0f, card.Y + 101.0f, 9.5f, C_GRAY, true);
        drawButton(g, BtnLayerProgramBase + slot,
                   RectF(card.X + 14.0f, card.Y + 119.0f, card.Width - 28.0f, 34.0f),
                   layerProgramName(layer), false, false, 9.5f);
        drawSlider(g, SliderLayer0 + slot, card.X + 16.0f, card.Y + 180.0f,
                   card.Width - 32.0f, 0.0f, 1.0f, gLayerVolumes[layer], L"VOLUME", percentText(gLayerVolumes[layer]));
        drawSlider(g, SliderLayerPan0 + slot, card.X + 16.0f, card.Y + 238.0f,
                   card.Width - 32.0f, 0.0f, 1.0f, gLayerPans[layer], L"PAN",
                   gLayerPans[layer] < 0.48f ? L"ESQUERDA" : (gLayerPans[layer] > 0.52f ? L"DIREITA" : L"CENTRO"));
        drawText(g, L"OITAVA", card.X + 16.0f, card.Y + 290.0f, 9.5f, C_GRAY, true);
        drawButton(g, BtnLayerOctMinusBase + slot, RectF(card.X + 14.0f, card.Y + 309.0f, 40.0f, 30.0f), L"−");
        drawPill(g, RectF(card.X + 61.0f, card.Y + 312.0f, card.Width - 122.0f, 24.0f),
                 (gLayerOctaves[layer] > 0 ? L"+" : L"") + std::to_wstring(gLayerOctaves[layer]), C_CARD_ALT, C_CYAN);
        drawButton(g, BtnLayerOctPlusBase + slot, RectF(card.X + card.Width - 54.0f, card.Y + 309.0f, 40.0f, 30.0f), L"+");
        const float half = (card.Width - 38.0f) * 0.5f;
        drawButton(g, BtnLayerMuteBase + slot, RectF(card.X + 14.0f, card.Y + 350.0f, half, 30.0f),
                   gLayerMutes[layer] ? L"MUTE ON" : L"MUTE", gLayerMutes[layer], false, 8.8f);
        drawButton(g, BtnLayerSoloBase + slot, RectF(card.X + 24.0f + half, card.Y + 350.0f, half, 30.0f),
                   gLayerSolos[layer] ? L"SOLO ON" : L"SOLO", gLayerSolos[layer], false, 8.8f);
        const std::wstring learnLabel = (gMidiLearnFader == slot) ? L"MOVA O FADER AGORA" :
            (gFaderMidiCc[slot] >= 0 ? L"FADER " + std::to_wstring(slot + 1) + L" · CC " +
                std::to_wstring(gFaderMidiCc[slot]) : L"APRENDER FADER FÍSICO");
        drawButton(g, BtnLayerMidiLearnBase + slot,
                   RectF(card.X + 14.0f, card.Y + 392.0f, card.Width - 28.0f, 34.0f),
                   learnLabel, gMidiLearnFader == slot, gFaderMidiCc[slot] >= 0, 8.8f);
    }
}

struct PresetStylePack {
    const wchar_t* name;
    const wchar_t* description;
    std::array<const wchar_t*, 9> terms;
};

const std::array<const wchar_t*, 7> PresetCategories{
    L"Todos", L"Piano", L"Baixo", L"Teclados", L"Strings", L"Synths / Pads", L"Efeitos"
};

const std::array<PresetStylePack, 8> PresetStylePacks{{
    {L"Worship / Gospel", L"Pianos, órgãos, cordas, coral e pads de ambiência.",
        {L"piano",L"pad",L"choir",L"church",L"string",L"organ",L"warm",L"atmosphere",nullptr}},
    {L"Jazz", L"Pianos elétricos, baixos, metais, órgãos e instrumentos acústicos.",
        {L"jazz",L"piano",L"bass",L"sax",L"trumpet",L"muted",L"vibes",L"organ",nullptr}},
    {L"Pop", L"Timbres versáteis para teclas, synths, cordas e bases.",
        {L"piano",L"electric",L"pad",L"string",L"synth",L"bass",L"choir",L"organ",nullptr}},
    {L"Rock", L"Órgãos, guitarras, baixos e synths de presença.",
        {L"rock",L"organ",L"guitar",L"distortion",L"power",L"synth",L"bass",L"lead",nullptr}},
    {L"Trap / Hip-Hop", L"Synth bass, leads, pads e timbres eletrônicos.",
        {L"synth bass",L"bass",L"808",L"lead",L"sweep",L"fx",L"pad",L"sub",nullptr}},
    {L"Electronic", L"Leads, basses, synths e texturas digitais.",
        {L"synth",L"lead",L"bass",L"square",L"saw",L"fx",L"pad",L"sequence",nullptr}},
    {L"Ambient", L"Pads, vozes, texturas longas e camadas atmosféricas.",
        {L"pad",L"atmosphere",L"choir",L"warm",L"sweep",L"string",L"rain",L"crystal",nullptr}},
    {L"Cinematic", L"Orquestra, coral, pads e efeitos de trilha.",
        {L"string",L"choir",L"orchestra",L"pad",L"impact",L"soundtrack",L"fx",L"halo",nullptr}}
}};

std::wstring lowerPresetText(std::wstring text) {
    std::transform(text.begin(), text.end(), text.begin(),
        [](wchar_t ch) { return static_cast<wchar_t>(towlower(ch)); });
    return text;
}

bool presetContainsAny(const std::wstring& name, std::initializer_list<const wchar_t*> terms) {
    const std::wstring lower = lowerPresetText(name);
    for (const wchar_t* term : terms) {
        if (term && lower.find(term) != std::wstring::npos) return true;
    }
    return false;
}

bool presetMatchesCategory(const std::wstring& name, int category) {
    switch (category) {
    case 1: return presetContainsAny(name, {L"piano",L"grand",L"bright",L"honky",L"celesta",L"harpsi"});
    case 2: return presetContainsAny(name, {L"bass",L"baixo",L"sub"});
    case 3: return presetContainsAny(name, {L"organ",L"órgão",L"clav",L"accordion",L"harmonica",L"harpsi",L"electric piano"});
    case 4: return presetContainsAny(name, {L"string",L"violin",L"viola",L"cello",L"harp",L"pizz",L"tremolo",L"orchestra"});
    case 5: return presetContainsAny(name, {L"synth",L"pad",L"lead",L"square",L"saw",L"sweep",L"polysynth"});
    case 6: return presetContainsAny(name, {L"fx",L"rain",L"echo",L"soundtrack",L"crystal",L"goblins",L"sci-fi",L"brightness"});
    default: return true;
    }
}

bool presetMatchesPack(const std::wstring& name, int packIndex) {
    if (packIndex < 0 || packIndex >= static_cast<int>(PresetStylePacks.size())) return true;
    const std::wstring lower = lowerPresetText(name);
    for (const wchar_t* term : PresetStylePacks[static_cast<size_t>(packIndex)].terms) {
        if (term && lower.find(term) != std::wstring::npos) return true;
    }
    return false;
}

bool presetMatchesCurrentFilter(int index, const std::wstring& name) {
    if (gPresetFavoritesOnly && gFavoritePresetIndices.find(index) == gFavoritePresetIndices.end()) return false;
    if (gPresetWorkspaceTab == 0 && !presetMatchesCategory(name, gPresetCategoryIndex)) return false;
    if (gPresetWorkspaceTab == 1 && !presetMatchesPack(name, gPresetPackIndex)) return false;
    if (!gPresetSearchQuery.empty()) {
        const std::wstring lowerQuery = lowerPresetText(gPresetSearchQuery);
        if (lowerPresetText(name).find(lowerQuery) == std::wstring::npos) return false;
    }
    return true;
}

int countMatchingPresets() {
    if (!gAudio) return 0;
    const int count = std::clamp(gAudio->presetCount(), 0, 8192);
    int matches = 0;
    for (int i = 0; i < count; ++i) {
        if (presetMatchesCurrentFilter(i, gAudio->presetName(i))) ++matches;
    }
    return matches;
}


void drawTimbresPage(Graphics& g, const Layout& l) {
    const float tabGap = 8.0f;
    const float tabW = (l.body.Width - tabGap * 2.0f) / 3.0f;
    drawButton(g, BtnPresetTabLibrary, RectF(l.body.X, l.body.Y, tabW, 32.0f),
        L"BIBLIOTECA", gPresetWorkspaceTab == 0, false, 10.0f);
    drawButton(g, BtnPresetTabPacks, RectF(l.body.X + tabW + tabGap, l.body.Y, tabW, 32.0f),
        L"PACKS POR ESTILO", gPresetWorkspaceTab == 1, false, 10.0f);
    drawButton(g, BtnPresetTabKeyboard, RectF(l.body.X + (tabW + tabGap) * 2.0f, l.body.Y, tabW, 32.0f),
        L"TECLADO", gPresetWorkspaceTab == 2, false, 10.0f);

    const float top = l.body.Y + 42.0f;
    const float cardH = std::min(360.0f, std::max(280.0f, l.body.Height * 0.62f));
    const float leftW = l.body.Width * 0.35f;
    RectF soundCard(l.body.X, top, leftW - 8.0f, cardH);
    RectF layerCard(l.body.X + leftW + 8.0f, top, l.body.Width - leftW - 8.0f, cardH);
    drawCard(g, soundCard, L"TIMBRES", L"Biblioteca e seleção de instrumentos");
    drawCard(g, layerCard, L"CAMADAS DE PERFORMANCE", L"Oito instrumentos independentes · seleção por banco");

    const float sx = soundCard.X + 18.0f;
    const float sw = soundCard.Width - 36.0f;
    const std::wstring selectedName = gAudio ? gAudio->presetName(gSelectedPreset) : L"";
    const std::wstring activePreset = selectedName.empty() ? L"Acoustic Grand Piano" : selectedName;

    if (gPresetWorkspaceTab == 0) {
        drawText(g, L"SOUNDFONT CARREGADO", sx, soundCard.Y + 66.0f, 9.5f, C_GRAY, true);
        drawTextBox(g, gSoundFontName, RectF(sx, soundCard.Y + 80.0f, sw, 20.0f),
                    12.0f, C_WHITE, true, Gdiplus::StringAlignmentNear);
        drawButton(g, BtnLoadSf2, RectF(sx, soundCard.Y + 105.0f, sw, 28.0f),
                   L"ABRIR SOUNDFONT (.SF2)", false, false, 9.0f);
        drawText(g, L"BUSCAR TIMBRE", sx, soundCard.Y + 145.0f, 9.5f, C_GRAY, true);
        gPresetSearchRect = RectF(sx, soundCard.Y + 163.0f, sw, 28.0f);
        fillRound(g, gPresetSearchRect, C_CARD_ALT, C_BORDER, 6.0f, 1.0f);
        gPresetSearchControlVisible = true;
        const int categoryIndex = std::clamp(gPresetCategoryIndex, 0,
            static_cast<int>(PresetCategories.size()) - 1);
        drawButton(g, BtnPresetCategory, RectF(sx, soundCard.Y + 200.0f, sw, 28.0f),
            L"CATEGORIA · " + std::wstring(PresetCategories[static_cast<size_t>(categoryIndex)]),
            false, false, 9.0f);
        drawButton(g, BtnPresetFavoriteFilter, RectF(sx, soundCard.Y + 236.0f, sw, 28.0f),
            gPresetFavoritesOnly ? L"★ MOSTRANDO FAVORITOS" : L"☆ FILTRAR FAVORITOS",
            gPresetFavoritesOnly, false, 9.0f);
        drawText(g, std::to_wstring(countMatchingPresets()) + L" timbres encontrados",
            sx, soundCard.Y + 273.0f, 9.0f, C_GRAY);
        drawButton(g, BtnPreset, RectF(sx, soundCard.Y + 294.0f, sw, 28.0f),
            activePreset, false, true, 9.0f);
        const bool favorite = gFavoritePresetIndices.find(gSelectedPreset) != gFavoritePresetIndices.end();
        drawButton(g, BtnPresetFavoriteToggle, RectF(sx, soundCard.Y + 328.0f, sw, 25.0f),
            favorite ? L"★ REMOVER DOS FAVORITOS" : L"☆ ADICIONAR AOS FAVORITOS",
            favorite, false, 8.5f);
    } else if (gPresetWorkspaceTab == 1) {
        const int packIndex = std::clamp(gPresetPackIndex, 0,
            static_cast<int>(PresetStylePacks.size()) - 1);
        const auto& pack = PresetStylePacks[static_cast<size_t>(packIndex)];
        drawText(g, L"SOUNDFONT CARREGADO", sx, soundCard.Y + 66.0f, 9.5f, C_GRAY, true);
        drawTextBox(g, gSoundFontName, RectF(sx, soundCard.Y + 80.0f, sw, 20.0f),
                    12.0f, C_WHITE, true, Gdiplus::StringAlignmentNear);
        drawButton(g, BtnLoadSf2, RectF(sx, soundCard.Y + 105.0f, sw, 28.0f),
                   L"ABRIR SOUNDFONT (.SF2)", false, false, 9.0f);
        drawText(g, L"PACK DE ESTILO", sx, soundCard.Y + 148.0f, 9.5f, C_GRAY, true);
        drawButton(g, BtnPresetPack, RectF(sx, soundCard.Y + 166.0f, sw, 32.0f),
                   pack.name, true, false, 10.0f);
        drawTextBox(g, std::wstring(pack.description), RectF(sx, soundCard.Y + 207.0f, sw, 42.0f),
                    9.5f, C_GRAY, false, Gdiplus::StringAlignmentNear);
        drawButton(g, BtnPresetFavoriteFilter, RectF(sx, soundCard.Y + 254.0f, sw, 28.0f),
            gPresetFavoritesOnly ? L"★ MOSTRANDO FAVORITOS" : L"☆ FILTRAR FAVORITOS",
            gPresetFavoritesOnly, false, 9.0f);
        drawText(g, std::to_wstring(countMatchingPresets()) + L" timbres disponíveis neste SoundFont",
            sx, soundCard.Y + 289.0f, 8.5f, C_GRAY);
        drawButton(g, BtnPreset, RectF(sx, soundCard.Y + 310.0f, sw, 28.0f),
                   activePreset, false, true, 9.0f);
        const bool favorite = gFavoritePresetIndices.find(gSelectedPreset) != gFavoritePresetIndices.end();
        drawButton(g, BtnPresetFavoriteToggle, RectF(sx, soundCard.Y + 342.0f, sw, 18.0f),
            favorite ? L"★ FAVORITO" : L"☆ FAVORITAR", favorite, false, 8.0f);
        drawText(g, L"Filtros de estilo sobre os programas disponíveis no SoundFont carregado.",
                 sx, soundCard.Y + cardH - 3.0f, 8.0f, C_GRAY);
    } else {
        drawText(g, L"INSTRUMENTO SELECIONADO", sx, soundCard.Y + 70.0f, 9.5f, C_GRAY, true);
        drawButton(g, BtnPreset, RectF(sx, soundCard.Y + 92.0f, sw, 36.0f),
                   activePreset, false, true, 10.0f);
        const bool favorite = gFavoritePresetIndices.find(gSelectedPreset) != gFavoritePresetIndices.end();
        drawButton(g, BtnPresetFavoriteToggle, RectF(sx, soundCard.Y + 137.0f, sw, 28.0f),
            favorite ? L"★ REMOVER FAVORITO" : L"☆ ADICIONAR FAVORITO",
            favorite, false, 9.0f);
        drawSlider(g, SliderMaster, sx, soundCard.Y + 192.0f, sw,
                   0.0f, 1.0f, gMasterVolume, L"VOLUME GERAL", percentText(gMasterVolume));
        drawText(g, L"TRANSPOSIÇÃO", sx, soundCard.Y + 254.0f, 9.5f, C_GRAY, true);
        drawButton(g, BtnMasterOctMinus, RectF(sx, soundCard.Y + 274.0f, 42.0f, 30.0f), L"−");
        drawPill(g, RectF(sx + 51.0f, soundCard.Y + 277.0f, 75.0f, 24.0f),
            (gMasterOctave > 0 ? L"+" : L"") + std::to_wstring(gMasterOctave), C_CARD_ALT, C_CYAN);
        drawButton(g, BtnMasterOctPlus, RectF(sx + 135.0f, soundCard.Y + 274.0f, 42.0f, 30.0f), L"+");
        drawText(g, L"Use as teclas virtuais abaixo ou o controlador físico.",
                 sx, soundCard.Y + 322.0f, 9.0f, C_GRAY);
    }

    const float bankY = layerCard.Y + 54.0f;
    const float bankW = (layerCard.Width - 52.0f) * 0.5f;
    drawButton(g, BtnLayerBankOne, RectF(layerCard.X + 18.0f, bankY, bankW, 30.0f),
               L"BANCO 1 · 1–4", gSelectedMixerBank == 0, false, 9.0f);
    drawButton(g, BtnLayerBankTwo, RectF(layerCard.X + 26.0f + bankW, bankY, bankW, 30.0f),
               L"BANCO 2 · 5–8", gSelectedMixerBank == 1, false, 9.0f);
    const float rowY = layerCard.Y + 96.0f;
    const float rowStep = std::min(63.0f, (cardH - 104.0f) / 4.0f);
    static constexpr const wchar_t* names[8] = {
        L"PIANO ACÚSTICO", L"SYNTH / PAD", L"PIANO ELÉTRICO", L"BAIXO",
        L"CORDAS", L"CORAL", L"ÓRGÃO", L"ATMOSFERA"
    };
    for (int slot = 0; slot < 4; ++slot) {
        const int layer = std::clamp(gFaderLayerTargets[slot], 0, 7);
        const float y = rowY + slot * rowStep;
        drawText(g, names[layer], layerCard.X + 20.0f, y, 9.5f, C_WHITE, true);
        drawText(g, percentText(gLayerVolumes[layer]), layerCard.X + layerCard.Width - 20.0f,
                 y, 9.5f, C_AMBER, true, Gdiplus::StringAlignmentFar);
        drawButton(g, BtnFaderTargetBase + slot,
            RectF(layerCard.X + 18.0f, y + 12.0f, std::min(118.0f, layerCard.Width * 0.26f), 22.0f),
            L"CAMADA " + std::to_wstring(layer + 1), false, false, 8.0f);
        const float controlX = layerCard.X + 142.0f;
        const float controlW = layerCard.Width - 162.0f;
        drawButton(g, BtnLayerProgramBase + slot, RectF(controlX, y + 12.0f, controlW, 22.0f),
                   layerProgramName(layer), false, false, 8.0f);
        drawSlider(g, SliderLayer0 + slot, controlX, y + 37.0f,
                   controlW, 0.0f, 1.0f, gLayerVolumes[layer], L"");
    }

    const float keyboardY = top + cardH + 25.0f;
    const float keyboardHeight = std::max(62.0f, l.body.Y + l.body.Height - keyboardY - 8.0f);
    drawText(g, L"TECLADO VIRTUAL · 37 TECLAS", l.body.X + 4.0f, keyboardY - 19.0f,
             9.0f, C_GRAY, true);
    RectF keyboard(l.body.X + 4.0f, keyboardY, l.body.Width - 8.0f,
                   std::min(150.0f, keyboardHeight));
    gLayout.keyboard = keyboard;
    drawVirtualKeyboard(g, keyboard);
}

const RgbModeItem* findRgbModeItem(RgbMode mode) {
    for (const auto& item : RgbModeItems) if (item.mode == mode) return &item;
    return &RgbModeItems[0];
}

void drawRgbPage(Graphics& g, const Layout& l) {
    const float leftW = l.body.Width * 0.57f;
    RectF previewCard(l.body.X, l.body.Y, leftW - 8.0f, l.body.Height);
    RectF controlCard(l.body.X + leftW + 8.0f, l.body.Y, l.body.Width - leftW - 8.0f, l.body.Height);
    drawCard(g, previewCard, L"RGB · MATRIZ DO SMK-37", L"16 LEDs físicos · duas fileiras de oito pads");
    drawCard(g, controlCard, L"ILUMINAÇÃO E PERSONALIZAÇÃO", L"Cor por pad, efeitos e envio MIDI SysEx");

    const float gridX = previewCard.X + 22.0f;
    const float gapX = 7.0f;
    const float padW = (previewCard.Width - 58.0f - gapX * 7.0f) / 8.0f;
    const float padH = std::min(84.0f, (previewCard.Height - 178.0f) / 2.0f);
    const float gridY = previewCard.Y + 112.0f;
    for (int i = 0; i < 16; ++i) {
        const int row = i / 8;
        const int col = i % 8;
        RectF pad(gridX + col * (padW + gapX), gridY + row * (padH + 14.0f), padW, padH);
        const auto color = gPadColors[i];
        const bool selected = i == gRgbSelectedPad;
        const Color base(255, color.r, color.g, color.b);
        fillRound(g, pad, Color(255, 20, 27, 38), selected ? C_AMBER : C_BORDER,
                  11.0f, selected ? 2.0f : 1.0f);
        SolidBrush glow(Color(70, color.r, color.g, color.b));
        SolidBrush led(base);
        const float ledSize = std::min(28.0f, padH * 0.36f);
        g.FillEllipse(&glow, pad.X + (pad.Width - ledSize * 1.55f) * 0.5f,
                      pad.Y + 8.0f, ledSize * 1.55f, ledSize * 1.55f);
        g.FillEllipse(&led, pad.X + (pad.Width - ledSize) * 0.5f,
                      pad.Y + 8.0f + ledSize * 0.275f, ledSize, ledSize);
        drawTextBox(g, L"PAD " + std::to_wstring(i + 1),
                    RectF(pad.X + 3.0f, pad.Y + padH - 26.0f, pad.Width - 6.0f, 20.0f),
                    10.0f, selected ? C_AMBER : C_WHITE, true);
        addButton(BtnRgbPadBase + i, pad);
    }

    const float x = controlCard.X + 20.0f;
    const float w = controlCard.Width - 40.0f;
    drawText(g, L"EFEITO RGB", x, controlCard.Y + 76.0f, 11.0f, C_GRAY, true);
    const auto* selectedMode = findRgbModeItem(gRgbMode);
    drawButton(g, BtnRgbModeSelect, RectF(x, controlCard.Y + 98.0f, w, 36.0f),
               L"EFEITO · " + std::wstring(selectedMode ? selectedMode->label : L"Estático"),
               gRgbMode != RgbMode::Static, false, 10.0f);

    const float columnGap = 18.0f;
    const float columnW = (w - columnGap) * 0.5f;
    const float leftX = x;
    const float rightX = x + columnW + columnGap;
    drawText(g, L"COR DO PAD " + std::to_wstring(gRgbSelectedPad + 1), leftX,
             controlCard.Y + 151.0f, 11.0f, C_GRAY, true);
    const std::array<RgbColor, 8> palette{{
        {90,174,255}, {67,213,216}, {255,98,138}, {255,195,107},
        {171,140,255}, {67,212,154}, {255,139,92}, {113,199,242}
    }};
    const float swatchGap = 6.0f;
    const float swatchW = (columnW - swatchGap * 3.0f) / 4.0f;
    for (int i = 0; i < 8; ++i) {
        const int row = i / 4;
        const int col = i % 4;
        RectF swatch(leftX + col * (swatchW + swatchGap),
                     controlCard.Y + 172.0f + row * 31.0f, swatchW, 24.0f);
        const auto c = palette[i];
        const Color fill(255, c.r, c.g, c.b);
        fillRound(g, swatch, fill, C_BORDER, 7.0f, 1.0f);
        if (gPadColors[gRgbSelectedPad].r == c.r && gPadColors[gRgbSelectedPad].g == c.g &&
            gPadColors[gRgbSelectedPad].b == c.b) {
            Pen selected(C_WHITE, 2.0f);
            g.DrawRectangle(&selected, swatch.X + 2.0f, swatch.Y + 2.0f,
                            swatch.Width - 4.0f, swatch.Height - 4.0f);
        }
        addButton(BtnRgbPaletteBase + i, swatch);
    }
    drawButton(g, BtnRgbCustom, RectF(leftX, controlCard.Y + 240.0f, columnW, 32.0f),
               L"OUTRA COR…", false, false, 10.0f);
    drawButton(g, BtnRgbApplyAll, RectF(leftX, controlCard.Y + 280.0f, columnW, 32.0f),
               L"APLICAR AOS 16", false, false, 10.0f);

    drawText(g, L"VELOCIDADE DO EFEITO", rightX, controlCard.Y + 151.0f, 10.0f, C_GRAY, true);
    drawSlider(g, SliderRgbBpm, rightX, controlCard.Y + 174.0f, columnW, 40.0f, 240.0f,
               static_cast<float>(gRgbBpm), L"", std::to_wstring(gRgbBpm) + L" BPM");
    drawButton(g, BtnRgbConnect, RectF(rightX, controlCard.Y + 224.0f, columnW, 32.0f),
               gMidiOut && gMidiOut->connected() ? L"MIDI OUT CONECTADO" : L"CONECTAR MIDI OUT",
               false, gMidiOut && gMidiOut->connected(), 9.0f);
    drawButton(g, BtnRgbSend, RectF(rightX, controlCard.Y + 264.0f, columnW, 32.0f),
               L"ENVIAR RGB", false, true, 10.0f);
    drawButton(g, BtnStartupSound, RectF(rightX, controlCard.Y + 304.0f, columnW, 32.0f),
               gStartupSoundEnabled ? L"SOM DE ABERTURA · ON" : L"SOM DE ABERTURA · OFF",
               gStartupSoundEnabled, false, 9.0f);
    const std::wstring rgbStatus = gMidiOut && gMidiOut->connected()
        ? (L"Saída: " + gMidiOut->connectedName())
        : (gMidiOut ? gMidiOut->status() : L"Saída MIDI RGB indisponível");
    drawTextBox(g, rgbStatus, RectF(rightX, controlCard.Y + 344.0f, columnW, 28.0f),
                9.0f, C_GRAY, false, Gdiplus::StringAlignmentNear);
}

void drawEffectsPage(Graphics& g, const Layout& l) {
    const float tabGap = 8.0f;
    const float tabW = (l.body.Width - tabGap * 4.0f) / 5.0f;
    for (int row = 0; row < 2; ++row) {
        for (int col = 0; col < 4; ++col) {
            const int layer = row * 4 + col;
            drawButton(g, BtnFxLayerBase + layer,
                RectF(l.body.X + col * (tabW + tabGap), l.body.Y + row * 38.0f, tabW, 32.0f),
                L"CAMADA " + std::to_wstring(layer + 1),
                !gFxMasterTab && gSelectedFxLayer == layer, false, 9.0f);
        }
    }
    drawButton(g, BtnFxMaster,
        RectF(l.body.X + 4.0f * (tabW + tabGap), l.body.Y + 38.0f, tabW, 32.0f),
        L"FX MASTER", gFxMasterTab, false, 9.0f);

    const float contentY = l.body.Y + 82.0f;
    const float contentH = l.body.Height - 88.0f;
    const float gap = 12.0f;
    const float cardW = (l.body.Width - gap) / 2.0f;
    const float cardH = (contentH - gap) / 2.0f;

    if (gFxMasterTab) {
        RectF eq(l.body.X, contentY, cardW, cardH);
        RectF delay(l.body.X + cardW + gap, contentY, cardW, cardH);
        RectF reverb(l.body.X, contentY + cardH + gap, cardW, cardH);
        RectF modulation(l.body.X + cardW + gap, contentY + cardH + gap, cardW, cardH);
        drawCard(g, eq, L"MASTER · EQUALIZADOR", L"Processamento do bus principal");
        drawSlider(g, SliderEqLow, eq.X + 20.0f, eq.Y + 64.0f, cardW - 40.0f, -12.0f, 12.0f, gEqLow, L"GRAVES", std::to_wstring(static_cast<int>(gEqLow)) + L" dB");
        drawSlider(g, SliderEqMid, eq.X + 20.0f, eq.Y + 111.0f, cardW - 40.0f, -12.0f, 12.0f, gEqMid, L"MÉDIOS", std::to_wstring(static_cast<int>(gEqMid)) + L" dB");
        drawSlider(g, SliderEqHigh, eq.X + 20.0f, eq.Y + 158.0f, cardW - 40.0f, -12.0f, 12.0f, gEqHigh, L"AGUDOS", std::to_wstring(static_cast<int>(gEqHigh)) + L" dB");
        drawCard(g, delay, L"MASTER · DELAY", L"Bus geral");
        drawSlider(g, SliderDelayMix, delay.X + 20.0f, delay.Y + 64.0f, cardW - 40.0f, 0.0f, 0.75f, gDelayMix, L"MIX", percentText(gDelayMix));
        drawSlider(g, SliderDelayFeedback, delay.X + 20.0f, delay.Y + 111.0f, cardW - 40.0f, 0.0f, 0.82f, gDelayFeedback, L"FEEDBACK", percentText(gDelayFeedback));
        drawSlider(g, SliderDelayTime, delay.X + 20.0f, delay.Y + 158.0f, cardW - 40.0f, 80.0f, 900.0f, gDelayTime, L"TEMPO", std::to_wstring(static_cast<int>(gDelayTime)) + L" ms");
        drawCard(g, reverb, L"MASTER · REVERB", L"Espaço do bus principal");
        drawSlider(g, SliderReverbMix, reverb.X + 20.0f, reverb.Y + 64.0f, cardW - 40.0f, 0.0f, 0.65f, gReverbMix, L"MIX", percentText(gReverbMix));
        drawSlider(g, SliderReverbSize, reverb.X + 20.0f, reverb.Y + 111.0f, cardW - 40.0f, 0.0f, 1.0f, gReverbSize, L"TAMANHO", percentText(gReverbSize));
        drawSlider(g, SliderReverbDamping, reverb.X + 20.0f, reverb.Y + 158.0f, cardW - 40.0f, 0.0f, 1.0f, gReverbDamping, L"AMORTECIMENTO", percentText(gReverbDamping));
        drawCard(g, modulation, L"MASTER · MODULAÇÃO", L"Chorus e largura estéreo do bus");
        drawSlider(g, SliderChorusMix, modulation.X + 20.0f, modulation.Y + 64.0f, cardW - 40.0f, 0.0f, 0.5f, gChorusMix, L"CHORUS", percentText(gChorusMix));
        drawSlider(g, SliderChorusRate, modulation.X + 20.0f, modulation.Y + 111.0f, cardW - 40.0f, 0.05f, 4.0f, gChorusRate, L"VELOCIDADE", std::to_wstring(gChorusRate).substr(0,4));
        drawSlider(g, SliderDrive, modulation.X + 20.0f, modulation.Y + 158.0f, cardW - 40.0f, 0.0f, 1.0f, gDrive, L"DRIVE", percentText(gDrive));
        drawSlider(g, SliderStereoWidth, modulation.X + 20.0f, modulation.Y + 186.0f, cardW - 40.0f, 0.0f, 2.0f, gStereoWidth, L"LARGURA ESTÉREO", std::to_wstring(static_cast<int>(gStereoWidth * 100.0f)) + L"%");
        return;
    }

    auto& fx = gLayerFx[static_cast<size_t>(gSelectedFxLayer)];
    const std::wstring active = L"CAMADA " + std::to_wstring(gSelectedFxLayer + 1);
    RectF delay(l.body.X, contentY, cardW, cardH);
    RectF reverb(l.body.X + cardW + gap, contentY, cardW, cardH);
    RectF motion(l.body.X, contentY + cardH + gap, cardW, cardH);
    RectF tone(l.body.X + cardW + gap, contentY + cardH + gap, cardW, cardH);
    drawCard(g, delay, active + L" · DELAY", L"Insert independente deste instrumento");
    drawSlider(g, SliderFxLayerDelayMix, delay.X + 18.0f, delay.Y + 62.0f, cardW - 36.0f, 0.0f, 0.75f, fx.delayMix, L"MIX", percentText(fx.delayMix));
    drawSlider(g, SliderFxLayerDelayFeedback, delay.X + 18.0f, delay.Y + 108.0f, cardW - 36.0f, 0.0f, 0.82f, fx.delayFeedback, L"FEEDBACK", percentText(fx.delayFeedback));
    drawSlider(g, SliderFxLayerDelayTime, delay.X + 18.0f, delay.Y + 154.0f, cardW - 36.0f, 80.0f, 900.0f, fx.delayTime, L"TEMPO", std::to_wstring(static_cast<int>(fx.delayTime)) + L" ms");
    drawCard(g, reverb, active + L" · REVERB", L"Cauda separada das outras camadas");
    drawSlider(g, SliderFxLayerReverbMix, reverb.X + 18.0f, reverb.Y + 62.0f, cardW - 36.0f, 0.0f, 0.65f, fx.reverbMix, L"MIX", percentText(fx.reverbMix));
    drawSlider(g, SliderFxLayerReverbSize, reverb.X + 18.0f, reverb.Y + 108.0f, cardW - 36.0f, 0.0f, 1.0f, fx.reverbSize, L"TAMANHO", percentText(fx.reverbSize));
    drawSlider(g, SliderFxLayerReverbDamping, reverb.X + 18.0f, reverb.Y + 154.0f, cardW - 36.0f, 0.0f, 1.0f, fx.reverbDamping, L"AMORTECIMENTO", percentText(fx.reverbDamping));
    drawCard(g, motion, active + L" · MOTION", L"Chorus, drive e largura estéreo");
    drawSlider(g, SliderFxLayerChorusMix, motion.X + 18.0f, motion.Y + 62.0f, cardW - 36.0f, 0.0f, 0.5f, fx.chorusMix, L"CHORUS", percentText(fx.chorusMix));
    drawSlider(g, SliderFxLayerChorusRate, motion.X + 18.0f, motion.Y + 108.0f, cardW - 36.0f, 0.10f, 2.50f, fx.chorusRate, L"VELOCIDADE", std::to_wstring(fx.chorusRate).substr(0,4));
    drawSlider(g, SliderFxLayerDrive, motion.X + 18.0f, motion.Y + 154.0f, cardW - 36.0f, 0.0f, 0.75f, fx.drive, L"DRIVE", percentText(fx.drive));
    drawSlider(g, SliderFxLayerStereoWidth, motion.X + 18.0f, motion.Y + 186.0f, cardW - 36.0f, 0.65f, 1.35f, fx.stereoWidth, L"STEREO", std::to_wstring(static_cast<int>(fx.stereoWidth * 100.0f)) + L"%");
    drawCard(g, tone, active + L" · TONE", L"Equalização só deste instrumento");
    drawSlider(g, SliderFxLayerEqLow, tone.X + 18.0f, tone.Y + 62.0f, cardW - 36.0f, -9.0f, 9.0f, fx.eqLow, L"GRAVES", std::to_wstring(static_cast<int>(fx.eqLow)) + L" dB");
    drawSlider(g, SliderFxLayerEqMid, tone.X + 18.0f, tone.Y + 108.0f, cardW - 36.0f, -9.0f, 9.0f, fx.eqMid, L"MÉDIOS", std::to_wstring(static_cast<int>(fx.eqMid)) + L" dB");
    drawSlider(g, SliderFxLayerEqHigh, tone.X + 18.0f, tone.Y + 154.0f, cardW - 36.0f, -9.0f, 9.0f, fx.eqHigh, L"AGUDOS", std::to_wstring(static_cast<int>(fx.eqHigh)) + L" dB");
}

UINT dpiForWindow(HWND window) {
    using GetDpiForWindowFn = UINT(WINAPI*)(HWND);
    static const auto getDpi = reinterpret_cast<GetDpiForWindowFn>(
        GetProcAddress(GetModuleHandleW(L"user32.dll"), "GetDpiForWindow"));
    return getDpi && window ? std::max(96u, getDpi(window)) : 96u;
}

UINT dpiForSystem() {
    using GetDpiForSystemFn = UINT(WINAPI*)();
    static const auto getDpi = reinterpret_cast<GetDpiForSystemFn>(
        GetProcAddress(GetModuleHandleW(L"user32.dll"), "GetDpiForSystem"));
    return getDpi ? std::max(96u, getDpi()) : 96u;
}

void enablePerMonitorDpiAwareness() {
    using SetDpiAwarenessFn = BOOL(WINAPI*)(HANDLE);
    const auto setAwareness = reinterpret_cast<SetDpiAwarenessFn>(
        GetProcAddress(GetModuleHandleW(L"user32.dll"), "SetProcessDpiAwarenessContext"));
    if (setAwareness) {
        setAwareness(reinterpret_cast<HANDLE>(static_cast<INT_PTR>(-4)));
    }
}

Layout makeLayout(HWND window) {
    RECT client{};
    GetClientRect(window, &client);
    gUiScale = static_cast<float>(dpiForWindow(window)) / 96.0f;
    Layout l;
    l.width = std::max(1, static_cast<int>(std::lround((client.right - client.left) / gUiScale)));
    l.height = std::max(1, static_cast<int>(std::lround((client.bottom - client.top) / gUiScale)));
    l.header = RectF(0.0f, 0.0f, static_cast<float>(l.width), 72.0f);
    l.tabs = RectF(12.0f, 84.0f, 190.0f, static_cast<float>(std::max(420, l.height - 108)));
    l.quick = RectF(220.0f, 84.0f, static_cast<float>(std::max(600, l.width - 238)), 52.0f);
    l.body = RectF(220.0f, 148.0f, static_cast<float>(std::max(600, l.width - 238)), static_cast<float>(std::max(420, l.height - 176)));
    l.midiButton = RectF(258.0f, 16.0f, 150.0f, 40.0f);
    l.presetButton = RectF(static_cast<float>(l.width - 286), 16.0f, 220.0f, 40.0f);
    l.favoriteButton = RectF(static_cast<float>(l.width - 58), 16.0f, 38.0f, 40.0f);
    l.audioButton = RectF(static_cast<float>(l.width - 264), 16.0f, 130.0f, 40.0f);
    l.testButton = RectF(static_cast<float>(l.width - 264), 16.0f, 130.0f, 40.0f);
    l.panicButton = RectF(static_cast<float>(l.width - 124), 16.0f, 110.0f, 40.0f);
    return l;
}

void syncPresetSearchControl(HWND hwnd) {
    if (!gPresetSearchEdit) return;
    if (!gPresetSearchControlVisible || gSection != Section::Timbres ||
        gPresetSearchRect.Width <= 0.0f || gPresetSearchRect.Height <= 0.0f) {
        ShowWindow(gPresetSearchEdit, SW_HIDE);
        return;
    }
    const int x = static_cast<int>(std::lround(gPresetSearchRect.X * gUiScale));
    const int y = static_cast<int>(std::lround(gPresetSearchRect.Y * gUiScale));
    const int width = std::max(40, static_cast<int>(std::lround(gPresetSearchRect.Width * gUiScale)));
    const int height = std::max(24, static_cast<int>(std::lround(gPresetSearchRect.Height * gUiScale)));
    SetWindowPos(gPresetSearchEdit, nullptr, x, y, width, height,
        SWP_NOZORDER | SWP_NOACTIVATE);
    ShowWindow(gPresetSearchEdit, SW_SHOWNA);
}

void drawApp(HWND hwnd, HDC hdc) {
    gButtonHits.clear();
    gSliderHits.clear();
    Graphics g(hdc);
    g.SetSmoothingMode(Gdiplus::SmoothingModeAntiAlias);
    g.SetTextRenderingHint(Gdiplus::TextRenderingHintClearTypeGridFit);
    g.SetPageUnit(Gdiplus::UnitPixel);
    gUiScale = static_cast<float>(dpiForWindow(hwnd)) / 96.0f;
    g.ScaleTransform(gUiScale, gUiScale);
    gLayout = makeLayout(hwnd);
    gLayout.keyboard = RectF(0.0f, 0.0f, 0.0f, 0.0f);
    gPresetSearchControlVisible = false;

    SolidBrush background(C_BG);
    g.FillRectangle(&background, 0, 0, gLayout.width, gLayout.height);
    drawHeader(g, gLayout);
    drawSidebar(g, gLayout);
    drawQuickAccess(g, gLayout);

    switch (gSection) {
    case Section::Stage: drawStagePage(g, gLayout); break;
    case Section::Timbres: drawTimbresPage(g, gLayout); break;
    case Section::Pads: drawPadPage(g, gLayout); break;
    case Section::Mixer: drawMixerPage(g, gLayout); break;
    case Section::Effects: drawEffectsPage(g, gLayout); break;
    case Section::Rgb: drawRgbPage(g, gLayout); break;
    case Section::System: drawSystemPage(g, gLayout); break;
    }

    SolidBrush statusBg(C_HEADER);
    g.FillRectangle(&statusBg, 0, gLayout.height - 24, gLayout.width, 24);
    const std::wstring midiStats = gMidi
        ? L"MIDI · " + std::to_wstring(gMidi->messagesReceived()) + L" mensagens"
        : L"MIDI · aguardando";
    drawText(g, midiStats, 20.0f, static_cast<float>(gLayout.height - 19), 9.0f, C_GRAY);
    drawText(g, gAudio ? gAudio->diagnostics() : L"Áudio indisponível",
             static_cast<float>(gLayout.width - 20), static_cast<float>(gLayout.height - 19),
             9.0f, C_GRAY, false, Gdiplus::StringAlignmentFar);
    syncPresetSearchControl(hwnd);
}

void publishLayerFx(int layer) {
    if (!gAudio || layer < 0 || layer >= 8) return;
    const auto& fx = gLayerFx[static_cast<size_t>(layer)];
    gAudio->setLayerEffects(layer, fx.delayMix, fx.delayFeedback, static_cast<int>(std::lround(fx.delayTime)),
        fx.reverbMix, fx.reverbSize, fx.reverbDamping, fx.chorusMix, fx.chorusRate, fx.drive,
        fx.stereoWidth, fx.eqLow, fx.eqMid, fx.eqHigh);
}

void saveLayerFxSettings(int layer) {
    if (layer < 0 || layer >= 8) return;
    const std::wstring ini = appDirectory() + L"\\SMK37Pro.ini";
    const std::wstring section = L"LayerFX" + std::to_wstring(layer + 1);
    const auto& fx = gLayerFx[static_cast<size_t>(layer)];
    auto write = [&](const wchar_t* key, float value) {
        const std::wstring text = std::to_wstring(value);
        WritePrivateProfileStringW(section.c_str(), key, text.c_str(), ini.c_str());
    };
    write(L"DelayMix", fx.delayMix); write(L"DelayFeedback", fx.delayFeedback); write(L"DelayTime", fx.delayTime);
    write(L"ReverbMix", fx.reverbMix); write(L"ReverbSize", fx.reverbSize); write(L"ReverbDamping", fx.reverbDamping);
    write(L"ChorusMix", fx.chorusMix); write(L"ChorusRate", fx.chorusRate); write(L"Drive", fx.drive);
    write(L"StereoWidth", fx.stereoWidth); write(L"EqLow", fx.eqLow); write(L"EqMid", fx.eqMid); write(L"EqHigh", fx.eqHigh);
}

void loadLayerFxSettings() {
    const std::wstring ini = appDirectory() + L"\\SMK37Pro.ini";
    for (int layer = 0; layer < 8; ++layer) {
        const std::wstring section = L"LayerFX" + std::to_wstring(layer + 1);
        auto read = [&](const wchar_t* key, float fallback) {
            wchar_t buffer[64]{};
            GetPrivateProfileStringW(section.c_str(), key, L"", buffer, static_cast<DWORD>(std::size(buffer)), ini.c_str());
            if (!buffer[0]) return fallback;
            wchar_t* end = nullptr;
            const float value = std::wcstof(buffer, &end);
            return end != buffer && std::isfinite(value) ? value : fallback;
        };
        auto& fx = gLayerFx[static_cast<size_t>(layer)];
        fx.delayMix = std::clamp(read(L"DelayMix", fx.delayMix), 0.0f, 0.75f);
        fx.delayFeedback = std::clamp(read(L"DelayFeedback", fx.delayFeedback), 0.0f, 0.82f);
        fx.delayTime = std::clamp(read(L"DelayTime", fx.delayTime), 80.0f, 900.0f);
        fx.reverbMix = std::clamp(read(L"ReverbMix", fx.reverbMix), 0.0f, 0.65f);
        fx.reverbSize = std::clamp(read(L"ReverbSize", fx.reverbSize), 0.0f, 1.0f);
        fx.reverbDamping = std::clamp(read(L"ReverbDamping", fx.reverbDamping), 0.0f, 1.0f);
        fx.chorusMix = std::clamp(read(L"ChorusMix", fx.chorusMix), 0.0f, 0.5f);
        fx.chorusRate = std::clamp(read(L"ChorusRate", fx.chorusRate), 0.10f, 2.50f);
        fx.drive = std::clamp(read(L"Drive", fx.drive), 0.0f, 0.75f);
        fx.stereoWidth = std::clamp(read(L"StereoWidth", fx.stereoWidth), 0.65f, 1.35f);
        fx.eqLow = std::clamp(read(L"EqLow", fx.eqLow), -9.0f, 9.0f);
        fx.eqMid = std::clamp(read(L"EqMid", fx.eqMid), -9.0f, 9.0f);
        fx.eqHigh = std::clamp(read(L"EqHigh", fx.eqHigh), -9.0f, 9.0f);
    }
}

void saveLayerMixerSettings() {
    const std::wstring ini = appDirectory() + L"\\SMK37Pro.ini";
    for (int layer = 0; layer < 8; ++layer) {
        const std::wstring section = L"Layer" + std::to_wstring(layer + 1);
        const std::wstring volume = std::to_wstring(static_cast<int>(std::lround(gLayerVolumes[layer] * 100.0f)));
        const std::wstring pan = std::to_wstring(static_cast<int>(std::lround(gLayerPans[layer] * 100.0f)));
        WritePrivateProfileStringW(section.c_str(), L"VolumePercent", volume.c_str(), ini.c_str());
        WritePrivateProfileStringW(section.c_str(), L"PanPercent", pan.c_str(), ini.c_str());
        WritePrivateProfileStringW(section.c_str(), L"Mute", gLayerMutes[layer] ? L"1" : L"0", ini.c_str());
        WritePrivateProfileStringW(section.c_str(), L"Solo", gLayerSolos[layer] ? L"1" : L"0", ini.c_str());
        WritePrivateProfileStringW(section.c_str(), L"Octave", std::to_wstring(gLayerOctaves[layer]).c_str(), ini.c_str());
    }
}

void saveLayerMidiMappings() {
    const std::wstring ini = appDirectory() + L"\\SMK37Pro.ini";
    WritePrivateProfileStringW(L"Mixer", L"FaderBank", std::to_wstring(gSelectedMixerBank).c_str(), ini.c_str());
    for (int slot = 0; slot < 4; ++slot) {
        const std::wstring ccKey = L"Fader" + std::to_wstring(slot + 1) + L"CC";
        const std::wstring layerKey = L"Fader" + std::to_wstring(slot + 1) + L"Layer";
        WritePrivateProfileStringW(L"Controller", ccKey.c_str(), std::to_wstring(gFaderMidiCc[slot]).c_str(), ini.c_str());
        WritePrivateProfileStringW(L"Controller", layerKey.c_str(), std::to_wstring(gFaderLayerTargets[slot]).c_str(), ini.c_str());
    }
}

void loadLayerMixerSettings(const std::wstring& ini) {
    gSelectedMixerBank = std::clamp(static_cast<int>(GetPrivateProfileIntW(L"Mixer", L"FaderBank", 0, ini.c_str())), 0, 1);
    for (int layer = 0; layer < 8; ++layer) {
        const std::wstring section = L"Layer" + std::to_wstring(layer + 1);
        const int defaultVolume = layer == 0 ? 85 : 0;
        gLayerVolumes[layer] = std::clamp(static_cast<float>(GetPrivateProfileIntW(section.c_str(), L"VolumePercent", defaultVolume, ini.c_str())) / 100.0f, 0.0f, 1.0f);
        gLayerPans[layer] = std::clamp(static_cast<float>(GetPrivateProfileIntW(section.c_str(), L"PanPercent", 50, ini.c_str())) / 100.0f, 0.0f, 1.0f);
        gLayerMutes[layer] = GetPrivateProfileIntW(section.c_str(), L"Mute", 0, ini.c_str()) != 0;
        gLayerSolos[layer] = GetPrivateProfileIntW(section.c_str(), L"Solo", 0, ini.c_str()) != 0;
        gLayerOctaves[layer] = std::clamp(static_cast<int>(GetPrivateProfileIntW(section.c_str(), L"Octave", 0, ini.c_str())), -2, 2);
    }
    for (int slot = 0; slot < 4; ++slot) {
        const std::wstring keyLayer = L"Fader" + std::to_wstring(slot + 1) + L"Layer";
        const std::wstring keyCc = L"Fader" + std::to_wstring(slot + 1) + L"CC";
        const std::wstring legacyCc = L"Layer" + std::to_wstring(slot + 1) + L"CC";
        gFaderLayerTargets[slot] = std::clamp(static_cast<int>(GetPrivateProfileIntW(L"Controller", keyLayer.c_str(), gSelectedMixerBank * 4 + slot, ini.c_str())), 0, 7);
        gFaderMidiCc[slot] = static_cast<int>(GetPrivateProfileIntW(L"Controller", keyCc.c_str(),
            GetPrivateProfileIntW(L"Controller", legacyCc.c_str(), -1, ini.c_str()), ini.c_str()));
    }
    for (int slot = 0; slot < 4; ++slot) {
        for (int previous = 0; previous < slot; ++previous) {
            if (gFaderLayerTargets[slot] == gFaderLayerTargets[previous])
                gFaderLayerTargets[slot] = gSelectedMixerBank * 4 + slot;
        }
    }
}

void showFaderTargetMenu(HWND window, int x, int y, int slot) {
    if (slot < 0 || slot >= 4) return;
    static constexpr const wchar_t* names[8] = {
        L"1 · Piano acústico", L"2 · Synth / Pad", L"3 · Piano elétrico", L"4 · Baixo",
        L"5 · Cordas", L"6 · Coral", L"7 · Órgão", L"8 · Atmosfera"
    };
    HMENU menu = CreatePopupMenu();
    for (int layer = 0; layer < 8; ++layer)
        AppendMenuW(menu, MF_STRING | (gFaderLayerTargets[slot] == layer ? MF_CHECKED : 0), 13000u + static_cast<UINT>(layer), names[layer]);
    POINT screenPoint{ x, y };
    ClientToScreen(window, &screenPoint);
    const UINT selected = TrackPopupMenu(menu, TPM_RETURNCMD | TPM_RIGHTBUTTON,
        screenPoint.x, screenPoint.y, 0, window, nullptr);
    DestroyMenu(menu);
    if (selected >= 13000u && selected < 13008u) {
        const int target = static_cast<int>(selected - 13000u);
        const int previousTarget = gFaderLayerTargets[slot];
        const int displaced = static_cast<int>(std::find(gFaderLayerTargets.begin(), gFaderLayerTargets.end(), target) - gFaderLayerTargets.begin());
        if (displaced >= 0 && displaced < 4 && displaced != slot) gFaderLayerTargets[displaced] = previousTarget;
        gFaderLayerTargets[slot] = target;
        saveLayerMidiMappings();
        gStatusMessage = L"Fader " + std::to_wstring(slot + 1) + L" atribuído à camada " + std::to_wstring(target + 1);
    }
    InvalidateRect(window, nullptr, FALSE);
}

void saveRgbSettings();

void applySlider(int id, float value) {
    if (id == SliderMaster) {
        gMasterVolume = value;
        if (gAudio) gAudio->setMasterVolume(value);
    } else if (id >= SliderLayer0 && id <= SliderLayer3) {
        const int slot = id - SliderLayer0;
        const int layer = std::clamp(gFaderLayerTargets[slot], 0, 7);
        gLayerVolumes[layer] = value;
        if (gAudio) gAudio->setLayerVolume(layer, value);
        saveLayerMixerSettings();
    } else if (id >= SliderLayerPan0 && id <= SliderLayerPan3) {
        const int slot = id - SliderLayerPan0;
        const int layer = std::clamp(gFaderLayerTargets[slot], 0, 7);
        gLayerPans[layer] = value;
        if (gAudio) gAudio->setLayerPan(layer, value);
        saveLayerMixerSettings();
    } else if (id >= SliderFxLayerDelayMix && id <= SliderFxLayerEqHigh) {
        auto& fx = gLayerFx[static_cast<size_t>(gSelectedFxLayer)];
        switch (id) {
        case SliderFxLayerDelayMix: fx.delayMix = value; break;
        case SliderFxLayerDelayFeedback: fx.delayFeedback = value; break;
        case SliderFxLayerDelayTime: fx.delayTime = value; break;
        case SliderFxLayerReverbMix: fx.reverbMix = value; break;
        case SliderFxLayerReverbSize: fx.reverbSize = value; break;
        case SliderFxLayerReverbDamping: fx.reverbDamping = value; break;
        case SliderFxLayerChorusMix: fx.chorusMix = value; break;
        case SliderFxLayerChorusRate: fx.chorusRate = value; break;
        case SliderFxLayerDrive: fx.drive = value; break;
        case SliderFxLayerStereoWidth: fx.stereoWidth = value; break;
        case SliderFxLayerEqLow: fx.eqLow = value; break;
        case SliderFxLayerEqMid: fx.eqMid = value; break;
        case SliderFxLayerEqHigh: fx.eqHigh = value; break;
        default: break;
        }
        publishLayerFx(gSelectedFxLayer);
        saveLayerFxSettings(gSelectedFxLayer);
    } else {
        switch (id) {
        case SliderEqLow: gEqLow = value; break;
        case SliderEqMid: gEqMid = value; break;
        case SliderEqHigh: gEqHigh = value; break;
        case SliderDelayMix: gDelayMix = value; break;
        case SliderDelayFeedback: gDelayFeedback = value; break;
        case SliderDelayTime: gDelayTime = value; break;
        case SliderReverbMix: gReverbMix = value; break;
        case SliderReverbSize: gReverbSize = value; break;
        case SliderReverbDamping: gReverbDamping = value; break;
        case SliderChorusMix: gChorusMix = value; break;
        case SliderChorusRate: gChorusRate = value; break;
        case SliderDrive: gDrive = value; break;
        case SliderStereoWidth: gStereoWidth = value; break;
        case SliderRgbBpm: gRgbBpm = std::clamp(static_cast<int>(std::round(value)), 40, 240); break;
        default: break;
        }
        if (gAudio) {
            gAudio->setEqualizer(gEqLow, gEqMid, gEqHigh);
            gAudio->setDelayMix(gDelayMix);
            gAudio->setDelayFeedback(gDelayFeedback);
            gAudio->setDelayTimeMs(static_cast<int>(std::round(gDelayTime)));
            gAudio->setReverbMix(gReverbMix);
            gAudio->setReverbSize(gReverbSize);
            gAudio->setReverbDamping(gReverbDamping);
            gAudio->setChorusMix(gChorusMix);
            gAudio->setChorusRate(gChorusRate);
            gAudio->setDrive(gDrive);
            gAudio->setStereoWidth(gStereoWidth);
        }
    }
}
void updateSliderFromX(int id, float x) {
    auto it = std::find_if(gSliderHits.begin(), gSliderHits.end(),
        [id](const SliderHit& hit) { return hit.id == id; });
    if (it == gSliderHits.end()) return;
    const float normalized = std::clamp((x - it->track.X) / it->track.Width, 0.0f, 1.0f);
    applySlider(id, it->minimum + normalized * (it->maximum - it->minimum));
}

bool hitVirtualKey(float x, float y, int& note) {
    const RectF k = gLayout.keyboard;
    if (k.Width <= 0 || x < k.X || x >= k.X + k.Width || y < k.Y || y >= k.Y + k.Height) return false;
    const int whiteIndex = std::clamp(static_cast<int>((x - k.X) / (k.Width / 22.0f)), 0, 21);
    constexpr int semitones[7] = {0, 2, 4, 5, 7, 9, 11};
    const float keyW = k.Width / 22.0f;
    constexpr int beforeWhite[5] = {0, 1, 3, 4, 5};
    constexpr int blackSemi[5] = {1, 3, 6, 8, 10};
    if (y <= k.Y + k.Height * 0.57f) {
        for (int octave = 0; octave < 3; ++octave) {
            for (int key = 0; key < 5; ++key) {
                const float center = k.X + (octave * 7 + beforeWhite[key] + 1) * keyW;
                const float half = keyW * 0.26f;
                if (x >= center - half && x <= center + half) {
                    note = 48 + octave * 12 + blackSemi[key];
                    return true;
                }
            }
        }
    }
    note = 48 + (whiteIndex / 7) * 12 + semitones[whiteIndex % 7];
    return true;
}

int rawMidiNoteForPad(int pad) {
    static constexpr int offsets[16] = {4, 5, 6, 7, 12, 13, 14, 15, 0, 1, 2, 3, 8, 9, 10, 11};
    return 36 + offsets[std::clamp(pad, 0, 15)];
}

int padIndexForRawMidiNote(int note) {
    static constexpr int offsets[16] = {4, 5, 6, 7, 12, 13, 14, 15, 0, 1, 2, 3, 8, 9, 10, 11};
    for (int pad = 0; pad < 16; ++pad) if (36 + offsets[pad] == note) return pad;
    return -1;
}

void flashRgbPad(HWND hwnd, int pad);

void triggerPad(HWND hwnd, int pad) {
    gSelectedPad = pad;
    const int raw = rawMidiNoteForPad(pad);
    if (gAudio) gAudio->noteOn(raw, 115, 9);
    flashRgbPad(hwnd, pad);
    SetTimer(hwnd, PadTimerBase + pad, 190, nullptr);
    InvalidateRect(hwnd, nullptr, FALSE);
}

void connectBestMidiDevice() {
    if (!gMidi) return;
    const auto& devices = gMidi->devices();
    if (devices.empty()) return;

    for (size_t i = 0; i < devices.size(); ++i) {
        std::wstring name = devices[i].name;
        std::transform(name.begin(), name.end(), name.begin(),
            [](wchar_t c) { return static_cast<wchar_t>(towlower(c)); });
        if (name.find(L"smk") != std::wstring::npos ||
            name.find(L"m-vave") != std::wstring::npos ||
            name.find(L"mvave") != std::wstring::npos) {
            std::wstring error;
            if (gMidi->connect(i, error)) { gSelectedMidiInput = static_cast<int>(i); return; }
        }
    }
    if (devices.size() == 1) {
        std::wstring error;
        if (gMidi->connect(0, error)) gSelectedMidiInput = 0;
    }
}

void showMidiMenu(HWND window, int x, int y) {
    if (!gMidi) return;
    HMENU menu = CreatePopupMenu();
    const auto& devices = gMidi->devices();
    if (devices.empty()) AppendMenuW(menu, MF_GRAYED, 1, L"Nenhuma entrada MIDI encontrada");
    for (size_t i = 0; i < devices.size(); ++i)
        AppendMenuW(menu, MF_STRING, 5000 + static_cast<UINT>(i), devices[i].name.c_str());
    AppendMenuW(menu, MF_SEPARATOR, 0, nullptr);
    AppendMenuW(menu, MF_STRING, 5900, L"Atualizar dispositivos");
    AppendMenuW(menu, MF_STRING, 5901, gMidi->connected() ? L"Desconectar MIDI" : L"Conectar selecionado");
    const UINT selected = TrackPopupMenu(menu, TPM_RETURNCMD | TPM_RIGHTBUTTON,
        x, y, 0, window, nullptr);
    DestroyMenu(menu);

    if (selected >= 5000 && selected < 5900) {
        const size_t index = selected - 5000;
        std::wstring error;
        if (!gMidi->connect(index, error))
            MessageBoxW(window, error.c_str(), L"Conexão MIDI", MB_ICONWARNING | MB_OK);
        else gSelectedMidiInput = static_cast<int>(index);
    } else if (selected == 5900) {
        gMidi->refresh();
        connectBestMidiDevice();
    } else if (selected == 5901) {
        if (gMidi->connected()) gMidi->disconnect();
        else connectBestMidiDevice();
    }
    InvalidateRect(window, nullptr, FALSE);
}

void showAudioMenu(HWND window, int x, int y) {
    if (!gAudio) return;
    HMENU menu = CreatePopupMenu();
    const auto& outputs = gAudio->outputs();
    for (size_t i = 0; i < outputs.size(); ++i) {
        std::wstring label = outputs[i].name;
        if (outputs[i].isDefault) label += L"  (padrão)";
        AppendMenuW(menu, MF_STRING, 6000 + static_cast<UINT>(i), label.c_str());
    }
    AppendMenuW(menu, MF_SEPARATOR, 0, nullptr);
    AppendMenuW(menu, MF_STRING, 6900, L"Atualizar saídas");
    const UINT selected = TrackPopupMenu(menu, TPM_RETURNCMD | TPM_RIGHTBUTTON,
        x, y, 0, window, nullptr);
    DestroyMenu(menu);

    if (selected >= 6000 && selected < 6900) {
        const size_t index = selected - 6000;
        if (!gAudio->selectOutput(index))
            MessageBoxW(window, gAudio->status().c_str(), L"Saída de áudio", MB_ICONWARNING | MB_OK);
    } else if (selected == 6900) {
        gAudio->refreshOutputs();
    }
    InvalidateRect(window, nullptr, FALSE);
}

void loadPresetFavorites() {
    gFavoritePresetIndices.clear();
    const std::wstring ini = appDirectory() + L"\\SMK37Pro.ini";
    wchar_t buffer[4096]{};
    GetPrivateProfileStringW(L"SoundFont", L"FavoritePrograms", L"", buffer,
        static_cast<DWORD>(std::size(buffer)), ini.c_str());
    const wchar_t* cursor = buffer;
    while (*cursor) {
        wchar_t* end = nullptr;
        const long value = std::wcstol(cursor, &end, 10);
        if (end == cursor) break;
        if (value >= 0 && value < 8192) gFavoritePresetIndices.insert(static_cast<int>(value));
        cursor = *end == L',' ? end + 1 : end;
    }
}

void savePresetFavorites() {
    const std::wstring ini = appDirectory() + L"\\SMK37Pro.ini";
    std::wstring serialized;
    for (const int index : gFavoritePresetIndices) {
        if (!serialized.empty()) serialized += L",";
        serialized += std::to_wstring(index);
    }
    WritePrivateProfileStringW(L"SoundFont", L"FavoritePrograms", serialized.c_str(), ini.c_str());
}

void showPresetCategoryMenu(HWND window, int x, int y) {
    HMENU menu = CreatePopupMenu();
    for (size_t index = 0; index < PresetCategories.size(); ++index) {
        AppendMenuW(menu, MF_STRING | (gPresetCategoryIndex == static_cast<int>(index) ? MF_CHECKED : 0),
            PresetCategoryMenuBase + static_cast<UINT>(index), PresetCategories[index]);
    }
    POINT point{ x, y };
    ClientToScreen(window, &point);
    const UINT selected = TrackPopupMenu(menu, TPM_RETURNCMD | TPM_RIGHTBUTTON,
        point.x, point.y, 0, window, nullptr);
    DestroyMenu(menu);
    if (selected >= PresetCategoryMenuBase &&
        selected < PresetCategoryMenuBase + PresetCategories.size()) {
        gPresetCategoryIndex = static_cast<int>(selected - PresetCategoryMenuBase);
    }
    InvalidateRect(window, nullptr, FALSE);
}

void showPresetPackMenu(HWND window, int x, int y) {
    HMENU menu = CreatePopupMenu();
    for (size_t index = 0; index < PresetStylePacks.size(); ++index) {
        AppendMenuW(menu, MF_STRING | (gPresetPackIndex == static_cast<int>(index) ? MF_CHECKED : 0),
            PresetPackMenuBase + static_cast<UINT>(index), PresetStylePacks[index].name);
    }
    POINT point{ x, y };
    ClientToScreen(window, &point);
    const UINT selected = TrackPopupMenu(menu, TPM_RETURNCMD | TPM_RIGHTBUTTON,
        point.x, point.y, 0, window, nullptr);
    DestroyMenu(menu);
    if (selected >= PresetPackMenuBase &&
        selected < PresetPackMenuBase + PresetStylePacks.size()) {
        gPresetPackIndex = static_cast<int>(selected - PresetPackMenuBase);
        gPresetWorkspaceTab = 1;
        gPresetFavoritesOnly = false;
    }
    InvalidateRect(window, nullptr, FALSE);
}

void showPresetMenu(HWND window, int x, int y) {
    if (!gAudio) return;
    HMENU menu = CreatePopupMenu();
    std::vector<int> visiblePresets;
    const int count = std::clamp(gAudio->presetCount(), 0, 8192);
    for (int index = 0; index < count; ++index) {
        const std::wstring name = gAudio->presetName(index);
        if (!presetMatchesCurrentFilter(index, name)) continue;
        visiblePresets.push_back(index);
        const UINT command = PresetMenuCommandBase + static_cast<UINT>(visiblePresets.size() - 1);
        const std::wstring label = (gFavoritePresetIndices.find(index) != gFavoritePresetIndices.end() ? L"★ " : L"") +
            (name.empty() ? L"Preset " + std::to_wstring(index + 1) : name);
        AppendMenuW(menu, MF_STRING | (index == gSelectedPreset ? MF_CHECKED : 0),
            command, label.c_str());
    }
    if (visiblePresets.empty()) {
        AppendMenuW(menu, MF_GRAYED, 1, L"Nenhum timbre corresponde aos filtros");
    }
    POINT point{ x, y };
    ClientToScreen(window, &point);
    const UINT selected = TrackPopupMenu(menu, TPM_RETURNCMD | TPM_RIGHTBUTTON,
        point.x, point.y, 0, window, nullptr);
    DestroyMenu(menu);
    const size_t picked = selected >= PresetMenuCommandBase
        ? static_cast<size_t>(selected - PresetMenuCommandBase)
        : visiblePresets.size();
    if (picked < visiblePresets.size()) {
        gSelectedPreset = visiblePresets[picked];
        gAudio->selectPreset(gSelectedPreset);
        gActivePresetName = gAudio->presetName(gSelectedPreset);
        if (gActivePresetName.empty()) gActivePresetName = L"Preset " + std::to_wstring(gSelectedPreset + 1);
    }
    InvalidateRect(window, nullptr, FALSE);
}



void showLayerProgramMenu(HWND window, int x, int y, int layer) {
    if (layer < 0 || layer >= 8) return;
    HMENU menu = CreatePopupMenu();
    struct Tone { int program; const wchar_t* label; };
    static constexpr Tone layer0[] = {
        {-1, L"Preset principal do SoundFont"}, {0, L"Piano acústico · Grand"},
        {1, L"Piano acústico · Bright"}, {2, L"Piano elétrico · Grand"}, {3, L"Piano Honky-Tonk"}
    };
    static constexpr Tone layer1[] = {
        {88,L"Pad New Age"},{89,L"Pad Warm"},{90,L"Pad Polysynth"},{91,L"Pad Choir"},
        {92,L"Pad Bowed"},{93,L"Pad Metallic"},{94,L"Pad Halo"},{95,L"Pad Sweep"},
        {80,L"Lead Square"},{81,L"Lead Sawtooth"},{83,L"Lead Chiff"}
    };
    static constexpr Tone layer2[] = {
        {4,L"Piano elétrico 1 · Rhodes"},{5,L"Piano elétrico 2 · DX"},
        {6,L"Cravo"},{7,L"Clavinet"},{88,L"Pad New Age"},{89,L"Pad Warm"}
    };
    static constexpr Tone layer3[] = {
        {32,L"Baixo acústico"},{33,L"Baixo elétrico"},{34,L"Baixo palhetado"},{35,L"Baixo fretless"},
        {36,L"Baixo slap 1"},{37,L"Baixo slap 2"},{38,L"Synth Bass 1"},{39,L"Synth Bass 2"}
    };
    static constexpr Tone layer4[] = {
        {48,L"String Ensemble 1"},{49,L"String Ensemble 2"},{50,L"Synth Strings 1"},
        {51,L"Synth Strings 2"},{44,L"Tremolo Strings"},{45,L"Pizzicato Strings"}
    };
    static constexpr Tone layer5[] = {
        {52,L"Choir Aahs"},{53,L"Voice Oohs"},{54,L"Synth Voice"},{55,L"Orchestra Hit"}
    };
    static constexpr Tone layer6[] = {
        {16,L"Drawbar Organ"},{17,L"Percussive Organ"},{18,L"Rock Organ"},{19,L"Church Organ"},
        {20,L"Reed Organ"},{21,L"Accordion"},{22,L"Harmonica"},{23,L"Bandoneon"}
    };
    static constexpr Tone layer7[] = {
        {88,L"Pad New Age"},{89,L"Pad Warm"},{90,L"Pad Polysynth"},{91,L"Pad Choir"},
        {92,L"Pad Bowed"},{93,L"Pad Metallic"},{94,L"Pad Halo"},{95,L"Pad Sweep"},
        {96,L"FX Rain"},{97,L"FX Soundtrack"},{98,L"FX Crystal"},{99,L"FX Atmosphere"},
        {100,L"FX Brightness"},{101,L"FX Goblins"},{102,L"FX Echoes"},{103,L"FX Sci-Fi"}
    };
    const Tone* tones = layer0;
    size_t count = std::size(layer0);
    if (layer == 1) { tones = layer1; count = std::size(layer1); }
    if (layer == 2) { tones = layer2; count = std::size(layer2); }
    if (layer == 3) { tones = layer3; count = std::size(layer3); }
    if (layer == 4) { tones = layer4; count = std::size(layer4); }
    if (layer == 5) { tones = layer5; count = std::size(layer5); }
    if (layer == 6) { tones = layer6; count = std::size(layer6); }
    if (layer == 7) { tones = layer7; count = std::size(layer7); }
    for (size_t i = 0; i < count; ++i) {
        const UINT id = 8000 + static_cast<UINT>(layer * 128 + (tones[i].program + 1));
        AppendMenuW(menu, MF_STRING | (gLayerPrograms[layer] == tones[i].program ? MF_CHECKED : 0),
                    id, tones[i].label);
    }
    POINT screenPoint{ x, y };
    ClientToScreen(window, &screenPoint);
    const UINT selected = TrackPopupMenu(menu, TPM_RETURNCMD | TPM_RIGHTBUTTON,
        screenPoint.x, screenPoint.y, 0, window, nullptr);
    DestroyMenu(menu);
    if (selected >= 8000 && selected < 9024) {
        const int value = static_cast<int>((selected - 8000) % 128) - 1;
        gLayerPrograms[layer] = value;
        if (gAudio) gAudio->setLayerProgram(layer, value);
    }
    InvalidateRect(window, nullptr, FALSE);
}

void openSoundFont(HWND window) {
    wchar_t path[MAX_PATH]{};
    OPENFILENAMEW ofn{};
    ofn.lStructSize = sizeof(ofn);
    ofn.hwndOwner = window;
    ofn.lpstrFilter = L"SoundFont 2 (*.sf2)\0*.sf2\0Todos os arquivos (*.*)\0*.*\0";
    ofn.lpstrFile = path;
    ofn.nMaxFile = MAX_PATH;
    ofn.Flags = OFN_FILEMUSTEXIST | OFN_PATHMUSTEXIST | OFN_EXPLORER;
    ofn.lpstrTitle = L"Selecionar SoundFont";
    if (!GetOpenFileNameW(&ofn)) return;

    std::wstring error;
    if (gAudio->loadSoundFont(path, error)) {
        const size_t slash = std::wstring(path).find_last_of(L"\\/");
        gSoundFontName = slash == std::wstring::npos ? std::wstring(path) : std::wstring(path).substr(slash + 1);
        gSelectedPreset = 0;
        gAudio->selectPreset(0);
    } else {
        MessageBoxW(window, error.c_str(), L"Não foi possível carregar o SoundFont", MB_ICONERROR | MB_OK);
    }
    InvalidateRect(window, nullptr, FALSE);
}

void saveCustomPadPackSettings() {
    const std::wstring ini = appDirectory() + L"\\SMK37Pro.ini";
    WritePrivateProfileStringW(L"DrumPads", L"CustomPackDirectory", gCustomPadPackDirectory.c_str(), ini.c_str());
    WritePrivateProfileStringW(L"DrumPads", L"CustomPackName", gCustomPadPackName.c_str(), ini.c_str());
    WritePrivateProfileStringW(L"DrumPads", L"CustomPackActive", gCustomPadPackActive ? L"1" : L"0", ini.c_str());
}

void openCustomPadPack(HWND window) {
    wchar_t path[MAX_PATH]{};
    OPENFILENAMEW ofn{};
    static constexpr wchar_t filter[] = L"Arquivo obrigatório pad01.wav\0pad01.wav\0Arquivos WAV (*.wav)\0*.wav\0Todos os arquivos (*.*)\0*.*\0";
    ofn.lStructSize = sizeof(ofn);
    ofn.hwndOwner = window;
    ofn.lpstrFilter = filter;
    ofn.lpstrFile = path;
    ofn.nMaxFile = MAX_PATH;
    ofn.Flags = OFN_FILEMUSTEXIST | OFN_PATHMUSTEXIST | OFN_EXPLORER;
    ofn.lpstrTitle = L"Selecione pad01.wav da pasta que contém pad01.wav até pad16.wav";
    if (!GetOpenFileNameW(&ofn)) return;

    std::wstring selectedFile(path);
    const size_t slash = selectedFile.find_last_of(L"\\/");
    const std::wstring fileName = slash == std::wstring::npos ? selectedFile : selectedFile.substr(slash + 1);
    std::wstring normalizedName = fileName;
    std::transform(normalizedName.begin(), normalizedName.end(), normalizedName.begin(),
        [](wchar_t c) { return static_cast<wchar_t>(towlower(c)); });
    if (normalizedName != L"pad01.wav" || slash == std::wstring::npos) {
        MessageBoxW(window, L"Escolha exatamente o arquivo pad01.wav. A pasta precisa conter os 16 arquivos pad01.wav até pad16.wav em PCM WAV 16-bit.", L"Importar pack de pads", MB_ICONINFORMATION | MB_OK);
        return;
    }

    std::wstring directory = selectedFile.substr(0, slash);
    std::wstring error;
    if (!gAudio || !gAudio->loadDrumSamplePack(2, directory, error)) {
        const std::wstring message = error.empty() ? L"Motor de áudio indisponível." : error;
        MessageBoxW(window, message.c_str(), L"Não foi possível importar o pack WAV", MB_ICONERROR | MB_OK);
        return;
    }

    gCustomPadPackDirectory = directory;
    const size_t nameSlash = directory.find_last_of(L"\\/");
    gCustomPadPackName = nameSlash == std::wstring::npos ? directory : directory.substr(nameSlash + 1);
    if (gCustomPadPackName.empty()) gCustomPadPackName = L"Meu Pack WAV";
    gCustomPadPackLoaded = true;
    gCustomPadPackActive = true;
    gSelectedDrumKit = 20;
    gAudio->setDrumKit(gSelectedDrumKit, 13, 2);
    const std::wstring ini = appDirectory() + L"\\SMK37Pro.ini";
    WritePrivateProfileStringW(L"DrumPads", L"SelectedKit", L"20", ini.c_str());
    saveCustomPadPackSettings();
    gStatusMessage = L"Pack WAV importado: " + gCustomPadPackName + L" · 16 pads";
    InvalidateRect(window, nullptr, FALSE);
}

void loadBundledSoundFont() {
    if (!gAudio) return;
    const std::wstring base = appDirectory();
    const std::array<std::wstring, 3> candidates{
        base + L"\\assets\\SoundFonts\\GeneralUser-GS.sf2",
        base + L"\\assets\\GeneralUser-GS.sf2",
        base + L"\\GeneralUser-GS.sf2"
    };
    for (const auto& path : candidates) {
        const DWORD attr = GetFileAttributesW(path.c_str());
        if (attr == INVALID_FILE_ATTRIBUTES || (attr & FILE_ATTRIBUTE_DIRECTORY)) continue;
        std::wstring error;
        if (gAudio->loadSoundFont(path, error)) {
            gSoundFontName = L"GeneralUser GS";
            gSelectedPreset = 0;
            return;
        }
    }
    gSoundFontName = L"Nenhum SoundFont carregado";
}

void saveLayerMixerSettings();

void applyStagePreset(bool liveBeat) {
    gActivePresetName = liveBeat ? L"Live Beat & Synth" : L"Stage Default";
    if (!gAudio) return;
    if (liveBeat) {
        gLayerVolumes = {0.80f, 0.36f, 0.28f, 0.18f, 0.18f, 0.12f, 0.12f, 0.22f};
        gLayerPrograms = {-1, 89, 4, 38, 48, 52, 19, 90};
    } else {
        gLayerVolumes = {0.85f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f};
        gLayerPrograms = {-1, 89, 4, 33, 48, 52, 19, 90};
    }
    for (int layer = 0; layer < 8; ++layer) {
        gLayerMutes[layer] = false;
        gLayerSolos[layer] = false;
        gAudio->setLayerProgram(layer, gLayerPrograms[layer]);
        gAudio->setLayerVolume(layer, gLayerVolumes[layer]);
        gAudio->setLayerPan(layer, gLayerPans[layer]);
        gAudio->setLayerMute(layer, false);
        gAudio->setLayerSolo(layer, false);
    }
    saveLayerMixerSettings();
}

void setRgbMode(HWND hwnd, RgbMode mode);

void saveRgbSettings() {
    const std::wstring ini = appDirectory() + L"\\SMK37Pro.ini";
    WritePrivateProfileStringW(L"RGB", L"BPM", std::to_wstring(gRgbBpm).c_str(), ini.c_str());
    WritePrivateProfileStringW(L"RGB", L"Mode",
        std::to_wstring(static_cast<int>(gRgbMode)).c_str(), ini.c_str());
    for (int pad = 0; pad < 16; ++pad) {
        const auto& color = gPadColors[pad];
        const std::wstring key = std::wstring(L"Pad") + (pad < 9 ? L"0" : L"") + std::to_wstring(pad + 1);
        const std::wstring value = std::to_wstring(color.r) + L"," +
            std::to_wstring(color.g) + L"," + std::to_wstring(color.b);
        WritePrivateProfileStringW(L"RGB", key.c_str(), value.c_str(), ini.c_str());
    }
}

void loadRgbSettings() {
    const std::wstring ini = appDirectory() + L"\\SMK37Pro.ini";
    gRgbBpm = std::clamp(static_cast<int>(GetPrivateProfileIntW(L"RGB", L"BPM", 120, ini.c_str())), 40, 240);
    const int mode = std::clamp(static_cast<int>(GetPrivateProfileIntW(L"RGB", L"Mode", 0, ini.c_str())),
                                0, RgbModeCount - 1);
    gRgbMode = static_cast<RgbMode>(mode);
    for (int pad = 0; pad < 16; ++pad) {
        const std::wstring key = std::wstring(L"Pad") + (pad < 9 ? L"0" : L"") + std::to_wstring(pad + 1);
        wchar_t value[64]{};
        GetPrivateProfileStringW(L"RGB", key.c_str(), L"", value,
                                 static_cast<DWORD>(std::size(value)), ini.c_str());
        unsigned int red = 0, green = 0, blue = 0;
        if (swscanf_s(value, L"%u,%u,%u", &red, &green, &blue) == 3) {
            gPadColors[pad] = {
                static_cast<uint8_t>(std::min(red, 255u)),
                static_cast<uint8_t>(std::min(green, 255u)),
                static_cast<uint8_t>(std::min(blue, 255u))
            };
        }
    }
    gRgbTouchComponents.fill(-1);
    gRgbDisplayedColors = gPadColors;
}

void showMidiOutputMenu(HWND window, int x, int y) {
    if (!gMidiOut) return;
    gMidiOut->refresh();
    HMENU menu = CreatePopupMenu();
    const auto& devices = gMidiOut->devices();
    if (devices.empty()) AppendMenuW(menu, MF_GRAYED, 1, L"Nenhuma saída MIDI encontrada");
    for (size_t i = 0; i < devices.size(); ++i)
        AppendMenuW(menu, MF_STRING, 6500 + static_cast<UINT>(i), devices[i].name.c_str());
    AppendMenuW(menu, MF_SEPARATOR, 0, nullptr);
    AppendMenuW(menu, MF_STRING, 6590, L"Atualizar saídas MIDI");
    AppendMenuW(menu, MF_STRING, 6591, L"Desconectar saída MIDI");
    POINT screenPoint{ x, y };
    ClientToScreen(window, &screenPoint);
    const UINT selected = TrackPopupMenu(menu, TPM_RETURNCMD | TPM_RIGHTBUTTON,
        screenPoint.x, screenPoint.y, 0, window, nullptr);
    DestroyMenu(menu);
    if (selected >= 6500 && selected < 6590) {
        std::wstring error;
        if (!gMidiOut->connect(selected - 6500, error))
            MessageBoxW(window, error.c_str(), L"Saída MIDI RGB", MB_ICONWARNING | MB_OK);
        else {
            if (gRgbMode == RgbMode::Static) gMidiOut->queueAllColors(gPadColors);
            else setRgbMode(window, gRgbMode);
        }
    } else if (selected == 6590) {
        gMidiOut->refresh();
        if (gMidiOut->connectBestMatch()) setRgbMode(window, gRgbMode);
    } else if (selected == 6591) {
        gMidiOut->disconnect();
    }
    InvalidateRect(window, nullptr, FALSE);
}

using RgbPadSet = std::set<int>;
using RgbPadFrameList = std::vector<RgbPadSet>;
using RgbColorFrame = std::array<RgbColor, 16>;

std::vector<int> rgbRange(int first, int last) {
    std::vector<int> values;
    const int step = first <= last ? 1 : -1;
    for (int value = first; value != last + step; value += step) values.push_back(value);
    return values;
}

RgbPadFrameList rgbSingles(const std::vector<int>& order) {
    RgbPadFrameList frames;
    frames.reserve(order.size());
    for (const int pad : order) frames.push_back({pad});
    return frames;
}

RgbPadFrameList rgbDoubleTail(const std::vector<int>& order, int length) {
    RgbPadFrameList frames;
    if (order.empty()) return frames;
    for (size_t i = 0; i < order.size(); ++i) {
        RgbPadSet frame;
        for (int tail = 0; tail < length; ++tail)
            frame.insert(order[(i + order.size() - static_cast<size_t>(tail) % order.size()) % order.size()]);
        frames.push_back(std::move(frame));
    }
    return frames;
}

RgbPadFrameList buildRgbPadFrames(RgbMode mode) {
    const auto forward = rgbRange(0, 15);
    auto bounce = forward;
    const auto bounceBack = rgbRange(14, 1);
    bounce.insert(bounce.end(), bounceBack.begin(), bounceBack.end());
    const auto top = rgbRange(0, 7);
    const auto bottom = rgbRange(8, 15);
    std::vector<RgbPadSet> columns;
    for (int col = 0; col < 8; ++col) columns.push_back({col, col + 8});

    RgbPadSet evenColumns, oddColumns, checker, inverseChecker;
    for (int index = 0; index < 16; ++index) {
        const int row = index / 8;
        const int col = index % 8;
        ((col % 2 == 0) ? evenColumns : oddColumns).insert(index);
        if ((row + col) % 2 == 0) checker.insert(index);
        else inverseChecker.insert(index);
    }

    std::vector<RgbPadSet> centerOut;
    for (int distance = 0; distance <= 7; ++distance)
        centerOut.push_back({7 - distance, 8 + distance});

    std::vector<RgbPadSet> centerExpansion;
    for (int radius = 0; radius <= 3; ++radius) {
        RgbPadSet frame;
        for (int col = 3 - radius; col <= 4 + radius; ++col) {
            frame.insert(col);
            frame.insert(col + 8);
        }
        centerExpansion.push_back(std::move(frame));
    }

    const RgbPadSet corners{0, 7, 8, 15};
    const RgbPadSet center{3, 4, 11, 12};
    const RgbPadSet outerColumns{0, 7, 8, 15};
    const RgbPadSet innerColumns{3, 4, 11, 12};

    std::vector<int> zigzag;
    for (int col = 0; col < 8; ++col) {
        if (col % 2 == 0) {
            zigzag.push_back(col);
            zigzag.push_back(col + 8);
        } else {
            zigzag.push_back(col + 8);
            zigzag.push_back(col);
        }
    }
    auto perimeter = top;
    const auto bottomReverse = rgbRange(15, 8);
    perimeter.insert(perimeter.end(), bottomReverse.begin(), bottomReverse.end());

    std::mt19937 random(static_cast<uint32_t>(GetTickCount()));
    std::uniform_int_distribution<int> padRandom(0, 15);
    std::uniform_int_distribution<int> bottomRandom(8, 15);
    std::bernoulli_distribution coin(0.5);

    RgbPadFrameList frames;
    switch (mode) {
    case RgbMode::Wave:
    case RgbMode::BpmPulse:
    case RgbMode::BpmDouble:
    case RgbMode::BpmHalf:
    case RgbMode::BlackoutBounce:
        frames = rgbSingles(bounce); break;
    case RgbMode::Rainbow:
        frames = rgbSingles([&] { auto v = forward; auto r = forward; std::reverse(r.begin(), r.end()); v.insert(v.end(), r.begin(), r.end()); return v; }()); break;
    case RgbMode::ChaseForward:
        frames = rgbSingles(forward); break;
    case RgbMode::BlackoutChase: {
        auto order = forward; auto reverse = forward; std::reverse(reverse.begin(), reverse.end());
        order.insert(order.end(), reverse.begin(), reverse.end()); frames = rgbSingles(order); break;
    }
    case RgbMode::ChaseReverse:
        frames = rgbSingles(rgbRange(15, 0)); break;
    case RgbMode::DoubleChase:
        for (int i = 0; i < 16; ++i) frames.push_back({i, (i + 8) % 16});
        break;
    case RgbMode::DualBounce:
        for (int i = 0; i <= 7; ++i) frames.push_back({i, 15 - i});
        for (int i = 6; i >= 1; --i) frames.push_back({i, 15 - i});
        break;
    case RgbMode::CenterOut: frames = centerOut; break;
    case RgbMode::CenterIn:
        frames = centerOut; std::reverse(frames.begin(), frames.end()); break;
    case RgbMode::TopRow: {
        auto order = top; auto reverse = top; std::reverse(reverse.begin(), reverse.end());
        order.insert(order.end(), reverse.begin(), reverse.end()); frames = rgbSingles(order); break;
    }
    case RgbMode::BottomRow: {
        auto order = bottom; auto reverse = bottom; std::reverse(reverse.begin(), reverse.end());
        order.insert(order.end(), reverse.begin(), reverse.end()); frames = rgbSingles(order); break;
    }
    case RgbMode::ColumnScan:
    case RgbMode::Waterfall: {
        frames = columns; auto reverse = columns; std::reverse(reverse.begin(), reverse.end());
        frames.insert(frames.end(), reverse.begin(), reverse.end()); break;
    }
    case RgbMode::Snake: {
        auto order = top; auto reverse = bottom; std::reverse(reverse.begin(), reverse.end());
        order.insert(order.end(), reverse.begin(), reverse.end()); frames = rgbSingles(order); break;
    }
    case RgbMode::Zigzag:
        frames = rgbSingles(zigzag); break;
    case RgbMode::BlackoutSnake: {
        auto order = zigzag; auto reverse = zigzag; std::reverse(reverse.begin(), reverse.end());
        order.insert(order.end(), reverse.begin(), reverse.end()); frames = rgbSingles(order); break;
    }
    case RgbMode::Orbit:
        frames = rgbSingles(perimeter); break;
    case RgbMode::OrbitReverse: {
        auto order = perimeter; std::reverse(order.begin(), order.end());
        frames = rgbSingles(order); break;
    }
    case RgbMode::BlackoutOrbit: {
        auto order = perimeter; auto reverse = perimeter; std::reverse(reverse.begin(), reverse.end());
        order.insert(order.end(), reverse.begin(), reverse.end()); frames = rgbSingles(order); break;
    }
    case RgbMode::Comet: frames = rgbDoubleTail(forward, 3); break;
    case RgbMode::RowAlternate:
        frames = {RgbPadSet(top.begin(), top.end()), RgbPadSet(bottom.begin(), bottom.end())}; break;
    case RgbMode::ColumnAlternate:
        frames = {evenColumns, oddColumns}; break;
    case RgbMode::Checkerboard:
    case RgbMode::AlternateStrobe:
        frames = {checker, inverseChecker}; break;
    case RgbMode::Corners:
        frames = {corners, {}, center, {}}; break;
    case RgbMode::Diagonal:
        for (int col = 0; col < 8; ++col) frames.push_back({col, 8 + (7 - col)});
        break;
    case RgbMode::Cross:
        frames = {center, {}, RgbPadSet{1, 6, 9, 14}, {}}; break;
    case RgbMode::Edges:
        frames = {outerColumns, innerColumns}; break;
    case RgbMode::InsideOut:
        frames = centerExpansion; break;
    case RgbMode::OutsideIn:
        frames = centerExpansion; std::reverse(frames.begin(), frames.end()); break;
    case RgbMode::Starfield:
        for (int i = 0; i < 24; ++i) frames.push_back({padRandom(random), padRandom(random)});
        break;
    case RgbMode::GlowTrail:
        frames = rgbDoubleTail(perimeter, 4); break;
    case RgbMode::Ripple:
        frames = centerOut; {
            auto reverse = centerOut; std::reverse(reverse.begin(), reverse.end());
            frames.insert(frames.end(), reverse.begin(), reverse.end());
        } break;
    case RgbMode::Sparkle:
        for (int i = 0; i < 32; ++i) frames.push_back(i % 2 == 0 ? RgbPadSet{padRandom(random)} : RgbPadSet{});
        break;
    case RgbMode::RandomSpark:
        for (int i = 0; i < 32; ++i) {
            if (coin(random)) frames.push_back({padRandom(random)});
            else frames.push_back({padRandom(random), padRandom(random)});
        }
        break;
    case RgbMode::Meteor: {
        std::vector<int> order;
        for (int col = 0; col < 8; ++col) { order.push_back(col); order.push_back(col + 8); }
        frames = rgbDoubleTail(order, 3); break;
    }
    case RgbMode::Fire:
        for (int i = 0; i < 24; ++i) frames.push_back({bottomRandom(random)});
        break;
    case RgbMode::Heartbeat:
        frames = {center, {}, center, {}, {}}; break;
    case RgbMode::DiagonalStrobe: {
        RgbPadSet even, odd;
        for (int col = 0; col < 8; ++col) {
            const int padA = col, padB = 8 + (7 - col);
            ((col % 2 == 0) ? even : odd).insert(padA);
            ((col % 2 == 0) ? even : odd).insert(padB);
        }
        frames = {even, odd}; break;
    }
    case RgbMode::DrumRoll: {
        auto order = zigzag; auto reverse = zigzag; std::reverse(reverse.begin(), reverse.end());
        order.insert(order.end(), reverse.begin(), reverse.end()); frames = rgbSingles(order); break;
    }
    case RgbMode::BlackoutDouble:
        for (int i = 0; i <= 7; ++i) frames.push_back({i, i + 8});
        for (int i = 7; i >= 0; --i) frames.push_back({i, i + 8});
        break;
    case RgbMode::BlackoutSpark:
        for (int i = 0; i < 36; ++i) frames.push_back(i % 2 == 0 ? RgbPadSet{padRandom(random)} : RgbPadSet{});
        break;
    case RgbMode::BlackoutRandom:
        for (int i = 0; i < 36; ++i)
            frames.push_back(coin(random) ? RgbPadSet{padRandom(random)} : RgbPadSet{});
        break;
    case RgbMode::BlackoutHeartbeat:
        frames = {{3}, {}, {4}, {}, {11}, {}, {12}, {}, {}}; break;
    case RgbMode::Nightfall:
        for (int count = 0; count < 16; ++count) {
            RgbPadSet frame;
            for (int i = 0; i <= count; ++i) frame.insert(i);
            frames.push_back(std::move(frame));
        }
        frames.push_back(std::set<int>(forward.begin(), forward.end()));
        frames.push_back(std::set<int>(forward.begin(), forward.end()));
        for (int last = 14; last >= 0; --last) {
            RgbPadSet frame;
            for (int i = 0; i <= last; ++i) frame.insert(i);
            frames.push_back(std::move(frame));
        }
        frames.push_back({});
        break;
    default:
        break;
    }
    if (frames.empty()) frames.push_back({});
    return frames;
}

std::vector<RgbColorFrame> buildRgbColorFrames(RgbMode mode) {
    const RgbColor black{0, 0, 0};
    const RgbColor white{255, 255, 255};
    const RgbColor blue{21, 158, 255};
    const RgbColor yellow{255, 201, 40};
    const auto blackFrame = [&] { RgbColorFrame frame{}; frame.fill(black); return frame; };
    const auto heart = [&](RgbColor top, RgbColor bottom) {
        auto frame = blackFrame();
        for (int pad : {1, 2, 5, 6}) frame[pad] = top;
        for (int pad : {10, 11, 12, 13}) frame[pad] = bottom;
        return frame;
    };
    const auto binaryFrame = [&](int topMask, int bottomMask) {
        auto frame = blackFrame();
        for (int col = 0; col < 8; ++col) {
            if ((topMask & (1 << col)) != 0) frame[col] = blue;
            if ((bottomMask & (1 << col)) != 0) frame[col + 8] = white;
        }
        return frame;
    };
    auto checker = blackFrame();
    auto inverseChecker = blackFrame();
    for (int index = 0; index < 16; ++index) {
        const int row = index / 8, col = index % 8;
        checker[index] = ((row + col) % 2 == 0) ? yellow : blue;
        inverseChecker[index] = ((row + col) % 2 == 0) ? blue : yellow;
    }

    std::vector<RgbColorFrame> frames;
    switch (mode) {
    case RgbMode::HeartStencil:
        frames = {blackFrame(), heart(white, white), blackFrame(), heart(white, white), blackFrame()}; break;
    case RgbMode::HeartDuotone:
        frames = {blackFrame(), heart(blue, yellow), heart(yellow, blue), blackFrame()}; break;
    case RgbMode::HeartPulseColor:
        frames = {heart(white, white), blackFrame(), heart(yellow, blue), blackFrame(), heart(white, white), blackFrame()}; break;
    case RgbMode::CodeRain:
        for (int col = 0; col <= 7; ++col) {
            auto frame = blackFrame(); frame[col] = white; frame[col + 8] = blue; frames.push_back(frame);
        }
        for (int col = 6; col >= 0; --col) {
            auto frame = blackFrame(); frame[col] = white; frame[col + 8] = blue; frames.push_back(frame);
        }
        frames.push_back(blackFrame()); break;
    case RgbMode::CodeBinary:
        frames = {
            binaryFrame(0b10101010, 0b01010101),
            binaryFrame(0b11001100, 0b00110011),
            blackFrame(),
            binaryFrame(0b11110000, 0b00001111),
            binaryFrame(0b00001111, 0b11110000),
            blackFrame()
        }; break;
    case RgbMode::DualColorWave:
        for (int col = 0; col <= 7; ++col) {
            auto frame = blackFrame();
            frame[col] = white; frame[col + 8] = blue;
            if (col > 0) { frame[col - 1] = blue; frame[col + 7] = white; }
            frames.push_back(frame);
        }
        for (int col = 6; col >= 0; --col) {
            auto frame = blackFrame();
            frame[col] = white; frame[col + 8] = blue;
            if (col < 7) { frame[col + 1] = blue; frame[col + 9] = white; }
            frames.push_back(frame);
        }
        frames.push_back(blackFrame()); break;
    case RgbMode::GoldBlueChecker:
        frames = {blackFrame(), checker, inverseChecker, blackFrame()}; break;
    case RgbMode::WhiteScanner:
        for (int pad = 0; pad < 16; ++pad) {
            auto frame = blackFrame(); frame[pad] = white; frames.push_back(frame);
        }
        for (int pad = 14; pad >= 1; --pad) {
            auto frame = blackFrame(); frame[pad] = white; frames.push_back(frame);
        }
        frames.push_back(blackFrame()); break;
    case RgbMode::MatrixCode:
        frames = {
            binaryFrame(0b10010010, 0b00101101),
            binaryFrame(0b01001001, 0b10010110),
            binaryFrame(0b00100100, 0b01011011),
            binaryFrame(0b11100001, 0b00011110),
            blackFrame()
        }; break;
    default:
        break;
    }
    return frames;
}

int rgbAccentComponent(int padIndex, RgbMode mode, int& original, int& highlight) {
    const auto color = gPadColors[std::clamp(padIndex, 0, 15)];
    const int channels[3] = {color.r, color.g, color.b};
    int component = mode == RgbMode::Rainbow ? padIndex % 3
        : (mode == RgbMode::BpmPulse ? (padIndex + 1) % 3 : 0);
    if (mode != RgbMode::Rainbow && mode != RgbMode::BpmPulse) {
        int bestScore = -1;
        for (int channel = 0; channel < 3; ++channel) {
            const int score = channels[channel] < 128 ? 255 - channels[channel] : channels[channel];
            if (score > bestScore) { bestScore = score; component = channel; }
        }
    }
    original = channels[component];
    highlight = original < 128 ? 255 : 0;
    return component;
}

long restoreRgbAnimation() {
    long packetCount = 0;
    if (!gMidiOut || !gMidiOut->connected()) {
        gRgbActivePads.fill(false);
        gRgbDisplayedColors = gPadColors;
        return 0;
    }
    const auto* previous = findRgbModeItem(gRgbMode);
    if (previous && previous->usesColorFrames) {
        for (int pad = 0; pad < 16; ++pad) {
            const auto from = gRgbDisplayedColors[pad];
            const auto to = gPadColors[pad];
            const int a[3] = {from.r, from.g, from.b};
            const int b[3] = {to.r, to.g, to.b};
            for (int component = 0; component < 3; ++component) {
                if (a[component] != b[component]) {
                    gMidiOut->queuePadComponent(pad, component, b[component]);
                    ++packetCount;
                }
            }
        }
    } else {
        for (int pad = 0; pad < 16; ++pad) {
            if (!gRgbActivePads[pad]) continue;
            if (previous && previous->usesFullBlackouts) {
                gMidiOut->queuePadColor(pad, gPadColors[pad]);
                packetCount += 3;
            } else {
                int original = 0, highlight = 0;
                const int component = rgbAccentComponent(pad, gRgbMode, original, highlight);
                gMidiOut->queuePadComponent(pad, component, original);
                ++packetCount;
            }
        }
    }
    gRgbActivePads.fill(false);
    gRgbDisplayedColors = gPadColors;
    return packetCount;
}

void setRgbMode(HWND hwnd, RgbMode mode) {
    if (gMidiOut) gMidiOut->clearQueue();
    long restorePackets = 0;
    for (int pad = 0; pad < 16; ++pad) {
        KillTimer(hwnd, RgbTouchTimerBase + pad);
        if (gMidiOut && gMidiOut->connected() && gRgbMode == RgbMode::TouchReactive &&
            gRgbTouchComponents[pad] >= 0) {
            gMidiOut->queuePadComponent(pad, gRgbTouchComponents[pad], gRgbTouchOriginals[pad]);
            ++restorePackets;
        }
        gRgbTouchComponents[pad] = -1;
    }
    KillTimer(hwnd, RgbAnimationTimer);
    restorePackets += restoreRgbAnimation();
    gRgbMode = mode;
    gRgbFrame = 0;
    gRgbLastLitPad = -1;
    gRgbLastComponent = -1;
    gRgbActivePads.fill(false);
    gRgbDisplayedColors = gPadColors;

    if (mode == RgbMode::Static) {
        if (gMidiOut && gMidiOut->connected()) gMidiOut->queueAllColors(gPadColors);
    } else if (mode != RgbMode::TouchReactive) {
        const auto* item = findRgbModeItem(mode);
        if (item && item->usesColorFrames) gRgbColorFrames = buildRgbColorFrames(mode);
        else gRgbPadFrames = buildRgbPadFrames(mode);
        const long restoreDelay = std::max(180L, restorePackets * 112L + (restorePackets > 0 ? 35L : 0L));
        SetTimer(hwnd, RgbAnimationTimer, static_cast<UINT>(restoreDelay), nullptr);
    }
    InvalidateRect(hwnd, nullptr, FALSE);
}

void showRgbModeMenu(HWND window, int x, int y) {
    HMENU root = CreatePopupMenu();
    const std::array<std::pair<const wchar_t*, const wchar_t*>, 7> groups{{
        {L"BASIC", L"Modos básicos"}, {L"MOVEMENT", L"Movimento"},
        {L"PATTERNS", L"Padrões"}, {L"ATMOSPHERE", L"Atmosfera"},
        {L"RHYTHM", L"Ritmo"}, {L"BLACKOUT", L"Apagões"}, {L"FIGURES", L"Figuras"}
    }};
    std::array<HMENU, 7> submenus{};
    for (size_t i = 0; i < groups.size(); ++i) {
        submenus[i] = CreatePopupMenu();
        AppendMenuW(root, MF_POPUP, reinterpret_cast<UINT_PTR>(submenus[i]), groups[i].second);
    }
    for (int i = 0; i < RgbModeCount; ++i) {
        size_t groupIndex = 0;
        for (size_t j = 0; j < groups.size(); ++j)
            if (std::wstring(groups[j].first) == RgbModeItems[i].group) groupIndex = j;
        AppendMenuW(submenus[groupIndex], MF_STRING | (gRgbMode == RgbModeItems[i].mode ? MF_CHECKED : 0),
                    RgbModeCommandBase + static_cast<UINT>(i), RgbModeItems[i].label);
    }
    const UINT selected = TrackPopupMenu(root, TPM_RETURNCMD | TPM_RIGHTBUTTON, x, y, 0, window, nullptr);
    DestroyMenu(root);
    if (selected >= RgbModeCommandBase && selected < RgbModeCommandBase + RgbModeCount)
        setRgbMode(window, static_cast<RgbMode>(selected - RgbModeCommandBase));
}

void advanceRgbAnimation(HWND hwnd) {
    const auto* item = findRgbModeItem(gRgbMode);
    if (!item || !item->usesColorFrames && gRgbPadFrames.empty()) return;

    int packetCount = 0;
    long requestedDelay = 210;
    if (item->usesColorFrames) {
        if (gRgbColorFrames.empty()) gRgbColorFrames = buildRgbColorFrames(gRgbMode);
        if (gRgbColorFrames.empty()) return;
        const auto& target = gRgbColorFrames[static_cast<size_t>(gRgbFrame) % gRgbColorFrames.size()];
        for (int pad = 0; pad < 16; ++pad) {
            const auto from = gRgbDisplayedColors[pad];
            const auto to = target[pad];
            const int a[3] = {from.r, from.g, from.b};
            const int b[3] = {to.r, to.g, to.b};
            for (int component = 0; component < 3; ++component) {
                if (a[component] != b[component]) {
                    if (gMidiOut && gMidiOut->connected()) gMidiOut->queuePadComponent(pad, component, b[component]);
                    ++packetCount;
                }
            }
            gRgbDisplayedColors[pad] = to;
        }
    } else {
        if (gRgbPadFrames.empty()) gRgbPadFrames = buildRgbPadFrames(gRgbMode);
        if (gRgbPadFrames.empty()) return;
        const auto& desired = gRgbPadFrames[static_cast<size_t>(gRgbFrame) % gRgbPadFrames.size()];
        std::array<bool, 16> desiredPads{};
        for (const int pad : desired) if (pad >= 0 && pad < 16) desiredPads[pad] = true;
        for (int pad = 0; pad < 16; ++pad) {
            if (desiredPads[pad] == gRgbActivePads[pad]) continue;
            if (gMidiOut && gMidiOut->connected()) {
                if (item->usesFullBlackouts) {
                    gMidiOut->queuePadColor(pad, desiredPads[pad] ? RgbColor{0, 0, 0} : gPadColors[pad]);
                    packetCount += 3;
                } else {
                    int original = 0, highlight = 0;
                    const int component = rgbAccentComponent(pad, gRgbMode, original, highlight);
                    gMidiOut->queuePadComponent(pad, component, desiredPads[pad] ? highlight : original);
                    ++packetCount;
                }
            } else {
                ++packetCount;
            }
            gRgbActivePads[pad] = desiredPads[pad];
        }
    }

    const int bpm = std::clamp(gRgbBpm, 40, 240);
    const long beatMs = 60000L / bpm;
    if (gRgbMode == RgbMode::BpmPulse) requestedDelay = beatMs / 2;
    else if (gRgbMode == RgbMode::BpmDouble) requestedDelay = beatMs / 4;
    else if (gRgbMode == RgbMode::BpmHalf) requestedDelay = beatMs;
    else if (gRgbMode == RgbMode::Heartbeat) requestedDelay = 150;
    else if (gRgbMode == RgbMode::DrumRoll) requestedDelay = 140;
    const long queueBudget = std::max(1, packetCount) * 112L + 35L;
    const long nextDelay = std::max(requestedDelay, queueBudget);
    ++gRgbFrame;
    SetTimer(hwnd, RgbAnimationTimer, static_cast<UINT>(std::clamp(nextDelay, 100L, 60000L)), nullptr);
    InvalidateRect(hwnd, nullptr, FALSE);
}

void flashRgbPad(HWND hwnd, int pad) {
    if (gRgbMode != RgbMode::TouchReactive || pad < 0 || pad >= 16 ||
        !gMidiOut || !gMidiOut->connected()) return;
    int original = 0, highlight = 0;
    const int component = rgbAccentComponent(pad, RgbMode::TouchReactive, original, highlight);
    gRgbTouchComponents[pad] = component;
    gRgbTouchOriginals[pad] = original;
    gMidiOut->queuePadComponent(pad, component, highlight);
    SetTimer(hwnd, RgbTouchTimerBase + pad, 420, nullptr);
}

void showDrumKitMenu(HWND window, int x, int y) {
    HMENU menu = CreatePopupMenu();
    const std::array<int, 2> worshipCollections{5, 6};
    for (const int index : worshipCollections) {
        const UINT id = 12000u + static_cast<UINT>(index);
        AppendMenuW(menu, MF_STRING | (!gCustomPadPackActive && gSelectedDrumKit == index ? MF_CHECKED : 0),
                    id, DrumKitCatalog[static_cast<size_t>(index)].name);
    }
    if (gCustomPadPackLoaded) {
        const std::wstring label = L"Meu Pack WAV · " + gCustomPadPackName;
        AppendMenuW(menu, MF_STRING | (gCustomPadPackActive ? MF_CHECKED : 0), 12007u, label.c_str());
    }
    AppendMenuW(menu, MF_SEPARATOR, 0, nullptr);
    AppendMenuW(menu, MF_STRING, 12050u, L"Importar pack WAV · 16 arquivos");
    POINT screenPoint{ x, y };
    ClientToScreen(window, &screenPoint);
    const UINT selected = TrackPopupMenu(menu, TPM_RETURNCMD | TPM_RIGHTBUTTON,
        screenPoint.x, screenPoint.y, 0, window, nullptr);
    DestroyMenu(menu);
    if (selected == 12000u + 5u || selected == 12000u + 6u) {
        gSelectedDrumKit = static_cast<int>(selected - 12000u);
        gCustomPadPackActive = false;
        const auto& kit = DrumKitCatalog[static_cast<size_t>(gSelectedDrumKit)];
        if (gAudio) gAudio->setDrumKit(gSelectedDrumKit, kit.nativeKitId, kit.sampleBank);
        const std::wstring ini = appDirectory() + L"\\SMK37Pro.ini";
        const std::wstring kitValue = std::to_wstring(gSelectedDrumKit);
        WritePrivateProfileStringW(L"DrumPads", L"SelectedKit", kitValue.c_str(), ini.c_str());
        saveCustomPadPackSettings();
        gStatusMessage = L"Kit carregado: " + std::wstring(kit.name);
    } else if (selected == 12007u && gCustomPadPackLoaded) {
        gSelectedDrumKit = 20;
        gCustomPadPackActive = true;
        if (gAudio) gAudio->setDrumKit(20, 13, 2);
        saveCustomPadPackSettings();
        gStatusMessage = L"Pack ativado: " + gCustomPadPackName;
    } else if (selected == 12050u) {
        openCustomPadPack(window);
    }
    InvalidateRect(window, nullptr, FALSE);
}

void applyButton(HWND hwnd, int id, int x, int y) {
    if (id == BtnPresetTabLibrary) {
        gPresetWorkspaceTab = 0;
        gPresetFavoritesOnly = false;
    }
    else if (id == BtnPresetTabPacks) {
        gPresetWorkspaceTab = 1;
        gPresetFavoritesOnly = false;
    }
    else if (id == BtnPresetTabKeyboard) {
        gPresetWorkspaceTab = 2;
    }
    else if (id == BtnPresetCategory) {
        showPresetCategoryMenu(hwnd, x, y);
    }
    else if (id == BtnPresetPack) {
        showPresetPackMenu(hwnd, x, y);
    }
    else if (id == BtnPresetFavoriteFilter) {
        gPresetFavoritesOnly = !gPresetFavoritesOnly;
    }
    else if (id == BtnPresetFavoriteToggle) {
        if (gFavoritePresetIndices.find(gSelectedPreset) == gFavoritePresetIndices.end())
            gFavoritePresetIndices.insert(gSelectedPreset);
        else
            gFavoritePresetIndices.erase(gSelectedPreset);
        savePresetFavorites();
        gStatusMessage = gFavoritePresetIndices.find(gSelectedPreset) != gFavoritePresetIndices.end()
            ? L"Timbre adicionado aos favoritos" : L"Timbre removido dos favoritos";
    }
    if (id == BtnLayerBankOne || id == BtnLayerBankTwo) {
        gSelectedMixerBank = id == BtnLayerBankOne ? 0 : 1;
        for (int slot = 0; slot < 4; ++slot)
            gFaderLayerTargets[slot] = gSelectedMixerBank * 4 + slot;
        saveLayerMidiMappings();
        gStatusMessage = gSelectedMixerBank == 0 ? L"Banco 1–4 ativado" : L"Banco 5–8 ativado";
    }
    else if (id >= BtnFxLayerBase && id < BtnFxLayerBase + 8) {
        gSelectedFxLayer = id - BtnFxLayerBase;
        gFxMasterTab = false;
    }
    else if (id == BtnFxMaster) {
        gFxMasterTab = true;
    }
    else if (id >= BtnFaderTargetBase && id < BtnFaderTargetBase + 4) {
        showFaderTargetMenu(hwnd, x, y, id - BtnFaderTargetBase);
    }
    else if (id >= BtnLayerMuteBase && id < BtnLayerMuteBase + 4) {
        const int slot = id - BtnLayerMuteBase;
        const int layer = std::clamp(gFaderLayerTargets[slot], 0, 7);
        gLayerMutes[layer] = !gLayerMutes[layer];
        if (gAudio) gAudio->setLayerMute(layer, gLayerMutes[layer]);
        saveLayerMixerSettings();
    }
    else if (id >= BtnLayerSoloBase && id < BtnLayerSoloBase + 4) {
        const int slot = id - BtnLayerSoloBase;
        const int layer = std::clamp(gFaderLayerTargets[slot], 0, 7);
        gLayerSolos[layer] = !gLayerSolos[layer];
        if (gAudio) gAudio->setLayerSolo(layer, gLayerSolos[layer]);
        saveLayerMixerSettings();
    }
    else if (id == BtnDrumKitSelect) showDrumKitMenu(hwnd, x, y);
    else if (id == BtnImportPadWav) openCustomPadPack(hwnd);
    else if (id >= BtnLayerMidiLearnBase && id < BtnLayerMidiLearnBase + 4) {
        gMidiLearnFader = id - BtnLayerMidiLearnBase;
        gStatusMessage = L"Aprendendo Fader " + std::to_wstring(gMidiLearnFader + 1) + L" · mova o controle físico do SMK-37.";
    }
    else if (id == BtnMidi) showMidiMenu(hwnd, x, y);
    else if (id == BtnAudio) showAudioMenu(hwnd, x, y);
    else if (id == BtnPreset) showPresetMenu(hwnd, x, y);
    else if (id == BtnFavorite) { gFavorite = !gFavorite; InvalidateRect(hwnd, nullptr, FALSE); }
    else if (id == BtnTestAudio) { if (gAudio) gAudio->triggerTestTone(); }
    else if (id == BtnPanicStop) {
        if (gAudio) gAudio->allNotesOff();
        gHeldVirtualNote = -1;
        gStatusMessage = L"PÂNICO · todas as notas foram interrompidas";
        InvalidateRect(hwnd, nullptr, FALSE);
    }
    else if (id == BtnLoadSf2) openSoundFont(hwnd);
    else if (id == BtnTabStage) gSection = Section::Stage;
    else if (id == BtnTabTimbres) gSection = Section::Timbres;
    else if (id == BtnTabPads) gSection = Section::Pads;
    else if (id == BtnTabMixer) gSection = Section::Mixer;
    else if (id == BtnTabEffects) gSection = Section::Effects;
    else if (id == BtnTabRgb) gSection = Section::Rgb;
    else if (id == BtnTabSystem) gSection = Section::System;
    else if (id == BtnRgbModeSelect) {
        showRgbModeMenu(hwnd, x, y);
    } else if (id >= RgbModeCommandBase && id < RgbModeCommandBase + RgbModeCount) {
        setRgbMode(hwnd, static_cast<RgbMode>(id - RgbModeCommandBase));
        saveRgbSettings();
    } else if (id >= BtnRgbPadBase && id < BtnRgbPadBase + 16) {
        gRgbSelectedPad = id - BtnRgbPadBase;
        flashRgbPad(hwnd, gRgbSelectedPad);
    } else if (id >= BtnRgbPaletteBase && id < BtnRgbPaletteBase + 8) {
        static constexpr RgbColor palette[8] = {
            {90,174,255}, {67,213,216}, {255,98,138}, {255,195,107},
            {171,140,255}, {67,212,154}, {255,139,92}, {113,199,242}
        };
        gPadColors[gRgbSelectedPad] = palette[id - BtnRgbPaletteBase];
        if (gRgbMode == RgbMode::Static) {
            if (gMidiOut) gMidiOut->queuePadColor(gRgbSelectedPad, gPadColors[gRgbSelectedPad]);
        } else {
            setRgbMode(hwnd, gRgbMode);
        }
        saveRgbSettings();
    } else if (id == BtnRgbCustom) {
        CHOOSECOLORW cc{};
        COLORREF customColors[16]{};
        const auto c = gPadColors[gRgbSelectedPad];
        cc.lStructSize = sizeof(cc);
        cc.hwndOwner = hwnd;
        cc.rgbResult = RGB(c.r, c.g, c.b);
        cc.lpCustColors = customColors;
        cc.Flags = CC_FULLOPEN | CC_RGBINIT;
        if (ChooseColorW(&cc)) {
            gPadColors[gRgbSelectedPad] = {
                static_cast<uint8_t>(GetRValue(cc.rgbResult)),
                static_cast<uint8_t>(GetGValue(cc.rgbResult)),
                static_cast<uint8_t>(GetBValue(cc.rgbResult))
            };
            if (gRgbMode == RgbMode::Static) {
                if (gMidiOut) gMidiOut->queuePadColor(gRgbSelectedPad, gPadColors[gRgbSelectedPad]);
            } else {
                setRgbMode(hwnd, gRgbMode);
            }
            saveRgbSettings();
        }
    } else if (id == BtnRgbApplyAll) {
        const auto selectedColor = gPadColors[gRgbSelectedPad];
        gPadColors.fill(selectedColor);
        if (gRgbMode == RgbMode::Static) {
            if (gMidiOut) gMidiOut->queueAllColors(gPadColors);
        } else {
            setRgbMode(hwnd, gRgbMode);
        }
        saveRgbSettings();
    } else if (id == BtnRgbSend) {
        if (gMidiOut) gMidiOut->queueAllColors(gPadColors);
    } else if (id == BtnRgbConnect) {
        showMidiOutputMenu(hwnd, x, y);
    } else if (id == BtnStartupSound) {
        gStartupSoundEnabled = !gStartupSoundEnabled;
        if (gAudio) gAudio->setStartupChimeEnabled(gStartupSoundEnabled);
        const std::wstring ini = appDirectory() + L"\\SMK37Pro.ini";
        WritePrivateProfileStringW(L"General", L"StartupSoundEnabled",
            gStartupSoundEnabled ? L"1" : L"0", ini.c_str());
    } else if (id == BtnStageDefault) applyStagePreset(false);
    else if (id == BtnLiveBeat) applyStagePreset(true);
    else if (id >= BtnPadBase && id < BtnPadBase + 16) triggerPad(hwnd, id - BtnPadBase);
    else if (id >= BtnLayerProgramBase && id < BtnLayerProgramBase + 4)
        showLayerProgramMenu(hwnd, x, y, std::clamp(gFaderLayerTargets[id - BtnLayerProgramBase], 0, 7));
    else if (id >= BtnLayerOctMinusBase && id < BtnLayerOctMinusBase + 4) {
        const int layer = std::clamp(gFaderLayerTargets[id - BtnLayerOctMinusBase], 0, 7);
        gLayerOctaves[layer] = std::max(-2, gLayerOctaves[layer] - 1);
        if (gAudio) gAudio->setLayerOctaveShift(layer, gLayerOctaves[layer]);
        saveLayerMixerSettings();
    } else if (id >= BtnLayerOctPlusBase && id < BtnLayerOctPlusBase + 4) {
        const int layer = std::clamp(gFaderLayerTargets[id - BtnLayerOctPlusBase], 0, 7);
        gLayerOctaves[layer] = std::min(2, gLayerOctaves[layer] + 1);
        if (gAudio) gAudio->setLayerOctaveShift(layer, gLayerOctaves[layer]);
        saveLayerMixerSettings();
    } else if (id == BtnMasterOctMinus) {
        gMasterOctave = std::max(-3, gMasterOctave - 1);
        if (gAudio) gAudio->setOctaveShift(gMasterOctave);
    } else if (id == BtnMasterOctPlus) {
        gMasterOctave = std::min(3, gMasterOctave + 1);
        if (gAudio) gAudio->setOctaveShift(gMasterOctave);
    }
    InvalidateRect(hwnd, nullptr, FALSE);
}

bool onMouseDown(HWND hwnd, int x, int y) {
    const float logicalX = static_cast<float>(x) / gUiScale;
    const float logicalY = static_cast<float>(y) / gUiScale;
    for (auto it = gSliderHits.rbegin(); it != gSliderHits.rend(); ++it) {
        if (logicalX >= it->track.X && logicalX <= it->track.X + it->track.Width &&
            logicalY >= it->track.Y && logicalY <= it->track.Y + it->track.Height) {
            gDragging = true;
            gDraggingSlider = it->id;
            SetCapture(hwnd);
            updateSliderFromX(it->id, logicalX);
            InvalidateRect(hwnd, nullptr, FALSE);
            return true;
        }
    }

    if (gSection == Section::Timbres || gSection == Section::Stage) {
        int note = -1;
        if (hitVirtualKey(logicalX, logicalY, note)) {
            gHeldVirtualNote = note;
            if (gAudio) gAudio->noteOn(note, 100, 0);
            SetCapture(hwnd);
            InvalidateRect(hwnd, nullptr, FALSE);
            return true;
        }
    }

    for (const auto& hit : gButtonHits) {
        if (logicalX >= hit.rect.X && logicalX <= hit.rect.X + hit.rect.Width &&
            logicalY >= hit.rect.Y && logicalY <= hit.rect.Y + hit.rect.Height) {
            // Keep original pixels for native popup menus.
            applyButton(hwnd, hit.id, x, y);
            return true;
        }
    }
    return false;
}

void onMouseMove(HWND hwnd, int x, int y) {
    const float logicalX = static_cast<float>(x) / gUiScale;
    const float logicalY = static_cast<float>(y) / gUiScale;
    if (gDragging && gDraggingSlider >= 0) {
        updateSliderFromX(gDraggingSlider, logicalX);
        InvalidateRect(hwnd, nullptr, FALSE);
    } else if (gHeldVirtualNote >= 0 && (gSection == Section::Timbres || gSection == Section::Stage)) {
        int note = -1;
        const bool overKey = hitVirtualKey(logicalX, logicalY, note);
        if (overKey && note != gHeldVirtualNote) {
            if (gAudio) {
                gAudio->noteOff(gHeldVirtualNote, 0);
                gAudio->noteOn(note, 100, 0);
            }
            gHeldVirtualNote = note;
            InvalidateRect(hwnd, nullptr, FALSE);
        }
    }
}

void releaseMouse(HWND hwnd) {
    if (gDragging) {
        if (gDraggingSlider == SliderRgbBpm) saveRgbSettings();
        gDragging = false;
        gDraggingSlider = -1;
        ReleaseCapture();
    }
    if (gHeldVirtualNote >= 0) {
        if (gAudio) gAudio->noteOff(gHeldVirtualNote, 0);
        gHeldVirtualNote = -1;
        ReleaseCapture();
        InvalidateRect(hwnd, nullptr, FALSE);
    }
}

LRESULT CALLBACK windowProc(HWND hwnd, UINT message, WPARAM wParam, LPARAM lParam) {
    switch (message) {
    case MidiUiEventMessage: {
        const uint32_t packed = static_cast<uint32_t>(wParam);
        const uint8_t status = static_cast<uint8_t>(packed & 0xFFu);
        const int data1 = static_cast<int>((packed >> 8u) & 0x7Fu);
        const int data2 = static_cast<int>((packed >> 16u) & 0x7Fu);
        const bool noteOn = (status & 0xF0u) == 0x90u && data2 > 0;
        const bool controlChange = (status & 0xF0u) == 0xB0u;
        const int channel = status & 0x0Fu;
        if (controlChange) {
            const int cc = data1;
            if (gMidiLearnFader >= 0 && gMidiLearnFader < 4) {
                const int slot = gMidiLearnFader;
                const int target = std::clamp(gFaderLayerTargets[slot], 0, 7);
                if (cc <= 119 && cc != 64) {
                    for (int i = 0; i < 4; ++i) {
                        if (i != slot && gFaderMidiCc[i] == cc) gFaderMidiCc[i] = -1;
                    }
                    gFaderMidiCc[slot] = cc;
                    gMidiLearnFader = -1;
                    gLayerVolumes[target] = static_cast<float>(data2) / 127.0f;
                    if (gAudio) gAudio->setLayerVolume(target, gLayerVolumes[target]);
                    saveLayerMidiMappings();
                    saveLayerMixerSettings();
                    gStatusMessage = L"Fader " + std::to_wstring(slot + 1) + L" vinculado · CC " +
                        std::to_wstring(cc) + L" → Camada " + std::to_wstring(target + 1);
                } else {
                    gStatusMessage = L"CC não permitido para fader. Mova um controle configurado como CC de 0 a 119 (exceto sustain).";
                }
            } else {
                for (int slot = 0; slot < 4; ++slot) {
                    if (gFaderMidiCc[slot] == cc) {
                        const int target = std::clamp(gFaderLayerTargets[slot], 0, 7);
                        gLayerVolumes[target] = static_cast<float>(data2) / 127.0f;
                        if (gAudio) gAudio->setLayerVolume(target, gLayerVolumes[target]);
                        gStatusMessage = L"Camada " + std::to_wstring(target + 1) + L" · Fader " +
                            std::to_wstring(slot + 1) + L" · CC " + std::to_wstring(cc);
                    }
                }
            }
            InvalidateRect(hwnd, nullptr, FALSE);
            return 0;
        }
        if (noteOn && channel == 9) {
            const int pad = padIndexForRawMidiNote(data1);
            if (pad >= 0) {
                gSelectedPad = pad;
                flashRgbPad(hwnd, pad);
                InvalidateRect(hwnd, nullptr, FALSE);
            }
        }
        return 0;
    }
    case WM_CREATE: {
        gPresetSearchBrush = CreateSolidBrush(RGB(26, 31, 40));
        gPresetSearchEdit = CreateWindowExW(WS_EX_CLIENTEDGE, L"EDIT", L"",
            WS_CHILD | ES_LEFT | ES_AUTOHSCROLL | WS_TABSTOP,
            0, 0, 1, 1, hwnd,
            reinterpret_cast<HMENU>(static_cast<INT_PTR>(PresetSearchControlId)),
            GetModuleHandleW(nullptr), nullptr);
        if (gPresetSearchEdit) {
            SendMessageW(gPresetSearchEdit, WM_SETFONT,
                reinterpret_cast<WPARAM>(GetStockObject(DEFAULT_GUI_FONT)), TRUE);
            SendMessageW(gPresetSearchEdit, EM_SETLIMITTEXT, 120, 0);
        }
        gAudio = std::make_unique<AudioEngine>();
        gMidi = std::make_unique<MidiInput>(*gAudio);
        gMidi->setMessageHandler([hwnd](uint32_t packed) {
            PostMessageW(hwnd, MidiUiEventMessage, static_cast<WPARAM>(packed), 0);
        });
        gMidiOut = std::make_unique<MidiOutput>();
        gMidiOut->refresh();
        gMidiOut->connectBestMatch();
        loadRgbSettings();
        const std::wstring ini = appDirectory() + L"\\SMK37Pro.ini";
        const int savedKit = std::clamp(static_cast<int>(GetPrivateProfileIntW(L"DrumPads", L"SelectedKit", 6, ini.c_str())), 0, 22);
        // This performance workspace is intentionally dedicated to worship FX, not conventional drum kits.
        gSelectedDrumKit = (savedKit == 5 || savedKit == 6) ? savedKit : 6;
        loadLayerMixerSettings(ini);
        loadLayerFxSettings();
        gStartupSoundEnabled = GetPrivateProfileIntW(L"General", L"StartupSoundEnabled", 1, ini.c_str()) != 0;
        std::wstring chimeError;
        gAudio->loadStartupChime(appDirectory() + L"\\assets\\smk37_startup.wav", chimeError);
        gAudio->setStartupChimeEnabled(gStartupSoundEnabled);
        const std::wstring assets = appDirectory() + L"\\assets\\drumkits\\genres\\";
        std::wstring drumError;
        gAudio->loadDrumSamplePack(0, assets + L"jazz_live", drumError);
        gAudio->loadDrumSamplePack(1, assets + L"urban_808", drumError);
        gAudio->loadDrumSamplePack(2, assets + L"house_core", drumError);
        wchar_t customPackPath[MAX_PATH]{};
        wchar_t customPackName[MAX_PATH]{};
        GetPrivateProfileStringW(L"DrumPads", L"CustomPackDirectory", L"", customPackPath,
            static_cast<DWORD>(std::size(customPackPath)), ini.c_str());
        GetPrivateProfileStringW(L"DrumPads", L"CustomPackName", L"", customPackName,
            static_cast<DWORD>(std::size(customPackName)), ini.c_str());
        if (customPackPath[0]) {
            if (gAudio->loadDrumSamplePack(2, customPackPath, drumError)) {
                gCustomPadPackDirectory = customPackPath;
                gCustomPadPackName = customPackName[0] ? customPackName : L"Meu Pack WAV";
                gCustomPadPackLoaded = true;
                gCustomPadPackActive = GetPrivateProfileIntW(L"DrumPads", L"CustomPackActive", 0, ini.c_str()) != 0;
                if (gCustomPadPackActive) gSelectedDrumKit = 20;
            }
        }
        gAudio->loadFactoryPadKit(3, 3, drumError); // Worship Atmos: long impacts, transitions and cymbal wash.
        gAudio->loadFactoryPadKit(4, 6, drumError); // Booms & Transitions: stage effects and crash.
        gAudio->loadWorshipAtmosSamples(appDirectory() + L"\\assets\\drumkits\\eagle_call.wav",
            appDirectory() + L"\\assets\\drumkits\\eagle_call_reverb.wav", drumError);
        gAudio->initialize();
        gMidi->refresh();
        connectBestMidiDevice();
        loadBundledSoundFont();
        loadPresetFavorites();
        if (gCustomPadPackActive) {
            gAudio->setDrumKit(20, 13, 2);
        } else {
            const auto& selectedKit = DrumKitCatalog[static_cast<size_t>(gSelectedDrumKit)];
            gAudio->setDrumKit(gSelectedDrumKit, selectedKit.nativeKitId, selectedKit.sampleBank);
        }
        setRgbMode(hwnd, gRgbMode);
        gAudio->setMasterVolume(gMasterVolume);
        if (gStartupSoundEnabled) gAudio->triggerStartupChime();
        for (int layer = 0; layer < 8; ++layer) {
            gAudio->setLayerVolume(layer, gLayerVolumes[layer]);
            gAudio->setLayerPan(layer, gLayerPans[layer]);
            gAudio->setLayerMute(layer, gLayerMutes[layer]);
            gAudio->setLayerSolo(layer, gLayerSolos[layer]);
            gAudio->setLayerOctaveShift(layer, gLayerOctaves[layer]);
            if (gLayerPrograms[layer] >= 0 || layer == 0)
                gAudio->setLayerProgram(layer, gLayerPrograms[layer]);
            publishLayerFx(layer);
        }
        gAudio->setEqualizer(gEqLow, gEqMid, gEqHigh);
        SetTimer(hwnd, StatusTimer, 500, nullptr);
        return 0;
    }
    case WM_COMMAND:
        if (LOWORD(wParam) == PresetSearchControlId && HIWORD(wParam) == EN_CHANGE && gPresetSearchEdit) {
            wchar_t query[128]{};
            GetWindowTextW(gPresetSearchEdit, query, static_cast<int>(std::size(query)));
            gPresetSearchQuery = query;
            InvalidateRect(hwnd, nullptr, FALSE);
            return 0;
        }
        break;
    case WM_CTLCOLOREDIT:
        if (reinterpret_cast<HWND>(lParam) == gPresetSearchEdit && gPresetSearchBrush) {
            SetTextColor(reinterpret_cast<HDC>(wParam), RGB(236, 240, 245));
            SetBkColor(reinterpret_cast<HDC>(wParam), RGB(26, 31, 40));
            return reinterpret_cast<LRESULT>(gPresetSearchBrush);
        }
        break;
    case WM_GETMINMAXINFO: {
        auto* limits = reinterpret_cast<MINMAXINFO*>(lParam);
        const UINT dpi = dpiForWindow(hwnd);
        limits->ptMinTrackSize.x = MulDiv(1100, static_cast<int>(dpi), 96);
        limits->ptMinTrackSize.y = MulDiv(680, static_cast<int>(dpi), 96);
        return 0;
    }
    case WM_DPICHANGED: {
        const UINT newDpi = HIWORD(wParam);
        gUiScale = static_cast<float>(std::max(96u, newDpi)) / 96.0f;
        const auto* suggested = reinterpret_cast<const RECT*>(lParam);
        if (suggested) {
            SetWindowPos(hwnd, nullptr, suggested->left, suggested->top,
                suggested->right - suggested->left, suggested->bottom - suggested->top,
                SWP_NOZORDER | SWP_NOACTIVATE);
        }
        InvalidateRect(hwnd, nullptr, TRUE);
        return 0;
    }
    case WM_SIZE:
        InvalidateRect(hwnd, nullptr, TRUE);
        return 0;
    case WM_KEYDOWN:
        if (wParam == VK_ESCAPE) {
            if (gAudio) gAudio->allNotesOff();
            gHeldVirtualNote = -1;
            gStatusMessage = L"PÂNICO · todas as notas foram interrompidas";
            InvalidateRect(hwnd, nullptr, FALSE);
            return 0;
        }
        break;
    case WM_LBUTTONDOWN:
        onMouseDown(hwnd, GET_X_LPARAM(lParam), GET_Y_LPARAM(lParam));
        return 0;
    case WM_MOUSEMOVE:
        if (wParam & MK_LBUTTON) onMouseMove(hwnd, GET_X_LPARAM(lParam), GET_Y_LPARAM(lParam));
        return 0;
    case WM_LBUTTONUP:
        releaseMouse(hwnd);
        return 0;
    case WM_CAPTURECHANGED:
        if (gHeldVirtualNote >= 0 && gAudio) {
            gAudio->noteOff(gHeldVirtualNote, 0);
            gHeldVirtualNote = -1;
        }
        gDragging = false;
        gDraggingSlider = -1;
        return 0;
    case WM_TIMER: {
        const UINT_PTR timer = static_cast<UINT_PTR>(wParam);
        if (timer == StatusTimer) {
            InvalidateRect(hwnd, nullptr, FALSE);
        } else if (timer == RgbAnimationTimer) {
            advanceRgbAnimation(hwnd);
        } else if (timer >= RgbTouchTimerBase && timer < RgbTouchTimerBase + 16) {
            const int pad = static_cast<int>(timer - RgbTouchTimerBase);
            KillTimer(hwnd, timer);
            if (gMidiOut && gRgbMode == RgbMode::TouchReactive && gRgbTouchComponents[pad] >= 0) {
                gMidiOut->queuePadComponent(pad, gRgbTouchComponents[pad], gRgbTouchOriginals[pad]);
                gRgbTouchComponents[pad] = -1;
            }
        } else if (timer >= PadTimerBase && timer < PadTimerBase + 16) {
            const int pad = static_cast<int>(timer - PadTimerBase);
            KillTimer(hwnd, timer);
            if (gAudio) gAudio->noteOff(rawMidiNoteForPad(pad), 9);
        }
        return 0;
    }
    case WM_PAINT: {
        PAINTSTRUCT ps{};
        HDC hdc = BeginPaint(hwnd, &ps);
        RECT client{};
        GetClientRect(hwnd, &client);
        const int width = static_cast<int>(std::max(1L, client.right - client.left));
        const int height = static_cast<int>(std::max(1L, client.bottom - client.top));
        HDC bufferDc = CreateCompatibleDC(hdc);
        HBITMAP bufferBitmap = CreateCompatibleBitmap(hdc, width, height);
        HGDIOBJ previousBitmap = SelectObject(bufferDc, bufferBitmap);

        // Render off-screen and present the finished frame in one operation.
        drawApp(hwnd, bufferDc);
        BitBlt(hdc, ps.rcPaint.left, ps.rcPaint.top,
               ps.rcPaint.right - ps.rcPaint.left,
               ps.rcPaint.bottom - ps.rcPaint.top,
               bufferDc, ps.rcPaint.left, ps.rcPaint.top, SRCCOPY);

        SelectObject(bufferDc, previousBitmap);
        DeleteObject(bufferBitmap);
        DeleteDC(bufferDc);
        EndPaint(hwnd, &ps);
        return 0;
    }
    case WM_ERASEBKGND:
        return 1;
    case WM_DESTROY:
        if (gPresetSearchBrush) { DeleteObject(gPresetSearchBrush); gPresetSearchBrush = nullptr; }
        gPresetSearchEdit = nullptr;
        KillTimer(hwnd, StatusTimer);
        KillTimer(hwnd, RgbAnimationTimer);
        for (int pad = 0; pad < 16; ++pad) KillTimer(hwnd, RgbTouchTimerBase + pad);
        if (gMidi) gMidi->disconnect();
        if (gMidiOut) gMidiOut->disconnect();
        gMidiOut.reset();
        if (gAudio) gAudio->shutdown();
        gBanner.reset();
        PostQuitMessage(0);
        return 0;
    }
    return DefWindowProcW(hwnd, message, wParam, lParam);
}

} // namespace

int APIENTRY wWinMain(HINSTANCE instance, HINSTANCE, PWSTR, int showCommand) {
    enablePerMonitorDpiAwareness();
    gUiScale = static_cast<float>(dpiForSystem()) / 96.0f;
    Gdiplus::GdiplusStartupInput gdiplusStartupInput;
    if (Gdiplus::GdiplusStartup(&gGdiPlusToken, &gdiplusStartupInput, nullptr) == Gdiplus::Ok)
        loadBanner();

    WNDCLASSEXW wc{};
    wc.cbSize = sizeof(wc);
    wc.lpfnWndProc = windowProc;
    wc.hInstance = instance;
    wc.hCursor = LoadCursorW(nullptr, IDC_ARROW);
    wc.hbrBackground = CreateSolidBrush(RGB(8, 11, 16));
    wc.lpszClassName = WindowClass;
    wc.hIcon = LoadIconW(nullptr, IDI_APPLICATION);
    RegisterClassExW(&wc);

    const int initialWidth = MulDiv(1500, static_cast<int>(dpiForSystem()), 96);
    const int initialHeight = MulDiv(980, static_cast<int>(dpiForSystem()), 96);
    HWND hwnd = CreateWindowExW(0, WindowClass, L"SMK37 Studio",
        WS_OVERLAPPEDWINDOW, CW_USEDEFAULT, CW_USEDEFAULT, initialWidth, initialHeight,
        nullptr, nullptr, instance, nullptr);
    if (!hwnd) {
        if (gGdiPlusToken) Gdiplus::GdiplusShutdown(gGdiPlusToken);
        return 1;
    }

    ShowWindow(hwnd, showCommand);
    UpdateWindow(hwnd);

    MSG msg{};
    while (GetMessageW(&msg, nullptr, 0, 0) > 0) {
        TranslateMessage(&msg);
        DispatchMessageW(&msg);
    }

    if (gGdiPlusToken) Gdiplus::GdiplusShutdown(gGdiPlusToken);
    return static_cast<int>(msg.wParam);
}
