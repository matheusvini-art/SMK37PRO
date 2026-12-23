# SMK37 Companion — PROGRESSO 4.0.3 RC1

## Alterações desta revisão
- Volume editável no mixer, pan estéreo por layer, mute e solo.
- Mute prevalece; havendo solo, camadas não soladas são silenciadas.
- Ganho suavizado no callback Oboe em ~30 ms; handlers de UI/MIDI atualizam apenas alvos atômicos.
- Pan/mute/solo salvos no preset e restaurados ao trocar de preset.
- Testes de serialização, pan, mute/solo e contratos de JNI/C++.
- Versão atualizada para 4.0.3 / versionCode 39.

## Inventário detalhado
| Função | Estado | Verificação atual | Pendências físicas/arquiteturais |
|---|---|---|---|
| USB MIDI e reconexão | Implementado na base | Backoff, anti-duplicação de abertura, logs/contratos | Teste real de desconectar/reconectar |
| 37 teclas Note On/Off e velocity | Caminho MIDI existe | Roteamento ao motor | Capturar todas as notas/velocity no SMK |
| Polifonia 64 vozes | Não confirmada | Sem medição atual | Medir limite real, CPU e cortes |
| Sustain/pitch bend | Parcial | Tratamento genérico MIDI | Capturar CC, polaridade e range físicos |
| Mod Wheel | Implementada via CC1 | LFO de vibrato no motor | Confirmar CC e curva do hardware |
| 16 Drum Pads | Implementados | Grade, WAV customizado, kits, hold/loop | Testar todos os pads físicos |
| Packs de drums | Parcial | GM, WAV e sons sintetizados cadastrados | Escuta crítica, licenças e consistência |
| RGB/cores por pad | Implementados em código | Protocol builders e fila serializada | Confirmar firmware, brilho e cor física |
| Animações RGB | Vários modos no código | Quadros e cadence de envio | Teste físico e prioridade contra áudio |
| Volume F1–F4 | Implementado | CC para volume da camada | Confirmar controle físico |
| Pan por layer | **Implementado nesta revisão** | TinySoundFont API, JNI, UI e preset | Ouvir L/C/R na saída P2/telefone |
| Mute por layer | **Implementado nesta revisão** | Política e rampa de ganho | Testar mute/retorno sem clique |
| Solo por layer | **Implementado nesta revisão** | Solo múltiplo e mute prioritário | Testar no teclado |
| Programa/oitava por layer | Implementado | Mudanças de patch/preset | Escutar catálogo, confirmar fallback e nota presa |
| Preview e troca sem cortar notas | Parcial | Seleção de timbre existe | Preview/confirmar e troca sem cortar vozes |
| Banco Faders 5–8 | **Não implementado** | Motor possui quatro canais | Ampliar o modelo de camadas real |
| FX independentes por layer | **Não implementado** | FX atual é bus master | Criar buses de efeitos por canal |
| FX temporário no fader/retorno | **Não implementado** | CC atualmente controla volume | State machine, limiar/debounce e retorno suave |
| FX master e cenas | Implementados | Delay/reverb/chorus/drive/stereo/EQ parametrizados | Escuta crítica, clipping e fase |
| Modo Show/setlists | Parcial | setlistName, showOrder, reordenação | Proteção de edição e troca sem cortar notas |
| BPM/tap tempo | App-side presente | BPM e divisões no código | Teste de sincronismo real |
| ARP/Note Repeat/Scale/Chord | App-side implementado | Processadores e testes | Teste real de transição e nota presa |
| Sequenciador 8×64 | Modelo/playback no app | Matriz serializável e handlers | Timing, edição em playback e CPU |
| Botões físicos ARP/Scale/Chord/Sequencer | Protocolo não confirmado | Sem comando físico presumido | Captura MIDI/SysEx de cada botão |
| Knobs K1–K8 | MIDI Learn e ações globais | Estado/bindings no código | Corrigir instabilidade relatada e capturar knobs |
| Pedal/transpose/octave físicos | Parcial | Pass-through e funções app-side | Capturar mensagens reais |
| Áudio USB/P2 e fallback | Implementados em código | DeviceCallback/seleção de rota | Confirmar P2, fallback e troca durante playback |
| Bluetooth | MIDI pode operar via BLE | Áudio Bluetooth não presumido no SMK | Confirmar aviso/rota do celular |
| Latência <20 ms | Não medida | Oboe LowLatency solicitado | Medição por dispositivo; 20 ms é meta |
| Audio focus/retomada | Parcial | Foco compartilhado/refresh de rota | Testar chamadas, apps concorrentes e 30 min |
| Gravação digital | Implementada em código | Ring buffer PCM e Recorder | Validar sincronismo, arquivo e lifecycle |
| Backup/importação | Implementados | JSON/DataStore | Testar presets antigos e arquivo inválido |
| Diagnóstico/export | Implementado | Histórico MIDI/rota/relatório | Testar exportação em aparelho |
| UX mobile/tablet | Parcial | Barra inferior e rail adaptável | M34, tablet, 130% fonte, TalkBack e 60fps |
| Redesign premium completo | Não aprovado | Navegação em quatro áreas existe | Auditoria visual real ainda falta |
| Acessibilidade | Não auditada | Suporte parcial nos componentes | TalkBack, contraste, foco, 48dp e texto ampliado |
| Curadoria de timbres profissionais | Parcial | GeneralUser GS, kits e samples existentes | Piano multicamada e curadoria ainda sem aprovação |
| Licenças de samples | Parcial | LICENSES/créditos de assets identificados | Auditar cada origem e redistribuição comercial |
| APK/AAB de produção | Pendente | CI gera APK debug | Secrets de keystore |
| Play Store/Data Safety/privacidade | Pendente | Documentação parcial | Revisão legal, metadados e publicação |

## Bloqueios de versão comercial
1. Não houve teste físico do SMK nesta sessão: CC/SysEx, P2, RGB, latência e 30 minutos de estabilidade não foram medidos.
2. O motor possui quatro canais. Banco 5–8 e FX por layer exigem ampliar arquitetura de renderização; não serão fingidos com controles.
3. Os FX atuais são master bus.
4. A biblioteca de som atual ainda não prova piano comercial multicamada.
5. AAB/APK de produção dependem de Secrets e keystore.
6. Play Store depende de política final, Data Safety, assets e revisão de licenças.

## Roteiro de QA físico
- Samsung M34: USB, 37 teclas, velocity, sustain, F1–F4, K1–K8, pan L/C/R, mute/solo, 16 pads, P2/fallback, chamadas e gravação.
- Tablet: retrato/paisagem, texto aumentado, pads, sequenciador, mixer e reprodução contínua de 30 min.
- Registrar Android, rota, buffer, latência medida, mensagens MIDI e falhas audíveis.
- Não declarar comercial até resolver os bloqueios e gerar AAB assinado.
