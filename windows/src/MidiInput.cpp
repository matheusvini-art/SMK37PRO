#include "MidiInput.h"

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
}

bool MidiInput::connect(size_t index, std::wstring& error) {
    disconnect();
    if (index >= devices_.size()) {
        error = L"Selecione uma entrada MIDI válida.";
        return false;
    }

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
        return false;
    }

    const MMRESULT startResult = midiInStart(handle_);
    if (startResult != MMSYSERR_NOERROR) {
        wchar_t buffer[MAXERRORLENGTH]{};
        midiInGetErrorTextW(startResult, buffer, MAXERRORLENGTH);
        error = buffer[0] ? buffer : L"Não foi possível iniciar a entrada MIDI.";
        disconnect();
        return false;
    }

    connectedName_ = devices_[index].name;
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
    if (message == MIM_DATA && instance != 0) {
        auto* self = reinterpret_cast<MidiInput*>(instance);
        self->audio_.sendMidi(static_cast<uint32_t>(param1));
    }
}
