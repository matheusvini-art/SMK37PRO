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

struct tsf;

class AudioEngine : public oboe::AudioStreamDataCallback,
                    public oboe::AudioStreamErrorCallback {
public:
    static constexpr int NUM_PADS = 16;
    static constexpr int MAX_PAD_VOICES = 32;

    AudioEngine();
    ~AudioEngine() override;

    bool start();
    void stop();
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

    // Master volume & octave offset (-3 to +3 octaves)
    void setMasterVolume(float volume);
    void setLayerVolume(int layerIndex, float volume);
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
    enum class MidiCommandType : uint8_t { NoteOn, NoteOff, ControlChange, LayerVolume, SelectPreset, LayerProgram, PadMidiConfig, PadKitChanged, AllNotesOff };
    struct MidiCommand {
        MidiCommandType type = MidiCommandType::NoteOn;
        int channel = 0;
        int data1 = 0;
        int data2 = 0;
        float floatValue = 0.0f;
    };

    static constexpr uint64_t kMidiQueueCapacity = 1024;
    bool enqueueMidiCommand(const MidiCommand& command);
    void processMidiCommandsLocked();
    void processNoteOnLocked(int channel, int note, int velocity);
    void processNoteOffLocked(int channel, int note);
    void processControlChangeLocked(int channel, int controller, int value);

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

    void triggerPad(int padIndex, int velocity);
    void applyPadDrumProgramLocked(int channel);
    void applyPerformanceLayerPresetsLocked();
    void renderPadVoices(float* stereoOut, int32_t numFrames);
    void enqueueRecordingSamples(const float* samples, int32_t sampleCount);
    void recordingWriterLoop();
    void writeWavHeader(uint32_t dataBytes);

    std::mutex mStreamMutex;
    std::shared_ptr<oboe::AudioStream> mStream;
    std::atomic<bool> mIsRunning{false};

    int32_t mSampleRate = 48000;
    int32_t mChannelCount = 2;

    std::mutex mSynthMutex;
    // USB MIDI and on-screen keys are serialized on producers; the audio
    // callback drains this bounded queue without waiting on the MIDI thread.
    std::array<MidiCommand, kMidiQueueCapacity> mMidiQueue{};
    std::mutex mMidiQueueProducerMutex;
    std::atomic<uint64_t> mMidiQueueWriteIndex{0};
    std::atomic<uint64_t> mMidiQueueReadIndex{0};
    std::atomic<uint64_t> mDroppedMidiCommands{0};
    tsf* mTsf = nullptr;
    int mCurrentPresetIndex = 0;
    std::atomic<int> mPadMidiChannel{9}; // zero-based MIDI channel 10 by default
    std::atomic<int> mPadBaseNote{36};
    std::atomic<int> mCurrentBuiltinKit{0};

    std::atomic<float> mMasterVolume{0.8f};
    std::array<std::atomic<float>, 4> mLayerVolumes;
    std::array<int, 4> mLayerPrograms{{-1, 89, 4, 33}};
    std::array<std::atomic<int>, 4> mLayerOctaveShifts;
    std::array<std::array<int, 128>, 4> mLayerLastNotes{};
    std::atomic<int> mOctaveShift{0};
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

    std::mutex mPadMutex;
    std::array<WavSampleBuffer, NUM_PADS> mPadSamples;
    std::array<std::atomic<float>, NUM_PADS> mPadVolumes;
    // 0 = one-shot, 1 = gate/hold, 2 = loop toggle.
    std::array<std::atomic<int>, NUM_PADS> mPadPlaybackModes;
    std::array<std::atomic<float>, NUM_PADS> mPadTrimStarts;
    std::array<std::atomic<float>, NUM_PADS> mPadTrimEnds;
    std::array<std::atomic<bool>, NUM_PADS> mPadNormalize;
    std::array<std::atomic<float>, NUM_PADS> mPadNormalizeGains;
    std::array<PadVoice, MAX_PAD_VOICES> mPadVoices;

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
