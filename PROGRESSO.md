# SMK37 Companion — PROGRESSO 4.1.0

## Implementado nesta revisão
- Motor C++/TinySoundFont ampliado para oito canais melódicos; o canal dos Drum Pads permanece separado.
- Volume, pan, mute, solo, programa e oitava por camada, salvos nos presets.
- Oito grupos iniciais: Piano Acústico, Synth/Pad, Piano Elétrico, Baixo, Cordas, Coral, Órgão e Atmosfera.
- Quatro faders físicos podem alternar entre banco 1–4 e 5–8, ou receber uma atribuição individual.
- Presets antigos são migrados sem alterar as quatro primeiras camadas; as quatro novas começam silenciosas.
- Modo Show com posição atual e botões Anterior/Próxima.

## Ainda pendente
- FX independentes por camada: o processamento de efeitos segue no bus master; buses por instrumento ainda não foram implementados.
- FX temporário no fader e retorno automático: falta state machine e validação do CC físico.
- Transição de música sem cortar notas: ainda precisa de validação do motor de vozes.
- Botões físicos ARP/Scale/Chord/Sequencer e detalhes RGB: exigem captura MIDI/SysEx real do teclado; comandos não serão presumidos.
- K1–K8, pedal e outros controles físicos: capturar e validar CCs do equipamento.
- Polifonia, latência <20 ms, saída P2/fallback USB, gravação A/V e sessão de 30 minutos: testar no M34 e tablet.
- Curadoria de piano multicamada profissional e auditoria de licenças de todos os samples.
- APK/AAB de produção, assinatura permanente, política de privacidade e Data Safety da Play Store.

## QA
CI valida contratos, testes unitários, lint, assembleDebug e alinhamento ELF 16 KiB. Isso não substitui testes com o SMK-37 Pro conectado.
