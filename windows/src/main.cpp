#include <windows.h>
#include <windowsx.h>
#include <commctrl.h>
#include <commdlg.h>
#include <mmsystem.h>
#include <gdiplus.h>

#include <algorithm>
#include <cwchar>
#include <cwctype>
#include <memory>
#include <string>

#include "AudioEngine.h"
#include "MidiInput.h"

#pragma comment(lib, "comctl32.lib")
#pragma comment(lib, "gdiplus.lib")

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
constexpr int ID_DIAGNOSTICS = 1012;
constexpr int ID_PAD_BASE = 1100;
constexpr int ID_TEST_TONE = 1200;
constexpr UINT_PTR ID_STATUS_TIMER = 7001;

constexpr COLORREF BgColor = RGB(10, 13, 19);
constexpr COLORREF CardColor = RGB(23, 29, 39);
constexpr COLORREF TextColor = RGB(239, 243, 248);
constexpr COLORREF MutedColor = RGB(162, 175, 191);
constexpr COLORREF AccentColor = RGB(183, 239, 0);

std::unique_ptr<AudioEngine> gAudio;
std::unique_ptr<MidiInput> gMidi;
HFONT gFont = nullptr;
HFONT gTitleFont = nullptr;
HWND gMidiCombo = nullptr;
HWND gAudioCombo = nullptr;
HWND gPresetCombo = nullptr;
HWND gMidiStatus = nullptr;
HWND gAudioStatus = nullptr;
HWND gSf2Status = nullptr;
HWND gGeneralStatus = nullptr;
HWND gDiagnostics = nullptr;
ULONG_PTR gGdiPlusToken = 0;
std::unique_ptr<Gdiplus::Image> gBanner;
int gHeldVirtualNote = -1;

std::wstring executableDirectory() {
    wchar_t path[MAX_PATH]{};
    const DWORD count = GetModuleFileNameW(nullptr, path, MAX_PATH);
    if (count == 0 || count >= MAX_PATH) return L".";
    std::wstring value(path, count);
    const size_t slash = value.find_last_of(L"\\/");
    if (slash == std::wstring::npos) return L".";
    return value.substr(0, slash);
}

void loadBanner() {
    const std::wstring imagePath = executableDirectory() + L"\\assets\\smk37-studio.jpg";
    auto image = std::make_unique<Gdiplus::Image>(imagePath.c_str(), FALSE);
    if (image && image->GetLastStatus() == Gdiplus::Ok)
        gBanner = std::move(image);
}

void setFont(HWND control, HFONT font = nullptr) {
    if (control) SendMessageW(control, WM_SETFONT,
        reinterpret_cast<WPARAM>(font ? font : gFont), TRUE);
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
    HPEN pen = CreatePen(PS_SOLID, 1, RGB(42, 52, 67));
    HGDIOBJ oldBrush = SelectObject(dc, brush);
    HGDIOBJ oldPen = SelectObject(dc, pen);
    RoundRect(dc, rect.left, rect.top, rect.right, rect.bottom, 16, 16);
    SelectObject(dc, oldBrush);
    SelectObject(dc, oldPen);
    DeleteObject(brush);
    DeleteObject(pen);
}

void drawText(HDC dc, const wchar_t* value, int x, int y, COLORREF color,
              HFONT font = nullptr) {
    SetBkMode(dc, TRANSPARENT);
    SetTextColor(dc, color);
    HGDIOBJ old = SelectObject(dc, font ? font : gFont);
    RECT rect{x, y, 1250, y + 34};
    DrawTextW(dc, value, -1, &rect, DT_LEFT | DT_SINGLELINE | DT_VCENTER);
    SelectObject(dc, old);
}

bool looksLikeSmk(const std::wstring& name) {
    std::wstring lower = name;
    std::transform(lower.begin(), lower.end(), lower.begin(),
        [](wchar_t c) { return static_cast<wchar_t>(towlower(c)); });
    return lower.find(L"smk") != std::wstring::npos ||
           lower.find(L"m-vave") != std::wstring::npos ||
           lower.find(L"mvave") != std::wstring::npos;
}

int whiteNoteFromIndex(int index) {
    static constexpr int semitones[7] = {0, 2, 4, 5, 7, 9, 11};
    return 48 + (index / 7) * 12 + semitones[index % 7];
}

bool blackKeyAt(int x, int y, int& note) {
    constexpr int x0 = 42;
    constexpr int keyWidth = 55;
    constexpr int blackWidth = 30;
    if (y < 760 || y > 826) return false;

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
    if (y < 760 || y > 875) return false;
    const int index = (x - 42) / 55;
    if (index < 0 || index >= 21) return false;
    note = whiteNoteFromIndex(index);
    return true;
}

void drawKeyboard(HDC dc) {
    constexpr int x0 = 42;
    constexpr int y0 = 760;
    constexpr int keyWidth = 55;
    constexpr int keyHeight = 115;

    for (int i = 0; i < 21; ++i) {
        RECT key{x0 + i * keyWidth, y0, x0 + (i + 1) * keyWidth - 1, y0 + keyHeight};
        HBRUSH brush = CreateSolidBrush(RGB(241, 244, 248));
        FillRect(dc, &key, brush);
        DeleteObject(brush);
        FrameRect(dc, &key, reinterpret_cast<HBRUSH>(GetStockObject(GRAY_BRUSH)));
    }

    static constexpr int beforeWhite[5] = {0, 1, 3, 4, 5};
    for (int octave = 0; octave < 3; ++octave) {
        for (int k = 0; k < 5; ++k) {
            const int center = x0 + (octave * 7 + beforeWhite[k] + 1) * keyWidth;
            RECT key{center - 15, y0, center + 15, y0 + 66};
            HBRUSH brush = CreateSolidBrush(RGB(10, 13, 19));
            FillRect(dc, &key, brush);
            DeleteObject(brush);
            FrameRect(dc, &key, reinterpret_cast<HBRUSH>(GetStockObject(BLACK_BRUSH)));
        }
    }
}

void updateStatus() {
    if (!gAudio || !gMidi) return;

    const std::wstring audioStatus = gAudio->status();
    SetWindowTextW(gAudioStatus, audioStatus.c_str());

    const std::wstring midiText = gMidi->connected()
        ? L"Conectado: " + gMidi->connectedName()
        : L"Desconectado — selecione a entrada do SMK-37 e clique em Conectar.";
    SetWindowTextW(gMidiStatus, midiText.c_str());

    const std::wstring general = gMidi->connected()
        ? L"CONTROLADOR CONECTADO"
        : L"AGUARDANDO CONTROLADOR";
    SetWindowTextW(gGeneralStatus, general.c_str());

    const std::wstring diag = gAudio->diagnostics();
    SetWindowTextW(gDiagnostics, diag.c_str());
}

void connectBestMidiDevice() {
    if (!gMidi) return;
    const auto& devices = gMidi->devices();
    for (size_t i = 0; i < devices.size(); ++i) {
        if (looksLikeSmk(devices[i].name)) {
            std::wstring error;
            if (gMidi->connect(i, error)) {
                if (gMidiCombo) SendMessageW(gMidiCombo, CB_SETCURSEL, static_cast<WPARAM>(i), 0);
                return;
            }
        }
    }
}

void populateMidi(bool autoConnect = false) {
    if (!gMidi || !gMidiCombo) return;
    gMidi->refresh();
    SendMessageW(gMidiCombo, CB_RESETCONTENT, 0, 0);

    int preferred = 0;
    const auto& devices = gMidi->devices();
    for (size_t i = 0; i < devices.size(); ++i) {
        const LRESULT pos = SendMessageW(gMidiCombo, CB_ADDSTRING, 0,
            reinterpret_cast<LPARAM>(devices[i].name.c_str()));
        SendMessageW(gMidiCombo, CB_SETITEMDATA, pos, static_cast<LPARAM>(i));
        if (looksLikeSmk(devices[i].name)) preferred = static_cast<int>(i);
    }

    if (!devices.empty()) SendMessageW(gMidiCombo, CB_SETCURSEL, preferred, 0);
    if (autoConnect) connectBestMidiDevice();
}

void populateAudio() {
    if (!gAudio || !gAudioCombo) return;
    SendMessageW(gAudioCombo, CB_RESETCONTENT, 0, 0);
    const auto& outputs = gAudio->outputs();

    int preferred = 0;
    for (size_t i = 0; i < outputs.size(); ++i) {
        std::wstring label = outputs[i].name;
        if (outputs[i].isDefault) label += L"  (padrão do Windows)";
        const LRESULT pos = SendMessageW(gAudioCombo, CB_ADDSTRING, 0,
            reinterpret_cast<LPARAM>(label.c_str()));
        SendMessageW(gAudioCombo, CB_SETITEMDATA, pos, static_cast<LPARAM>(i));
        if (looksLikeSmk(outputs[i].name)) preferred = static_cast<int>(i);
        else if (outputs[i].isDefault && preferred == 0) preferred = static_cast<int>(i);
    }

    if (!outputs.empty())
        SendMessageW(gAudioCombo, CB_SETCURSEL, static_cast<WPARAM>(preferred), 0);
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
    gGeneralStatus = makeControl(window, L"STATIC", L"AGUARDANDO CONTROLADOR",
        SS_LEFT, 46, 218, 620, 24, ID_STATUS);

    gMidiCombo = makeControl(window, L"COMBOBOX", L"",
        CBS_DROPDOWNLIST | WS_VSCROLL, 44, 286, 335, 260, ID_MIDI_COMBO);
    makeControl(window, L"BUTTON", L"Conectar", BS_PUSHBUTTON, 392, 284, 124, 34, ID_MIDI_CONNECT);
    makeControl(window, L"BUTTON", L"Atualizar", BS_PUSHBUTTON, 526, 284, 102, 34, ID_MIDI_REFRESH);
    gMidiStatus = makeControl(window, L"STATIC", L"MIDI: aguardando...",
        SS_LEFT, 44, 327, 570, 38, ID_MIDI_STATUS);

    gAudioCombo = makeControl(window, L"COMBOBOX", L"",
        CBS_DROPDOWNLIST | WS_VSCROLL, 664, 286, 330, 260, ID_AUDIO_COMBO);
    makeControl(window, L"BUTTON", L"Aplicar saída", BS_PUSHBUTTON, 1008, 284, 118, 34, ID_AUDIO_APPLY);
    makeControl(window, L"BUTTON", L"Testar áudio", BS_PUSHBUTTON, 1138, 284, 112, 34, ID_TEST_TONE);
    gAudioStatus = makeControl(window, L"STATIC", L"Áudio: inicializando...",
        SS_LEFT, 664, 327, 570, 38, ID_AUDIO_STATUS);

    makeControl(window, L"BUTTON", L"Carregar SoundFont (.SF2)", BS_PUSHBUTTON,
        44, 414, 214, 36, ID_SF2_LOAD);
    gPresetCombo = makeControl(window, L"COMBOBOX", L"",
        CBS_DROPDOWNLIST | WS_VSCROLL, 276, 414, 205, 260, ID_PRESET_COMBO);
    gSf2Status = makeControl(window, L"STATIC",
        L"Sem SF2: som de teste interno ativo para verificar o áudio.",
        SS_LEFT, 503, 418, 730, 28, ID_SF2_STATUS);

    gDiagnostics = makeControl(window, L"STATIC", L"MIDI: 0 eventos / 0 notas  |  Áudio: aguardando...",
        SS_LEFT, 44, 474, 1190, 28, ID_DIAGNOSTICS);

    for (int i = 0; i < 16; ++i) {
        wchar_t label[24]{};
        swprintf_s(label, L"PAD %02d", i + 1);
        const int row = i / 8;
        const int col = i % 8;
        makeControl(window, L"BUTTON", label, BS_PUSHBUTTON | BS_OWNERDRAW,
            44 + col * 148, 550 + row * 45, 132, 36, ID_PAD_BASE + i);
    }
}

void drawOwnerButton(const DRAWITEMSTRUCT* item) {
    HDC dc = item->hDC;
    RECT rect = item->rcItem;
    const bool down = (item->itemState & ODS_SELECTED) != 0;
    HBRUSH brush = CreateSolidBrush(down ? RGB(91, 121, 28) : RGB(38, 49, 63));
    HPEN pen = CreatePen(PS_SOLID, 1, down ? AccentColor : RGB(74, 88, 107));
    HGDIOBJ oldBrush = SelectObject(dc, brush);
    HGDIOBJ oldPen = SelectObject(dc, pen);

    RoundRect(dc, rect.left, rect.top, rect.right, rect.bottom, 9, 9);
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
        gFont = CreateFontW(17, 0, 0, 0, FW_NORMAL, FALSE, FALSE, FALSE,
            DEFAULT_CHARSET, OUT_DEFAULT_PRECIS, CLIP_DEFAULT_PRECIS, CLEARTYPE_QUALITY,
            DEFAULT_PITCH | FF_DONTCARE, L"Segoe UI");
        gTitleFont = CreateFontW(30, 0, 0, 0, FW_SEMIBOLD, FALSE, FALSE, FALSE,
            DEFAULT_CHARSET, OUT_DEFAULT_PRECIS, CLIP_DEFAULT_PRECIS, CLEARTYPE_QUALITY,
            DEFAULT_PITCH | FF_DONTCARE, L"Segoe UI");

        loadBanner();
        createControls(window);

        gAudio = std::make_unique<AudioEngine>();
        gMidi = std::make_unique<MidiInput>(*gAudio);
        gAudio->initialize();
        populateAudio();
        populateMidi(true);
        populatePresets();

        if (!gAudio->smkOutputDetected()) {
            const std::wstring note = L"SMK-37 ainda não aparece como saída de áudio. Confira o driver/cabo.";
            SetWindowTextW(gAudioStatus, note.c_str());
        }

        SetTimer(window, ID_STATUS_TIMER, 250, nullptr);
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
            populateMidi(true);
            updateStatus();
        } else if (id == ID_AUDIO_APPLY && HIWORD(wParam) == BN_CLICKED) {
            const LRESULT selected = SendMessageW(gAudioCombo, CB_GETCURSEL, 0, 0);
            if (selected != CB_ERR) {
                const size_t index = static_cast<size_t>(SendMessageW(gAudioCombo, CB_GETITEMDATA, selected, 0));
                if (!gAudio->selectOutput(index))
                    MessageBoxW(window, gAudio->status().c_str(), L"Saída de áudio", MB_ICONWARNING | MB_OK);
            }
            updateStatus();
        } else if (id == ID_TEST_TONE && HIWORD(wParam) == BN_CLICKED) {
            gAudio->triggerTestTone();
            updateStatus();
        } else if (id == ID_SF2_LOAD && HIWORD(wParam) == BN_CLICKED) {
            loadSoundFont(window);
        } else if (id == ID_PRESET_COMBO && HIWORD(wParam) == CBN_SELCHANGE) {
            const LRESULT selected = SendMessageW(gPresetCombo, CB_GETCURSEL, 0, 0);
            if (selected != CB_ERR) gAudio->programChange(static_cast<int>(selected), 0);
        } else if (id >= ID_PAD_BASE && id < ID_PAD_BASE + 16 && HIWORD(wParam) == BN_CLICKED) {
            const int note = 36 + (id - ID_PAD_BASE);
            gAudio->noteOn(note, 115, 9);
            SetTimer(window, static_cast<UINT_PTR>(3000 + note), 180, nullptr);
        }
        return 0;
    }
    case WM_TIMER: {
        const UINT_PTR timer = static_cast<UINT_PTR>(wParam);
        if (timer == ID_STATUS_TIMER) {
            updateStatus();
        } else if (timer >= 3000 + 36 && timer <= 3000 + 51) {
            const int note = static_cast<int>(timer - 3000);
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
        SetBkMode(dc, TRANSPARENT);
        return reinterpret_cast<LRESULT>(GetStockObject(NULL_BRUSH));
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
        drawCard(dc, 22, 228, 618, 145);
        drawCard(dc, 650, 228, 604, 145);
        drawCard(dc, 22, 387, 1232, 105);
        drawCard(dc, 22, 510, 1232, 126);
        drawCard(dc, 22, 650, 1232, 255);

        if (gBanner) {
            Gdiplus::Graphics graphics(dc);
            graphics.SetInterpolationMode(Gdiplus::InterpolationModeHighQualityBicubic);
            graphics.DrawImage(gBanner.get(), 22, 18, 1232, 192);
            Gdiplus::SolidBrush shade(Gdiplus::Color(158, 4, 7, 11));
            graphics.FillRectangle(&shade, 22, 18, 1232, 192);
        } else {
            drawCard(dc, 22, 18, 1232, 192);
        }

        drawText(dc, L"SMK-37 PRO STUDIO", 48, 48, AccentColor, gTitleFont);
        drawText(dc, L"Seu teclado. Seus timbres. Seu palco.", 50, 91, TextColor);
        drawText(dc, L"CONTROLADOR MIDI + MÓDULO DE SOM PARA WINDOWS", 50, 132, MutedColor);
        drawText(dc, L"STATUS DO SISTEMA", 46, 235, AccentColor);
        drawText(dc, L"ENTRADA MIDI", 44, 252, MutedColor);
        drawText(dc, L"SAÍDA DE ÁUDIO USB", 664, 252, MutedColor);
        drawText(dc, L"SOUNDFONT E TIMBRES", 44, 391, AccentColor);
        drawText(dc, L"16 DRUM PADS", 44, 516, AccentColor);
        drawText(dc, L"TECLADO VIRTUAL — CLIQUE E SEGURE PARA TOCAR", 44, 656, AccentColor);
        drawKeyboard(dc);
        EndPaint(window, &ps);
        return 0;
    }
    case WM_DESTROY:
        KillTimer(window, ID_STATUS_TIMER);
        if (gMidi) gMidi->disconnect();
        if (gAudio) gAudio->shutdown();
        gBanner.reset();
        if (gFont) DeleteObject(gFont);
        if (gTitleFont) DeleteObject(gTitleFont);
        PostQuitMessage(0);
        return 0;
    }
    return DefWindowProcW(window, message, wParam, lParam);
}
}

int APIENTRY wWinMain(HINSTANCE instance, HINSTANCE, PWSTR, int showCommand) {
    Gdiplus::GdiplusStartupInput gdiplusStartupInput;
    if (Gdiplus::GdiplusStartup(&gGdiPlusToken, &gdiplusStartupInput, nullptr) != Gdiplus::Ok)
        gGdiPlusToken = 0;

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
        WS_OVERLAPPEDWINDOW, CW_USEDEFAULT, CW_USEDEFAULT, 1320, 980,
        nullptr, nullptr, instance, nullptr);
    if (!window) {
        if (gGdiPlusToken) Gdiplus::GdiplusShutdown(gGdiPlusToken);
        return 1;
    }

    ShowWindow(window, showCommand);
    UpdateWindow(window);

    MSG msg{};
    while (GetMessageW(&msg, nullptr, 0, 0) > 0) {
        TranslateMessage(&msg);
        DispatchMessageW(&msg);
    }

    if (gGdiPlusToken) Gdiplus::GdiplusShutdown(gGdiPlusToken);
    return static_cast<int>(msg.wParam);
}
