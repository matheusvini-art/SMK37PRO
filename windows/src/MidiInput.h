#pragma once

#include <windows.h>
#include <mmsystem.h>
#include <string>
#include <vector>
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
    bool connect(size_t index, std::wstring& error);
    void disconnect();
    const std::vector<MidiInputDevice>& devices() const { return devices_; }
    bool connected() const { return handle_ != nullptr; }
    std::wstring connectedName() const { return connectedName_; }

private:
    static void CALLBACK midiCallback(HMIDIIN input, UINT message, DWORD_PTR instance,
                                      DWORD_PTR param1, DWORD_PTR param2);
    AudioEngine& audio_;
    HMIDIIN handle_ = nullptr;
    std::vector<MidiInputDevice> devices_;
    std::wstring connectedName_;
};
