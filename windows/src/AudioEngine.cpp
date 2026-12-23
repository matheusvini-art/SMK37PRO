#define MINIAUDIO_IMPLEMENTATION
#include "AudioEngine.h"

#include <algorithm>
#include <cmath>
#include <cwctype>
#include <fstream>
#include <iterator>
#include <limits>
#include <vector>

#define TSF_IMPLEMENTATION
#include "tsf.h"

namespace {
constexpr float TwoPi = 6.28318530717958647692f;

std::wstring lowerCopy(std::wstring value) {
    std::transform(value.begin(), value.end(), value.begin(),
        [](wchar_t c) { return static_cast<wchar_t>(towlower(c)); });
    return value;
}

int drumProgramForNativeKit(int kitId) {
    switch (kitId) {
    case 2: return 25;  // 808 / 909-style fallback
    case 3: return 56;  // SFX / cinematic fallback
    case 4: return 16;  // Power / rock fallback
    case 6: return 56;  // Booms and transitions fallback
    case 7: return 32;  // Jazz
    case 8: return 40;  // Brush
    case 9: return 8;   // Room
    case 10: return 16; // Power rock
    case 11: return 24; // Electronic
    case 12: return 25; // 808 / 909
    case 13: return 26; // Dance
    case 14: return 48; // Orchestral
    case 15: return 56; // SFX
    case 16: return 0;  // Latin percussion notes
    case 17: return 1;  // Standard variation
    default: return 0;
    }
}


struct AtmosPadParams { double duration, startHz, endHz, decay, bodyHz, snap; int kind; };

std::vector<float> synthesizeAtmosPadStereo(int kitId, int padIndex, int sampleRate) {
    static constexpr AtmosPadParams worship[16] = {
        {5.0,92,28,1.55,0,.50,18}, {5.6,72,22,2.05,0,.38,18},
        {4.7,128,31,1.35,0,.72,25}, {4.2,0,0,0,178,.82,19},
        {3.8,0,0,0,0,1.2,20}, {6.2,0,0,0,54,0,21},
        {5.0,0,0,0,440,0,22}, {4.6,180,38,1.25,0,0,23},
        {5.8,0,0,0,261.63,0,24}, {6.4,0,0,0,880,0,26},
        {3.9,0,0,0,710,0,27}, {5.8,0,0,0,710,0,27},
        {4.0,164,43,1.20,0,.65,25}, {5.5,78,24,1.85,0,.42,18},
        {6.3,0,0,0,6200,0,28}, {4.8,0,0,0,145,0,29}
    };
    static constexpr AtmosPadParams booms[16] = {
        {5.4,78,24,1.90,0,.50,18}, {4.8,62,20,2.10,0,.38,18},
        {3.8,0,0,0,185,0,19}, {4.2,0,0,0,0,0,20},
        {5.0,0,0,0,48,0,21}, {4.8,0,0,0,392,0,22},
        {4.4,170,34,1.10,0,0,23}, {5.2,0,0,0,330,0,24},
        {3.5,150,38,1.00,0,0,25}, {5.7,0,0,0,1046,0,26},
        {4.1,0,0,0,710,0,27}, {5.0,0,0,0,5200,0,28},
        {4.4,68,22,1.70,0,0,18}, {4.6,0,0,0,145,0,29},
        {3.2,0,0,0,220,0,11}, {2.8,0,0,0,220,0,19}
    };
    if ((kitId != 3 && kitId != 6) || padIndex < 0 || padIndex >= 16 || sampleRate <= 0) return {};
    const AtmosPadParams p = kitId == 3 ? worship[padIndex] : booms[padIndex];
    const size_t frames = std::max<size_t>(2, static_cast<size_t>(p.duration * sampleRate));
    std::vector<float> mono(frames, 0.0f);
    uint32_t rng = 0x37A5B19Du ^ (static_cast<uint32_t>(kitId) * 7919u) ^
        (static_cast<uint32_t>(padIndex) * 104729u);
    float previousNoise = 0.0f, lowNoise = 0.0f;
    constexpr double pi = 3.14159265358979323846;
    for (size_t i = 0; i < frames; ++i) {
        const double t = static_cast<double>(i) / sampleRate, progress = t / p.duration;
        rng = rng * 1664525u + 1013904223u;
        const float white = (static_cast<float>((rng >> 8) & 0x00ffffffu) / 8388607.5f) - 1.0f;
        const float highNoise = white - previousNoise * .84f;
        previousNoise = white; lowNoise += .25f * (highNoise - lowNoise);
        double value = 0.0;
        switch (p.kind) {
        case 11: {
            const double rise=std::pow(std::clamp(progress,0.0,1.0),1.45);
            value=highNoise*rise*(.55+.45*std::sin(2*pi*(80+120*t)*t))*.72; break;
        }
        case 18: {
            const double phase=2*pi*(p.endHz*t+(p.startHz-p.endHz)*.19*(1.0-std::exp(-t/.19)));
            const double env=std::exp(-t/p.decay);
            value=(std::sin(phase)+.28*std::sin(phase*1.51)+.10*std::sin(phase*2.04))*env;
            value+=white*std::exp(-t/.014)*p.snap; break;
        }
        case 19: {
            const double tail=std::exp(-t/1.18);
            value=highNoise*std::exp(-t/.014)*.94+lowNoise*tail*.52;
            value+=std::sin(2*pi*p.bodyHz*t)*std::exp(-t/.48)*.28;
            value+=std::sin(2*pi*(p.bodyHz*1.73)*t+.3)*std::exp(-t/.31)*.12; break;
        }
        case 20: {
            const double starts[6]={0,.035,.082,.155,.255,.42}, decays[6]={.020,.042,.075,.16,.28,.62};
            const double gains[6]={1.0,.72,.52,.38,.24,.12}; double env=0;
            for(int layer=0;layer<6;++layer) if(t>=starts[layer]) env+=gains[layer]*std::exp(-(t-starts[layer])/decays[layer]);
            value=highNoise*env*.68+lowNoise*std::exp(-t/.9)*.15; break;
        }
        case 21: {
            const double rumble=std::sin(2*pi*(34.0+11.0*std::sin(2*pi*.19*t))*t);
            value=lowNoise*std::exp(-t/2.75)*.72+rumble*std::exp(-t/2.15)*.28;
            value+=std::sin(2*pi*48.0*t+.7*std::sin(2*pi*.31*t))*std::exp(-t/3.4)*.18; break;
        }
        case 22: {
            const double rise=std::pow(std::clamp(progress,0.0,1.0),1.7), sweepHz=110.0+1250.0*progress*progress;
            value=highNoise*rise*.47+std::sin(2*pi*sweepHz*t)*rise*.20;
            value+=std::sin(2*pi*(p.bodyHz*.5)*t)*rise*.10; break;
        }
        case 23: {
            const double rise=std::pow(std::clamp(progress,0.0,1.0),2.5);
            const double phase=2*pi*(p.endHz*t+(p.startHz-p.endHz)*.11*(1.0-std::exp(-t/.11)));
            value=(highNoise*.52+std::sin(phase)*.42)*rise+std::sin(2*pi*p.bodyHz*t)*rise*.12; break;
        }
        case 24: {
            const double swell=std::pow(std::clamp(progress,0.0,1.0),1.35)*(1.0-.18*progress);
            const double chord=std::sin(2*pi*261.63*t)+.78*std::sin(2*pi*329.63*t+.2)+
                .62*std::sin(2*pi*392.0*t+.5)+.34*std::sin(2*pi*523.25*t+.8);
            value=chord*.16*swell+lowNoise*.20*swell; break;
        }
        case 25: {
            const double phase=2*pi*(p.endHz*t+(p.startHz-p.endHz)*.14*(1.0-std::exp(-t/.14)));
            value=std::sin(phase)*std::exp(-t/p.decay)*.72;
            value+=std::sin(2*pi*(p.bodyHz>200.0?118.0:76.0)*t)*std::exp(-t/.72)*.24;
            value+=white*std::exp(-t/.008)*p.snap; break;
        }
        case 26: {
            const double partials=.38*std::sin(2*pi*p.bodyHz*t)+.24*std::sin(2*pi*p.bodyHz*2.71*t+.3)+
                .15*std::sin(2*pi*p.bodyHz*4.13*t+.7)+.09*std::sin(2*pi*p.bodyHz*5.82*t+1.1)+
                .05*std::sin(2*pi*p.bodyHz*8.17*t+.4);
            value=partials*std::exp(-t/2.45)+white*std::exp(-t/.003)*.045; break;
        }
        case 27: {
            const double sweep=920.0-370.0*std::sin(2*pi*.43*t)-190.0*progress;
            const double vibrato=1.0+.035*std::sin(2*pi*7.2*t);
            const double envelope=std::pow(std::max(0.0,std::sin(pi*progress)),.72);
            value=(std::sin(2*pi*sweep*vibrato*t)+.30*std::sin(2*pi*sweep*2.03*t+.4)+
                .12*std::sin(2*pi*sweep*3.07*t+.8))*envelope*.48+highNoise*envelope*.08; break;
        }
        case 28: { // Full cymbal crash with a long tail, made for song openings.
            const double env=std::exp(-t/2.05);
            const double metallic=std::sin(2*pi*5100*t)+.72*std::sin(2*pi*7300*t+.2)+
                .51*std::sin(2*pi*9100*t+.7)+.28*std::sin(2*pi*11700*t);
            value=(highNoise*.72+metallic*.24)*env+white*std::exp(-t/.002)*.16; break;
        }
        case 29: {
            const double rate=3.0+13.0*progress, pulse=std::pow(std::max(0.0,std::sin(2*pi*rate*t)),5.0);
            value=(highNoise*.65+std::sin(2*pi*(150.0-72.0*progress)*t)*.34)*pulse*(.15+.85*progress); break;
        }
        default: break;
        }
        mono[i]=static_cast<float>(value);
    }
    if (kitId == 3) {
        const double delays[]={.037,.061,.089,.131,.173,.241,.317,.421,.557,.739};
        const float gains[]={.25f,.22f,.19f,.16f,.135f,.115f,.095f,.078f,.060f,.045f};
        for(int tap=0;tap<10;++tap) {
            const size_t offset=std::max<size_t>(1,static_cast<size_t>(sampleRate*delays[tap]));
            for(size_t i=offset;i<frames;++i) mono[i]+=mono[i-offset]*gains[tap];
        }
    }
    float peak=0.0f; for(float v:mono) peak=std::max(peak,std::abs(v));
    if(peak>.0001f) { const float gain=.86f/peak; for(float& v:mono) v*=gain; }
    std::vector<float> stereo(frames*2u);
    for(size_t i=0;i<frames;++i) { stereo[i*2u]=mono[i]*.985f; stereo[i*2u+1u]=mono[i]*.965f; }
    return stereo;
}

bool decodePcm16Wav(const std::wstring& path, int targetRate, std::vector<float>& stereo, std::wstring& error) {
    std::ifstream file(path, std::ios::binary);
    if (!file) { error = L"Arquivo WAV não encontrado: " + path; return false; }
    std::vector<uint8_t> bytes((std::istreambuf_iterator<char>(file)), std::istreambuf_iterator<char>());
    if (bytes.size() < 44 || std::string(reinterpret_cast<const char*>(bytes.data()), 4) != "RIFF" ||
        std::string(reinterpret_cast<const char*>(bytes.data() + 8), 4) != "WAVE") {
        error = L"Arquivo WAV inválido: " + path; return false;
    }
    const auto read16 = [&bytes](size_t p) -> uint16_t {
        return static_cast<uint16_t>(bytes[p] | (static_cast<uint16_t>(bytes[p + 1]) << 8));
    };
    const auto read32 = [&bytes](size_t p) -> uint32_t {
        return static_cast<uint32_t>(bytes[p]) | (static_cast<uint32_t>(bytes[p + 1]) << 8) |
            (static_cast<uint32_t>(bytes[p + 2]) << 16) | (static_cast<uint32_t>(bytes[p + 3]) << 24);
    };
    uint16_t format = 0, channels = 0, bits = 0;
    uint32_t sourceRate = 0, dataOffset = 0, dataSize = 0;
    for (size_t offset = 12; offset + 8 <= bytes.size();) {
        const uint32_t chunkSize = read32(offset + 4);
        const size_t start = offset + 8;
        if (start + chunkSize > bytes.size()) break;
        const std::string id(reinterpret_cast<const char*>(bytes.data() + offset), 4);
        if (id == "fmt " && chunkSize >= 16) {
            format = read16(start); channels = read16(start + 2); sourceRate = read32(start + 4); bits = read16(start + 14);
        } else if (id == "data") { dataOffset = static_cast<uint32_t>(start); dataSize = chunkSize; }
        offset = start + chunkSize + (chunkSize & 1u);
    }
    if (format != 1 || (channels != 1 && channels != 2) || bits != 16 || sourceRate == 0 ||
        dataOffset == 0 || dataSize < static_cast<uint32_t>(channels * 2)) {
        error = L"Formato WAV incompatível: esperado PCM 16-bit mono/estéreo."; return false;
    }
    const size_t sourceFrames = dataSize / (static_cast<size_t>(channels) * 2u);
    if (sourceFrames < 2) { error = L"WAV sem amostras suficientes."; return false; }
    const size_t outputFrames = std::max<size_t>(2, static_cast<size_t>(std::llround(
        static_cast<double>(sourceFrames) * targetRate / sourceRate)));
    stereo.assign(outputFrames * 2u, 0.0f);
    const auto readSample = [&](size_t frame, int channel) {
        frame = std::min(frame, sourceFrames - 1);
        const int sourceChannel = channels == 1 ? 0 : channel;
        const size_t pos = dataOffset + (frame * channels + static_cast<size_t>(sourceChannel)) * 2u;
        return static_cast<float>(static_cast<int16_t>(read16(pos))) / 32768.0f;
    };
    for (size_t frame = 0; frame < outputFrames; ++frame) {
        const double pos = static_cast<double>(frame) * sourceRate / targetRate;
        const size_t a = std::min(static_cast<size_t>(pos), sourceFrames - 1);
        const size_t b = std::min(a + 1, sourceFrames - 1);
        const float f = static_cast<float>(pos - static_cast<double>(a));
        for (int channel = 0; channel < 2; ++channel)
            stereo[frame * 2u + static_cast<size_t>(channel)] =
                (readSample(a, channel) + (readSample(b, channel) - readSample(a, channel)) * f) * 0.82f;
    }
    error.clear();
    return true;
}
}

AudioEngine::AudioEngine() {
    channelVolume_.fill(1.0f);
    pitchBend_.fill(0.0f);
    constexpr std::array<int, LayerCount> defaultPrograms{-1, 89, 4, 33, 48, 52, 19, 90};
    for (int layer = 0; layer < LayerCount; ++layer) {
        layerVolumes_[layer].store(layer == 0 ? 0.85f : 0.0f);
        layerPans_[layer].store(0.5f);
        layerMutes_[layer].store(false);
        layerSolos_[layer].store(false);
        layerPrograms_[layer].store(defaultPrograms[static_cast<size_t>(layer)]);
        layerOctaveShifts_[layer].store(0);
        layerLastNotes_[layer].fill(-1);
        layerSynths_[layer].store(nullptr, std::memory_order_relaxed);
        layerRenderBuffers_[layer].assign(static_cast<size_t>(sampleRate_) * 4u, 0.0f);
        auto& fx = layerFx_[layer];
        const size_t delayFrames = static_cast<size_t>(sampleRate_) * 95u / 100u;
        const size_t reverbFrames = static_cast<size_t>(sampleRate_) * 30u / 100u;
        const size_t chorusFrames = static_cast<size_t>(sampleRate_) / 20u;
        fx.delayBuffer.assign(std::max<size_t>(16, delayFrames) * 2u, 0.0f);
        fx.reverbBuffer.assign(std::max<size_t>(16, reverbFrames) * 8u, 0.0f);
        fx.chorusBuffer.assign(std::max<size_t>(16, chorusFrames) * 2u, 0.0f);
    }
    const size_t effectFrames = static_cast<size_t>(sampleRate_) * 2u;
    const size_t chorusFrames = static_cast<size_t>(sampleRate_) / 20u;
    delayBuffer_.assign(effectFrames * 2u, 0.0f);
    reverbBuffers_.assign(effectFrames * 8u, 0.0f);
    chorusBuffer_.assign(std::max<size_t>(chorusFrames, 8u) * 2u, 0.0f);
}

AudioEngine::~AudioEngine() {
    shutdown();
}

std::wstring AudioEngine::utf8ToWide(const char* text) {
    if (!text || !*text) return L"";
    const int count = MultiByteToWideChar(CP_UTF8, 0, text, -1, nullptr, 0);
    if (count <= 1) return L"";
    std::wstring value(static_cast<size_t>(count), L'\0');
    MultiByteToWideChar(CP_UTF8, 0, text, -1, value.data(), count);
    value.pop_back();
    return value;
}

bool AudioEngine::initialize() {
    if (!contextInitialized_) {
        const ma_result result = ma_context_init(nullptr, 0, nullptr, &context_);
        if (result != MA_SUCCESS) {
            status_ = L"Falha ao inicializar o áudio do Windows.";
            return false;
        }
        contextInitialized_ = true;
    }
    return refreshOutputs();
}

bool AudioEngine::refreshOutputs() {
    if (!contextInitialized_) {
        const ma_result initResult = ma_context_init(nullptr, 0, nullptr, &context_);
        if (initResult != MA_SUCCESS) {
            status_ = L"Falha ao inicializar WASAPI.";
            return false;
        }
        contextInitialized_ = true;
    }

    stopDevice();
    ma_device_info* playbackInfos = nullptr;
    ma_device_info* captureInfos = nullptr;
    ma_uint32 playbackCount = 0;
    ma_uint32 captureCount = 0;

    const ma_result result = ma_context_get_devices(
        &context_, &playbackInfos, &playbackCount, &captureInfos, &captureCount);
    if (result != MA_SUCCESS || playbackCount == 0) {
        status_ = L"Nenhuma saída de áudio foi encontrada no Windows.";
        outputs_.clear();
        return false;
    }

    outputs_.clear();
    smkOutputDetected_ = false;
    size_t defaultIndex = 0;

    for (ma_uint32 i = 0; i < playbackCount; ++i) {
        AudioOutput output;
        output.name = utf8ToWide(playbackInfos[i].name);
        output.id = playbackInfos[i].id;
        output.isDefault = playbackInfos[i].isDefault == MA_TRUE;
        if (output.isDefault) defaultIndex = outputs_.size();
        if ((lowerCopy(output.name).find(L"smk") != std::wstring::npos ||
             lowerCopy(output.name).find(L"m-vave") != std::wstring::npos ||
             lowerCopy(output.name).find(L"mvave") != std::wstring::npos))
            smkOutputDetected_ = true;
        outputs_.push_back(std::move(output));
    }

    size_t preferred = defaultIndex;
    for (size_t i = 0; i < outputs_.size(); ++i) {
        if ((lowerCopy(outputs_[i].name).find(L"smk") != std::wstring::npos ||
            lowerCopy(outputs_[i].name).find(L"m-vave") != std::wstring::npos ||
            lowerCopy(outputs_[i].name).find(L"mvave") != std::wstring::npos)) {
            preferred = i;
            break;
        }
    }

    if (!startDevice(preferred)) {
        status_ = L"Não foi possível abrir a saída de áudio selecionada.";
        return false;
    }
    return true;
}

bool AudioEngine::selectOutput(size_t index) {
    if (index >= outputs_.size()) return false;
    return startDevice(index);
}

bool AudioEngine::startDevice(size_t index) {
    if (!contextInitialized_ || index >= outputs_.size()) return false;
    stopDevice();

    ma_device_config config = ma_device_config_init(ma_device_type_playback);
    config.playback.pDeviceID = outputs_[index].isDefault ? nullptr : &outputs_[index].id;
    config.playback.format = ma_format_f32;
    config.playback.channels = 2;
    config.playback.shareMode = ma_share_mode_shared;
    config.sampleRate = static_cast<ma_uint32>(sampleRate_);
    config.periodSizeInFrames = 128;
    config.performanceProfile = ma_performance_profile_low_latency;
    config.dataCallback = &AudioEngine::audioCallback;
    config.pUserData = this;

    const ma_result initResult = ma_device_init(&context_, &config, &device_);
    if (initResult != MA_SUCCESS) {
        status_ = L"Não foi possível abrir essa saída (WASAPI).";
        return false;
    }
    deviceInitialized_ = true;

    const ma_result startResult = ma_device_start(&device_);
    if (startResult != MA_SUCCESS) {
        stopDevice();
        status_ = L"Falha ao iniciar áudio. Verifique o dispositivo USB.";
        return false;
    }

    selectedOutput_ = index;
    status_ = L"Saída: " + outputs_[index].name +
        L"  |  WASAPI compartilhado  |  48 kHz  |  128 frames solicitados";
    if (!smkOutputDetected_) status_ += L"  |  SMK-37 não listado como saída USB";
    return true;
}

void AudioEngine::stopDevice() {
    if (deviceInitialized_) {
        ma_device_stop(&device_);
        ma_device_uninit(&device_);
        deviceInitialized_ = false;
    }
}

void AudioEngine::shutdown() {
    activeSynth_.store(nullptr, std::memory_order_release);
    stopDevice();

    for (tsf* synth : retainedSynths_) {
        if (synth) tsf_close(synth);
    }
    retainedSynths_.clear();

    if (contextInitialized_) {
        ma_context_uninit(&context_);
        contextInitialized_ = false;
    }
}

bool AudioEngine::loadSoundFont(const std::wstring& path, std::wstring& error) {
    std::ifstream file(path, std::ios::binary);
    if (!file) {
        error = L"Não foi possível abrir o arquivo SoundFont.";
        return false;
    }

    std::vector<char> bytes(
        (std::istreambuf_iterator<char>(file)), std::istreambuf_iterator<char>());
    if (bytes.empty() || bytes.size() > static_cast<size_t>(std::numeric_limits<int>::max())) {
        error = L"Arquivo SF2 vazio ou grande demais.";
        return false;
    }

    tsf* synth = tsf_load_memory(bytes.data(), static_cast<int>(bytes.size()));
    if (!synth) {
        error = L"O arquivo não parece ser um SoundFont SF2 válido.";
        return false;
    }

    tsf_set_output(synth, TSF_STEREO_INTERLEAVED, sampleRate_, -3.0f);
    tsf_set_max_voices(synth, 128);
    for (int channel = 0; channel < 16; ++channel)
        tsf_channel_set_presetindex(synth, channel, 0);
    tsf_channel_set_presetnumber(synth, padMidiChannel_, 0, 1);

    // Each melodic layer owns an independent TinySoundFont instance and FX state.
    // tsf_copy shares immutable SF2 sample data while isolating voices and channel state.
    constexpr int layerCount = LayerCount;
    std::array<tsf*, layerCount> clonedLayers{};
    for (int layer = 0; layer < LayerCount; ++layer) {
        tsf* layerSynth = tsf_copy(synth);
        if (!layerSynth) {
            error = L"Não foi possível criar a camada de instrumento " + std::to_wstring(layer + 1) + L".";
            for (auto* clone : clonedLayers) if (clone) tsf_close(clone);
            tsf_close(synth);
            return false;
        }
        tsf_set_output(layerSynth, TSF_STEREO_INTERLEAVED, sampleRate_, 0.0f);
        tsf_set_max_voices(layerSynth, 128);
        const int program = layerPrograms_[layer].load(std::memory_order_relaxed);
        bool selected = false;
        if (layer == 0 && program < 0) selected = tsf_channel_set_presetindex(layerSynth, 0, currentPresetIndex_.load()) != 0;
        else selected = tsf_channel_set_presetnumber(layerSynth, 0, std::max(0, program), 0) != 0;
        if (!selected) tsf_channel_set_presetindex(layerSynth, 0, 0);
        tsf_channel_set_volume(layerSynth, 0, layerVolumes_[layer].load(std::memory_order_relaxed));
        tsf_channel_set_pan(layerSynth, 0, layerPans_[layer].load(std::memory_order_relaxed));
        clonedLayers[static_cast<size_t>(layer)] = layerSynth;
    }

    // Old synth instances remain alive until shutdown so a concurrent audio callback
    // can finish safely while the atomically published layer pointers are replaced.
    retainedSynths_.push_back(synth);
    for (int layer = 0; layer < LayerCount; ++layer) {
        auto* clone = clonedLayers[static_cast<size_t>(layer)];
        retainedSynths_.push_back(clone);
        layerSynths_[layer].store(clone, std::memory_order_release);
    }
    activeSynth_.store(synth, std::memory_order_release);
    error.clear();
    return true;
}

void AudioEngine::sendMidi(uint32_t packedMessage) {
    midiMessages_.fetch_add(1, std::memory_order_relaxed);
    AcquireSRWLockExclusive(&queueLock_);
    if (queueWrite_ - queueRead_ >= QueueCapacity) ++queueRead_;
    queue_[queueWrite_ % QueueCapacity].message = packedMessage;
    ++queueWrite_;
    ReleaseSRWLockExclusive(&queueLock_);
}

void AudioEngine::allNotesOff() {
    // Channel 0 clears all eight performance layers; channel 9 clears the pad bus.
    sendMidi(0xB0u | (123u << 8u));
    sendMidi(0xB0u | 9u | (123u << 8u));
}

void AudioEngine::noteOn(int note, int velocity, int channel) {
    const uint32_t message = 0x90u | static_cast<uint32_t>(channel & 0x0F) |
        (static_cast<uint32_t>(note & 0x7F) << 8) |
        (static_cast<uint32_t>(velocity & 0x7F) << 16);
    sendMidi(message);
}

void AudioEngine::noteOff(int note, int channel) {
    const uint32_t message = 0x80u | static_cast<uint32_t>(channel & 0x0F) |
        (static_cast<uint32_t>(note & 0x7F) << 8);
    sendMidi(message);
}

void AudioEngine::programChange(int program, int channel) {
    const uint32_t message = 0xC0u | static_cast<uint32_t>(channel & 0x0F) |
        (static_cast<uint32_t>(program & 0x7F) << 8);
    sendMidi(message);
}

void AudioEngine::audioCallback(ma_device* device, void* output, const void*, ma_uint32 frameCount) {
    auto* self = static_cast<AudioEngine*>(device->pUserData);
    if (self && output) {
        self->audioCallbacks_.fetch_add(1, std::memory_order_relaxed);
        self->render(static_cast<float*>(output), frameCount);
    }
}

void AudioEngine::drainEvents() {
    std::array<uint32_t, QueueCapacity> local{};
    size_t count = 0;

    // O callback nunca espera por um produtor MIDI/UI; se a fila estiver
    // ocupada por poucos microssegundos, ela será drenada no próximo bloco.
    if (!TryAcquireSRWLockExclusive(&queueLock_)) return;
    while (queueRead_ < queueWrite_ && count < local.size()) {
        local[count++] = queue_[queueRead_ % QueueCapacity].message;
        ++queueRead_;
    }
    ReleaseSRWLockExclusive(&queueLock_);

    for (size_t i = 0; i < count; ++i) applyMidi(local[i]);
}

void AudioEngine::applyMidi(uint32_t message) {
    // 0xFF in the top byte is reserved for commands generated by the app UI.
    if ((message & 0xFF000000u) == 0xFF000000u) {
        const int command = static_cast<int>((message >> 16) & 0xFFu);
        const int target = static_cast<int>((message >> 8) & 0xFFu);
        const int value = static_cast<int>(message & 0xFFu);
        const int presetIndex = static_cast<int>(message & 0xFFFFu);
        tsf* synth = activeSynth_.load(std::memory_order_acquire);
        if (synth && command == 1) {
            const int count = tsf_get_presetcount(synth);
            if (presetIndex >= 0 && presetIndex < count) {
                currentPresetIndex_.store(presetIndex, std::memory_order_relaxed);
                for (int layer = 0; layer < LayerCount; ++layer) {
                    tsf* layerSynth = layerSynths_[layer].load(std::memory_order_acquire);
                    if (!layerSynth) continue;
                    tsf_channel_note_off_all(layerSynth, 0);
                    const int program = layerPrograms_[layer].load(std::memory_order_relaxed);
                    const bool selected = (layer == 0 && program < 0)
                        ? (tsf_channel_set_presetindex(layerSynth, 0, presetIndex) != 0)
                        : (tsf_channel_set_presetnumber(layerSynth, 0, std::max(0, program), 0) != 0);
                    if (!selected) tsf_channel_set_presetindex(layerSynth, 0, presetIndex);
                }
            }
        } else if (synth && command == 2 && target >= 0 && target < LayerCount) {
            tsf* layerSynth = layerSynths_[target].load(std::memory_order_acquire);
            if (layerSynth) {
                if (target == 0 && value == 255) {
                    layerPrograms_[target].store(-1, std::memory_order_relaxed);
                    tsf_channel_set_presetindex(layerSynth, 0, currentPresetIndex_.load());
                } else {
                    layerPrograms_[target].store(value, std::memory_order_relaxed);
                    tsf_channel_set_presetnumber(layerSynth, 0, value, 0);
                }
            }
        } else if (command == 4) {
            if (synth) tsf_channel_set_presetnumber(synth, padMidiChannel_,
                drumProgramForNativeKit(target), 1);
        }
        return;
    }

    const int status = static_cast<int>(message & 0xF0u);
    const int inputChannel = static_cast<int>(message & 0x0Fu);
    const int data1 = static_cast<int>((message >> 8) & 0x7Fu);
    const int data2 = static_cast<int>((message >> 16) & 0x7Fu);
    tsf* synth = activeSynth_.load(std::memory_order_acquire);

    if (status == 0x90 && data2 > 0) {
        noteOns_.fetch_add(1, std::memory_order_relaxed);
        if (inputChannel == padMidiChannel_) {
            static constexpr int padOffsets[16] = {
                4, 5, 6, 7, 12, 13, 14, 15,
                0, 1, 2, 3, 8, 9, 10, 11
            };
            int padIndex = -1;
            const int offset = data1 - padBaseNote_;
            for (int i = 0; i < 16; ++i) {
                if (padOffsets[i] == offset) { padIndex = i; break; }
            }
            const int drumNote = padIndex >= 0 ? 36 + padIndex : data1;
            const int sampleBank = activeDrumSampleBank_.load(std::memory_order_relaxed);
            if (padIndex >= 0 && sampleBank >= 0 && sampleBank < static_cast<int>(padSampleBanks_.size())) {
                const auto bank = std::atomic_load_explicit(&padSampleBanks_[static_cast<size_t>(sampleBank)], std::memory_order_acquire);
                if (bank && (*bank)[static_cast<size_t>(padIndex)].size() >= 4) {
                    startPadSampleVoice(sampleBank, padIndex, data2);
                    return;
                }
            }
            if (synth) {
                tsf_channel_set_presetnumber(synth, padMidiChannel_,
                    drumProgramForNativeKit(activeDrumNativeKit_.load(std::memory_order_relaxed)), 1);
                tsf_channel_note_on(synth, padMidiChannel_, drumNote,
                    static_cast<float>(data2) / 127.0f);
            } else {
                Voice* selected = nullptr;
                for (auto& voice : voices_) {
                    if (!voice.active && !selected) selected = &voice;
                }
                if (!selected) selected = &*std::min_element(voices_.begin(), voices_.end(),
                    [](const Voice& a, const Voice& b) { return a.envelope < b.envelope; });
                selected->active = true;
                selected->keyDown = true;
                selected->note = drumNote;
                selected->channel = padMidiChannel_;
                selected->phase = 0.0f;
                selected->velocity = static_cast<float>(data2) / 127.0f;
                selected->envelope = 0.0f;
                selected->releaseStep = 0.0f;
            }
            return;
        }

        const int transposed = std::clamp(data1 + octaveShift_.load(std::memory_order_relaxed) * 12, 0, 127);
        const float velocity = static_cast<float>(data2) / 127.0f;
        for (int layer = 0; layer < LayerCount; ++layer) {
            const int layerNote = std::clamp(
                transposed + layerOctaveShifts_[layer].load(std::memory_order_relaxed) * 12,
                0, 127);
            layerLastNotes_[layer][data1] = layerNote;
            tsf* layerSynth = layerSynths_[layer].load(std::memory_order_acquire);
            if (layerSynth) {
                tsf_channel_note_on(layerSynth, 0, layerNote, velocity);
            } else {
                Voice* selected = nullptr;
                for (auto& voice : voices_) {
                    if (voice.active && voice.note == layerNote && voice.channel == layer) {
                        selected = &voice;
                        break;
                    }
                    if (!voice.active && !selected) selected = &voice;
                }
                if (!selected) selected = &*std::min_element(voices_.begin(), voices_.end(),
                    [](const Voice& a, const Voice& b) { return a.envelope < b.envelope; });
                selected->active = true;
                selected->keyDown = true;
                selected->note = layerNote;
                selected->channel = layer;
                selected->phase = 0.0f;
                selected->velocity = velocity;
                selected->envelope = 0.0f;
                selected->releaseStep = 0.0f;
            }
        }
        return;
    }

    if (status == 0x80 || (status == 0x90 && data2 == 0)) {
        if (inputChannel == padMidiChannel_) {
            static constexpr int padOffsets[16] = {
                4, 5, 6, 7, 12, 13, 14, 15,
                0, 1, 2, 3, 8, 9, 10, 11
            };
            int padIndex = -1;
            const int offset = data1 - padBaseNote_;
            for (int i = 0; i < 16; ++i) {
                if (padOffsets[i] == offset) { padIndex = i; break; }
            }
            const int drumNote = padIndex >= 0 ? 36 + padIndex : data1;
            const int sampleBank = activeDrumSampleBank_.load(std::memory_order_relaxed);
            if (padIndex >= 0 && sampleBank >= 0 && sampleBank < static_cast<int>(padSampleBanks_.size())) {
                const auto bank = std::atomic_load_explicit(&padSampleBanks_[static_cast<size_t>(sampleBank)], std::memory_order_acquire);
                if (bank && (*bank)[static_cast<size_t>(padIndex)].size() >= 4) return;
            }
            if (synth) tsf_channel_note_off(synth, padMidiChannel_, drumNote);
            else {
                for (auto& voice : voices_) {
                    if (voice.active && voice.channel == padMidiChannel_ && voice.note == drumNote) {
                        voice.keyDown = false;
                        voice.releaseStep = 1.0f / (sampleRate_ * 0.12f);
                    }
                }
            }
            return;
        }

        for (int layer = 0; layer < LayerCount; ++layer) {
            const int lastNote = layerLastNotes_[layer][data1];
            const int layerNote = lastNote >= 0 ? lastNote :
                std::clamp(data1 + octaveShift_.load(std::memory_order_relaxed) * 12 +
                    layerOctaveShifts_[layer].load(std::memory_order_relaxed) * 12, 0, 127);
            tsf* layerSynth = layerSynths_[layer].load(std::memory_order_acquire);
            if (layerSynth) tsf_channel_note_off(layerSynth, 0, layerNote);
            else {
                for (auto& voice : voices_) {
                    if (voice.active && voice.channel == layer && voice.note == layerNote) {
                        voice.keyDown = false;
                        if (!sustain_[layer]) voice.releaseStep = 1.0f / (sampleRate_ * 0.32f);
                    }
                }
            }
            layerLastNotes_[layer][data1] = -1;
        }
        return;
    }

    if (status == 0xB0) {
        if (inputChannel == padMidiChannel_) {
            if (synth) tsf_channel_midi_control(synth, padMidiChannel_, data1, data2);
            else sustain_[padMidiChannel_] = data1 == 64 ? data2 >= 64 : sustain_[padMidiChannel_];
        } else {
            for (int layer = 0; layer < LayerCount; ++layer) {
                tsf* layerSynth = layerSynths_[layer].load(std::memory_order_acquire);
                if (layerSynth) {
                    if (data1 == 64) tsf_channel_set_sustain(layerSynth, 0, data2 >= 64 ? 1 : 0);
                    tsf_channel_midi_control(layerSynth, 0, data1, data2);
                    if (data1 == 120 || data1 == 123) tsf_channel_note_off_all(layerSynth, 0);
                } else {
                    if (data1 == 7) channelVolume_[layer] = static_cast<float>(data2) / 127.0f;
                    if (data1 == 64) sustain_[layer] = data2 >= 64;
                    if (data1 == 120 || data1 == 123) {
                        for (auto& voice : voices_) {
                            if (voice.active && voice.channel == layer) {
                                voice.keyDown = false;
                                voice.releaseStep = 1.0f / (sampleRate_ * 0.08f);
                            }
                        }
                    }
                }
            }
            if (synth && (data1 == 120 || data1 == 123)) tsf_channel_note_off_all(synth, 0);
        }
        return;
    }

    if (status == 0xC0) {
        const int layer = (inputChannel >= 0 && inputChannel < LayerCount) ? inputChannel : 0;
        tsf* layerSynth = layerSynths_[layer].load(std::memory_order_acquire);
        if (layerSynth) tsf_channel_set_presetnumber(layerSynth, 0, data1, 0);
        layerPrograms_[layer].store(data1, std::memory_order_relaxed);
        return;
    }

    if (status == 0xE0) {
        const int wheel = data1 | (data2 << 7);
        const float normalized = (static_cast<float>(wheel) - 8192.0f) / 8192.0f;
        if (inputChannel == padMidiChannel_) {
            pitchBend_[padMidiChannel_] = normalized;
            if (synth) tsf_channel_set_pitchwheel(synth, padMidiChannel_, wheel);
        } else {
            for (int layer = 0; layer < LayerCount; ++layer) {
                pitchBend_[layer] = normalized;
                tsf* layerSynth = layerSynths_[layer].load(std::memory_order_acquire);
                if (layerSynth) tsf_channel_set_pitchwheel(layerSynth, 0, wheel);
            }
        }
    }
}
int AudioEngine::presetCount() const {
    tsf* synth = activeSynth_.load(std::memory_order_acquire);
    return synth ? tsf_get_presetcount(synth) : 0;
}

std::wstring AudioEngine::presetName(int index) const {
    tsf* synth = activeSynth_.load(std::memory_order_acquire);
    if (!synth || index < 0 || index >= tsf_get_presetcount(synth)) return L"";
    const char* name = tsf_get_presetname(synth, index);
    if (!name) return L"";
    return utf8ToWide(name);
}

void AudioEngine::selectPreset(int index) {
    const int count = presetCount();
    if (index < 0 || index >= count) return;
    const uint32_t message = 0xFF010000u | static_cast<uint32_t>(index & 0xFFFF);
    sendMidi(message);
}

void AudioEngine::setMasterVolume(float volume) {
    masterVolume_.store(std::clamp(volume, 0.0f, 1.5f), std::memory_order_relaxed);
}

float AudioEngine::effectiveLayerVolume(int layer) const {
    if (layer < 0 || layer >= LayerCount) return 0.0f;
    bool anySolo = false;
    for (int index = 0; index < LayerCount; ++index)
        anySolo = anySolo || layerSolos_[index].load(std::memory_order_relaxed);
    if (layerMutes_[layer].load(std::memory_order_relaxed) ||
        (anySolo && !layerSolos_[layer].load(std::memory_order_relaxed))) return 0.0f;
    return std::clamp(layerVolumes_[layer].load(std::memory_order_relaxed), 0.0f, 1.0f);
}

void AudioEngine::setLayerVolume(int layer, float volume) {
    if (layer < 0 || layer >= LayerCount) return;
    layerVolumes_[layer].store(std::clamp(volume, 0.0f, 1.0f), std::memory_order_relaxed);
}
void AudioEngine::setLayerPan(int layer, float pan) {
    if (layer < 0 || layer >= LayerCount) return;
    layerPans_[layer].store(std::clamp(pan, 0.0f, 1.0f), std::memory_order_relaxed);
}
void AudioEngine::setLayerMute(int layer, bool muted) {
    if (layer < 0 || layer >= LayerCount) return;
    layerMutes_[layer].store(muted, std::memory_order_relaxed);
}
void AudioEngine::setLayerSolo(int layer, bool solo) {
    if (layer < 0 || layer >= LayerCount) return;
    layerSolos_[layer].store(solo, std::memory_order_relaxed);
}
void AudioEngine::setLayerEffects(int layer, float delayMix, float delayFeedback, int delayTimeMs,
                                  float reverbMix, float reverbSize, float reverbDamping,
                                  float chorusMix, float chorusRate, float drive, float stereoWidth,
                                  float eqLowDb, float eqMidDb, float eqHighDb) {
    if (layer < 0 || layer >= LayerCount) return;
    auto& fx = layerFx_[layer];
    fx.delayMix.store(std::clamp(delayMix, 0.0f, 0.75f), std::memory_order_relaxed);
    fx.delayFeedback.store(std::clamp(delayFeedback, 0.0f, 0.82f), std::memory_order_relaxed);
    fx.delayTimeMs.store(std::clamp(delayTimeMs, 80, 900), std::memory_order_relaxed);
    fx.reverbMix.store(std::clamp(reverbMix, 0.0f, 0.65f), std::memory_order_relaxed);
    fx.reverbSize.store(std::clamp(reverbSize, 0.0f, 1.0f), std::memory_order_relaxed);
    fx.reverbDamping.store(std::clamp(reverbDamping, 0.0f, 1.0f), std::memory_order_relaxed);
    fx.chorusMix.store(std::clamp(chorusMix, 0.0f, 0.5f), std::memory_order_relaxed);
    fx.chorusRate.store(std::clamp(chorusRate, 0.10f, 2.50f), std::memory_order_relaxed);
    fx.drive.store(std::clamp(drive, 0.0f, 0.75f), std::memory_order_relaxed);
    fx.stereoWidth.store(std::clamp(stereoWidth, 0.65f, 1.35f), std::memory_order_relaxed);
    fx.eqLowDb.store(std::clamp(eqLowDb, -9.0f, 9.0f), std::memory_order_relaxed);
    fx.eqMidDb.store(std::clamp(eqMidDb, -9.0f, 9.0f), std::memory_order_relaxed);
    fx.eqHighDb.store(std::clamp(eqHighDb, -9.0f, 9.0f), std::memory_order_relaxed);
}

void AudioEngine::publishPadSampleBank(size_t bank, std::shared_ptr<const PadSampleBank> samples) {
    if (bank >= padSampleBanks_.size() || !samples) return;
    auto previous = std::atomic_load_explicit(&padSampleBanks_[bank], std::memory_order_acquire);
    if (previous) retiredPadSampleBanks_.push_back(std::move(previous));
    std::atomic_store_explicit(&padSampleBanks_[bank], std::move(samples), std::memory_order_release);
}

bool AudioEngine::loadDrumSamplePack(int sampleBank, const std::wstring& directory, std::wstring& error) {
    if (sampleBank < 0 || sampleBank >= 3) { error = L"Banco de samples inválido."; return false; }
    std::array<std::vector<float>, 16> decoded{};
    for (int pad = 0; pad < 16; ++pad) {
        const std::wstring number = (pad + 1 < 10 ? L"0" : L"") + std::to_wstring(pad + 1);
        const std::wstring path = directory + L"\\pad" + number + L".wav";
        if (!decodePcm16Wav(path, sampleRate_, decoded[pad], error)) return false;
    }
    publishPadSampleBank(static_cast<size_t>(sampleBank),
        std::make_shared<const PadSampleBank>(std::move(decoded)));
    error.clear();
    return true;
}

bool AudioEngine::loadFactoryPadKit(int sampleBank, int nativeKitId, std::wstring& error) {
    if (!((sampleBank == 3 && nativeKitId == 3) || (sampleBank == 4 && nativeKitId == 6))) {
        error = L"Banco de efeitos Worship inválido."; return false;
    }
    std::array<std::vector<float>, 16> decoded{};
    for (int pad = 0; pad < 16; ++pad) {
        decoded[pad] = synthesizeAtmosPadStereo(nativeKitId, pad, sampleRate_);
        if (decoded[pad].size() < 4) { error = L"Falha ao gerar efeito do pad " + std::to_wstring(pad+1); return false; }
    }
    publishPadSampleBank(static_cast<size_t>(sampleBank),
        std::make_shared<const PadSampleBank>(std::move(decoded)));
    error.clear(); return true;
}

bool AudioEngine::loadWorshipAtmosSamples(const std::wstring& eaglePath, const std::wstring& echoPath, std::wstring& error) {
    std::vector<float> eagle, echo;
    if (!decodePcm16Wav(eaglePath, sampleRate_, eagle, error)) return false;
    if (!decodePcm16Wav(echoPath, sampleRate_, echo, error)) return false;
    auto worshipBank = std::atomic_load_explicit(&padSampleBanks_[3], std::memory_order_acquire);
    auto boomsBank = std::atomic_load_explicit(&padSampleBanks_[4], std::memory_order_acquire);
    auto nextWorship = std::make_shared<PadSampleBank>(worshipBank ? *worshipBank : PadSampleBank{});
    auto nextBooms = std::make_shared<PadSampleBank>(boomsBank ? *boomsBank : PadSampleBank{});
    (*nextWorship)[10] = eagle;
    (*nextWorship)[11] = echo;
    // The live eagle call is also available on Booms & Transitions pad 11.
    (*nextBooms)[10] = std::move(eagle);
    publishPadSampleBank(3, std::shared_ptr<const PadSampleBank>(nextWorship));
    publishPadSampleBank(4, std::shared_ptr<const PadSampleBank>(nextBooms));
    error.clear(); return true;
}

void AudioEngine::setDrumKit(int catalogIndex, int nativeKitId, int sampleBank) {
    activeDrumKit_.store(std::clamp(catalogIndex, 0, 22), std::memory_order_relaxed);
    activeDrumNativeKit_.store(std::clamp(nativeKitId, 0, 17), std::memory_order_relaxed);
    activeDrumSampleBank_.store(sampleBank >= 0 && sampleBank <= 4 ? sampleBank : -1, std::memory_order_relaxed);
    const uint32_t message = 0xFF040000u | (static_cast<uint32_t>(nativeKitId & 0xFF) << 8);
    sendMidi(message);
}

void AudioEngine::setLayerProgram(int layer, int program) {
    if (layer < 0 || layer >= LayerCount || program < -1 || program > 127) return;
    const uint32_t encodedProgram = program < 0 ? 255u : static_cast<uint32_t>(program);
    const uint32_t message = 0xFF020000u | (static_cast<uint32_t>(layer & 0xFF) << 8) |
        encodedProgram;
    sendMidi(message);
}

void AudioEngine::setLayerOctaveShift(int layer, int octaves) {
    if (layer < 0 || layer >= LayerCount) return;
    layerOctaveShifts_[layer].store(std::clamp(octaves, -2, 2), std::memory_order_relaxed);
}

void AudioEngine::setOctaveShift(int octaves) {
    octaveShift_.store(std::clamp(octaves, -3, 3), std::memory_order_relaxed);
}

void AudioEngine::setDelayMix(float value) { delayMix_.store(std::clamp(value, 0.0f, 0.75f)); }
void AudioEngine::setDelayFeedback(float value) { delayFeedback_.store(std::clamp(value, 0.0f, 0.82f)); }
void AudioEngine::setDelayTimeMs(int value) { delayTimeMs_.store(std::clamp(value, 80, 900)); }
void AudioEngine::setReverbMix(float value) { reverbMix_.store(std::clamp(value, 0.0f, 0.65f)); }
void AudioEngine::setReverbSize(float value) { reverbSize_.store(std::clamp(value, 0.0f, 1.0f)); }
void AudioEngine::setReverbDamping(float value) { reverbDamping_.store(std::clamp(value, 0.0f, 1.0f)); }
void AudioEngine::setChorusMix(float value) { chorusMix_.store(std::clamp(value, 0.0f, 0.5f)); }
void AudioEngine::setChorusRate(float value) { chorusRate_.store(std::clamp(value, 0.05f, 4.0f)); }
void AudioEngine::setDrive(float value) { drive_.store(std::clamp(value, 0.0f, 1.0f)); }
void AudioEngine::setStereoWidth(float value) { stereoWidth_.store(std::clamp(value, 0.0f, 2.0f)); }
void AudioEngine::setEqualizer(float lowDb, float midDb, float highDb) {
    eqLowDb_.store(std::clamp(lowDb, -12.0f, 12.0f));
    eqMidDb_.store(std::clamp(midDb, -12.0f, 12.0f));
    eqHighDb_.store(std::clamp(highDb, -12.0f, 12.0f));
}

void AudioEngine::triggerTestTone() {
    testToneFrames_.store(sampleRate_, std::memory_order_release);
}

bool AudioEngine::loadStartupChime(const std::wstring& path, std::wstring& error) {
    std::ifstream file(path, std::ios::binary);
    if (!file) {
        error = L"Arquivo do som de abertura não encontrado.";
        return false;
    }
    std::vector<uint8_t> bytes((std::istreambuf_iterator<char>(file)), std::istreambuf_iterator<char>());
    if (bytes.size() < 44 || std::string(reinterpret_cast<const char*>(bytes.data()), 4) != "RIFF" ||
        std::string(reinterpret_cast<const char*>(bytes.data() + 8), 4) != "WAVE") {
        error = L"Arquivo de abertura WAV inválido.";
        return false;
    }

    uint16_t format = 0, channels = 0, bitsPerSample = 0;
    uint32_t sourceRate = 0, dataOffset = 0, dataSize = 0;
    auto read16 = [&bytes](size_t p) -> uint16_t {
        return static_cast<uint16_t>(bytes[p] | (static_cast<uint16_t>(bytes[p + 1]) << 8));
    };
    auto read32 = [&bytes](size_t p) -> uint32_t {
        return static_cast<uint32_t>(bytes[p]) |
            (static_cast<uint32_t>(bytes[p + 1]) << 8) |
            (static_cast<uint32_t>(bytes[p + 2]) << 16) |
            (static_cast<uint32_t>(bytes[p + 3]) << 24);
    };

    for (size_t offset = 12; offset + 8 <= bytes.size();) {
        const uint32_t chunkSize = read32(offset + 4);
        const size_t dataStart = offset + 8;
        if (dataStart + chunkSize > bytes.size()) break;
        const std::string chunkId(reinterpret_cast<const char*>(bytes.data() + offset), 4);
        if (chunkId == "fmt " && chunkSize >= 16) {
            format = read16(dataStart);
            channels = read16(dataStart + 2);
            sourceRate = read32(dataStart + 4);
            bitsPerSample = read16(dataStart + 14);
        } else if (chunkId == "data") {
            dataOffset = static_cast<uint32_t>(dataStart);
            dataSize = chunkSize;
        }
        offset = dataStart + chunkSize + (chunkSize & 1u);
    }

    if (format != 1 || (channels != 1 && channels != 2) || bitsPerSample != 16 ||
        sourceRate == 0 || dataOffset == 0 || dataSize < channels * 2u) {
        error = L"Formato do som de abertura incompatível (esperado WAV PCM 16-bit mono/estéreo).";
        return false;
    }

    const size_t sourceFrames = dataSize / (static_cast<size_t>(channels) * 2u);
    const size_t outputFrames = std::max<size_t>(1,
        static_cast<size_t>(std::llround(static_cast<double>(sourceFrames) * sampleRate_ / sourceRate)));
    std::vector<float> decoded(outputFrames * 2u, 0.0f);
    const auto sampleAt = [&](size_t frame, int channel) -> float {
        frame = std::min(frame, sourceFrames - 1);
        const int sourceChannel = channels == 1 ? 0 : channel;
        const size_t pos = dataOffset + (frame * channels + static_cast<size_t>(sourceChannel)) * 2u;
        const int16_t sample = static_cast<int16_t>(read16(pos));
        return static_cast<float>(sample) / 32768.0f;
    };

    for (size_t frame = 0; frame < outputFrames; ++frame) {
        const double sourcePosition = static_cast<double>(frame) * sourceRate / sampleRate_;
        const size_t index0 = std::min(static_cast<size_t>(sourcePosition), sourceFrames - 1);
        const size_t index1 = std::min(index0 + 1, sourceFrames - 1);
        const float fraction = static_cast<float>(sourcePosition - static_cast<double>(index0));
        for (int channel = 0; channel < 2; ++channel) {
            const float a = sampleAt(index0, channel);
            const float b = sampleAt(index1, channel);
            decoded[frame * 2u + static_cast<size_t>(channel)] = (a + (b - a) * fraction) * 0.30f;
        }
    }

    startupChimeSamples_ = std::move(decoded);
    startupChimeReadFrame_ = 0;
    error.clear();
    return true;
}

void AudioEngine::triggerStartupChime() {
    if (startupChimeEnabled_.load(std::memory_order_relaxed) && !startupChimeSamples_.empty())
        startupChimeRestart_.store(true, std::memory_order_release);
}

void AudioEngine::setStartupChimeEnabled(bool enabled) {
    startupChimeEnabled_.store(enabled, std::memory_order_release);
    if (!enabled) startupChimeRestart_.store(false, std::memory_order_release);
}

void AudioEngine::applyLayerEffects(int layer, float* stereo, ma_uint32 frameCount) {
    if (layer < 0 || layer >= LayerCount || !stereo || frameCount == 0) return;
    auto& fx = layerFx_[layer];
    const size_t delayCapacity = fx.delayBuffer.size() / 2u;
    const size_t reverbLineCapacity = fx.reverbBuffer.size() / 8u;
    const size_t chorusCapacity = fx.chorusBuffer.size() / 2u;
    if (delayCapacity < 4 || reverbLineCapacity < 4 || chorusCapacity < 4) return;

    const float delayMix = fx.delayMix.load(std::memory_order_relaxed);
    const float feedback = fx.delayFeedback.load(std::memory_order_relaxed);
    const int delayMs = fx.delayTimeMs.load(std::memory_order_relaxed);
    const float reverbMix = fx.reverbMix.load(std::memory_order_relaxed);
    const float reverbSize = fx.reverbSize.load(std::memory_order_relaxed);
    const float damping = 0.12f + fx.reverbDamping.load(std::memory_order_relaxed) * 0.72f;
    const float chorusMix = fx.chorusMix.load(std::memory_order_relaxed);
    const float chorusRate = fx.chorusRate.load(std::memory_order_relaxed);
    const float drive = fx.drive.load(std::memory_order_relaxed);
    const float width = fx.stereoWidth.load(std::memory_order_relaxed);
    const float lowDb = fx.eqLowDb.load(std::memory_order_relaxed);
    const float midDb = fx.eqMidDb.load(std::memory_order_relaxed);
    const float highDb = fx.eqHighDb.load(std::memory_order_relaxed);
    const bool hasInsertProcessing =
        delayMix > 0.0001f || reverbMix > 0.0001f || chorusMix > 0.0001f ||
        drive > 0.0001f || std::abs(width - 1.0f) > 0.0001f ||
        std::abs(lowDb) > 0.0001f || std::abs(midDb) > 0.0001f || std::abs(highDb) > 0.0001f;
    if (!hasInsertProcessing) return;
    const float lowGain = std::pow(10.0f, lowDb / 20.0f);
    const float midGain = std::pow(10.0f, midDb / 20.0f);
    const float highGain = std::pow(10.0f, highDb / 20.0f);
    const float lowAlpha = 1.0f - std::exp(-2.0f * 3.14159265358979323846f * 180.0f / static_cast<float>(sampleRate_));
    const float upperAlpha = 1.0f - std::exp(-2.0f * 3.14159265358979323846f * 2600.0f / static_cast<float>(sampleRate_));
    const float gainSmooth = 1.0f - std::exp(-1.0f / (0.02f * static_cast<float>(sampleRate_)));
    const size_t delayFrames = std::clamp<size_t>(
        static_cast<size_t>(static_cast<int64_t>(sampleRate_) * delayMs / 1000), 1, delayCapacity - 1);
    const float roomScale = 0.90f + reverbSize * 2.15f;
    constexpr size_t reverbBaseDelayMs[4] = {47, 61, 73, 89};
    constexpr float reverbBaseFeedback[4] = {0.60f, 0.58f, 0.56f, 0.54f};
    constexpr float reverbGains[4] = {0.20f, 0.18f, 0.16f, 0.14f};
    const double chorusStep = 6.283185307179586 * static_cast<double>(chorusRate) / static_cast<double>(sampleRate_);
    const size_t chorusBaseDelay = static_cast<size_t>(sampleRate_ * 0.016f);
    const size_t chorusDepth = static_cast<size_t>(sampleRate_ * 0.004f);
    float lowCurrent = fx.eqLowGainCurrent;
    float midCurrent = fx.eqMidGainCurrent;
    float highCurrent = fx.eqHighGainCurrent;

    for (ma_uint32 frame = 0; frame < frameCount; ++frame) {
        const size_t dRead = (fx.delayWriteFrame + delayCapacity - delayFrames) % delayCapacity;
        const float delayedL = fx.delayBuffer[dRead * 2];
        const float delayedR = fx.delayBuffer[dRead * 2 + 1];
        const double phaseL = std::sin(fx.chorusPhase);
        const double phaseR = std::sin(fx.chorusPhase + 1.5707963267948966);
        const size_t delayL = std::clamp<size_t>(chorusBaseDelay + static_cast<size_t>((phaseL * 0.5 + 0.5) * chorusDepth), 1, chorusCapacity - 1);
        const size_t delayR = std::clamp<size_t>(chorusBaseDelay + static_cast<size_t>((phaseR * 0.5 + 0.5) * chorusDepth), 1, chorusCapacity - 1);
        const size_t cReadL = (fx.chorusWriteFrame + chorusCapacity - delayL) % chorusCapacity;
        const size_t cReadR = (fx.chorusWriteFrame + chorusCapacity - delayR) % chorusCapacity;
        const float chorusL = fx.chorusBuffer[cReadL * 2];
        const float chorusR = fx.chorusBuffer[cReadR * 2 + 1];
        const float inputL = stereo[frame * 2];
        const float inputR = stereo[frame * 2 + 1];
        fx.delayBuffer[fx.delayWriteFrame * 2] = inputL + delayedR * feedback;
        fx.delayBuffer[fx.delayWriteFrame * 2 + 1] = inputR + delayedL * feedback;
        fx.chorusBuffer[fx.chorusWriteFrame * 2] = inputL;
        fx.chorusBuffer[fx.chorusWriteFrame * 2 + 1] = inputR;

        float roomL = 0.0f, roomR = 0.0f;
        for (size_t line = 0; line < 4; ++line) {
            const size_t base = line * reverbLineCapacity * 2u;
            const size_t lineDelay = std::clamp<size_t>(
                static_cast<size_t>(static_cast<double>(sampleRate_) * static_cast<double>(reverbBaseDelayMs[line]) * roomScale / 1000.0),
                1, reverbLineCapacity - 1);
            const size_t readFrame = (fx.reverbWriteFrame + reverbLineCapacity - lineDelay) % reverbLineCapacity;
            const float echoL = fx.reverbBuffer[base + readFrame * 2];
            const float echoR = fx.reverbBuffer[base + readFrame * 2 + 1];
            float& filterL = fx.reverbFilterState[line][0];
            float& filterR = fx.reverbFilterState[line][1];
            filterL += damping * (echoL - filterL);
            filterR += damping * (echoR - filterR);
            const float lineFeedback = std::clamp(reverbBaseFeedback[line] + reverbSize * 0.13f, 0.0f, 0.78f);
            fx.reverbBuffer[base + fx.reverbWriteFrame * 2] = inputL + filterR * lineFeedback;
            fx.reverbBuffer[base + fx.reverbWriteFrame * 2 + 1] = inputR + filterL * lineFeedback;
            roomL += filterL * reverbGains[line];
            roomR += filterR * reverbGains[line];
        }

        float wetL = inputL * (1.0f - delayMix * 0.18f) + delayedL * delayMix;
        float wetR = inputR * (1.0f - delayMix * 0.18f) + delayedR * delayMix;
        wetL += roomL * reverbMix + chorusL * chorusMix * 0.36f;
        wetR += roomR * reverbMix + chorusR * chorusMix * 0.36f;
        const float midSide = (wetL + wetR) * 0.5f;
        const float side = (wetL - wetR) * 0.5f * width;
        wetL = midSide + side;
        wetR = midSide - side;
        lowCurrent += gainSmooth * (lowGain - lowCurrent);
        midCurrent += gainSmooth * (midGain - midCurrent);
        highCurrent += gainSmooth * (highGain - highCurrent);
        float* channels[2] = {&wetL, &wetR};
        for (int channel = 0; channel < 2; ++channel) {
            const float input = *channels[channel];
            float& lowState = fx.eqLowState[static_cast<size_t>(channel)];
            float& upperState = fx.eqUpperState[static_cast<size_t>(channel)];
            lowState += lowAlpha * (input - lowState);
            upperState += upperAlpha * (input - upperState);
            const float lowBand = lowState;
            const float midBand = upperState - lowState;
            const float highBand = input - upperState;
            *channels[channel] = lowBand * lowCurrent + midBand * midCurrent + highBand * highCurrent;
        }
        if (drive > 0.0001f) {
            const float gain = 1.0f + drive * 4.0f;
            const float compensation = std::max(1.0f, std::tanh(gain));
            wetL = std::tanh(wetL * gain) / compensation;
            wetR = std::tanh(wetR * gain) / compensation;
        }
        stereo[frame * 2] = wetL;
        stereo[frame * 2 + 1] = wetR;
        fx.delayWriteFrame = (fx.delayWriteFrame + 1) % delayCapacity;
        fx.reverbWriteFrame = (fx.reverbWriteFrame + 1) % reverbLineCapacity;
        fx.chorusWriteFrame = (fx.chorusWriteFrame + 1) % chorusCapacity;
        fx.chorusPhase += chorusStep;
        if (fx.chorusPhase >= 6.283185307179586) fx.chorusPhase -= 6.283185307179586;
    }
    fx.eqLowGainCurrent = lowCurrent;
    fx.eqMidGainCurrent = midCurrent;
    fx.eqHighGainCurrent = highCurrent;
}

void AudioEngine::applyEffects(float* out, ma_uint32 numFrames) {
    const size_t effectFrames = delayBuffer_.size() / 2u;
    const size_t chorusFrames = chorusBuffer_.size() / 2u;
    if (effectFrames <= 4 || chorusFrames <= 4 || reverbBuffers_.size() < effectFrames * 8u) return;

    const float delayMix = delayMix_.load(std::memory_order_relaxed);
    const float delayFeedback = delayFeedback_.load(std::memory_order_relaxed);
    const int delayMs = delayTimeMs_.load(std::memory_order_relaxed);
    const float reverbMix = reverbMix_.load(std::memory_order_relaxed);
    const float reverbSize = reverbSize_.load(std::memory_order_relaxed);
    const float reverbDamping = reverbDamping_.load(std::memory_order_relaxed);
    const float chorusMix = chorusMix_.load(std::memory_order_relaxed);
    const float chorusRate = chorusRate_.load(std::memory_order_relaxed);
    const float drive = drive_.load(std::memory_order_relaxed);
    const float stereoWidth = stereoWidth_.load(std::memory_order_relaxed);
    const float eqLowGain = std::pow(10.0f, eqLowDb_.load(std::memory_order_relaxed) / 20.0f);
    const float eqMidGain = std::pow(10.0f, eqMidDb_.load(std::memory_order_relaxed) / 20.0f);
    const float eqHighGain = std::pow(10.0f, eqHighDb_.load(std::memory_order_relaxed) / 20.0f);
    const float eqLowAlpha = 1.0f - std::exp(-2.0f * 3.14159265358979323846f * 180.0f / static_cast<float>(sampleRate_));
    const float eqUpperAlpha = 1.0f - std::exp(-2.0f * 3.14159265358979323846f * 2600.0f / static_cast<float>(sampleRate_));
    const float eqSmoothing = 1.0f - std::exp(-1.0f / (0.02f * static_cast<float>(sampleRate_)));
    const size_t delayFrames = std::clamp<size_t>(
        static_cast<size_t>(static_cast<int64_t>(sampleRate_) * delayMs / 1000),
        1u, effectFrames - 1u);

    constexpr size_t reverbDelayMs[4] = {47, 61, 73, 89};
    constexpr float reverbFeedbackBase[4] = {0.67f, 0.65f, 0.63f, 0.61f};
    constexpr float reverbGain[4] = {0.20f, 0.18f, 0.16f, 0.14f};
    const float roomScale = 0.90f + reverbSize * 2.15f;
    const float damping = 0.12f + (1.0f - reverbDamping) * 0.78f;
    const double phaseStep = 6.283185307179586 * static_cast<double>(chorusRate) / static_cast<double>(sampleRate_);
    const double chorusBase = static_cast<double>(sampleRate_) * 0.018;
    const double chorusDepth = static_cast<double>(sampleRate_) * 0.0048;

    for (ma_uint32 frame = 0; frame < numFrames; ++frame) {
        eqLowGainCurrent_ += eqSmoothing * (eqLowGain - eqLowGainCurrent_);
        eqMidGainCurrent_ += eqSmoothing * (eqMidGain - eqMidGainCurrent_);
        eqHighGainCurrent_ += eqSmoothing * (eqHighGain - eqHighGainCurrent_);

        float dryL = out[frame * 2];
        float dryR = out[frame * 2 + 1];
        float* channels[2] = {&dryL, &dryR};
        for (int channel = 0; channel < 2; ++channel) {
            const float input = *channels[channel];
            float& lowState = eqLowState_[static_cast<size_t>(channel)];
            float& upperState = eqUpperState_[static_cast<size_t>(channel)];
            lowState += eqLowAlpha * (input - lowState);
            upperState += eqUpperAlpha * (input - upperState);
            const float lowBand = lowState;
            const float midBand = upperState - lowState;
            const float highBand = input - upperState;
            *channels[channel] = lowBand * eqLowGainCurrent_ +
                midBand * eqMidGainCurrent_ + highBand * eqHighGainCurrent_;
        }

        const size_t chorusWrite = chorusWriteFrame_;
        chorusBuffer_[chorusWrite * 2u] = dryL;
        chorusBuffer_[chorusWrite * 2u + 1u] = dryR;
        const double modL = std::sin(chorusPhase_);
        const double modR = std::sin(chorusPhase_ + 1.5707963267948966);
        const auto readChorus = [&](int channel, double delaySamples) -> float {
            double position = static_cast<double>(chorusWrite) - delaySamples;
            while (position < 0.0) position += static_cast<double>(chorusFrames);
            while (position >= static_cast<double>(chorusFrames)) position -= static_cast<double>(chorusFrames);
            const size_t a = static_cast<size_t>(position);
            const size_t b = (a + 1u) % chorusFrames;
            const float t = static_cast<float>(position - static_cast<double>(a));
            const float sa = chorusBuffer_[a * 2u + static_cast<size_t>(channel)];
            const float sb = chorusBuffer_[b * 2u + static_cast<size_t>(channel)];
            return sa * (1.0f - t) + sb * t;
        };
        const float chorusL = readChorus(0, chorusBase + modL * chorusDepth);
        const float chorusR = readChorus(1, chorusBase + modR * chorusDepth);
        const float inputL = dryL + chorusL * chorusMix * 0.38f;
        const float inputR = dryR + chorusR * chorusMix * 0.38f;
        chorusWriteFrame_ = (chorusWriteFrame_ + 1u) % chorusFrames;
        chorusPhase_ += phaseStep;
        if (chorusPhase_ >= 6.283185307179586) chorusPhase_ -= 6.283185307179586;

        const size_t writeFrame = delayWriteFrame_;
        const size_t delayRead = (writeFrame + effectFrames - delayFrames) % effectFrames;
        const float delayedL = delayBuffer_[delayRead * 2u];
        const float delayedR = delayBuffer_[delayRead * 2u + 1u];
        delayBuffer_[writeFrame * 2u] = inputL + delayedR * delayFeedback;
        delayBuffer_[writeFrame * 2u + 1u] = inputR + delayedL * delayFeedback;

        float roomL = 0.0f;
        float roomR = 0.0f;
        for (size_t line = 0; line < 4u; ++line) {
            const size_t lineDelay = std::clamp<size_t>(
                static_cast<size_t>(static_cast<double>(sampleRate_) *
                    static_cast<double>(reverbDelayMs[line]) * roomScale / 1000.0),
                1u, effectFrames - 1u);
            const size_t readFrame = (reverbWriteFrame_ + effectFrames - lineDelay) % effectFrames;
            const size_t base = line * effectFrames * 2u;
            const float echoL = reverbBuffers_[base + readFrame * 2u];
            const float echoR = reverbBuffers_[base + readFrame * 2u + 1u];
            float& filterL = reverbFilterState_[line][0];
            float& filterR = reverbFilterState_[line][1];
            filterL += damping * (echoL - filterL);
            filterR += damping * (echoR - filterR);
            const float feedback = std::clamp(reverbFeedbackBase[line] + reverbSize * 0.11f, 0.0f, 0.79f);
            reverbBuffers_[base + reverbWriteFrame_ * 2u] = inputL + filterR * feedback;
            reverbBuffers_[base + reverbWriteFrame_ * 2u + 1u] = inputR + filterL * feedback;
            roomL += filterL * reverbGain[line];
            roomR += filterR * reverbGain[line];
        }

        const float wetL = inputL + delayedL * delayMix + roomL * reverbMix;
        const float wetR = inputR + delayedR * delayMix + roomR * reverbMix;
        const float mid = (wetL + wetR) * 0.5f;
        const float side = (wetL - wetR) * 0.5f * stereoWidth;
        const float wideL = mid + side;
        const float wideR = mid - side;

        const float driveBlend = drive * 0.72f;
        const float driveGain = 1.0f + drive * 5.0f;
        const float drivenL = std::tanh(wideL * driveGain) / driveGain;
        const float drivenR = std::tanh(wideR * driveGain) / driveGain;
        out[frame * 2u] = std::tanh(wideL * (1.0f - driveBlend) + drivenL * driveBlend);
        out[frame * 2u + 1u] = std::tanh(wideR * (1.0f - driveBlend) + drivenR * driveBlend);

        delayWriteFrame_ = (delayWriteFrame_ + 1u) % effectFrames;
        reverbWriteFrame_ = (reverbWriteFrame_ + 1u) % effectFrames;
    }
}

std::wstring AudioEngine::diagnostics() const {
    const auto midi = midiMessages_.load(std::memory_order_relaxed);
    const auto notes = noteOns_.load(std::memory_order_relaxed);
    const auto callbacks = audioCallbacks_.load(std::memory_order_relaxed);
    const auto frames = renderedFrames_.load(std::memory_order_relaxed);
    const float peak = outputPeak_.load(std::memory_order_relaxed);
    const int level = static_cast<int>(peak * 100.0f);
    return L"MIDI: " + std::to_wstring(midi) + L" eventos / " +
        std::to_wstring(notes) + L" notas   |   Áudio: " +
        std::to_wstring(callbacks) + L" blocos / " +
        std::to_wstring(frames) + L" frames   |   pico: " +
        std::to_wstring(level) + L"%";
}

void AudioEngine::startPadSampleVoice(int bank, int pad, int velocity) {
    if (bank < 0 || bank >= static_cast<int>(padSampleBanks_.size()) || pad < 0 || pad >= 16) return;
    auto samples = std::atomic_load_explicit(&padSampleBanks_[static_cast<size_t>(bank)], std::memory_order_acquire);
    if (!samples || (*samples)[static_cast<size_t>(pad)].size() < 4) return;
    PadSampleVoice* slot = nullptr;
    for (auto& voice : padSampleVoices_) if (!voice.active) { slot = &voice; break; }
    if (!slot) slot = &padSampleVoices_[0];
    slot->active = true;
    slot->bank = bank;
    slot->pad = pad;
    slot->cursor = 0;
    slot->gain = std::clamp(static_cast<float>(velocity) / 127.0f, 0.05f, 1.0f) * 0.86f;
    slot->samples = std::move(samples);
}

void AudioEngine::renderPadSampleVoices(float* output, ma_uint32 frameCount) {
    for (auto& voice : padSampleVoices_) {
        if (!voice.active || !voice.samples || voice.pad < 0 || voice.pad >= 16) continue;
        const auto& sample = (*voice.samples)[static_cast<size_t>(voice.pad)];
        const size_t totalFrames = sample.size() / 2u;
        for (ma_uint32 frame = 0; frame < frameCount; ++frame) {
            if (voice.cursor >= totalFrames) {
                voice.active = false;
                break;
            }
            const size_t source = voice.cursor * 2u;
            const size_t target = static_cast<size_t>(frame) * 2u;
            output[target] += sample[source] * voice.gain;
            output[target + 1u] += sample[source + 1u] * voice.gain;
            ++voice.cursor;
        }
    }
}

void AudioEngine::render(float* output, ma_uint32 frameCount) {
    drainEvents();
    tsf* synth = activeSynth_.load(std::memory_order_acquire);

    if (synth) {
        std::fill(output, output + static_cast<size_t>(frameCount) * 2u, 0.0f);
        const size_t requiredSamples = static_cast<size_t>(frameCount) * 2u;
        for (int layer = 0; layer < LayerCount; ++layer) {
            tsf* layerSynth = layerSynths_[layer].load(std::memory_order_acquire);
            auto& scratch = layerRenderBuffers_[layer];
            if (!layerSynth || requiredSamples > scratch.size()) continue;
            tsf_channel_set_volume(layerSynth, 0, effectiveLayerVolume(layer));
            tsf_channel_set_pan(layerSynth, 0, layerPans_[layer].load(std::memory_order_relaxed));
            tsf_render_float(layerSynth, scratch.data(), static_cast<int>(frameCount), 0);
            applyLayerEffects(layer, scratch.data(), frameCount);
            for (size_t sample = 0; sample < requiredSamples; ++sample) output[sample] += scratch[sample];
        }
        // Keep the root instance dedicated to the SMK percussion channel.
        tsf_render_float(synth, output, static_cast<int>(frameCount), 1);
    } else {
        std::fill(output, output + static_cast<size_t>(frameCount) * 2u, 0.0f);
        for (ma_uint32 frame = 0; frame < frameCount; ++frame) {
            float mixed = 0.0f;
            for (auto& voice : voices_) {
                if (!voice.active) continue;
                const int channel = std::clamp(voice.channel, 0, 15);
                if (!voice.keyDown && !sustain_[channel]) {
                    if (voice.releaseStep <= 0.0f)
                        voice.releaseStep = 1.0f / (sampleRate_ * 0.32f);
                    voice.envelope -= voice.releaseStep;
                    if (voice.envelope <= 0.0005f) {
                        voice.active = false;
                        continue;
                    }
                } else if (voice.envelope < 1.0f) {
                    voice.envelope = std::min(1.0f, voice.envelope + 1.0f / (sampleRate_ * 0.008f));
                }
                const float semitones = pitchBend_[channel] * 2.0f;
                const float frequency = 440.0f * std::pow(2.0f,
                    (static_cast<float>(voice.note) - 69.0f + semitones) / 12.0f);
                const float increment = TwoPi * frequency / static_cast<float>(sampleRate_);
                const float fundamental = std::sin(voice.phase);
                const float harmonics = 0.28f * std::sin(voice.phase * 2.0f) +
                                        0.10f * std::sin(voice.phase * 3.0f);
                const float layerGain = (channel < LayerCount)
                    ? effectiveLayerVolume(channel) : 0.65f;
                mixed += (fundamental * 0.72f + harmonics) * voice.envelope *
                    voice.velocity * channelVolume_[channel] * layerGain * 0.16f;
                voice.phase += increment;
                if (voice.phase >= TwoPi) voice.phase -= TwoPi;
            }
            output[frame * 2] = mixed;
            output[frame * 2 + 1] = mixed;
        }
    }

    renderPadSampleVoices(output, frameCount);

    if (startupChimeRestart_.exchange(false, std::memory_order_acq_rel))
        startupChimeReadFrame_ = 0;
    if (startupChimeEnabled_.load(std::memory_order_relaxed)) {
        const size_t chimeFrames = startupChimeSamples_.size() / 2u;
        for (ma_uint32 frame = 0; frame < frameCount && startupChimeReadFrame_ < chimeFrames; ++frame) {
            const size_t source = startupChimeReadFrame_ * 2u;
            const size_t target = static_cast<size_t>(frame) * 2u;
            output[target] += startupChimeSamples_[source];
            output[target + 1u] += startupChimeSamples_[source + 1u];
            ++startupChimeReadFrame_;
        }
    }

    int toneFrames = testToneFrames_.load(std::memory_order_acquire);
    const int framesToPlay = std::min(toneFrames, static_cast<int>(frameCount));
    const float toneIncrement = TwoPi * 440.0f / static_cast<float>(sampleRate_);
    const float master = masterVolume_.load(std::memory_order_relaxed);
    float peak = 0.0f;

    for (ma_uint32 frame = 0; frame < frameCount; ++frame) {
        float tone = 0.0f;
        if (static_cast<int>(frame) < framesToPlay) {
            tone = 0.18f * std::sin(testTonePhase_);
            testTonePhase_ += toneIncrement;
            if (testTonePhase_ >= TwoPi) testTonePhase_ -= TwoPi;
        }
        const size_t left = static_cast<size_t>(frame) * 2u;
        const float leftValue = std::tanh((output[left] + tone) * master);
        const float rightValue = std::tanh((output[left + 1u] + tone) * master);
        output[left] = leftValue;
        output[left + 1u] = rightValue;
        peak = std::max(peak, std::max(std::abs(leftValue), std::abs(rightValue)));
    }

    if (framesToPlay > 0)
        testToneFrames_.fetch_sub(framesToPlay, std::memory_order_acq_rel);
    applyEffects(output, frameCount);
    outputPeak_.store(peak, std::memory_order_relaxed);
    renderedFrames_.fetch_add(frameCount, std::memory_order_relaxed);
}
