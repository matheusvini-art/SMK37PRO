#pragma once

#ifndef NOMINMAX
#define NOMINMAX
#endif
#include <windows.h>
#include <string>
#include <vector>
#include <array>
#include <atomic>
#include <cstdint>
#include "miniaudio.h"

struct tsf;

struct AudioOutput {
    std::wstring name;
    ma_device_id id{};
    bool isDefault = false;
};

class AudioEngine {
public:
    AudioEngine();
    ~AudioEngine();

    bool initialize();
    void shutdown();
    bool refreshOutputs();
    bool selectOutput(size_t index);
    const std::vector<AudioOutput>& outputs() const { return outputs_; }
    size_t selectedOutput() const { return selectedOutput_; }
    bool smkOutputDetected() const { return smkOutputDetected_; }
    std::wstring status() const { return status_; }

    bool loadSoundFont(const std::wstring& path, std::wstring& error);
    int presetCount() const;
    std::wstring presetName(int index) const;
    void selectPreset(int index);
    void setMasterVolume(float volume);
    void setLayerVolume(int layer, float volume);
    void setLayerProgram(int layer, int program);
    void setLayerOctaveShift(int layer, int octaves);
    void setOctaveShift(int octaves);
    void triggerTestTone();
    std::wstring diagnostics() const;
    void sendMidi(uint32_t packedMessage);
    void noteOn(int note, int velocity, int channel = 0);
    void noteOff(int note, int channel = 0);
    void programChange(int program, int channel = 0);

private:
    struct QueuedEvent { uint32_t message = 0; };
    struct Voice {
        bool active = false;
        bool keyDown = false;
        int note = 0;
        int channel = 0;
        float phase = 0.0f;
        float velocity = 0.0f;
        float envelope = 0.0f;
        float releaseStep = 0.0f;
    };

    static void audioCallback(ma_device* device, void* output, const void* input, ma_uint32 frameCount);
    void render(float* output, ma_uint32 frameCount);
    void drainEvents();
    void applyMidi(uint32_t message);
    void stopDevice();
    bool startDevice(size_t index);
    static std::wstring utf8ToWide(const char* text);

    ma_context context_{};
    bool contextInitialized_ = false;
    ma_device device_{};
    bool deviceInitialized_ = false;
    std::vector<AudioOutput> outputs_;
    size_t selectedOutput_ = 0;
    bool smkOutputDetected_ = false;
    std::wstring status_ = L"Áudio ainda não inicializado";

    static constexpr size_t QueueCapacity = 2048;
    std::array<QueuedEvent, QueueCapacity> queue_{};
    size_t queueRead_ = 0;
    size_t queueWrite_ = 0;
    SRWLOCK queueLock_ = SRWLOCK_INIT;

    std::atomic<tsf*> activeSynth_{nullptr};
    std::atomic<uint64_t> midiMessages_{0};
    std::atomic<uint64_t> noteOns_{0};
    std::atomic<uint64_t> audioCallbacks_{0};
    std::atomic<uint64_t> renderedFrames_{0};
    std::atomic<float> outputPeak_{0.0f};
    std::atomic<int> testToneFrames_{0};
    std::atomic<float> masterVolume_{0.8f};
    std::atomic<int> octaveShift_{0};
    std::array<std::atomic<float>, 4> layerVolumes_{};
    std::array<std::atomic<int>, 4> layerPrograms_{};
    std::array<std::atomic<int>, 4> layerOctaveShifts_{};
    std::array<std::array<int, 128>, 4> layerLastNotes_{};
    std::atomic<int> currentPresetIndex_{0};
    int padMidiChannel_ = 9;
    int padBaseNote_ = 36;
    float testTonePhase_ = 0.0f;
    std::vector<tsf*> retainedSynths_;
    std::array<Voice, 96> voices_{};
    std::array<bool, 16> sustain_{};
    std::array<float, 16> channelVolume_{};
    std::array<float, 16> pitchBend_{};
    int sampleRate_ = 48000;
};
