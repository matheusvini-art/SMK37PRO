# Auditoria dos 32 recursos ainda não comprovados

Branch: `smk37-professional-qa-20261223`  
Revisão de código: 24/12/2026  
Escopo: os 32 itens que a matriz inicial marcava como “Pendente de auditoria”. Esta revisão é estática (leitura do código); não equivale a teste em aparelho.

## Resultado executivo

- **3 itens têm uma parte funcional encontrada e precisam ser promovidos de “pendente” para “parcial”:** repertório/próxima música (#7), músicas/cenas baseadas em presets (#1) e gravação/captura MIDI interna (#42 — eventos são armazenados, mas exportação/recovery não comprovada).
- **2 itens têm estruturas de dados, mas não fluxo de produto completo:** acorde por preset (#4) e BPM/sequenciador (#5).
- **27 itens não têm implementação suficiente identificada nesta passagem** ou exigem integração/validação específica.
- Nenhum dos 32 foi certificado por teste integrado ou físico nesta auditoria. Não marcar nenhum como concluído.

## Matriz de auditoria estática

| # | Recurso | Evidência localizada | Diagnóstico | Próximo trabalho |
|---:|---|---|---|---|
| 1 | Músicas com tom, BPM, timbres, pads, efeitos e partes | `CompanionPreset` tem BPM, camadas, pads, FX, setlist e cenas; `MainViewModel` persiste presets. | **Parcial** — falta modelo explícito de tom/partes e fluxo de música completo. | Criar Song/Part model versionado e migrar sem perder presets existentes. |
| 4 | Cifra inserida pelo usuário e timbre por parte | `CompanionPreset.chordType` existe; oito camadas podem guardar programas. | **Parcial** — não foi localizado editor de cifra nem vínculo de partes da cifra com camadas. | Editor de cifra, parser validado, mapeamento parte→camada e persistência. |
| 5 | Metrônomo e bases por música | BPM e padrões do sequenciador 64×16 existem em `PresetModels.kt`; reprodução do sequenciador está no ViewModel. | **Parcial** — não foi localizado metrônomo dedicado nem base de áudio por música. | Clock de metrônomo no mesmo relógio do sequenciador, acentos/contagem e base offline. |
| 6 | Modo show com bloqueio de toques | `ShowModeSection` tem repertório e rótulo “MODO PALCO · BLOQUEADO”. | **Parcial/defeito UX** — o switch visível controla edição de ordem; não foi encontrada proteção global de toques acidentais. | Implementar estado show-mode real, bloqueio seletivo, saída protegida e testes de interação. |
| 7 | Repertório com próxima música | `ShowModeSection` calcula anterior/próxima, lista músicas e chama `onSelectPreset`; ViewModel reordena repertório. | **Parcial com fluxo presente** — falta validar transição completa de preset e preservar estado de palco. | Testes de ordenação, próximo/anterior, mudança de cena e persistência. |
| 11 | Modos simples e avançado | Nenhum estado persistido/selector de nível de interface identificado na Activity/ViewModel. | **Ausente na auditoria**. | Preferência de modo, agrupamento de controles e testes de que nenhum recurso avançado seja apagado. |
| 12 | Temas claro, escuro e palco | Tema e tokens Android existem; especificação visual descreve paleta escura. | **Parcial** — tema escuro presente; alternância clara/palco não comprovada. | Implementar tema dinâmico persistente e contraste/acessibilidade. |
| 14 | Tutorial no próprio teclado | Onboarding de conexão/pad/kit existe em `MainActivity`; tutorial musical contextual não localizado. | **Parcial** — onboarding não ensina execução/recursos no teclado. | Tutorial passo a passo com overlay opcional e progresso persistente. |
| 16 | Calibração de teclas e pads | Não foi localizado fluxo de calibração de velocity, zonas mortas ou sensibilidade. | **Ausente na auditoria**. | Calibrador com captura MIDI, limites por dispositivo e restauração de padrão. |
| 21 | Modo aprender | MIDI Learn para mapeamento de controles existe, mas não é um modo didático de música. | **Ausente como recurso didático**. | Lições guiadas, notas-alvo, feedback e conteúdo offline. |
| 22 | Reconhecimento de acordes | Processador gera acordes, mas não foi localizado detector de notas simultâneas para nomear acordes. | **Ausente na auditoria**. | Detector com janela temporal, inversões e testes de ambiguidades. |
| 23 | Treino de ritmo | Sequenciador/arpejador existem; avaliação de precisão rítmica não foi localizada. | **Ausente na auditoria**. | Exercícios de ritmo e medição de desvio temporal sem pontuação enganosa. |
| 24 | Perfil por versão de firmware | Protocolo documenta o alvo SMK-37 Pro v15; seletor/perfis por firmware não foram localizados. | **Ausente na auditoria**. | Perfis declarativos por versão, identificação segura e fallback compatível. |
| 27 | Redução de carga antes de falhar | Não foi localizado monitor de carga/limite de vozes com degradação gradual. | **Ausente na auditoria**. | Telemetria de CPU/underruns/vozes e política previsível de redução, sem cortar áudio abruptamente. |
| 29 | Compartilhar por arquivo ou QR code | Backup JSON exporta/importa via Storage Access Framework. Não foi localizado fluxo de compartilhar/QR. | **Parcial** — arquivo existe; compartilhamento direto/QR não. | Exportar pacote com manifesto e checksum; compartilhar por Android Sharesheet; QR só para metadados pequenos. |
| 31 | Checagem antes do show | Diagnóstico de conexão/áudio/MIDI exporta relatório; checklist operacional guiado não foi localizado. | **Parcial** — diagnóstico não é checklist de pré-show. | Checklist configurável, teste de saída, sustain, pads, faders, bateria e confirmação manual. |
| 32 | Orientação para “Não perturbe” | Não foram encontrados fluxo de orientação nem permissões/integração DND. | **Ausente na auditoria**. | Orientação contextual; não ativar DND sem ação e consentimento do usuário. |
| 33 | Alerta e economia de bateria | Não foram localizados BatteryManager/alertas ou modo de economia. | **Ausente na auditoria**. | Indicador de bateria quando disponível, avisos e modo econômico de animação/CPU. |
| 35 | Desfazer e refazer | Não foi localizado histórico de comandos undo/redo para edição de presets/pads/mixer. | **Ausente na auditoria**. | Command history limitado, transacional e compatível com migrações. |
| 36 | Comparação A/B | Não foi localizado estado A/B de comparação de preset/FX. | **Ausente na auditoria**. | Snapshot A/B não destrutivo para preset e FX com alternância sem perder alterações. |
| 38 | Curvas dos faders | Faders e mapeamento existem; não foi localizada curva linear/log/exponencial persistida. | **Parcial** — controles físicos existem, curva customizável não. | Modelo de curva por fader, normalização e testes de monotonicidade. |
| 39 | Transição gradual entre cenas | Cenas/presets existem; não foi localizado crossfade ou rampa temporal entre estados. | **Parcial** — cenas existem, transição suave não. | Scheduler de parâmetros com rampas; não trocar/fechar sintetizadores no callback. |
| 40 | Pedal configurável | CC64 sustain está integrado; não foi localizado editor para atribuir função a pedal/CC de expressão. | **Parcial** — sustain reconhecido, atribuição genérica não. | Learn de pedal, polaridade/curva e mapeamento seguro para funções suportadas. |
| 42 | Captura da última ideia em MIDI | `recordMidiEvent` armazena eventos MIDI em memória. Não foi localizada exportação MIDI SMF nem captura retrospectiva circular completa. | **Parcial** — captura interna existe; recuperação/exportação não. | Buffer circular com timestamps e exportação Standard MIDI File testada. |
| 43 | Sampler pelo microfone | `CameraVideoRecorder` usa câmera e o comentário confirma que não configura microfone; permissão RECORD_AUDIO não existe no Manifest. | **Ausente**. | Consentimento/permissão, captura PCM fora do callback, corte/normalização e import para pad. |
| 44 | Tocar junto, repetindo e desacelerando áudio | Não foi localizado player de áudio externo com loop e time-stretch. | **Ausente na auditoria**. | Player separado do motor MIDI, loop A/B e time-stretch sem alterar pitch. |
| 45 | Afinação de referência ajustável | Pitch bend MIDI existe; não foi localizado ajuste de referência A4 em Hz/centésimos. | **Ausente como afinação global**. | Afinador de referência separado do pitch wheel, aplicado às oito camadas e persistido. |
| 46 | Modo canhoto e tela personalizável | Layout adaptativo e navegação responsiva existem; preferência de espelhamento/personalização não foi localizada. | **Parcial** — responsividade não equivale a modo canhoto. | Preferência de layout, espelhamento de controles e ordem configurável. |
| 47 | Segundo aparelho mostrando repertório | Nenhum transporte/sessão de rede ou tela remota foi localizado. | **Ausente**. | Definir protocolo local seguro, emparelhamento, estado somente leitura e tolerância à perda de rede. |
| 48 | Exportação em faixas e MIDI | Gravação de mix estéreo e vídeo existem; exportação por stems e MIDI não foi localizada. | **Parcial** — mixdown não equivale a stems. | Render offline por camada, export WAV individual e MIDI SMF com tempo/tempo map. |
| 49 | Ajuda offline | Não foi localizado catálogo de ajuda/FAQ local navegável. | **Ausente na auditoria**. | Conteúdo embarcado versionado e busca local sem rede. |
| 50 | Novidades e backup antes de atualizar | Backup manual JSON existe; feed de novidades e lembrete de backup pré-atualização não foram localizados. | **Parcial** — backup manual não cobre aviso/novidades. | Changelog local e fluxo de backup antes de migração relevante, com opção de adiar. |

## Ordem de implementação recomendada

1. **Confiabilidade sem hardware extra:** #6, #11, #12, #14, #29, #31, #35, #36, #38, #39, #40, #42, #45, #46, #49, #50.
2. **Performance e música:** #1, #4, #5, #7, #16, #21, #22, #23, #27.
3. **Integrações/dispositivos:** #24, #32, #33, #43, #44, #47, #48.

## Regras de engenharia

- Cada recurso deve ter implementação real, persistência quando necessária, testes unitários/contratuais e teste de UI quando aplicável.
- Não criar botões que apenas mudam rótulo ou estado sem produzir o resultado anunciado.
- Não inventar suporte do firmware: documentar o que depende do SMK-37 Pro e manter fallback seguro.
- Preservar presets e compatibilidade do schema atual; adicionar migrações versionadas.
- Não fazer permissões invasivas por antecipação: microfone, DND e rede só quando o usuário habilitar a função.
- Não gerar APK até o conjunto aprovado, licenças e validação física.
