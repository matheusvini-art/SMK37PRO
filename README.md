# SMK37 Companion — versão única 4.0.2

Projeto Android para o controlador MIDI M-VAVE SMK-37 Pro.

## Versão ativa

- **Versão:** 4.0.2
- **Version code:** 38
- **Branch de lançamento:** `main`
- **Tecnologias:** Kotlin, Jetpack Compose, C++/NDK, Oboe e TinySoundFont.

## Compilação

A compilação é feita pelo GitHub Actions:

1. Abra a aba **Actions**.
2. Execute **Build SMK37 Companion 4.0.2**.
3. Baixe o artefato **SMK37-Companion-4.0.2-Debug-APK**.

O aplicativo prioriza a saída de áudio USB do SMK-37 Pro quando conectada e usa a rota de mídia padrão do Android quando o dispositivo USB não está disponível.

## Organização

O repositório mantém uma única linha de produto: **SMK37 Companion 4.0.2**. As atualizações numeradas antigas foram consolidadas no fluxo de compilação da versão atual; não são mais necessárias para montar a aplicação.

O histórico Git permanece preservado para auditoria e recuperação, mas não representa versões instaláveis separadas.

## Recursos principais

- Motor de áudio nativo de baixa latência.
- Timbres SoundFont e camadas de performance.
- 16 Drum Pads com kits e amostras.
- Controles MIDI, faders e knobs configuráveis.
- Controle RGB dos pads físicos.
- Efeitos, gravação e recuperação da rota de áudio USB.
