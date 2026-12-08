# SMK37 Companion

Open-source Android companion app (**Kotlin + Jetpack Compose + C++/NDK + Google Oboe + TinySoundFont**) for the **M-VAVE SMK-37 Pro** MIDI controller keyboard.

---

## Português

### Visão Geral
O **SMK37 Companion** transforma seu celular ou tablet Android em um módulo de som de **ultrabaixa latência** e controlador de iluminação RGB para o **M-VAVE SMK-37 Pro**:
- **Sintetizador SF2 em C++ (NDK):** Integra **Google Oboe** e **TinySoundFont (`tsf.h`)** para reproduzir arquivos `.sf2` locais com seleção de presets, ajuste de oitava (`-3` a `+3`) e visualização de teclas em tempo real.
- **16 Drum Pads (Grid 4x4):** Carregue arquivos `.wav` (PCM 8/16/24-bit e Float 32-bit, mono ou estéreo, com reamostragem automática) no Canal MIDI 10, com volume individual e feedback visual.
- **Controle RGB dos Pads:** Modos *Estático*, *Reativo ao Toque*, *Efeito Onda*, *Arco-íris* e *Pulso no BPM*, com protocolo isolado em `Smk37RgbProtocol.kt`.
- **Persistência com DataStore:** Salva presets completos (`.sf2`, `.wav` dos 16 pads, volumes, oitava, BPM e configurações RGB).

### Como compilar no GitHub Actions
1. Extraia o arquivo `.zip` e envie todos os arquivos para o seu repositório no GitHub.
2. Faça o `push` ou `commit` na branch principal (`main` ou `master`).
3. Acesse a aba **Actions**, aguarde o workflow **Build SMK37 Companion APK** concluir e baixe **`app-debug.apk`** em **Artifacts**.

### Contribuindo com o Protocolo RGB
Edite `app/src/main/java/com/smk37/companion/midi/Smk37RgbProtocol.kt` para refinar ou adicionar bytes SysEx/MIDI específicos do firmware do M-VAVE SMK-37 Pro e envie um *Pull Request*.

---

## English

### Overview
**SMK37 Companion** turns an Android phone or tablet into an **ultra-low-latency** sound module and RGB pad lighting controller for the **M-VAVE SMK-37 Pro**:
- **C++ NDK Audio Engine:** Uses **Google Oboe** and **TinySoundFont (`tsf.h`)** to play local `.sf2` SoundFonts with preset selection, octave shifting (`-3` to `+3`), and live key feedback.
- **16 Drum Pads (4x4 Grid):** Assign local `.wav` samples (8/16/24-bit PCM and 32-bit Float, mono/stereo with automatic resampling) on MIDI Channel 10 with per-pad volume and visual flash feedback.
- **Pad RGB Control:** Supports *Static*, *Touch Reactive*, *Wave*, *Rainbow*, and *BPM Pulse* modes, with protocol constants isolated in `Smk37RgbProtocol.kt`.
- **DataStore Persistence:** Saves full presets including `.sf2` URI, all 16 `.wav` pad mappings, volumes, octave, BPM, and RGB settings.

### Building via GitHub Actions
1. Extract the `.zip` archive and upload all files to your GitHub repository.
2. Push or commit to `main` or `master`.
3. Open the **Actions** tab, wait for **Build SMK37 Companion APK** to finish, and download **`app-debug.apk`** from **Artifacts**.

### Contributing RGB Protocol Updates
Update `app/src/main/java/com/smk37/companion/midi/Smk37RgbProtocol.kt` with verified SMK-37 Pro firmware SysEx/MIDI bytes and open a Pull Request.


### PAD Ambiental (v1.9.2)
- Timbre estéreo em camadas com suboitava, terça, quinta e brilho harmônico suave.
- Modulação lenta de volume e panorama para uma ambiência em evolução.
- Sustentação em loop contínuo enquanto a nota permanece pressionada e release suave de 4,5 segundos.
- Vozes simultâneas para tocar notas e acordes em conjunto.
