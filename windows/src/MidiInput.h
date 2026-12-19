#pragma once

#include <windows.h>
#include <mmsystem.h>
#include <string>
#include <vector>
#include <functional>
#include <utility>
#include "AudioEngine.h"

struct MidiInputDevice {
    std::wstring name;
    UINT id = 0;
};

class MidiInput {
public:
    explicit MidiInput(AudioEngine& audio);
    ~MidiInput();

    void refresh();
    void setMessageHandler(std::function<void(uint32_t)> handler) { messageHandler_ = std::move(handler); }
    bool connect(size_t index, std::wstring& error);
    void disconnect();
    const std::vector<MidiInputDevice>& devices() const { return devices_; }
    bool connected() const { return handle_ != nullptr; }
    std::wstring connectedName() const { return connectedName_; }
    uint64_t messagesReceived() const { return messagesReceived_.load(std::memory_order_relaxed); }
    uint32_t lastMessage() const { return lastMessage_.load(std::memory_order_relaxed); }
    std::wstring lastError() const { return lastError_; }

private:
    static void CALLBACK midiCallback(HMIDIIN input, UINT message, DWORD_PTR instance,
                                      DWORD_PTR param1, DWORD_PTR param2);
    AudioEngine& audio_;
    HMIDIIN handle_ = nullptr;
    std::vector<MidiInputDevice> devices_;
    std::wstring connectedName_;
    std::atomic<uint64_t> messagesReceived_{0};
    std::atomic<uint32_t> lastMessage_{0};
    std::wstring lastError_;
    std::function<void(uint32_t)> messageHandler_;
};
