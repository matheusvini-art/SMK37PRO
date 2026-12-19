#include <windows.h>
#include <windowsx.h>
#include <commctrl.h>
#include <commdlg.h>
#include <mmsystem.h>

#include <algorithm>
#include <cwchar>
#include <cwctype>
#include <memory>
#include <string>

#include "AudioEngine.h"
#include "MidiInput.h"

namespace {
constexpr wchar_t WindowClass[] = L"SMK37ProWindowsClass";
constexpr int ID_MIDI_COMBO = 1001;
constexpr int ID_MIDI_CONNECT = 1002;
constexpr int ID_MIDI_REFRESH = 1003;
constexpr int ID_AUDIO_COMBO = 1004;
constexpr int ID_AUDIO_APPLY = 1005;
constexpr int ID_SF2_LOAD = 1006;
constexpr int ID_PRESET_COMBO = 1007;
constexpr int ID_STATUS = 1008;
constexpr int ID_AUDIO_STATUS = 1009;
constexpr int ID_SF2_STATUS = 1010;
constexpr int ID_MIDI_STATUS = 1011;
constexpr int ID_PAD_BASE = 1100;
constexpr int ID_TIMER_BASE = 2100;

constexpr COLORREF BgColor = RGB(13, 17, 24);
constexpr COLORREF CardColor = RGB(25, 32, 43);
constexpr COLORREF TextColor = RGB(236, 241, 248);
constexpr COLORREF MutedColor = RGB(157, 170, 188);
constexpr COLORREF AccentColor = RGB(178, 237, 45);

std::unique_ptr<AudioEngine> gAudio;
std::unique_ptr<MidiInput> gMidi;
HFONT gFont = nullptr;
HWND gMidiCombo = nullptr;
HWND gAudioCombo = nullptr;
HWND gPresetCombo = nullptr;
HWND gMidiStatus = nullptr;
HWND gAudioStatus = nullptr;
HWND gSf2Status = nullptr;
HWND gGeneralStatus = nullptr;
int gHeldVirtualNote = -1;

void setFont(HWND control) {
    if (control && gFont) SendMessageW(control, WM_SETFONT, reinterpret_cast<WPARAM>(gFont), TRUE);
}

HWND makeControl(HWND parent, const wchar_t* cls, const wchar_t* text,
                 DWORD style, int x, int y, int width, int height, int id) {
    HWND control = CreateWindowExW(0, cls, text, WS_CHILD | WS_VISIBLE | style,
        x, y, width, height, parent, reinterpret_cast<HMENU>(static_cast<INT_PTR>(id)),
        GetModuleHandleW(nullptr), nullptr);
    setFont(control);
    return control;
}

void drawCard(HDC dc, int x, int y, int width, int height) {
    RECT rect{x, y, x + width, y + height};
    HBRUSH brush = CreateSolidBrush(CardColor);
    HPEN pen = CreatePen(PS_SOLID, 1, RGB(43, 54, 70));
    HGDIOBJ oldBrush = SelectObject(dc, brush);
    HGDIOBJ oldPen = SelectObject(dc, pen);
    RoundRect(dc, rect.left, rect.top, rect.right, rect.bottom, 14, 14);
    SelectObject(dc, oldBrush);
    SelectObject(dc, oldPen);
    DeleteObject(brush);
    DeleteObject(pen);
}

void drawText(HDC dc, const wchar_t* value, int x, int y, COLORREF color) {
    SetBkMode(dc, TRANSPARENT);
    SetTextColor(dc, color);
    HGDIOBJ old = SelectObject(dc, gFont);
    RECT rect{x, y, 1030, y + 30};
    DrawTextW(dc, value, -1, &rect, DT_LEFT | DT_SINGLELINE | DT_VCENTER);
    SelectObject(dc, old);
}

int whiteNoteFromIndex(int index) {
    static constexpr int semitones[7] = {0, 2, 4, 5, 7, 9, 11};
    return 48 + (index / 7) * 12 + semitones[index % 7];
}

bool blackKeyAt(int x, int y, int& note) {
    const int x0 = 34;
    const int keyWidth = 45;
    const int blackWidth = 27;
    if (y < 608 || y > 676) return false;
    static constexpr int beforeWhite[5] = {0, 1, 3, 4, 5};
    static constexpr int semitones[5] = {1, 3, 6, 8, 10};
    for (int octave = 0; octave < 3; ++octave) {
        for (int k = 0; k < 5; ++k) {
            const int center = x0 + (octave * 7 + beforeWhite[k] + 1) * keyWidth;
            const int left = center - blackWidth / 2;
            if (x >= left && x <= left + blackWidth) {
                note = 48 + octave * 12 + semitones[k];
                return true;
            }
        }
    }
    return false;
}

bool whiteKeyAt(int x, int y, int& note) {
    if (y < 608 || y > 728) return false;
    const int index = (x - 34) / 45;
    if (index < 0 || index >= 21) return false;
    note = whiteNoteFromIndex(index);
    return true;
}

void drawKeyboard(HDC dc) {
    const int x0 = 34;
    const int y0 = 608;
    const int keyWidth = 45;
    const int keyHeight = 120;

    for (int i = 0; i < 21; ++i) {
        RECT key{x0 + i * keyWidth, y0, x0 + (i + 1) * keyWidth - 1, y0 + keyHeight};
        HBRUSH brush = CreateSolidBrush(RGB(240, 243, 247));
        FillRect(dc, &key, brush);
        DeleteObject(brush);
        FrameRect(dc, &key, reinterpret_cast<HBRUSH>(GetStockObject(GRAY_BRUSH)));
    }

    static constexpr int beforeWhite[5] = {0, 1, 3, 4, 5};
    for (int octave = 0; octave < 3; ++octave) {
        for (int k = 0; k < 5; ++k) {
            const int center = x0 + (octave * 7 + beforeWhite[k] + 1) * keyWidth;
            RECT key{center - 13, y0, center + 13, y0 + 68};
            HBRUSH brush = CreateSolidBrush(RGB(18, 22, 29));
            FillRect(dc, &key, brush);
            DeleteObject(brush);
            FrameRect(dc, &key, reinterpret_cast<HBRUSH>(GetStockObject(BLACK_BRUSH)));
        }
    }
}

void updateStatus() {
    if (!gAudio || !gMidi) return;
    SetWindowTextW(gAudioStatus, gAudio->status().c_str());

    const std::wstring midiText = gMidi->connected()
        ? L"MIDI conectado: " + gMidi->connectedName()
        : L"MIDI desconectado — selecione SMK-37 Pro e clique em Conectar.";
    SetWindowTextW(gMidiStatus, midiText.c_str());

    const std::wstring general = gMidi->connected()
        ? L"CONTROLADOR CONECTADO"
        : L"AGUARDANDO CONTROLADOR";
    SetWindowTextW(gGeneralStatus, general.c_str());
}

void populateMidi() {
    if (!gMidi || !gMidiCombo) return;
    gMidi->refresh();
    SendMessageW(gMidiCombo, CB_RESETCONTENT, 0, 0);
    int preferred = 0;
    const auto& devices = gMidi->devices();

    for (size_t i = 0; i < devices.size(); ++i) {
        const LRESULT pos = SendMessageW(gMidiCombo, CB_ADDSTRING, 0,
            reinterpret_cast<LPARAM>(devices[i].name.c_str()));
        SendMessageW(gMidiCombo, CB_SETITEMDATA, pos, static_cast<LPARAM>(i));

        std::wstring lower = devices[i].name;
        std::transform(lower.begin(), lower.end(), lower.begin(),
            [](wchar_t c) { return static_cast<wchar_t>(towlower(c)); });
        if (lower.find(L"smk-37") != std::wstring::npos) preferred = static_cast<int>(i);
    }
    if (!devices.empty()) SendMessageW(gMidiCombo, CB_SETCURSEL, preferred, 0);
}

void populateAudio() {
    if (!gAudio || !gAudioCombo) return;
    SendMessageW(gAudioCombo, CB_RESETCONTENT, 0, 0);
    const auto& outputs = gAudio->outputs();

    for (size_t i = 0; i < outputs.size(); ++i) {
        std::wstring label = outputs[i].name;
        if (outputs[i].isDefault) label += L"  (padrão do Windows)";
        const LRESULT pos = SendMessageW(gAudioCombo, CB_ADDSTRING, 0,
            reinterpret_cast<LPARAM>(label.c_str()));
        SendMessageW(gAudioCombo, CB_SETITEMDATA, pos, static_cast<LPARAM>(i));
    }
    if (!outputs.empty())
        SendMessageW(gAudioCombo, CB_SETCURSEL, static_cast<WPARAM>(gAudio->selectedOutput()), 0);
}

void populatePresets() {
    if (!gPresetCombo) return;
    SendMessageW(gPresetCombo, CB_RESETCONTENT, 0, 0);
    for (int i = 0; i < 128; ++i) {
        wchar_t label[64]{};
        swprintf_s(label, L"Preset %03d", i);
        SendMessageW(gPresetCombo, CB_ADDSTRING, 0, reinterpret_cast<LPARAM>(label));
    }
    SendMessageW(gPresetCombo, CB_SETCURSEL, 0, 0);
}

void loadSoundFont(HWND window) {
    wchar_t path[MAX_PATH]{};
    OPENFILENAMEW ofn{};
    ofn.lStructSize = sizeof(ofn);
    ofn.hwndOwner = window;
    ofn.lpstrFilter = L"SoundFont 2 (*.sf2)\0*.sf2\0Todos os arquivos (*.*)\0*.*\0";
    ofn.lpstrFile = path;
    ofn.nMaxFile = MAX_PATH;
    ofn.Flags = OFN_FILEMUSTEXIST | OFN_PATHMUSTEXIST | OFN_EXPLORER;
    ofn.lpstrTitle = L"Selecionar SoundFont SF2";

    if (!GetOpenFileNameW(&ofn)) return;

    std::wstring error;
    if (gAudio->loadSoundFont(path, error)) {
        const std::wstring fullPath(path);
        const size_t slash = fullPath.find_last_of(L"\\/");
        const std::wstring fileName = slash == std::wstring::npos ? fullPath : fullPath.substr(slash + 1);
        SetWindowTextW(gSf2Status, (L"SoundFont carregado: " + fileName).c_str());
        gAudio->programChange(0, 0);
    } else {
        MessageBoxW(window, error.c_str(), L"Falha ao carregar SoundFont", MB_ICONERROR | MB_OK);
    }
}

void createControls(HWND window) {
    makeControl(window, L"STATIC", L"SMK-37 PRO  |  WINDOWS STUDIO", SS_LEFT, 30, 20, 700, 34, 0);
    makeControl(window, L"STATIC", L"MIDI USB + áudio USB do teclado  •  Motor SF2 de baixa latência", SS_LEFT, 32, 56, 850, 24, 0);
    gGeneralStatus = makeControl(window, L"STATIC", L"INICIALIZANDO", SS_LEFT, 32, 86, 600, 24, ID_STATUS);

    gMidiCombo = makeControl(window, L"COMBOBOX", L"", CBS_DROPDOWNLIST | WS_VSCROLL, 34, 154, 420, 260, ID_MIDI_COMBO);
    makeControl(window, L"BUTTON", L"Conectar MIDI", BS_PUSHBUTTON, 466, 152, 142, 32, ID_MIDI_CONNECT);
    makeControl(window, L"BUTTON", L"Atualizar", BS_PUSHBUTTON, 616, 152, 110, 32, ID_MIDI_REFRESH);
    gMidiStatus = makeControl(window, L"STATIC", L"MIDI: aguardando...", SS_LEFT, 35, 190, 940, 22, ID_MIDI_STATUS);

    gAudioCombo = makeControl(window, L"COMBOBOX", L"", CBS_DROPDOWNLIST | WS_VSCROLL, 34, 238, 420, 260, ID_AUDIO_COMBO);
    makeControl(window, L"BUTTON", L"Aplicar saída", BS_PUSHBUTTON, 466, 236, 142, 32, ID_AUDIO_APPLY);
    gAudioStatus = makeControl(window, L"STATIC", L"Áudio: inicializando...", SS_LEFT, 35, 274, 970, 22, ID_AUDIO_STATUS);

    makeControl(window, L"BUTTON", L"Carregar SoundFont (.SF2)", BS_PUSHBUTTON, 34, 338, 205, 34, ID_SF2_LOAD);
    gSf2Status = makeControl(window, L"STATIC", L"Sem SF2 carregado — som de teste interno ativo.", SS_LEFT, 252, 344, 750, 22, ID_SF2_STATUS);
    gPresetCombo = makeControl(window, L"COMBOBOX", L"", CBS_DROPDOWNLIST | WS_VSCROLL, 34, 385, 205, 260, ID_PRESET_COMBO);

    for (int i = 0; i < 16; ++i) {
        wchar_t label[24]{};
        swprintf_s(label, L"PAD %02d", i + 1);
        const int row = i / 8;
        const int col = i % 8;
        makeControl(window, L"BUTTON", label, BS_PUSHBUTTON | BS_OWNERDRAW,
            270 + col * 91, 382 + row * 42, 82, 34, ID_PAD_BASE + i);
    }
}

void drawOwnerButton(const DRAWITEMSTRUCT* item) {
    HDC dc = item->hDC;
    RECT rect = item->rcItem;
    const bool down = (item->itemState & ODS_SELECTED) != 0;
    HBRUSH brush = CreateSolidBrush(down ? RGB(69, 94, 35) : RGB(42, 55, 70));
    HPEN pen = CreatePen(PS_SOLID, 1, RGB(91, 115, 137));
    HGDIOBJ oldBrush = SelectObject(dc, brush);
    HGDIOBJ oldPen = SelectObject(dc, pen);

    RoundRect(dc, rect.left, rect.top, rect.right, rect.bottom, 8, 8);
    SetBkMode(dc, TRANSPARENT);
    SetTextColor(dc, TextColor);
    wchar_t text[32]{};
    GetWindowTextW(item->hwndItem, text, 32);
    DrawTextW(dc, text, -1, &rect, DT_CENTER | DT_VCENTER | DT_SINGLELINE);

    SelectObject(dc, oldBrush);
    SelectObject(dc, oldPen);
    DeleteObject(brush);
    DeleteObject(pen);
}

LRESULT CALLBACK windowProc(HWND window, UINT message, WPARAM wParam, LPARAM lParam) {
    switch (message) {
    case WM_CREATE: {
        gFont = CreateFontW(18, 0, 0, 0, FW_NORMAL, FALSE, FALSE, FALSE,
            DEFAULT_CHARSET, OUT_DEFAULT_PRECIS, CLIP_DEFAULT_PRECIS, CLEARTYPE_QUALITY,
            DEFAULT_PITCH | FF_DONTCARE, L"Segoe UI");

        createControls(window);
        gAudio = std::make_unique<AudioEngine>();
        gMidi = std::make_unique<MidiInput>(*gAudio);

        gAudio->initialize();
        populateAudio();
        populateMidi();
        populatePresets();

        const auto& devices = gMidi->devices();
        for (size_t i = 0; i < devices.size(); ++i) {
            std::wstring lower = devices[i].name;
            std::transform(lower.begin(), lower.end(), lower.begin(),
                [](wchar_t c) { return static_cast<wchar_t>(towlower(c)); });
            if (lower.find(L"smk-37") != std::wstring::npos) {
                std::wstring error;
                gMidi->connect(i, error);
                break;
            }
        }
        updateStatus();
        return 0;
    }
    case WM_COMMAND: {
        const int id = LOWORD(wParam);
        if (id == ID_MIDI_CONNECT && HIWORD(wParam) == BN_CLICKED) {
            const LRESULT selected = SendMessageW(gMidiCombo, CB_GETCURSEL, 0, 0);
            if (selected != CB_ERR) {
                const size_t index = static_cast<size_t>(SendMessageW(gMidiCombo, CB_GETITEMDATA, selected, 0));
                std::wstring error;
                if (!gMidi->connect(index, error))
                    MessageBoxW(window, error.c_str(), L"Conexão MIDI", MB_ICONWARNING | MB_OK);
            }
            updateStatus();
        } else if (id == ID_MIDI_REFRESH && HIWORD(wParam) == BN_CLICKED) {
            populateMidi();
            updateStatus();
        } else if (id == ID_AUDIO_APPLY && HIWORD(wParam) == BN_CLICKED) {
            const LRESULT selected = SendMessageW(gAudioCombo, CB_GETCURSEL, 0, 0);
            if (selected != CB_ERR) {
                const size_t index = static_cast<size_t>(SendMessageW(gAudioCombo, CB_GETITEMDATA, selected, 0));
                if (!gAudio->selectOutput(index))
                    MessageBoxW(window, gAudio->status().c_str(), L"Saída de áudio", MB_ICONWARNING | MB_OK);
            }
            updateStatus();
        } else if (id == ID_SF2_LOAD && HIWORD(wParam) == BN_CLICKED) {
            loadSoundFont(window);
        } else if (id == ID_PRESET_COMBO && HIWORD(wParam) == CBN_SELCHANGE) {
            const LRESULT selected = SendMessageW(gPresetCombo, CB_GETCURSEL, 0, 0);
            if (selected != CB_ERR) gAudio->programChange(static_cast<int>(selected), 0);
        } else if (id >= ID_PAD_BASE && id < ID_PAD_BASE + 16 && HIWORD(wParam) == BN_CLICKED) {
            const int note = 36 + (id - ID_PAD_BASE);
            gAudio->noteOn(note, 115, 9);
            SetTimer(window, ID_TIMER_BASE + note, 180, nullptr);
        }
        return 0;
    }
    case WM_TIMER: {
        const UINT_PTR timer = static_cast<UINT_PTR>(wParam);
        if (timer >= ID_TIMER_BASE + 36 && timer <= ID_TIMER_BASE + 51) {
            const int note = static_cast<int>(timer - ID_TIMER_BASE);
            KillTimer(window, timer);
            gAudio->noteOff(note, 9);
        }
        return 0;
    }
    case WM_LBUTTONDOWN: {
        const int x = GET_X_LPARAM(lParam);
        const int y = GET_Y_LPARAM(lParam);
        int note = -1;
        if (blackKeyAt(x, y, note) || whiteKeyAt(x, y, note)) {
            gHeldVirtualNote = note;
            gAudio->noteOn(note, 100, 0);
            SetCapture(window);
        }
        return 0;
    }
    case WM_LBUTTONUP:
        if (gHeldVirtualNote >= 0) {
            gAudio->noteOff(gHeldVirtualNote, 0);
            gHeldVirtualNote = -1;
            ReleaseCapture();
        }
        return 0;
    case WM_DRAWITEM:
        if (wParam >= ID_PAD_BASE && wParam < ID_PAD_BASE + 16) {
            drawOwnerButton(reinterpret_cast<const DRAWITEMSTRUCT*>(lParam));
            return TRUE;
        }
        break;
    case WM_CTLCOLORSTATIC: {
        HDC dc = reinterpret_cast<HDC>(wParam);
        SetTextColor(dc, TextColor);
        SetBkColor(dc, CardColor);
        static HBRUSH brush = CreateSolidBrush(CardColor);
        return reinterpret_cast<LRESULT>(brush);
    }
    case WM_ERASEBKGND: {
        RECT rect{};
        GetClientRect(window, &rect);
        HBRUSH brush = CreateSolidBrush(BgColor);
        FillRect(reinterpret_cast<HDC>(wParam), &rect, brush);
        DeleteObject(brush);
        return 1;
    }
    case WM_PAINT: {
        PAINTSTRUCT ps{};
        HDC dc = BeginPaint(window, &ps);
        drawCard(dc, 22, 112, 1034, 190);
        drawCard(dc, 22, 315, 1034, 166);
        drawCard(dc, 22, 555, 1034, 190);
        drawText(dc, L"CONEXÃO USB", 36, 120, AccentColor);
        drawText(dc, L"ENTRADA MIDI", 36, 140, MutedColor);
        drawText(dc, L"SAÍDA DE ÁUDIO USB", 36, 220, MutedColor);
        drawText(dc, L"SOUNDFONT E TIMBRES", 36, 325, AccentColor);
        drawText(dc, L"16 DRUM PADS", 270, 365, AccentColor);
        drawText(dc, L"TECLADO VIRTUAL — TESTE DE NOTAS", 36, 565, AccentColor);
        drawKeyboard(dc);
        EndPaint(window, &ps);
        return 0;
    }
    case WM_DESTROY:
        if (gMidi) gMidi->disconnect();
        if (gAudio) gAudio->shutdown();
        if (gFont) DeleteObject(gFont);
        PostQuitMessage(0);
        return 0;
    }
    return DefWindowProcW(window, message, wParam, lParam);
}
}

int APIENTRY wWinMain(HINSTANCE instance, HINSTANCE, PWSTR, int showCommand) {
    INITCOMMONCONTROLSEX common{sizeof(common), ICC_STANDARD_CLASSES};
    InitCommonControlsEx(&common);

    WNDCLASSEXW wc{};
    wc.cbSize = sizeof(wc);
    wc.lpfnWndProc = windowProc;
    wc.hInstance = instance;
    wc.hCursor = LoadCursorW(nullptr, IDC_ARROW);
    wc.hbrBackground = CreateSolidBrush(BgColor);
    wc.lpszClassName = WindowClass;
    wc.hIcon = LoadIconW(nullptr, IDI_APPLICATION);
    RegisterClassExW(&wc);

    HWND window = CreateWindowExW(0, WindowClass, L"SMK-37 PRO Studio — Windows",
        WS_OVERLAPPEDWINDOW, CW_USEDEFAULT, CW_USEDEFAULT, 1100, 820,
        nullptr, nullptr, instance, nullptr);
    if (!window) return 1;

    ShowWindow(window, showCommand);
    UpdateWindow(window);

    MSG msg{};
    while (GetMessageW(&msg, nullptr, 0, 0) > 0) {
        TranslateMessage(&msg);
        DispatchMessageW(&msg);
    }
    return static_cast<int>(msg.wParam);
}
