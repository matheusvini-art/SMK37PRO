#include "MidiOutput.h"

#include <algorithm>
#include <cwctype>

namespace {
std::wstring lowerMidiName(std::wstring value) {
    std::transform(value.begin(), value.end(), value.begin(),
        [](wchar_t c) { return static_cast<wchar_t>(towlower(c)); });
    return value;
}
}

MidiOutput::MidiOutput() : worker_(&MidiOutput::workerLoop, this) {}

MidiOutput::~MidiOutput() {
    {
        std::lock_guard<std::mutex> lock(queueMutex_);
        stopping_ = true;
        queue_.clear();
    }
    queueCondition_.notify_all();
    if (worker_.joinable()) worker_.join();
    disconnect();
}

void MidiOutput::refresh() {
    std::vector<MidiOutputDevice> found;
    const UINT count = midiOutGetNumDevs();
    for (UINT i = 0; i < count; ++i) {
        MIDIOUTCAPSW caps{};
        if (midiOutGetDevCapsW(i, &caps, sizeof(caps)) == MMSYSERR_NOERROR)
            found.push_back({caps.szPname, i});
    }
    devices_ = std::move(found);
    const bool isConnected = connected();
    std::lock_guard<std::mutex> lock(queueMutex_);
    if (devices_.empty()) lastError_ = L"O Windows não enumerou nenhuma saída MIDI.";
    else if (!isConnected) lastError_ = L"Selecione a saída MIDI do SMK-37 para controlar o RGB.";
}

bool MidiOutput::connect(size_t index, std::wstring& error) {
    if (index >= devices_.size()) {
        error = L"Selecione uma saída MIDI válida.";
        return false;
    }

    HMIDIOUT opened = nullptr;
    const MMRESULT result = midiOutOpen(&opened, devices_[index].id, 0, 0, CALLBACK_NULL);
    if (result != MMSYSERR_NOERROR) {
        wchar_t buffer[MAXERRORLENGTH]{};
        midiOutGetErrorTextW(result, buffer, MAXERRORLENGTH);
        error = buffer[0] ? buffer : L"Não foi possível abrir a saída MIDI.";
        std::lock_guard<std::mutex> lock(queueMutex_);
        lastError_ = error;
        return false;
    }

    {
        std::lock_guard<std::mutex> lock(handleMutex_);
        if (handle_) {
            midiOutReset(handle_);
            midiOutClose(handle_);
        }
        handle_ = opened;
        connectedName_ = devices_[index].name;
    }
    {
        std::lock_guard<std::mutex> lock(queueMutex_);
        queue_.clear();
        lastError_.clear();
    }
    error.clear();
    return true;
}

bool MidiOutput::connectBestMatch() {
    refresh();
    for (size_t i = 0; i < devices_.size(); ++i) {
        const auto name = lowerMidiName(devices_[i].name);
        if (name.find(L"smk") != std::wstring::npos ||
            name.find(L"m-vave") != std::wstring::npos ||
            name.find(L"mvave") != std::wstring::npos) {
            std::wstring error;
            return connect(i, error);
        }
    }
    return false;
}

void MidiOutput::disconnect() {
    std::lock_guard<std::mutex> lock(handleMutex_);
    if (handle_) {
        midiOutReset(handle_);
        midiOutClose(handle_);
        handle_ = nullptr;
    }
    connectedName_.clear();
}

bool MidiOutput::connected() const {
    std::lock_guard<std::mutex> lock(handleMutex_);
    return handle_ != nullptr;
}

std::wstring MidiOutput::connectedName() const {
    std::lock_guard<std::mutex> lock(handleMutex_);
    return connectedName_;
}

std::wstring MidiOutput::status() const {
    {
        std::lock_guard<std::mutex> lock(handleMutex_);
        if (handle_) return L"Saída MIDI RGB: " + connectedName_;
    }
    std::lock_guard<std::mutex> lock(queueMutex_);
    return lastError_;
}

void MidiOutput::queuePadColor(int padIndex, const RgbColor& color) {
    std::vector<std::vector<uint8_t>> messages;
    messages.push_back(buildPadComponentMessage(padIndex, 0, color.r));
    messages.push_back(buildPadComponentMessage(padIndex, 1, color.g));
    messages.push_back(buildPadComponentMessage(padIndex, 2, color.b));
    enqueue(std::move(messages), false);
}

void MidiOutput::queueAllColors(const std::array<RgbColor, 16>& colors) {
    std::vector<std::vector<uint8_t>> messages;
    messages.reserve(48);
    for (int pad = 0; pad < 16; ++pad) {
        messages.push_back(buildPadComponentMessage(pad, 0, colors[pad].r));
        messages.push_back(buildPadComponentMessage(pad, 1, colors[pad].g));
        messages.push_back(buildPadComponentMessage(pad, 2, colors[pad].b));
    }
    enqueue(std::move(messages), true);
}

void MidiOutput::queuePadComponent(int padIndex, int component, int value) {
    enqueue({buildPadComponentMessage(padIndex, component, value)}, false);
}

void MidiOutput::clearQueue() {
    std::lock_guard<std::mutex> lock(queueMutex_);
    queue_.clear();
}

void MidiOutput::enqueue(std::vector<std::vector<uint8_t>> messages, bool replaceQueue) {
    {
        std::lock_guard<std::mutex> lock(queueMutex_);
        if (replaceQueue) queue_.clear();
        for (auto& message : messages) {
            if (queue_.size() >= 512) queue_.pop_front();
            queue_.push_back(std::move(message));
        }
    }
    queueCondition_.notify_one();
}

void MidiOutput::workerLoop() {
    for (;;) {
        std::vector<uint8_t> message;
        {
            std::unique_lock<std::mutex> lock(queueMutex_);
            queueCondition_.wait(lock, [this] { return stopping_ || !queue_.empty(); });
            if (stopping_) return;
            message = std::move(queue_.front());
            queue_.pop_front();
        }
        sendSysEx(message);
        // The SMK-37 Pro v15 RGB field-write path needs paced SysEx packets.
        Sleep(100);
    }
}

bool MidiOutput::sendSysEx(const std::vector<uint8_t>& message) {
    std::lock_guard<std::mutex> lock(handleMutex_);
    if (!handle_ || message.empty()) return false;

    std::vector<char> data(message.begin(), message.end());
    MIDIHDR header{};
    header.lpData = data.data();
    header.dwBufferLength = static_cast<DWORD>(data.size());

    MMRESULT result = midiOutPrepareHeader(handle_, &header, sizeof(header));
    if (result == MMSYSERR_NOERROR) {
        result = midiOutLongMsg(handle_, &header, sizeof(header));
        if (result == MMSYSERR_NOERROR) {
            DWORD waited = 0;
            while ((header.dwFlags & MHDR_DONE) == 0 && waited < 3000) {
                Sleep(1);
                ++waited;
            }
            if ((header.dwFlags & MHDR_DONE) == 0) {
                midiOutReset(handle_);
                result = MMSYSERR_ERROR;
            }
        }
        const MMRESULT unprepare = midiOutUnprepareHeader(handle_, &header, sizeof(header));
        if (result == MMSYSERR_NOERROR && unprepare != MMSYSERR_NOERROR) result = unprepare;
    }

    if (result != MMSYSERR_NOERROR) {
        wchar_t buffer[MAXERRORLENGTH]{};
        midiOutGetErrorTextW(result, buffer, MAXERRORLENGTH);
        std::lock_guard<std::mutex> queueLock(queueMutex_);
        lastError_ = buffer[0] ? buffer : L"Falha ao enviar SysEx RGB.";
        return false;
    }
    return true;
}

std::vector<uint8_t> MidiOutput::buildPadComponentMessage(int padIndex, int component, int value) {
    if (padIndex < 0 || padIndex >= 16 || component < 0 || component > 2) return {};

    constexpr uint32_t rgbBase = 0x11B;
    constexpr uint32_t padStride = 74;
    const uint32_t address = rgbBase + static_cast<uint32_t>(padIndex) * padStride +
        static_cast<uint32_t>(component);

    const std::array<uint8_t, 9> body{
        0x05,
        static_cast<uint8_t>(address & 0xFFu),
        static_cast<uint8_t>((address >> 8u) & 0xFFu),
        static_cast<uint8_t>((address >> 16u) & 0xFFu),
        static_cast<uint8_t>((address >> 24u) & 0xFFu),
        0x01, 0x00, 0x00,
        static_cast<uint8_t>(std::clamp(value, 0, 255))
    };
    uint32_t sum = 0;
    for (const auto byte : body) sum += byte;
    const uint8_t checksum = static_cast<uint8_t>((~sum) & 0xFFu);

    std::vector<uint8_t> raw{0x00, 0x59, 0x22, 0x09, 0x00, 0x00};
    raw.insert(raw.end(), body.begin(), body.end());
    raw.push_back(checksum);

    std::vector<uint8_t> packed;
    packed.reserve(raw.size() + 2);
    uint32_t accumulator = 0;
    int bits = 0;
    for (const uint8_t byte : raw) {
        accumulator |= static_cast<uint32_t>(byte) << bits;
        bits += 8;
        while (bits >= 7) {
            packed.push_back(static_cast<uint8_t>(accumulator & 0x7Fu));
            accumulator >>= 7u;
            bits -= 7;
        }
    }
    if (bits > 0) packed.push_back(static_cast<uint8_t>(accumulator & 0x7Fu));

    std::vector<uint8_t> sysex;
    sysex.reserve(packed.size() + 2);
    sysex.push_back(0xF0);
    sysex.insert(sysex.end(), packed.begin(), packed.end());
    sysex.push_back(0xF7);
    return sysex;
}
