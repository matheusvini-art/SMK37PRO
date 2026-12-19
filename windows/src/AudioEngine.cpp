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
}

AudioEngine::AudioEngine() {
    channelVolume_.fill(1.0f);
    pitchBend_.fill(0.0f);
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
    tsf_channel_set_presetnumber(synth, 0, 0, 0);
    tsf_channel_set_presetnumber(synth, 9, 0, 1);

    // Mantém synths antigos até o encerramento para não liberar memória
    // enquanto o callback de áudio ainda pode estar usando o instrumento.
    retainedSynths_.push_back(synth);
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
    const int status = static_cast<int>(message & 0xF0u);
    const int channel = static_cast<int>(message & 0x0Fu);
    const int data1 = static_cast<int>((message >> 8) & 0x7Fu);
    const int data2 = static_cast<int>((message >> 16) & 0x7Fu);
    tsf* synth = activeSynth_.load(std::memory_order_acquire);

    if (status == 0x90 && data2 > 0) {
        noteOns_.fetch_add(1, std::memory_order_relaxed);
        if (synth) {
            tsf_channel_note_on(synth, channel, data1, static_cast<float>(data2) / 127.0f);
        } else {
            Voice* selected = nullptr;
            for (auto& voice : voices_) {
                if (voice.active && voice.note == data1 && voice.channel == channel) {
                    selected = &voice;
                    break;
                }
                if (!voice.active && !selected) selected = &voice;
            }
            if (!selected) {
                selected = &*std::min_element(voices_.begin(), voices_.end(),
                    [](const Voice& a, const Voice& b) { return a.envelope < b.envelope; });
            }
            selected->active = true;
            selected->keyDown = true;
            selected->note = data1;
            selected->channel = channel;
            selected->phase = 0.0f;
            selected->velocity = static_cast<float>(data2) / 127.0f;
            selected->envelope = 0.0f;
            selected->releaseStep = 0.0f;
        }
        return;
    }

    if (status == 0x80 || (status == 0x90 && data2 == 0)) {
        if (synth) {
            tsf_channel_note_off(synth, channel, data1);
        } else {
            for (auto& voice : voices_) {
                if (voice.active && voice.note == data1 && voice.channel == channel) {
                    voice.keyDown = false;
                    if (!sustain_[channel])
                        voice.releaseStep = 1.0f / (sampleRate_ * 0.32f);
                }
            }
        }
        return;
    }

    if (status == 0xB0) {
        if (synth) {
            if (data1 == 64) tsf_channel_set_sustain(synth, channel, data2 >= 64 ? 1 : 0);
            tsf_channel_midi_control(synth, channel, data1, data2);
            if (data1 == 120 || data1 == 123) tsf_channel_note_off_all(synth, channel);
        } else {
            if (data1 == 7) channelVolume_[channel] = static_cast<float>(data2) / 127.0f;
            if (data1 == 64) {
                const bool wasOn = sustain_[channel];
                sustain_[channel] = data2 >= 64;
                if (wasOn && !sustain_[channel]) {
                    for (auto& voice : voices_) {
                        if (voice.active && voice.channel == channel && !voice.keyDown)
                            voice.releaseStep = 1.0f / (sampleRate_ * 0.32f);
                    }
                }
            }
            if (data1 == 120 || data1 == 123) {
                for (auto& voice : voices_) {
                    if (voice.active && voice.channel == channel) {
                        voice.keyDown = false;
                        voice.releaseStep = 1.0f / (sampleRate_ * 0.08f);
                    }
                }
            }
        }
        return;
    }

    if (status == 0xC0) {
        if (synth) tsf_channel_set_presetnumber(synth, channel, data1, channel == 9 ? 1 : 0);
        return;
    }

    if (status == 0xE0) {
        const int wheel = data1 | (data2 << 7);
        pitchBend_[channel] = (static_cast<float>(wheel) - 8192.0f) / 8192.0f;
        if (synth) tsf_channel_set_pitchwheel(synth, channel, wheel);
    }
}

void AudioEngine::triggerTestTone() {
    testToneFrames_.store(sampleRate_, std::memory_order_release);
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

void AudioEngine::render(float* output, ma_uint32 frameCount) {
    drainEvents();
    tsf* synth = activeSynth_.load(std::memory_order_acquire);
    if (synth) {
        tsf_render_float(synth, output, static_cast<int>(frameCount), 0);
    } else {
        std::fill(output, output + static_cast<size_t>(frameCount) * 2u, 0.0f);
        for (ma_uint32 frame = 0; frame < frameCount; ++frame) {
            float mixed = 0.0f;
            for (auto& voice : voices_) {
                if (!voice.active) continue;

                if (!voice.keyDown && !sustain_[voice.channel]) {
                    if (voice.releaseStep <= 0.0f)
                        voice.releaseStep = 1.0f / (sampleRate_ * 0.32f);
                    voice.envelope -= voice.releaseStep;
                    if (voice.envelope <= 0.0005f) {
                        voice.active = false;
                        continue;
                    }
                } else if (voice.envelope < 1.0f) {
                    voice.envelope = std::min(1.0f,
                        voice.envelope + 1.0f / (sampleRate_ * 0.008f));
                }

                const float semitones = pitchBend_[voice.channel] * 2.0f;
                const float frequency = 440.0f * std::pow(2.0f,
                    (static_cast<float>(voice.note) - 69.0f + semitones) / 12.0f);
                const float increment = TwoPi * frequency / static_cast<float>(sampleRate_);
                const float fundamental = std::sin(voice.phase);
                const float harmonics = 0.28f * std::sin(voice.phase * 2.0f) +
                                        0.10f * std::sin(voice.phase * 3.0f);
                mixed += (fundamental * 0.72f + harmonics) *
                    voice.envelope * voice.velocity * channelVolume_[voice.channel] * 0.16f;

                voice.phase += increment;
                if (voice.phase >= TwoPi) voice.phase -= TwoPi;
            }
            output[frame * 2] = mixed;
            output[frame * 2 + 1] = mixed;
        }
    }

    int toneFrames = testToneFrames_.load(std::memory_order_acquire);
    const int framesToPlay = std::min(toneFrames, static_cast<int>(frameCount));
    float peak = 0.0f;
    const float increment = TwoPi * 440.0f / static_cast<float>(sampleRate_);

    for (ma_uint32 frame = 0; frame < frameCount; ++frame) {
        float tone = 0.0f;
        if (static_cast<int>(frame) < framesToPlay) {
            tone = 0.18f * std::sin(testTonePhase_);
            testTonePhase_ += increment;
            if (testTonePhase_ >= TwoPi) testTonePhase_ -= TwoPi;
        }
        const size_t left = static_cast<size_t>(frame) * 2u;
        output[left] = std::clamp(output[left] + tone, -0.95f, 0.95f);
        output[left + 1u] = std::clamp(output[left + 1u] + tone, -0.95f, 0.95f);
        peak = std::max(peak, std::max(std::abs(output[left]), std::abs(output[left + 1u])));
    }

    if (framesToPlay > 0)
        testToneFrames_.fetch_sub(framesToPlay, std::memory_order_acq_rel);

    outputPeak_.store(peak, std::memory_order_relaxed);
    renderedFrames_.fetch_add(frameCount, std::memory_order_relaxed);
}
