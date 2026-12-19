#ifndef SMK37_WAV_LOADER_H
#define SMK37_WAV_LOADER_H

#include <cstdint>
#include <string>
#include <vector>

struct WavSampleBuffer {
    uint32_t sampleRate = 48000;
    uint16_t numChannels = 1;
    // Interleaved mono or stereo float32 PCM samples normalized to [-1.0, 1.0]
    std::vector<float> samples;
    bool valid = false;
};

class WavLoader {
public:
    static WavSampleBuffer loadFromBytes(const uint8_t* data, size_t size, uint32_t targetSampleRate);
    static WavSampleBuffer loadFromFile(const std::string& filePath, uint32_t targetSampleRate);
};

#endif // SMK37_WAV_LOADER_H
