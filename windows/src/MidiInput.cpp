#include "MidiInput.h"

#include <algorithm>

MidiInput::MidiInput(AudioEngine& audio) : audio_(audio) {}

MidiInput::~MidiInput() {
    disconnect();
}

void MidiInput::refresh() {
    disconnect();
    devices_.clear();

    const UINT count = midiInGetNumDevs();
    for (UINT i = 0; i < count; ++i) {
        MIDIINCAPSW caps{};
        if (midiInGetDevCapsW(i, &caps, sizeof(caps)) == MMSYSERR_NOERROR) {
            devices_.push_back({caps.szPname, i});
        }
    }
    if (devices_.empty()) {
        lastError_ = L"O Windows não enumerou nenhuma entrada MIDI.";
    } else {
        lastError_.clear();
    }
}

bool MidiInput::connect(size_t index, std::wstring& error) {
    disconnect();
    if (index >= devices_.size()) {
        error = L"Selecione uma entrada MIDI válida.";
        lastError_ = error;
        return false;
    }

    messagesReceived_.store(0, std::memory_order_relaxed);
    lastMessage_.store(0, std::memory_order_relaxed);

    const MMRESULT result = midiInOpen(
        &handle_,
        devices_[index].id,
        reinterpret_cast<DWORD_PTR>(&MidiInput::midiCallback),
        reinterpret_cast<DWORD_PTR>(this),
        CALLBACK_FUNCTION);

    if (result != MMSYSERR_NOERROR) {
        handle_ = nullptr;
        wchar_t buffer[MAXERRORLENGTH]{};
        midiInGetErrorTextW(result, buffer, MAXERRORLENGTH);
        error = buffer[0] ? buffer : L"Não foi possível abrir a entrada MIDI.";
        lastError_ = error;
        return false;
    }

    const MMRESULT startResult = midiInStart(handle_);
    if (startResult != MMSYSERR_NOERROR) {
        wchar_t buffer[MAXERRORLENGTH]{};
        midiInGetErrorTextW(startResult, buffer, MAXERRORLENGTH);
        error = buffer[0] ? buffer : L"Não foi possível iniciar a entrada MIDI.";
        lastError_ = error;
        disconnect();
        return false;
    }

    connectedName_ = devices_[index].name;
    lastError_.clear();
    error.clear();
    return true;
}

void MidiInput::disconnect() {
    if (handle_) {
        midiInStop(handle_);
        midiInReset(handle_);
        midiInClose(handle_);
        handle_ = nullptr;
    }
    connectedName_.clear();
}

void CALLBACK MidiInput::midiCallback(
    HMIDIIN, UINT message, DWORD_PTR instance, DWORD_PTR param1, DWORD_PTR) {
    if (instance == 0) return;
    auto* self = reinterpret_cast<MidiInput*>(instance);

    if (message == MIM_DATA || message == MIM_MOREDATA) {
        const uint32_t packed = static_cast<uint32_t>(param1);
        const uint8_t status = static_cast<uint8_t>(packed & 0xFFu);
        if (status >= 0x80u && status <= 0xEFu) {
            self->messagesReceived_.fetch_add(1, std::memory_order_relaxed);
            self->lastMessage_.store(packed, std::memory_order_relaxed);
            self->audio_.sendMidi(packed);
            const bool isPadNoteOn = (status & 0xF0u) == 0x90u &&
                (status & 0x0Fu) == 9u && ((packed >> 16u) & 0x7Fu) > 0u;
            const bool isControlChange = (status & 0xF0u) == 0xB0u;
            if (self->messageHandler_ && (isPadNoteOn || isControlChange))
                self->messageHandler_(packed);
        }
    } else if (message == MIM_ERROR || message == MIM_MOREDATA) {
        self->lastMessage_.store(static_cast<uint32_t>(param1), std::memory_order_relaxed);
    }
}
