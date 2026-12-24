# SMK37 Studio — progresso mobile-first e paridade visual

**Versão de referência Android no código:** 4.1.8 · `versionCode 48`.

## Direção do produto

O **Android é a referência principal de experiência e identidade visual**. Celular, tablet e Windows devem representar o mesmo SMK37 Studio, com os mesmos nomes, ordem de áreas, hierarquia, cores, estados, rótulos e conceitos. As diferenças devem ficar na proporção, densidade e disposição dos componentes para cada tela.

A especificação oficial é [DESIGN-SPEC-SMK37-STUDIO.md](DESIGN-SPEC-SMK37-STUDIO.md).

## Ordem canônica das áreas

1. **Palco** — cena ativa, timbre principal, atalhos de performance, volume, transporte e teclado virtual.
2. **Timbres** — biblioteca SoundFont, packs, favoritos, camadas e teclado virtual de 37 teclas.
3. **Pads** — matriz 4×4, 16 pads, kits e samples.
4. **Mixer** — camadas, volume, pan, mute/solo, oitavas e MIDI Learn.
5. **Efeitos** — processamento por camada e efeitos master.
6. **RGB** — preview físico 2×8, animações e cores dos 16 pads.
7. **Sistema** — áudio/conexão, controladores MIDI, dados e licenças.

## Implementação de layout

### Android — prioridade

- Celular: cinco destinos frequentes na barra inferior e RGB/Sistema agrupados em **Mais**.
- Tablet: rail adaptativo com as sete áreas; em retrato, a composição pode retornar a uma coluna para não comprimir os controles.
- RGB agora é uma área de primeira classe, fora das abas internas de Sistema.
- Sistema foi simplificado para Áudio, MIDI e Dados.
- As telas de Timbres, Pads, Mixer e Efeitos mantêm seus subfluxos funcionais existentes.

### Windows — adaptação da mesma experiência

- Barra global alinhada ao mobile: marca, MIDI, cena ativa e favorito.
- Navegação lateral com a mesma ordem das sete áreas.
- Palco e Sistema acrescentados para remover a diferença estrutural de navegação.
- Palco inclui cenas, atalhos, controles de performance e teclado virtual interativo de 37 teclas.
- O desenho do teclado virtual é compartilhado entre Palco e Timbres.
- Tema e paleta RGB alinhados aos tokens Android.
- A barra lateral e os painéis usam a largura maior sem introduzir uma segunda arquitetura.

## Diferenças funcionais conhecidas

A paridade de layout não deve ser confundida com paridade completa de recursos:

- O motor Windows foi ampliado para oito camadas independentes, com uma instância TinySoundFont por instrumento, renderização separada, pan, mute/solo e banco de faders 1–4/5–8.
- Studio de gravação de vídeo + áudio interno e backup/importação completos ainda não estão disponíveis no Windows.
- O importador de packs WAV por pasta ainda não está disponível no Windows.
- O catálogo de packs/favoritos, geradores de pads, editor avançado de pads, importação WAV, gravação e backup ainda não têm paridade funcional completa no Windows.
- A revisão desta branch adiciona insert FX isolado por instrumento e FX Master independente; o build e a validação física permanecem pendentes.

Essas lacunas precisam ser resolvidas em etapas próprias; a interface não deve simular funções inexistentes.

## Recursos Android que devem ser preservados

- Oito camadas independentes com volume, pan, mute, solo, programa e oitava.
- Quatro faders físicos mapeáveis para qualquer camada, com bancos 1–4 e 5–8.
- Insert FX independente por camada e processamento master separado.
- Drum Pads 4×4 com kits, WAVs personalizados e controles individuais.
- MIDI Learn, recuperação de rota USB de áudio, diagnóstico e backup.
- RGB: catálogo de modos, cores por pad, resposta física e envio ao controlador.
- Studio mobile com gravação de vídeo e áudio interno.

## Validação automatizada desta revisão

- QA de contratos das áreas e da preservação dos 16 pads.
- Testes unitários, lint e compilação APK Android.
- Build x64 e empacotamento ZIP do Windows.
- Contratos de paridade Windows para oito camadas, bancos, mapeamento CC e insert FX por camada.
- A validação de contratos de MIDI/áudio e dos arquivos/assets passou na execução Android anterior à compilação do APK.
- Uma execução Android identificou imports ausentes nos componentes de Mixer e Timbres; esses imports foram corrigidos e uma nova compilação está em andamento.
- A compilação Windows anterior passou para a navegação e shell. A ampliação atual do motor para oito camadas e FX por instrumento está na branch `windows-full-parity-layerengine-20261223`, com build x64 e QA específico em execução.

Consulte as execuções atuais:
- [Android CI](https://github.com/matheusvini-art/SMK37PRO/actions/workflows/android.yml?query=branch%3Amobile-first-workspace-parity-20261223)
- [Windows CI](https://github.com/matheusvini-art/SMK37PRO/actions/workflows/build-windows.yml?query=branch%3Amobile-first-workspace-parity-20261223)

## Validação ainda necessária em aparelhos e computadores reais

- Revisão visual no Samsung M34 e em tablet, retrato e paisagem.
- Testar Windows em 1280×720, 1366×768 e 1920×1080, com escalas 100%, 125%, 150% e 200%.
- Testar teclas, faders, knobs, MIDI Learn, pads, RGB e troca de áreas.
- Confirmar saída P2 do SMK, reconexão USB, fallback Android, latência e ausência de notas duplicadas.
- Verificar se a tela Palco e o teclado virtual permanecem utilizáveis nas alturas mínimas suportadas.
- Testar Studio mobile, salvamento e sincronismo de áudio/vídeo.
- Auditar licenças, política de privacidade, Data Safety e assinatura permanente para distribuição comercial.

## Limite da entrega

Compilação verde não comprova o layout nos aparelhos nem o funcionamento elétrico do controlador. Testes físicos continuam obrigatórios. Sem os segredos `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` e `KEY_PASSWORD`, o APK/AAB Release não tem assinatura permanente e não está pronto para Play Store.


---

# Auditoria de entrega profissional — checkpoint 23/12/2026

> Esta seção é o estado atual da branch `smk37-professional-qa-20261223`. Onde este registro divergir de notas antigas acima, este checkpoint é o mais recente. **Nenhum APK foi gerado ou publicado nesta etapa.**

## Base e isolamento

- Repositório: `matheusvini-art/SMK37PRO`.
- Base de trabalho: branch `main`, commit inicial `abede302f0e0c2cfb166f7479616bbe449b2fae6`.
- Branch de trabalho: `smk37-professional-qa-20261223`.
- Versão encontrada no código da base: Android `4.1.8`, `versionCode 48`, pacote `com.smk37.companion`.
- A branch foi criada sem alterar a `main`. Presets, migrações e dados existentes não foram apagados ou regravados.
- Inventário da árvore Git: 186 entradas, árvore recursiva não truncada.

## Inventário do que já existe no repositório

| Área | Arquivos/elementos encontrados | Situação inicial observada |
|---|---|---|
| Android | Kotlin, Jetpack Compose, Material 3, Activity principal e Recorder Activity | Aplicativo e navegação já estruturados |
| Áudio nativo | `AudioEngine.cpp/.h`, `native-lib.cpp`, `WavLoader.cpp/.h`, Oboe, TinySoundFont | Motor nativo e renderização em camadas; requer auditoria RT |
| MIDI | `MidiController.kt`, deduplicador, protocolo RGB | Parser já identifica Note On/Off, CC, Program Change, channel/poly aftertouch e pitch bend |
| Estado/presets | `PresetDataStore.kt`, `PresetModels.kt`, migração de camadas, catálogo de timbres | Persistência e migração existentes; preservar compatibilidade |
| Performance | `MainViewModel.kt`, processador de notas, catálogo de camadas | Oito camadas, macros/controles e sequenciador parcial presentes |
| Mixer/FX | Mixer de oito camadas, FX por camada e master | Inserções por camada estão no código; qualidade/isolamento ainda precisa de testes de áudio |
| Pads/RGB | Grade 4×4, catálogo de kits, samples WAV, protocolo e tela RGB | 16 pads e três kits de 16 WAVs encontrados; resposta física ainda não comprovada |
| Gravação | Recorder Activity, CameraVideoRecorder, StudioMediaMuxer, gravação WAV nativa | Gravação de áudio e vídeo parcial; MIDI multifaixa não comprovado |
| Diagnóstico | DiagnosticsSection e relatório de diagnóstico | Ferramentas de teste internas encontradas |
| Interface | StageScreen, RgbControlScreen, WorkspaceNavigation e componentes | Layout adaptativo previsto; validação visual real pendente |
| Testes | `Smk37BehaviorTest.kt`, `qa_contracts.py`, `qa_mixer_contracts.py`, `qa_windows_parity.py` | Contratos e testes existentes; devem ser executados na branch atual |
| Documentação | README, licenças, política de privacidade, checklist Play Store e checklist físico | Base documental existente; parte dela está desatualizada ou lista pendências |

### Inventário de recursos comprovados por leitura do código (não equivale a teste físico)

- 8 camadas independentes, com volume, pan, mute/solo, programa e oitava.
- 4 faders físicos com destinos configuráveis e bancos 1–4 / 5–8.
- Efeitos insert por camada e bus master.
- Grade virtual 4×4 e protocolo de 16 pads, kits WAV e modos de reprodução.
- MIDI Learn para faders e K1–K8, mensagens de diagnóstico e registro de eventos.
- Seleção de saída de áudio, tentativa de rota USB e recuperação do stream Oboe.
- Sequenciador, arpejador e ferramentas de performance no ViewModel.
- Backup/persistência de presets, favoritos, configurações de pads e controladores.
- Gravação de áudio digital e fluxo de câmera/vídeo.

## Bloqueios identificados na primeira auditoria técnica

1. **Sustain CC64:** corrigido na branch: `MidiPerformanceRouting` encaminha CC64 ao `AudioEngine.controlChange` antes das atribuições de knob/fader. TinySoundFont implementa CC64 como `tsf_channel_set_sustain(value >= 64)`. Os testes unitários, contratos, lint, compilação Kotlin e compilação nativa Release passaram no GitHub Actions (`51493670016`). **Teste físico no SMK-37 Pro ainda pendente.**
2. **Pitch bend:** corrigido na branch. O valor MIDI de 14 bits (0–16383, centro 8192) percorre ViewModel → Kotlin/JNI → estado atômico do motor → `tsf_channel_set_pitchwheel` nas oito camadas. CC1 continua separado como vibrato. A roda volta ao centro quando o controlador desconecta. Testes unitários, contratos, lint, compilação Kotlin e compilação nativa Release passaram no Actions run `51494326083`. **Teste físico no SMK-37 Pro ainda pendente.**
3. **Aftertouch:** channel/poly aftertouch são recebidos e podem ser atribuídos a controles; não há API nativa explícita para expressão de aftertouch. Integração sonora ainda não implementada/comprovada.
4. **Callback de áudio:** `AudioEngine::onAudioReady` adquire `mSynthMutex`; o render dos pads também adquire `mPadMutex`. Isso contradiz o objetivo de callback livre de mutex. Não alterar/remover esses locks sem introduzir uma arquitetura segura de comandos/estado, pois o código atual também altera e libera objetos TSF e samples fora do callback.
5. **Allocations/IO no callback:** o callback não apresenta leitura direta de arquivos no trecho auditado; a gravação usa ring buffer e writer separado. A ausência completa de alocação no caminho de áudio ainda precisa ser verificada com instrumentação e revisão de todos os helpers.
6. **Tela ligada/serviço em primeiro plano:** não foi encontrado `FLAG_KEEP_SCREEN_ON`, wake lock ou serviço foreground de áudio na Activity/Manifest auditados.
7. **Reconexão e outros apps:** há callback de dispositivos e recuperação USB no código. O stream tenta modo Exclusive antes do Shared; impacto em outros apps e recuperação contínua precisam ser testados em aparelho real.
8. **ABI:** `app/build.gradle.kts` inclui atualmente `arm64-v8a` e `x86_64`; `armeabi-v7a` não está incluída.
9. **Release:** `release.isDebuggable = false`, R8/minify e shrinkResources já estão configurados. Isso é configuração encontrada, não validação de APK Release.
10. **SoundFont/memória:** o SoundFont empacotado ocupa aproximadamente 32,3 MB. O motor cria instâncias de sintetizador por camada; medir memória e concorrência de carregamento antes de alterar a estratégia.
11. **ViewModel:** `MainViewModel.kt` possui 2.777 linhas (aprox. 136 KB). Precisa ser dividido por responsabilidades sem perder contratos de estado ou persistência.
12. **Licença do SoundFont:** o arquivo incluído permite explicitamente uso privado/comercial da obra, mas declara incerteza sobre a origem/direitos de algumas amostras internas. Como o requisito é uso comercial sem risco de origem incerta, a inclusão atual não pode ser aprovada automaticamente para a Play Store. Nenhum asset foi removido nesta etapa.

## Correção do fluxo GitHub Actions já aplicada nesta branch

O workflow `.github/workflows/android.yml` foi substituído por um fluxo de duas fases:

- `verify`: executa contratos, testes unitários, lint, compilação Kotlin e compilação nativa Release sem empacotar APK.
- `publish-final-apk`: só inicia por acionamento manual explícito, após `verify` passar, apenas na `main`, com confirmação física e os quatro secrets de assinatura presentes.
- A fase final executa somente `assembleRelease`, exige exatamente um APK, verifica `debuggable=false`, alinhamento 16 KiB e assinatura com `apksigner`, e publica um arquivo `SMK37-Companion.apk`.
- Foram removidos do workflow novo: geração/upload de APK debug, AAB e artefatos intermediários de APK.
- O workflow foi commitado na branch em `3c8dc1c4f3b7c3387fba6c6df68f8cd026197b77`.
- A execução automatizada da branch ainda precisa ser observada. Não declarar build verde antes do resultado do GitHub Actions.
- Nenhum release foi criado. Não acionar `publish_release=true` até a conclusão de todos os requisitos e validações.

## Matriz inicial dos 50 recursos solicitados

Legenda: **Encontrado parcialmente** = há elementos de código relacionados, mas falta comprovar o fluxo completo; **Pendente de auditoria** = não foi comprovado na primeira leitura; **Bloqueado** = há falha ou limitação técnica identificada. Nenhuma linha abaixo representa teste físico aprovado.

| # | Recurso | Estado inicial |
|---:|---|---|
| 1 | Músicas com tom, BPM, timbres, pads, efeitos e partes | Pendente de auditoria integrada |
| 2 | Troca de timbre sem cortar notas | Bloqueado: troca de preset chama note-off-all |
| 3 | Volume equilibrado entre timbres | Encontrado parcialmente: mixer por camada; loudness matching não comprovado |
| 4 | Cifra inserida pelo usuário e timbre por parte | Pendente de auditoria |
| 5 | Metrônomo e bases por música | Pendente de auditoria |
| 6 | Modo show com bloqueio de toques | Pendente de auditoria |
| 7 | Repertório com próxima música | Pendente de auditoria |
| 8 | Transposição com um toque | Encontrado parcialmente: oitava global existe; transposição cromática não comprovada |
| 9 | Knob/fader mostrando função e valor | Encontrado parcialmente: MIDI Learn e status; feedback persistente a validar |
| 10 | Editor visual de split e camadas | Encontrado parcialmente: camadas; zonas split não comprovadas |
| 11 | Modos simples e avançado | Pendente de auditoria |
| 12 | Temas claro, escuro e palco | Pendente de auditoria |
| 13 | Busca, favoritos e pré-escuta de timbres | Encontrado parcialmente: categorias/favoritos; busca e pré-escuta a validar |
| 14 | Tutorial no próprio teclado | Pendente de auditoria |
| 15 | Abrir onde parou | Encontrado parcialmente: preset ativo é persistido |
| 16 | Calibração de teclas e pads | Pendente de auditoria |
| 17 | Pad contínuo no tom da música | Encontrado parcialmente: kit de ambiência/hold; sincronização tonal não comprovada |
| 18 | Pacotes de som offline | Encontrado parcialmente: SF2 e kits WAV locais |
| 19 | Acordes com um dedo e escala assistida | Encontrado parcialmente: processador de performance; cobertura a validar |
| 20 | Looper no BPM | Encontrado parcialmente: pads loop e sequenciador; looper sincronizado a validar |
| 21 | Modo aprender | Pendente de auditoria (MIDI Learn não equivale a modo didático) |
| 22 | Reconhecimento de acordes | Pendente de auditoria |
| 23 | Treino de ritmo | Pendente de auditoria |
| 24 | Perfil por versão de firmware | Pendente de auditoria; protocolo documenta alvo SMK-37 Pro v15 |
| 25 | Presets versionados e backup automático | Encontrado parcialmente: persistência/migração; versionamento e backup automático não comprovados |
| 26 | Simulador MIDI e testes de áudio | Encontrado parcialmente: log MIDI e tom de teste; simulador completo não comprovado |
| 27 | Redução de carga antes de falhar | Pendente de auditoria |
| 28 | Relatório de diagnóstico com um toque | Encontrado parcialmente: construtor de relatório existe |
| 29 | Compartilhar por arquivo ou QR code | Pendente de auditoria |
| 30 | Gravação em MIDI, áudio e vídeo | Encontrado parcialmente: áudio e vídeo; gravação/exportação MIDI não comprovada |
| 31 | Checagem antes do show | Pendente de auditoria dentro do app; há checklist documental |
| 32 | Orientação para “Não perturbe” | Pendente de auditoria |
| 33 | Alerta e economia de bateria | Pendente de auditoria |
| 34 | Proteção contra saltos de volume | Encontrado parcialmente: limites e limiter; proteção de transições a validar |
| 35 | Desfazer e refazer | Pendente de auditoria |
| 36 | Comparação A/B | Pendente de auditoria |
| 37 | Macros nos knobs | Encontrado parcialmente: mapeamento K1–K8; macros compostas não comprovadas |
| 38 | Curvas dos faders | Pendente de auditoria |
| 39 | Transição gradual entre cenas | Pendente de auditoria |
| 40 | Pedal configurável | Pendente de auditoria |
| 41 | Arpejador visual | Encontrado parcialmente: rotina de arpejo; interface visual sincronizada a validar |
| 42 | Captura da última ideia em MIDI | Pendente de auditoria |
| 43 | Sampler pelo microfone | Pendente de auditoria; permissão de câmera existe, microfone não comprovado |
| 44 | Tocar junto, repetindo e desacelerando áudio | Pendente de auditoria |
| 45 | Afinação de referência ajustável | Pendente de auditoria |
| 46 | Modo canhoto e tela personalizável | Pendente de auditoria |
| 47 | Segundo aparelho mostrando repertório | Pendente de auditoria |
| 48 | Exportação em faixas e MIDI | Pendente de auditoria |
| 49 | Ajuda offline | Pendente de auditoria |
| 50 | Novidades e backup antes de atualizar | Pendente de auditoria |

## Próximas etapas obrigatórias — sem APK

1. Observar o resultado do workflow `verify` nesta branch e corrigir qualquer falha.
2. Concluir auditoria de MIDI, mantendo CC64 e pitch bend com CI aprovado; finalizar a validação automatizada do aftertouch antes de avançar para outra função.
3. Projetar e testar uma arquitetura de áudio RT sem mutex no callback e sem corridas com troca de SoundFont, samples, gravação ou MIDI.
4. Resolver, por etapas verificáveis, tela ligada/serviço foreground, reconexão USB, compatibilidade de áudio compartilhado, ABI `armeabi-v7a`, memória e divisão do ViewModel.
5. Auditar a origem/licença de todos os sons e dependências; pedir decisão ao responsável se um asset existente não puder ser comprovado para uso comercial.
6. Verificar os 50 recursos por código, teste automatizado e teste físico, sem marcar como concluído só por existir uma tela.
7. Executar o checklist físico no teclado real, telefone e tablet. A confirmação deve corresponder a testes realmente feitos.
8. Gerar APK Release somente após todas as etapas anteriores passarem e assinatura permanente estar configurada.

**Regra de continuidade:** preservar presets/dados existentes e não publicar APK, AAB, artefato de demonstração ou pacote parcial durante esta execução.


## Execução de validação — sustain CC64

- Código: `MidiPerformanceRouting.kt` e integração em `MainViewModel.handleMidiEvent(ControlChange)`.
- Testes adicionados: CC64 deve ser sempre encaminhado ao motor; CC1, CC7 e CC123 não devem entrar nesse caminho dedicado.
- Contrato de integração adicionado em `tools/qa_contracts.py`.
- GitHub Actions run: `51493670016` — job `QA automatizado sem gerar APK`: **success**.
- Passaram: validação de assets/arquivos, contratos Python, `testDebugUnitTest`, `lintDebug`, `compileReleaseKotlin` e `externalNativeBuildRelease`.
- Release job: skipped; artefatos: zero; nenhum APK/AAB foi gerado.
- O resultado acima valida código e build automatizado, não comportamento no teclado real. O roteiro físico de pressionar, segurar e soltar sustain continua obrigatório.
- Próximo item isolado: implementar pitch bend MIDI 14-bit real, mantendo o controle CC1 de modulação independente.


## Execução de validação — pitch bend MIDI de 14 bits

- Implementado em `MidiPerformanceRouting.kt`, `MainViewModel.kt`, `NativeAudioEngine.kt`, `native-lib.cpp` e `AudioEngine.h/.cpp`.
- Ajuste posterior de faixa: o motor usa agora pitch wheel padrão de ±2 semitons (`tsf_channel_set_pitchrange(..., 2.0f)`); CC1 fica limitado a aproximadamente ±0,20 semitom. O contrato Python exige esses valores. Essa alteração ainda aguarda CI na execução mais recente.
- Os valores externos são limitados à faixa válida de 0–16383; 8192 é o centro neutro.
- O pitch wheel real é independente de CC1. O valor de CC1 permanece como modulação/vibrato.
- A desconexão MIDI redefine pitch bend para 8192, para evitar que o instrumento permaneça desafinado após remover o USB.
- Testes unitários verificam limites inferiores/superiores e centro; contrato Python verifica a ligação ViewModel → Kotlin → JNI → C++ → TinySoundFont e o reset de desconexão.
- GitHub Actions run: `51494326083`, commit `db9fe6727b4582d8bf6719e9ef7dc66c0f524376`: **success**.
- Passaram: validação de assets/arquivos, contratos, `testDebugUnitTest`, `lintDebug`, `compileReleaseKotlin` e `externalNativeBuildRelease`.
- Release job foi skipped; artefatos: zero; não foi gerado APK ou AAB.
- Ainda falta verificar, com o teclado real, o centro sem desafinação, os dois extremos da roda, a modulação independente e a restauração após desconexão.
- Próximo item isolado: aftertouch dos pads, por evento poly-aftertouch e resposta audível proporcional à pressão. Aftertouch de canal configurável por knobs será auditado separadamente.


## Execução de validação — aftertouch MIDI (em verificação)

- Implementado em `MidiPerformanceRouting.kt`, `MainViewModel.kt`, `NativeAudioEngine.kt`, `native-lib.cpp` e `AudioEngine.h/.cpp`.
- Poly-aftertouch por nota é mapeado para um dos 16 pads usando o mesmo mapa de notas físicas já usado pelo motor. O aftertouch de canal também é separado entre o canal de pads e os canais de teclado.
- A pressão é limitada a 0–127; nos pads ela altera o ganho da voz correspondente, e nas camadas de teclado a expressão é suavizada dentro do callback.
- A pressão é zerada no novo Note On, no Note Off correspondente, em All Notes Off e quando o controlador desconecta.
- Testes unitários cobrem o mapa de notas dos 16 pads e rejeição de canal/notas fora do mapa. Contrato Python verifica o caminho Kotlin → JNI → C++ e os dois caminhos de áudio.
- Primeira execução `51495363185` falhou em um teste de índice esperado incorreto (o teste esperava pad 16 para a nota 51; o mapa real existente retorna índice 7). A expectativa foi corrigida; nota 47 valida o índice 15. Também foi acrescentado reset de pressão no Note Off. Essa falha não foi ocultada nem marcada como aprovada.
- Última execução do código de aftertouch antes do ajuste final de pitch: `51495913424` (`1d0341aa9e6461051583e7cb99e365eaac801dab`) acabou cancelada por uma execução mais nova, não por falha de teste. O checkpoint que a sucedeu foi `51496371937` (`042f4e994abd2e59e1cbe0419bf31fd7ed287c4d`), também cancelado pela concorrência de commits seguintes. Não há um resultado final verde para aftertouch.
- O pitch bend foi depois ampliado para ±2 semitons e o contrato correspondente foi atualizado; por isso, as aprovações antigas de pitch bend não cobrem essa alteração final.
- Workflow atualizado em `36a0d457bee7fa5114143dad9055f7dc0f49fe75`: alterações apenas em `PROGRESSO.md` deixam de disparar a compilação Android completa, evitando cancelar builds úteis por documentação. Mudanças de código e do próprio workflow continuam disparando `verify`.
- Execução mais recente observada no momento deste checkpoint: `51496595827`, commit `36a0d457bee7fa5114143dad9055f7dc0f49fe75`, **pending**; a execução `51496516848` ainda aparecia `in_progress` e aguardava resolução pela política de concorrência. Verificar qual delas executa o commit atual e aguardar o resultado final.
- A última consulta ao endpoint de artefatos ainda não foi feita após essa execução; nenhum release foi acionado e o job de publicação está fora deste evento push. Não foi solicitado nem produzido APK/AAB.
- **Estado: NÃO APROVADO AINDA.** Aguardar o resultado final do Actions. Se falhar, abrir log, corrigir e repetir todo o verify.
- Teste físico obrigatório ainda pendente: ativar pad aftertouch no menu de hardware, pressionar/segurar pads e verificar resposta individual; configurar knob para channel aftertouch e verificar expressão das camadas; confirmar que a pressão retorna a zero ao soltar/desconectar. Não presumir aftertouch no keybed de 37 teclas sem comprovação do controlador/firmware.
- Não iniciar outra função até essa execução terminar verde.


## Checkpoint adicional — faixa do pitch bend e fila de CI (24/12/2026 UTC)

- O intervalo de pitch wheel foi corrigido para ±2 semitons; a modulação CC1 permanece limitada a cerca de ±0,20 semitom para evitar vibrato excessivo. O teste de contrato exige esses dois valores.
- O estado atual da branch é `36a0d457bee7fa5114143dad9055f7dc0f49fe75`.
- A fila de GitHub Actions estava com uma execução `verify` pendente (`51496595827`) no momento do checkpoint. O aftertouch e a alteração de pitch range **não estão aprovados no estado atual** até uma execução integral bem-sucedida (contratos, unit tests, lint, Kotlin e C++ Release).
- A execução inicial que falhou (teste de índice) foi corrigida, mas a execução corrigida não terminou verde antes de ser substituída/cancelada por commits subsequentes. Não atribuir sucesso aos testes que não concluíram.
- Não houve build Release APK, AAB, artefato de demonstração nem publicação. `main` continua intocada.


## Atualização final de CI MIDI — 24/12/2026

Este bloco substitui os estados de CI pendentes descritos nos checkpoints anteriores:
- Run `51496595827`, commit `36a0d457bee7fa5114143dad9055f7dc0f49fe75`: **success**.
- Passaram: validação de assets, contratos Python, `testDebugUnitTest`, `lintDebug`, `compileReleaseKotlin` e `externalNativeBuildRelease`.
- O commit validado inclui aftertouch para pads/canal e pitch bend padrão ±2 semitons com CC1 limitado.
- O job de publicação foi skipped; artefatos retornados: zero. Nenhum APK/AAB foi gerado.
- O HEAD atual `b7fc7fb3cb122ee7f2950d03bdd82d79d9797743` só difere do commit testado por atualização documental em `PROGRESSO.md`.
- CI aprovado não substitui teste físico do controlador. Sustain, pitch wheel e aftertouch continuam exigindo verificação no SMK-37 Pro.

## Próxima frente de engenharia — callback de áudio sem bloqueio

- Problema confirmado: `onAudioReady` adquire `mSynthMutex`; `renderPadVoices` adquire `mPadMutex`.
- Plano: fila MPMC limitada e pré-alocada para eventos MIDI; o callback será o único consumidor e o único mutador de vozes/sintetizador em tempo real. Operações raras que substituem SoundFont/samples usarão uma barreira atômica de pausa do callback, esperando o callback sair fora da thread de áudio, antes de modificar ou liberar memória.
- Não remover os mutexes até que eventos MIDI estejam enfileirados, mutações de recursos protegidas pela barreira, testes de contrato provem callback sem locks e o CI completo passe.
- Não gerar APK durante essa frente.


## Auditoria estática dos 32 recursos — 24/12/2026

- Auditoria individual dos 32 itens antes classificados como “Pendente de auditoria” registrada em [AUDITORIA-32-RECURSOS.md](AUDITORIA-32-RECURSOS.md).
- A leitura do código encontrou fluxos existentes que a primeira matriz ainda não tinha reconhecido: repertório anterior/próximo (#7), estruturas de música/preset (#1), estruturas de cifra/camadas (#4), BPM/sequenciador (#5), modo show superficial (#6), backup JSON (#29), diagnóstico pré-show parcial (#31) e captura MIDI em memória (#42), entre outros.
- Isso não significa 32 recursos concluídos. A auditoria reclassifica recursos em parcial, ausente e parcial com fluxo presente; cada um ainda precisa de implementação, testes e validação apropriada.
- Itens que dependem de permissões/dispositivos/serviços externos (microfone, DND, bateria, segunda tela remota) foram separados para não adicionar permissões ou serviços sem necessidade.
- Próximo passo de engenharia: implementar por fatias pequenas, começando por funções de software que não dependem de novo hardware, mantendo testes automatizados por recurso.
- A execução de QA após correção do contrato de callback está na fila do GitHub Actions (51501984088, commit 55aeea1c3ba9acb57c7b9d5f9c3c2d57e307be6f no momento da consulta). Não afirmar sucesso até concluir.
- Nenhum APK foi gerado; a branch main permanece intocada.

---

## Regra de execução revisada — entrega integrada das 50 melhorias (24/12/2026)

O responsável pelo projeto solicitou evitar entregas fragmentadas e ciclos redundantes de implementação/compilação para cada pequena melhoria. A partir deste checkpoint, seguir este fluxo:

1. **Congelar o escopo funcional:** usar a matriz completa dos 50 recursos do projeto como lista de entrega; os 32 itens da auditoria complementar são um subconjunto de pendências a resolver, não um escopo separado nem um motivo para esquecer os outros 18.
2. **Inventariar antes de editar:** conferir o código existente e preservar funções já operacionais. Não reescrever o que já funciona apenas para produzir commits novos.
3. **Implementar em um ciclo integrado:** completar o código necessário para todos os recursos ainda ausentes/incompletos antes de iniciar a rodada geral de compilação. Organizar em arquivos/classes/módulos responsáveis; não concentrar artificialmente tudo em um único arquivo.
4. **Sem marcar parcial como concluído:** uma função só recebe status **Concluída** depois de estar implementada de ponta a ponta, com persistência/UX/integração exigidas, testes automatizados aplicáveis e validação correspondente. Botão, tela, modelo de dados ou compilação isolada não bastam.
5. **Uma rodada principal de QA após a implementação integrada:** executar contratos, testes unitários, testes de UI/instrumentação aplicáveis, lint, compilação Kotlin, compilação nativa e build de release de verificação quando for seguro. Em seguida, corrigir erros concretos encontrados e repetir a suíte completa até ficar verde.
6. **Validação fora do build:** manter uma lista objetiva dos testes que exigem SMK-37 Pro, telefone/tablet, microfone, segunda tela, permissões, firmware, conta/serviço ou confirmação de licenças. Não declarar esses itens aprovados por compilação.
7. **Entrega única:** não gerar APK/AAB intermediário. Gerar o APK final apenas após a implementação integrada, QA verde, testes físicos aplicáveis, auditoria de licenças e assinatura permanente.
8. **Commits:** mudanças coerentes e consolidadas na branch de trabalho; evitar commits de implementação a cada micro-etapa que acionem execuções redundantes. A branch `main` continua protegida até a autorização de publicação.

**Estado neste checkpoint:** esta regra altera o método de trabalho, não o estado funcional dos recursos. Nenhuma das 50 melhorias deve ser contada como concluída por causa desta nota. O trabalho de implementação integrada ainda precisa ser executado e validado.


## Implementação integrada — preferências de palco e controladores (24/12/2026)

Código adicionado na branch de trabalho:
- Preferências persistidas no DataStore e carregadas na interface.
- Modo simples/avançado: o modo simples oculta o acesso às ferramentas musicais na área Palco.
- Bloqueio global de toques: cobre navegação e controles e só sai pelo comando explícito DESBLOQUEAR.
- Economia de energia: impede o início das animações RGB automáticas e encerra animações quando habilitada.
- Curvas por fader físico F1–F4: curva escolhida é aplicada aos valores MIDI recebidos; os sliders de mixer em tela continuam lineares.
- Pedal configurável: CC mapeável para sustain (encaminha CC64), volume master, modulação, ambiência ou volume da camada selecionada. O CC64 padrão permanece como sustain.
- Calibração de velocidade aplicada às notas MIDI que acionam teclado e pads.
- Afinação de referência aplicada ao pitch bend recebido, com A4 em 440 Hz como padrão.
- Checklist pré-show persistido e ajuda local de diagnóstico incorporada à tela Estúdio.
- Testes unitários adicionados para normalização de preferências, curvas de fader, calibração de velocity, reconhecimento básico de tríades, referência de pitch e avaliação rítmica.

Validação:
- A execução anterior à mudança (51505965571, commit 7c8fae3) passou nos contratos, testes unitários, lint, compilação Kotlin Release e compilação C++ Release, sem gerar APK.
- A nova implementação ainda precisa executar a suíte completa de CI. Nenhum recurso desta frente será marcado como validado até o resultado verde.
- Bloqueios externos que permanecem: teste no hardware físico, confirmação das licenças dos assets, assinatura Release permanente e conclusão das demais melhorias da matriz de 50 itens.


## Correção da suíte de contratos — 24/12/2026
A execução 51507302572 identificou apenas uma expectativa desatualizada na auditoria de fonte: o contrato ainda exigia exatamente três abas do Sistema. A interface agora inclui a quarta aba Estúdio; o contrato foi atualizado para exigir o novo conjunto e verificar as ligações reais de preferências, MIDI, faders, pedal, velocidade, pitch, economia de energia e checklist. A compilação Kotlin ainda não foi iniciada nessa execução porque a suíte de contratos interrompeu o job.


## Implementação integrada — repertório, cifra e treinamento rítmico (24/12/2026)

Código adicionado:
- Editor por música para tom, cifra, transposição e partes; cada parte aceita nome, acordes e associação a uma das oito camadas.
- Transposição de música aplicada ao teclado e preservada entre Note On/Note Off; pads mantêm suas notas originais.
- Reconhecimento de acordes em tempo real com base nas notas ativas, mostrado na tela principal de palco.
- Treinamento rítmico por toques, com precisão e desvio médio em relação ao BPM atual; trocar o BPM limpa a medição anterior.
- Persistência das alterações do repertório com atraso curto para evitar gravações a cada tecla digitada.
- A configuração de afinação de referência agora atualiza o pitch bend imediatamente e mantém o desvio ao desconectar o controlador.
- A fila de áudio trata CC64 como comando crítico: se a fila lotar, solicita all-notes-off para não deixar sustain preso.

Validação:
- A frente anterior de preferências passou nos contratos, testes unitários, lint, compilação Kotlin Release e compilação nativa C++ Release na execução 51507513403. Nenhum APK foi empacotado.
- Esta frente requer nova execução completa de CI; ainda não deve ser marcada como concluída antes do resultado.


## Ajuste de contrato de pitch — 24/12/2026
A execução 51508469954 parou nos contratos porque a checagem antiga exigia que o pitch wheel voltasse literalmente a 8192 ao desconectar. Com afinação A4 configurável, o reset correto preserva a referência escolhida e só usa 8192 como centro de entrada do cálculo. O contrato foi atualizado para verificar esse comportamento mais novo. A compilação Android e a compilação C++ desta frente ainda não foram executadas, pois o contrato interrompeu o job.


## Alerta de bateria baixa do aparelho — 24/12/2026

Foi conectado um monitor da bateria do próprio telefone/tablet via broadcast do Android. A tela de palco avisa quando a carga está em 15% ou menos e o aparelho não está carregando, com orientação para conectar à energia ou ativar a economia do Android. O aviso não afirma medir a bateria do controlador SMK-37, pois o protocolo/firmware não fornece essa leitura validada.

A alteração está aguardando a execução completa da CI. Ainda não é validação em hardware físico.


## Transição gradual de cenas de efeitos — 24/12/2026

A troca de cena FX agora interpola delay, feedback, tempo, reverb, chorus, drive, largura estéreo e EQ em 16 passos ao longo de aproximadamente 400 ms. Uma nova seleção cancela a transição anterior e começa do último estado de áudio aplicado, evitando saltos abruptos entre cenas. A gravação do preset é feita ao concluir a rampa, não em cada quadro.

A implementação está aguardando CI; não foi validada em SMK-37 físico.


## Histórico de desfazer/refazer do preset — 24/12/2026

Adicionado histórico limitado a 30 estados do preset ativo, com coalescência de alterações próximas (400 ms) para reduzir a fragmentação durante ajustes contínuos. Os botões Desfazer/Refazer ficam no editor da música e restauram o preset completo, persistindo o estado recuperado. Histórico é mantido em memória durante a sessão; não é um histórico permanente entre reinicializações.

Aguardar CI completa antes de considerar validado.


## Correção pós-CI — interpolação do editor de música (24/12/2026)

A primeira execução de contratos identificou uma expectativa incorreta no teste de Undo/Redo. Durante a correção também foi removido o escape indevido de interpolação Kotlin nos textos dinâmicos do editor de música e do treino rítmico, para que tom, BPM, contagem e nomes de parte sejam exibidos com os valores reais. A nova execução completa deve validar a correção.
