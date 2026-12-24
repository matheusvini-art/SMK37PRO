#ifndef SMK37_AUDIO_ENGINE_H
#define SMK37_AUDIO_ENGINE_H

#include <array>
#include <fstream>
#include <thread>
#include <atomic>
#include <cstdint>
#include <memory>
#include <mutex>
#include <string>
#include <vector>

#include <oboe/Oboe.h>
#include "WavLoader.h"
#include "RealtimeCommandQueue.h"

struct tsf;

class AudioEngine : public oboe::AudioStreamDataCallback,
                    public oboe::AudioStreamErrorCallback {
public:
    static constexpr int NUM_PADS = 16;
    static constexpr int NUM_LAYERS = 8;
    static constexpr int MAX_PAD_VOICES = 32;

    AudioEngine();
    ~AudioEngine() override;

    bool start();
    void stop();
    void setPreferredOutputDeviceId(int32_t deviceId);
    bool isRunning() const { return mIsRunning.load(); }

    // SoundFont (.sf2) management
    bool loadSoundFontFromPath(const std::string& path);
    bool loadSoundFontFromBytes(const uint8_t* data, size_t size);
    int getPresetCount() const;
    std::string getPresetName(int index) const;
    void selectPreset(int index);
    void setPadMidiConfig(int channel, int baseNote);

    // Drum pad (.wav) management
    bool loadPadWavFromPath(int padIndex, const std::string& path);
    bool loadPadWavFromBytes(int padIndex, const uint8_t* data, size_t size);
    bool loadBuiltinPadKit(int kitId);
    void setPadVolume(int padIndex, float volume);
    float getPadVolume(int padIndex) const;
    void setPadPlaybackMode(int padIndex, int mode);
    void setPadTrim(int padIndex, float start, float end);
    void setPadNormalize(int padIndex, bool enabled);
    void setPadEffects(int padIndex, float delayMix, float delayFeedback, int delayTimeMs,
                       float reverbMix, float reverbSize, float reverbDamping,
                       float chorusMix, float chorusRate, float drive, float stereoWidth,
                       float eqLowDb, float eqMidDb, float eqHighDb);

    // Master volume & octave offset (-3 to +3 octaves)
    void setMasterVolume(float volume);
    void setLayerVolume(int layerIndex, float volume);
    void setLayerPan(int layerIndex, float pan);
    void setLayerMute(int layerIndex, bool muted);
    void setLayerSolo(int layerIndex, bool solo);
    void setLayerEffects(int layerIndex, float delayMix, float delayFeedback, int delayTimeMs,
                         float reverbMix, float reverbSize, float reverbDamping,
                         float chorusMix, float chorusRate, float drive, float stereoWidth,
                         float eqLowDb, float eqMidDb, float eqHighDb);
    bool setLayerProgram(int layerIndex, int programNumber);
    void setLayerOctaveShift(int layerIndex, int octaves);
    float getMasterVolume() const { return mMasterVolume.load(); }

    void setOctaveShift(int octaves);
    void setDelayMix(float mix);
    void setDelayFeedback(float feedback);
    void setDelayTimeMs(int milliseconds);
    void setReverbMix(float mix);
    void setReverbSize(float size);
    void setReverbDamping(float damping);
    void setChorusMix(float mix);
    void setChorusRate(float rateHz);
    void setDrive(float amount);
    void setStereoWidth(float width);
    void setEqualizer(float lowDb, float midDb, float highDb);
    void setAmbientEnabled(bool enabled);
    int getOctaveShift() const { return mOctaveShift.load(); }

    // Real-time MIDI events
    void noteOn(int channel, int note, int velocity);
    void noteOff(int channel, int note);
    void controlChange(int channel, int controller, int value);
    void setPitchBend(int value);
    void setChannelAftertouch(int channel, int pressure);
    void setPadAftertouch(int padIndex, int pressure);
    void resetAftertouch();
    void allNotesOff();

    // Captures the exact rendered engine output as stereo 16-bit PCM WAV.
    bool startRecording(const std::string& path);
    bool stopRecording();
    void setRecordingPaused(bool paused);

    // Oboe callbacks
    oboe::DataCallbackResult onAudioReady(
        oboe::AudioStream* audioStream,
        void* audioData,
        int32_t numFrames
    ) override;

    void onErrorAfterClose(
        oboe::AudioStream* obsoletedStream,
        oboe::Result error
    ) override;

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

    struct PadVoice {
        bool active = false;
        int padIndex = -1;
        size_t frameCursor = 0;
        float gain = 1.0f;
        bool held = false;
        bool looping = false;
        size_t startFrame = 0;
        size_t endFrame = 0;
        int releaseFrames = 0;
        int releaseTotalFrames = 0;
        int attackFrames = 0;
    };

    enum class AudioCommandType : uint8_t {
        NoteOn,
        NoteOff,
        ControlChange,
        AllNotesOff
    };

    struct AudioCommand {
        AudioCommandType type = AudioCommandType::NoteOn;
        int channel = 0;
        int data1 = 0;
        int data2 = 0;
    };

    class AudioMutationGuard {
    public:
        explicit AudioMutationGuard(AudioEngine& engine);
        ~AudioMutationGuard();
        AudioMutationGuard(const AudioMutationGuard&) = delete;
        AudioMutationGuard& operator=(const AudioMutationGuard&) = delete;
    private:
        AudioEngine& engine_;
    };

    void beginAudioMutation();
    void endAudioMutation();
    bool enqueueAudioCommand(const AudioCommand& command, bool emergencyOnFull = false);
    void processAudioCommands() noexcept;
    void processNoteOn(int channel, int note, int velocity) noexcept;
    void processNoteOff(int channel, int note) noexcept;
    void processControlChange(int channel, int controller, int value) noexcept;
    void processAllNotesOff() noexcept;
    void processAmbientRelease() noexcept;
    void triggerPad(int padIndex, int velocity);
    void applyPadDrumProgramLocked(int channel);
    void applyPadDrumProgramLocked(tsf* synth, int channel);
    void applyPerformanceLayerPresetsLocked();
    void closeLayerSynthsLocked();
    void rebuildLayerSynthsLocked();
    void closePadSynthsLocked();
    void rebuildPadSynthsLocked();
    void renderInsertEffects(LayerFxState& fx, float* stereo, int32_t numFrames);
    float effectiveLayerVolume(int layerIndex) const;
    void renderPadVoices(std::array<std::vector<float>, NUM_PADS>& padBuffers, int32_t numFrames);
    void enqueueRecordingSamples(const float* samples, int32_t sampleCount);
    void recordingWriterLoop();
    void writeWavHeader(uint32_t dataBytes);

    std::mutex mStreamMutex;
    std::shared_ptr<oboe::AudioStream> mStream;
    std::atomic<bool> mIsRunning{false};
    std::atomic<int32_t> mPreferredOutputDeviceId{-1};

    int32_t mSampleRate = 48000;
    int32_t mChannelCount = 2;

    // Control-thread resource writers pause the callback through an atomic
    // handshake. The callback never takes mAudioMutationMutex.
    std::mutex mAudioMutationMutex;
    std::atomic<bool> mAudioMutationRequested{false};
    std::atomic<bool> mAudioCallbackActive{false};

    std::mutex mSynthMutex; // Serializes control-thread SoundFont mutations/readers only.
    tsf* mTsf = nullptr; // Shared SoundFont owner and fallback for unmapped pad-channel notes.
    std::array<tsf*, NUM_LAYERS> mLayerTsfs{}; // Independent playback state per melodic layer.
    std::array<tsf*, NUM_PADS> mPadTsfs{}; // Independent percussion synth per pad for GM-backed kits.
    std::array<std::vector<float>, NUM_LAYERS> mLayerRenderBuffers;
    std::array<LayerFxState, NUM_LAYERS> mLayerFx;
    // One isolated render bus and insert-effects state per WAV pad.
    std::array<std::vector<float>, NUM_PADS> mPadRenderBuffers;
    std::array<LayerFxState, NUM_PADS> mPadFx;
    int mCurrentPresetIndex = 0;
    std::atomic<int> mPadMidiChannel{9}; // zero-based MIDI channel 10 by default
    std::atomic<int> mPadBaseNote{36};
    std::atomic<int> mCurrentBuiltinKit{0};

    std::atomic<float> mMasterVolume{0.8f};
    std::array<std::atomic<float>, NUM_LAYERS> mLayerVolumes;
    std::array<std::atomic<float>, NUM_LAYERS> mLayerPans;
    std::array<std::atomic<bool>, NUM_LAYERS> mLayerMuted;
    std::array<std::atomic<bool>, NUM_LAYERS> mLayerSolo;
    std::array<float, NUM_LAYERS> mLayerAppliedVolumes{};
    std::array<float, NUM_LAYERS> mLayerAppliedPans{{0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f}};
    std::array<int, NUM_LAYERS> mLayerPrograms{{-1, 89, 4, 33, 48, 52, 19, 90}};
    std::array<std::atomic<int>, NUM_LAYERS> mLayerOctaveShifts;
    std::array<std::array<int, 128>, NUM_LAYERS> mLayerLastNotes{};
    std::atomic<int> mOctaveShift{0};
    // The bundled TinySoundFont does not implement SF2 modulators, so CC1 drives
    // a lightweight per-layer vibrato LFO in the real-time audio callback.
    std::atomic<int> mModulationValue{0};
    std::atomic<int> mPitchBendValue{8192}; // MIDI 14-bit center until the first wheel event.
    std::atomic<int> mChannelAftertouchValue{0};
    std::atomic<int> mPadChannelAftertouchValue{0};
    float mChannelAftertouchGainCurrent = 1.0f; // Audio-callback-owned smoothing state.
    double mModulationPhase = 0.0;
    std::atomic<float> mDelayMix{0.0f};
    std::atomic<float> mDelayFeedback{0.28f};
    std::atomic<int> mDelayTimeMs{360};
    std::atomic<float> mReverbMix{0.0f};
    std::atomic<float> mReverbSize{0.55f};
    std::atomic<float> mReverbDamping{0.45f};
    std::atomic<float> mChorusMix{0.0f};
    std::atomic<float> mChorusRate{0.65f};
    std::atomic<float> mDrive{0.0f};
    std::atomic<float> mStereoWidth{1.0f};
    std::atomic<float> mEqLowDb{0.0f};
    std::atomic<float> mEqMidDb{0.0f};
    std::atomic<float> mEqHighDb{0.0f};
    std::array<float, 2> mEqLowState{};
    std::array<float, 2> mEqUpperState{};
    float mEqLowGainCurrent = 1.0f;
    float mEqMidGainCurrent = 1.0f;
    float mEqHighGainCurrent = 1.0f;
    std::atomic<bool> mAmbientEnabled{true};
    std::vector<float> mDelayBuffer;
    std::vector<float> mReverbBuffers;
    size_t mDelayWriteFrame = 0;
    size_t mReverbWriteFrame = 0;
    std::array<std::array<float, 2>, 4> mReverbFilterState{};
    std::vector<float> mChorusBuffer;
    size_t mChorusWriteFrame = 0;
    double mChorusPhase = 0.0;

    std::mutex mPadMutex; // Serializes control-thread sample replacement only.
    std::array<WavSampleBuffer, NUM_PADS> mPadSamples;
    std::array<std::atomic<float>, NUM_PADS> mPadVolumes;
    // 0 = one-shot, 1 = gate/hold, 2 = loop toggle.
    std::array<std::atomic<int>, NUM_PADS> mPadPlaybackModes;
    std::array<std::atomic<float>, NUM_PADS> mPadTrimStarts;
    std::array<std::atomic<float>, NUM_PADS> mPadTrimEnds;
    std::array<std::atomic<bool>, NUM_PADS> mPadNormalize;
    std::array<std::atomic<float>, NUM_PADS> mPadNormalizeGains;
    std::array<std::atomic<int>, NUM_PADS> mPadAftertouchValues;
    std::array<PadVoice, MAX_PAD_VOICES> mPadVoices;

    // MIDI/UI producers enqueue fixed-size commands; the Oboe callback is
    // the only consumer and the only writer of synth/pad voice state.
    RealtimeCommandQueue<AudioCommand, 2048> mAudioCommandQueue;
    std::atomic<bool> mEmergencyAllNotesOff{false};
    std::atomic<bool> mAmbientReleaseRequested{false};
    std::atomic<uint64_t> mDroppedAudioCommands{0};

    // Single-producer (Oboe callback) / single-consumer (writer thread) ring buffer.
    std::vector<float> mRecordRing;
    std::atomic<uint64_t> mRecordWriteIndex{0};
    std::atomic<uint64_t> mRecordReadIndex{0};
    std::atomic<bool> mIsRecording{false};
    std::atomic<bool> mRecordingPaused{false};
    std::atomic<uint64_t> mRecordDataBytes{0};
    std::atomic<int> mRecordCallbackWriters{0};
    int32_t mRecordSampleRate = 48000;
    std::ofstream mRecordFile;
    std::thread mRecordWriterThread;
};

#endif // SMK37_AUDIO_ENGINE_H
