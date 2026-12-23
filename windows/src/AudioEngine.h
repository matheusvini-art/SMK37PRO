#pragma once

#ifndef NOMINMAX
#define NOMINMAX
#endif
#include <windows.h>
#include <string>
#include <vector>
#include <array>
#include <atomic>
#include <memory>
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
    static constexpr int LayerCount = 8;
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
    void setLayerPan(int layer, float pan);
    void setLayerMute(int layer, bool muted);
    void setLayerSolo(int layer, bool solo);
    void setLayerEffects(int layer, float delayMix, float delayFeedback, int delayTimeMs,
                         float reverbMix, float reverbSize, float reverbDamping,
                         float chorusMix, float chorusRate, float drive, float stereoWidth,
                         float eqLowDb, float eqMidDb, float eqHighDb);
    void setLayerProgram(int layer, int program);
    bool loadDrumSamplePack(int sampleBank, const std::wstring& directory, std::wstring& error);
    bool loadFactoryPadKit(int sampleBank, int nativeKitId, std::wstring& error);
    bool loadWorshipAtmosSamples(const std::wstring& eaglePath, const std::wstring& echoPath, std::wstring& error);
    void setDrumKit(int catalogIndex, int nativeKitId, int sampleBank);
    void setLayerOctaveShift(int layer, int octaves);
    void setOctaveShift(int octaves);
    void setDelayMix(float value);
    void setDelayFeedback(float value);
    void setDelayTimeMs(int value);
    void setReverbMix(float value);
    void setReverbSize(float value);
    void setReverbDamping(float value);
    void setChorusMix(float value);
    void setChorusRate(float value);
    void setDrive(float value);
    void setStereoWidth(float value);
    void setEqualizer(float lowDb, float midDb, float highDb);
    void triggerTestTone();
    bool loadStartupChime(const std::wstring& path, std::wstring& error);
    void triggerStartupChime();
    void setStartupChimeEnabled(bool enabled);
    std::wstring diagnostics() const;
    void sendMidi(uint32_t packedMessage);
    void allNotesOff();
    void noteOn(int note, int velocity, int channel = 0);
    void noteOff(int note, int channel = 0);
    void programChange(int program, int channel = 0);

private:
    struct LayerFxState {
        std::atomic<float> delayMix{0.0f};
        std::atomic<float> delayFeedback{0.28f};
        std::atomic<int> delayTimeMs{360};
        std::atomic<float> reverbMix{0.0f};
        std::atomic<float> reverbSize{0.55f};
        std::atomic<float> reverbDamping{0.45f};
        std::atomic<float> chorusMix{0.0f};
        std::atomic<float> chorusRate{0.65f};
        std::atomic<float> drive{0.0f};
        std::atomic<float> stereoWidth{1.0f};
        std::atomic<float> eqLowDb{0.0f};
        std::atomic<float> eqMidDb{0.0f};
        std::atomic<float> eqHighDb{0.0f};
        std::vector<float> delayBuffer;
        std::vector<float> reverbBuffer;
        std::vector<float> chorusBuffer;
        size_t delayWriteFrame = 0;
        size_t reverbWriteFrame = 0;
        size_t chorusWriteFrame = 0;
        double chorusPhase = 0.0;
        std::array<std::array<float, 2>, 4> reverbFilterState{};
        std::array<float, 2> eqLowState{};
        std::array<float, 2> eqUpperState{};
        float eqLowGainCurrent = 1.0f;
        float eqMidGainCurrent = 1.0f;
        float eqHighGainCurrent = 1.0f;
    };

    using PadSampleBank = std::array<std::vector<float>, 16>;
    struct QueuedEvent { uint32_t message = 0; };
    struct PadSampleVoice { bool active = false; int bank = -1; int pad = -1; size_t cursor = 0; float gain = 0.0f; std::shared_ptr<const PadSampleBank> samples; };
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
    void applyEffects(float* output, ma_uint32 frameCount);
    void applyLayerEffects(int layer, float* stereo, ma_uint32 frameCount);
    float effectiveLayerVolume(int layer) const;
    void drainEvents();
    void applyMidi(uint32_t message);
    void startPadSampleVoice(int bank, int pad, int velocity);
    void publishPadSampleBank(size_t bank, std::shared_ptr<const PadSampleBank> samples);
    void renderPadSampleVoices(float* output, ma_uint32 frameCount);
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
    std::array<std::atomic<tsf*>, LayerCount> layerSynths_{};
    std::array<std::vector<float>, LayerCount> layerRenderBuffers_{};
    std::array<LayerFxState, LayerCount> layerFx_{};
    std::atomic<uint64_t> midiMessages_{0};
    std::atomic<uint64_t> noteOns_{0};
    std::atomic<uint64_t> audioCallbacks_{0};
    std::atomic<uint64_t> renderedFrames_{0};
    std::atomic<float> outputPeak_{0.0f};
    std::atomic<int> testToneFrames_{0};
    std::vector<float> startupChimeSamples_;
    std::atomic<bool> startupChimeEnabled_{true};
    std::atomic<bool> startupChimeRestart_{false};
    size_t startupChimeReadFrame_ = 0;
    std::atomic<float> masterVolume_{0.8f};
    std::atomic<int> octaveShift_{0};
    std::array<std::atomic<float>, LayerCount> layerVolumes_{};
    std::array<std::atomic<float>, LayerCount> layerPans_{};
    std::array<std::atomic<bool>, LayerCount> layerMutes_{};
    std::array<std::atomic<bool>, LayerCount> layerSolos_{};
    std::array<std::atomic<int>, LayerCount> layerPrograms_{};
    std::array<std::atomic<int>, LayerCount> layerOctaveShifts_{};
    std::array<std::array<int, 128>, LayerCount> layerLastNotes_{};
    std::atomic<int> currentPresetIndex_{0};
    std::atomic<float> delayMix_{0.0f};
    std::atomic<float> delayFeedback_{0.28f};
    std::atomic<int> delayTimeMs_{360};
    std::atomic<float> reverbMix_{0.0f};
    std::atomic<float> reverbSize_{0.55f};
    std::atomic<float> reverbDamping_{0.45f};
    std::atomic<float> chorusMix_{0.0f};
    std::atomic<float> chorusRate_{0.65f};
    std::atomic<float> drive_{0.0f};
    std::atomic<float> stereoWidth_{1.0f};
    std::atomic<float> eqLowDb_{0.0f};
    std::atomic<float> eqMidDb_{0.0f};
    std::atomic<float> eqHighDb_{0.0f};
    std::vector<float> delayBuffer_;
    std::vector<float> reverbBuffers_;
    std::vector<float> chorusBuffer_;
    size_t delayWriteFrame_ = 0;
    size_t reverbWriteFrame_ = 0;
    size_t chorusWriteFrame_ = 0;
    std::array<std::array<float, 2>, 4> reverbFilterState_{};
    std::array<float, 2> eqLowState_{};
    std::array<float, 2> eqUpperState_{};
    float eqLowGainCurrent_ = 1.0f;
    float eqMidGainCurrent_ = 1.0f;
    float eqHighGainCurrent_ = 1.0f;
    double chorusPhase_ = 0.0;
    int padMidiChannel_ = 9;
    int padBaseNote_ = 36;
    float testTonePhase_ = 0.0f;
    std::vector<tsf*> retainedSynths_;
    std::array<Voice, 96> voices_{};
    // Immutable banks are atomically replaced; active pad voices keep their source bank alive.
    std::array<std::shared_ptr<const PadSampleBank>, 5> padSampleBanks_{};
    std::vector<std::shared_ptr<const PadSampleBank>> retiredPadSampleBanks_;
    std::array<PadSampleVoice, 32> padSampleVoices_{};
    std::atomic<int> activeDrumKit_{0};
    std::atomic<int> activeDrumNativeKit_{0};
    std::atomic<int> activeDrumSampleBank_{-1};
    std::array<bool, 16> sustain_{};
    std::array<float, 16> channelVolume_{};
    std::array<float, 16> pitchBend_{};
    int sampleRate_ = 48000;
};
