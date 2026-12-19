#pragma once
#ifndef NOMINMAX
#define NOMINMAX
#endif
#include <windows.h>
#include <mmsystem.h>
#include <array>
#include <atomic>
#include <condition_variable>
#include <cstdint>
#include <deque>
#include <mutex>
#include <string>
#include <thread>
#include <vector>

struct RgbColor {
    uint8_t r = 183;
    uint8_t g = 239;
    uint8_t b = 0;
};

struct MidiOutputDevice {
    std::wstring name;
    UINT id = 0;
};

class MidiOutput {
public:
    MidiOutput();
    ~MidiOutput();

    void refresh();
    bool connect(size_t index, std::wstring& error);
    bool connectBestMatch();
    void disconnect();
    bool connected() const;
    std::wstring connectedName() const;
    std::wstring status() const;
    const std::vector<MidiOutputDevice>& devices() const { return devices_; }

    void queuePadColor(int padIndex, const RgbColor& color);
    void queueAllColors(const std::array<RgbColor, 16>& colors);
    void queuePadComponent(int padIndex, int component, int value);
    void clearQueue();

private:
    void workerLoop();
    bool sendSysEx(const std::vector<uint8_t>& message);
    static std::vector<uint8_t> buildPadComponentMessage(int padIndex, int component, int value);
    void enqueue(std::vector<std::vector<uint8_t>> messages, bool replaceQueue);

    mutable std::mutex queueMutex_;
    std::condition_variable queueCondition_;
    std::deque<std::vector<uint8_t>> queue_;
    std::vector<MidiOutputDevice> devices_;
    bool stopping_ = false;
    std::thread worker_;

    mutable std::mutex handleMutex_;
    HMIDIOUT handle_ = nullptr;
    std::wstring connectedName_;
    std::wstring lastError_ = L"Saída MIDI RGB não conectada";
};
