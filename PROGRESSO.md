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


## Atualização de implementação e QA — 23/12/2026

### Recursos adicionados na linha 4.0.2
- Modo Show no app: lista de presets por setlist, seleção de uma música e reordenação com modo de edição explícito.
- Funções internas de performance: Arpejador, Note Repeat, Scale e Chord, com parâmetros salvos por preset. As funções são processadas no aplicativo; não presumem mensagens dos botões especiais do SMK-37.
- Sequenciador de bateria: 8 padrões, 64 passos por padrão, 16 faixas de pads, edição em páginas, cópia para o próximo padrão, limpeza e transporte Play/Stop. Tap Tempo atualiza o BPM do preset.
- Diagnóstico no app: histórico de até 80 mensagens MIDI reais, teste de tom, teste RGB do pad 1, entrada para teste dos quatro faders e exportação de relatório TXT.
- Rota de áudio: lista de saídas físicas Android, seleção manual persistida pelo tipo/nome e opção Automática. Dispositivos Bluetooth de áudio ficam fora do seletor para manter o Bluetooth dedicado ao MIDI; a rota automática prioriza USB SMK/M-VAVE e faz fallback para a rota padrão Android.
- A correção do layout de DrumPadGrid preserva BoxWithConstraints onde a largura é efetivamente utilizada; o contêiner da grade não usa mais escopo de constraints sem leitura.

### QA automatizado mais recente
- Execução 51247462489 do GitHub Actions: **sucesso**.
- Verificações de contrato de código, lint Android e assembleDebug: aprovados.
- Essa execução não incluiu a tela Diagnóstico nem o seletor manual de áudio; essas alterações serão submetidas a uma nova execução separada.
- O workflow mantém a publicação de Release/APK/AAB desabilitada por padrão. A publicação só ocorre por disparo manual com publish_release=true.
- A verificação automatizada atual inclui testes de contrato em Python (stdlib), não testes unitários Kotlin/JUnit nem testes de integração em Android instrumentado.

### O que continua sem comprovação ou incompleto
- Nenhuma medição de latência real no SMK-37 Pro ou no Xiaomi 23073RPBFG; não declarar meta abaixo de 20 ms atingida.
- Nenhum teste de 30 minutos, estabilidade de áudio/MIDI, 60 fps, TalkBack ou escala de fonte 130%.
- Saída USB/P2, reconexão, LEDs, cores, brilho, taxa de atualização, botões e controles físicos continuam pendentes de confirmação no teclado físico.
- O teste RGB atual envia uma cor ao primeiro pad e depois restaura a cor salva; não demonstra todos os modos/animações.
- O mixer mantém quatro camadas com seleção de programa, oitava, volume e MIDI Learn. Pan, mute, solo, FX independentes por camada, modo temporário de efeitos, restauração automática do fader e bancos 5–8 ainda não estão completos.
- A tela de Diagnóstico não substitui o monitoramento físico de botões proprietários. Só registra eventos MIDI efetivamente recebidos.
- A biblioteca sonora usa o GeneralUser GS e packs licenciados identificados no LICENSES.md. Ainda não foi realizada curadoria completa por instrumento, nem validação de 4 camadas de velocity no piano.
- O projeto não está pronto para publicação comercial/Play Store: assinatura de produção, AAB release, verificação final de 16 KB, política de privacidade publicada, Data Safety, screenshots e testes de hardware permanecem pendentes.

