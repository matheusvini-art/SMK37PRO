# SMK37 Companion

Open-source Android companion app (**Kotlin + Jetpack Compose + C++/NDK + Google Oboe + TinySoundFont**) for the **M-VAVE SMK-37 Pro** MIDI controller keyboard.

---

## Português

### Visão Geral
O **SMK37 Companion** transforma seu celular ou tablet Android em um módulo de som de **ultrabaixa latência** e controlador de iluminação RGB para o **M-VAVE SMK-37 Pro**:
- **Sintetizador SF2 em C++ (NDK):** Integra **Google Oboe** e **TinySoundFont (`tsf.h`)** para reproduzir arquivos `.sf2` locais com seleção de presets, ajuste de oitava (`-3` a `+3`) e visualização de teclas em tempo real.
- **16 Drum Pads (Grid 4x4):** Carregue arquivos `.wav` (PCM 8/16/24-bit e Float 32-bit, mono ou estéreo, com reamostragem automática) no Canal MIDI 10, com volume individual e feedback visual.
- **Controle RGB dos Pads:** 40 animações físicas em quatro grupos (*Movimento*, *Padrões*, *Atmosfera* e *Ritmo*), além de modos *Estático* e *Reativo ao Toque*. Os efeitos incluem perseguições, órbitas, tabuleiro, flashes, brilhos, cometa, cachoeira, chamas e sincronia BPM. O protocolo fica isolado em `Smk37RgbProtocol.kt`; as escritas USB são espaçadas para respeitar o firmware do SMK-37 Pro v15.
- **Persistência com DataStore:** Salva presets completos (`.sf2`, `.wav` dos 16 pads, volumes, oitava, BPM e configurações RGB).

### Como compilar no GitHub Actions
1. Extraia o arquivo `.zip` e envie todos os arquivos para o seu repositório no GitHub.
2. Faça o `push` ou `commit` na branch principal (`main` ou `master`).
3. Acesse a aba **Actions**, aguarde o workflow **Build SMK37 Companion APK** concluir e baixe **`app-debug.apk`** em **Artifacts**.

### Bancos WAV Worship e Estações
- Selecione **Worship** para abrir o banco de 16 slots preparado para os WAVs de Drum Pads usados em performances worship (incluindo o pack Morada).
- Selecione **Estações · Dunamis** para abrir os slots de bateria, percussão, baixo, piano, pad, arpejador, lead synth e camadas de guitarra.
- Na área **PAD MATRIX**, toque em **IMPORTAR PACK WAV** e selecione vários arquivos `.wav` de uma vez. O app tenta organizar os arquivos pelo nome; no banco Estações, click, guia e vocais são ignorados.
- Os arquivos importados são associados somente ao banco selecionado e permanecem salvos no preset. Os controles de volume dos 16 pads continuam independentes.
- Os packs comerciais não são distribuídos dentro do APK. Importe somente WAVs que você tenha obtido legitimamente e possa usar.

### Contribuindo com o Protocolo RGB
Edite `app/src/main/java/com/smk37/companion/midi/Smk37RgbProtocol.kt` para refinar ou adicionar bytes SysEx/MIDI específicos do firmware do M-VAVE SMK-37 Pro e envie um *Pull Request*.

---

## English

### Overview
**SMK37 Companion** turns an Android phone or tablet into an **ultra-low-latency** sound module and RGB pad lighting controller for the **M-VAVE SMK-37 Pro**:
- **C++ NDK Audio Engine:** Uses **Google Oboe** and **TinySoundFont (`tsf.h`)** to play local `.sf2` SoundFonts with preset selection, octave shifting (`-3` to `+3`), and live key feedback.
- **16 Drum Pads (4x4 Grid):** Assign local `.wav` samples (8/16/24-bit PCM and 32-bit Float, mono/stereo with automatic resampling) on MIDI Channel 10 with per-pad volume and visual flash feedback.
- **Pad RGB Control:** Includes 40 physical animations across *Movement*, *Patterns*, *Atmosphere*, and *Rhythm*, plus *Static* and *Touch Reactive*. Effects include chases, orbits, checkerboard, strobes, sparkles, comet, waterfall, fire, and BPM-synced patterns. USB writes are paced for SMK-37 Pro v15 firmware safety.
- **DataStore Persistence:** Saves full presets including `.sf2` URI, all 16 `.wav` pad mappings, volumes, octave, BPM, and RGB settings.

### Building via GitHub Actions
1. Extract the `.zip` archive and upload all files to your GitHub repository.
2. Push or commit to `main` or `master`.
3. Open the **Actions** tab, wait for **Build SMK37 Companion APK** to finish, and download **`app-debug.apk`** from **Artifacts**.

### Contributing RGB Protocol Updates
Update `app/src/main/java/com/smk37/companion/midi/Smk37RgbProtocol.kt` with verified SMK-37 Pro firmware SysEx/MIDI bytes and open a Pull Request.


## SMK37 Companion 1.3.0 — landscape stage, pads and RGB

- Main stage and Studio Recorder are locked to landscape orientation.
- Pad matrix now follows the physical 2×8 SMK-37 pad layout.
- Drum input defaults to MIDI channel 10 with the captured two-row SMK-37 note order (base note 36); channel and base note can be changed in the Stage pad panel and are stored on the device.
- Pads with a loaded WAV play that sample; pads without a WAV fall back to the SoundFont percussion bank instead of being silent.
- MIDI input/output device handles are retained for the duration of the connection and closed cleanly on disconnect.
- RGB color messages use the community reverse-engineered SMK-37 Pro stock v15 USB SysEx field-write format, serialized at about 100 ms per component. This is not an official M-VAVE protocol; Elite, BLE, changed presets and firmware v16+ are not verified. Dynamic Wave/Rainbow/BPM modes remain app previews; no undocumented effect-mode SysEx is sent. Physical RGB values are runtime edits and can revert on keyboard power-off.


### Mixer de quatro faders (v1.9.2)
- Fader 1: piano acústico (GM Acoustic Grand Piano).
- Fader 2: sintetizador ambiente (GM Warm Pad).
- Fader 3: piano elétrico (GM Electric Piano 1).
- Fader 4: baixo fingered (GM Fingered Bass).
- As quatro camadas tocam juntas e mantêm volumes independentes no motor de áudio.
- Use **APRENDER** no app e mova o fader físico correspondente para associar seu MIDI CC; os vínculos são salvos no dispositivo.
