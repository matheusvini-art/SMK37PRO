#include "WavLoader.h"

#include <algorithm>
#include <cmath>
#include <cstring>
#include <fstream>
#include <android/log.h>

#define LOG_TAG "SMK37WavLoader"
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

namespace {

uint16_t readU16LE(const uint8_t* p) {
    return static_cast<uint16_t>(p[0]) | (static_cast<uint16_t>(p[1]) << 8);
}

uint32_t readU32LE(const uint8_t* p) {
    return static_cast<uint32_t>(p[0]) |
           (static_cast<uint32_t>(p[1]) << 8) |
           (static_cast<uint32_t>(p[2]) << 16) |
           (static_cast<uint32_t>(p[3]) << 24);
}

std::vector<float> resampleLinear(
    const std::vector<float>& input,
    uint16_t channels,
    uint32_t srcRate,
    uint32_t dstRate
) {
    if (input.empty() || srcRate == 0 || dstRate == 0 || srcRate == dstRate) {
        return input;
    }

    const size_t srcFrames = input.size() / channels;
    if (srcFrames < 2) return input;

    // Output frame count must scale by dst/src while source positions advance by src/dst.
    const double ratio = static_cast<double>(srcRate) / static_cast<double>(dstRate);
    const size_t dstFrames = static_cast<size_t>(std::llround(static_cast<double>(srcFrames) / ratio));
    std::vector<float> output(dstFrames * channels, 0.0f);

    for (size_t i = 0; i < dstFrames; ++i) {
        double srcPos = static_cast<double>(i) * ratio;
        size_t idx0 = static_cast<size_t>(srcPos);
        if (idx0 >= srcFrames - 1) {
            idx0 = srcFrames - 2;
        }
        size_t idx1 = idx0 + 1;
        float frac = static_cast<float>(srcPos - static_cast<double>(idx0));

        for (uint16_t ch = 0; ch < channels; ++ch) {
            float s0 = input[idx0 * channels + ch];
            float s1 = input[idx1 * channels + ch];
            output[i * channels + ch] = s0 + frac * (s1 - s0);
        }
    }
    return output;
}

} // namespace

WavSampleBuffer WavLoader::loadFromBytes(const uint8_t* data, size_t size, uint32_t targetSampleRate) {
    WavSampleBuffer result;
    if (!data || size < 44) {
        LOGE("Invalid or empty WAV buffer (size=%zu)", size);
        return result;
    }

    if (std::memcmp(data, "RIFF", 4) != 0 || std::memcmp(data + 8, "WAVE", 4) != 0) {
        LOGE("Not a valid RIFF/WAVE file");
        return result;
    }

    uint16_t audioFormat = 0;
    uint16_t numChannels = 0;
    uint32_t sampleRate = 0;
    uint16_t bitsPerSample = 0;

    const uint8_t* pcmData = nullptr;
    size_t pcmBytes = 0;

    size_t offset = 12;
    while (offset + 8 <= size) {
        const char* chunkId = reinterpret_cast<const char*>(data + offset);
        uint32_t chunkSize = readU32LE(data + offset + 4);
        size_t chunkDataOffset = offset + 8;

        if (chunkDataOffset + chunkSize > size) {
            chunkSize = static_cast<uint32_t>(size - chunkDataOffset);
        }

        if (std::memcmp(chunkId, "fmt ", 4) == 0 && chunkSize >= 16) {
            audioFormat = readU16LE(data + chunkDataOffset);
            numChannels = readU16LE(data + chunkDataOffset + 2);
            sampleRate = readU32LE(data + chunkDataOffset + 4);
            bitsPerSample = readU16LE(data + chunkDataOffset + 14);
        } else if (std::memcmp(chunkId, "data", 4) == 0) {
            pcmData = data + chunkDataOffset;
            pcmBytes = chunkSize;
        }

        offset = chunkDataOffset + chunkSize + (chunkSize % 2);
    }

    if (!pcmData || pcmBytes == 0 || numChannels == 0 || sampleRate == 0) {
        LOGE("Missing fmt or data chunks in WAV");
        return result;
    }

    // Support PCM (1) and IEEE float (3)
    if (audioFormat != 1 && audioFormat != 3) {
        LOGE("Unsupported WAV format code: %u", audioFormat);
        return result;
    }

    std::vector<float> floatSamples;
    if (audioFormat == 1 && bitsPerSample == 16) {
        size_t totalSamples = pcmBytes / sizeof(int16_t);
        floatSamples.resize(totalSamples);
        const int16_t* s16 = reinterpret_cast<const int16_t*>(pcmData);
        for (size_t i = 0; i < totalSamples; ++i) {
            int16_t val = static_cast<int16_t>(
                static_cast<uint16_t>(pcmData[i * 2]) |
                (static_cast<uint16_t>(pcmData[i * 2 + 1]) << 8)
            );
            (void)s16;
            floatSamples[i] = static_cast<float>(val) / 32768.0f;
        }
    } else if (audioFormat == 1 && bitsPerSample == 24) {
        size_t totalSamples = pcmBytes / 3;
        floatSamples.resize(totalSamples);
        for (size_t i = 0; i < totalSamples; ++i) {
            int32_t raw = (static_cast<int32_t>(pcmData[i * 3]) << 8) |
                          (static_cast<int32_t>(pcmData[i * 3 + 1]) << 16) |
                          (static_cast<int32_t>(pcmData[i * 3 + 2]) << 24);
            int32_t s24 = raw >> 8;
            floatSamples[i] = static_cast<float>(s24) / 8388608.0f;
        }
    } else if (audioFormat == 1 && bitsPerSample == 8) {
        floatSamples.resize(pcmBytes);
        for (size_t i = 0; i < pcmBytes; ++i) {
            floatSamples[i] = (static_cast<float>(pcmData[i]) - 128.0f) / 128.0f;
        }
    } else if (audioFormat == 3 && bitsPerSample == 32) {
        size_t totalSamples = pcmBytes / sizeof(float);
        floatSamples.resize(totalSamples);
        for (size_t i = 0; i < totalSamples; ++i) {
            uint32_t bits = readU32LE(pcmData + i * 4);
            float f = 0.0f;
            std::memcpy(&f, &bits, sizeof(float));
            floatSamples[i] = std::clamp(f, -1.0f, 1.0f);
        }
    } else {
        LOGE("Unsupported bit depth: %u for format %u", bitsPerSample, audioFormat);
        return result;
    }

    if (targetSampleRate > 0 && sampleRate != targetSampleRate) {
        floatSamples = resampleLinear(floatSamples, numChannels, sampleRate, targetSampleRate);
        sampleRate = targetSampleRate;
    }

    result.samples = std::move(floatSamples);
    result.numChannels = numChannels;
    result.sampleRate = sampleRate;
    result.valid = !result.samples.empty();
    return result;
}

WavSampleBuffer WavLoader::loadFromFile(const std::string& filePath, uint32_t targetSampleRate) {
    WavSampleBuffer empty;
    std::ifstream file(filePath, std::ios::binary | std::ios::ate);
    if (!file.is_open()) {
        LOGE("Failed to open WAV file: %s", filePath.c_str());
        return empty;
    }

    std::streamsize size = file.tellg();
    if (size <= 0) return empty;
    file.seekg(0, std::ios::beg);

    std::vector<uint8_t> buffer(static_cast<size_t>(size));
    if (!file.read(reinterpret_cast<char*>(buffer.data()), size)) {
        LOGE("Failed to read WAV file bytes: %s", filePath.c_str());
        return empty;
    }

    return loadFromBytes(buffer.data(), buffer.size(), targetSampleRate);
}
