# PROGRESSO — SMK37 Companion 4.0.2

## Objetivo desta consolidação

Manter uma única linha pública do produto, SMK37 Companion 4.0.2, com uma única descarga APK na página Releases. O código Android é consolidado em app/; os patches numerados e o ZIP-base não são mais necessários para compilar depois desta migração.

## Inventário estático do código-fonte

| Área | Evidência encontrada no código | Estado |
|---|---|---|
| Aplicativo Android | Pacote com.smk37.companion, Kotlin, Jetpack Compose, target SDK 36 | Presente |
| Motor de áudio | Código C++/NDK, Oboe, TinySoundFont e camada JNI | Presente no projeto; build CI necessário |
| MIDI | Note On/Off, Control Change, Program Change, Aftertouch e Pitch Bend; supressão de mensagens duplicadas entre portas | Implementado no código; hardware não testado nesta revisão |
| Camadas/faders | Quatro camadas, destinos de fader configuráveis e persistência de CC | Implementado parcialmente; isolamento físico entre portas/canais requer teste |
| Knobs K1–K8 | Mapeamento global com origem de porta/canal/CC no estado salvo | Implementado no código; aprendizagem em equipamento não testada |
| Drum Pads | Grid 4×4, catálogo de kits, carregamento de WAV e configuração por pad | Implementado no código; resposta dos 16 pads físicos não testada |
| RGB | Protocolo isolado em Smk37RgbProtocol.kt, prévia e catálogo de modos | Implementado no código; cores/frames reais do firmware não confirmados no teclado |
| Timbres e efeitos | SoundFont, camadas de performance, reverb, delay, chorus e drive | Implementado no código; curadoria e qualidade sonora precisam de escuta controlada |
| Gravação | Telas e componentes de gravação de áudio/vídeo presentes | Fluxo precisa de teste real; não declarar mixagem digital interna sem validar |
| Responsividade | Layout Compose e telas de palco, pads, mixer e RGB | Precisa de capturas e teste em telefone/tablet nas densidades descritas no prompt |

## Portões de qualidade exigidos pelo prompt

| Critério | Como validar | Estado |
|---|---|---|
| Testes unitários | testDebugUnitTest no GitHub Actions | Pendente até execução verde |
| Lint Android | lintDebug no GitHub Actions | Pendente até execução verde |
| APK de depuração | assembleDebug + instalação em Android | Pendente |
| Release APK/AAB | assembleRelease bundleRelease, R8 e verificação de assinatura | Pendente |
| Alinhamento nativo 16 KB | zipalign + inspeção ELF dos segmentos LOAD | Gate de CI |
| MIDI do SMK-37 Pro | Monitorar 37 teclas, 16 pads, 8 knobs, 4 faders e botões | Não testado fisicamente |
| Saída USB/P2 do teclado | Conectar, tocar, remover USB e verificar fallback Android | Não testado fisicamente |
| Latência abaixo de 20 ms | Medir por loopback/áudio de referência no dispositivo real | Não medida |
| LEDs e animações | Verificar cores, brilho, taxa de atualização e modos no firmware real | Não testado fisicamente |
| Sessão contínua de 30 min | Teste de estabilidade, áudio, MIDI e memória | Não executado |
| 60 fps e acessibilidade | Capturas em 360, 390, 430 dp e tablets; TalkBack e fonte 130% | Não medido |
| Play Store | Keystore de produção, AAB assinado, política, Data Safety e assets | Depende dos Secrets e da revisão de publicação |

## Limitações conhecidas que não podem ser declaradas como resolvidas

- O mapeamento de faders no código-base continua baseado em CC; o isolamento por porta/canal de cada fader precisa ser validado e, se necessário, concluído antes da distribuição comercial.
- Não há evidência de uma captura MIDI de todos os botões especiais (ARP, Note Repeat, Scale, Chord, sequenciador, bancos e funções) no dispositivo físico. Só se deve implementar controle bidirecional quando a mensagem for observada.
- A latência real varia por telefone/tablet, firmware, interface USB e rota. Não há número medido que possa ser publicado nesta revisão.
- Compatibilidade de cada animação RGB, brilho e taxa de atualização depende do protocolo aceito pelo firmware; a prévia visual não é prova de funcionamento físico.
- O fluxo de gravação precisa confirmar que o áudio gravado vem do motor digital e não do microfone do aparelho.
- A assinatura de debug não é uma assinatura de produção. Para atualizações comerciais, os quatro Secrets de keystore devem ser configurados e mantidos sem alteração.

## Histórico da consolidação

- Identificada a branch de redesign como fonte da versão 4.0.2.
- Removidos do ramo principal os diretórios de patch numerados e o ZIP-base.
- Padronizados README, workflow e nome do APK público.
- Próxima etapa automática: consolidar o código Android em app/, executar testes/lint e publicar um único asset SMK37-Companion.apk.
