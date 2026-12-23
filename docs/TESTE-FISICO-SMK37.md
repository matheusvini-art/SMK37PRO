# Checklist de validação física — SMK37 Studio

Este checklist serve para validar a compilação no equipamento real. Marque cada item somente depois de executar o teste no aparelho e registre o resultado, a versão do app e o modelo do dispositivo. **Não considere um teste aprovado apenas porque o APK compilou ou a tela aparece.**

## Identificação do teste

- Data:
- Versão do aplicativo:
- Modelo do telefone/tablet:
- Versão do Android:
- Modelo/firmware do controlador:
- Tipo de cabo/adaptador USB:
- Resultado geral: ☐ Aprovado ☐ Aprovado com ressalvas ☐ Reprovado

## 1. Instalação e navegação

- [ ] Instalação limpa abre sem travar.
- [ ] Atualização sobre a versão anterior mantém os dados que deveriam ser preservados.
- [ ] Todas as áreas principais abrem: Palco, Timbres, Pads, Mixer, Efeitos e Sistema.
- [ ] Não há textos cortados, sobreposição ou controles fora da tela.
- [ ] O celular funciona em retrato e paisagem.
- [ ] O tablet funciona em retrato e paisagem.
- [ ] Os controles principais têm área de toque confortável.
- [ ] A seleção de timbre/cena fica clara e corresponde ao som ativo.

## 2. USB e MIDI

- [ ] O controlador é detectado ao conectar por USB.
- [ ] As 37 teclas enviam notas corretas.
- [ ] Pressionar e soltar teclas encerra as notas corretamente.
- [ ] Notas simultâneas funcionam sem cortes inesperados.
- [ ] Não há som duplicado ao tocar uma única tecla.
- [ ] Desconectar e reconectar o USB recupera a conexão MIDI.
- [ ] O botão de parada de emergência encerra notas presas.
- [ ] O MIDI Learn identifica a porta, o canal e o controle esperado.
- [ ] Faders e knobs podem ser aprendidos, salvos e restaurados.
- [ ] Controles não alteram parâmetros diferentes daqueles que foram atribuídos.

Anote qualquer controle físico que envie um valor incorreto ou dispare uma nota inesperada:

## 3. Áudio e rota de saída

- [ ] O Android identifica o SMK-37 Pro como dispositivo USB compatível.
- [ ] A rota de áudio selecionada aparece corretamente no diagnóstico.
- [ ] O som do aplicativo chega à saída P2 do controlador.
- [ ] O áudio permanece estável enquanto o MIDI é utilizado.
- [ ] Desconectar o USB leva a uma rota de áudio Android funcional, quando disponível.
- [ ] Reconectar o controlador recupera a rota USB sem exigir reinicialização do telefone.
- [ ] O controle de reinício da engine recupera o áudio quando necessário.
- [ ] Outros aplicativos de áudio do Android continuam funcionando após conectar/desconectar o controlador.
- [ ] Não há estalos, interrupções, notas presas ou duplicação durante uma sessão prolongada.

Registre a rota exibida, a taxa de amostragem e qualquer mensagem de diagnóstico:

## 4. Timbres, camadas e mixer

- [ ] A biblioteca SoundFont abre e carrega os timbres disponíveis.
- [ ] Favoritos e categorias funcionam.
- [ ] O teclado virtual produz notas e feedback visual.
- [ ] As oito camadas podem ser configuradas independentemente.
- [ ] Volume, oitava, pan, mute e solo correspondem à camada selecionada.
- [ ] Os bancos de faders 1–4 e 5–8 controlam as camadas esperadas.
- [ ] As atribuições permanecem corretas após salvar e reabrir uma cena.
- [ ] O timbre selecionado é identificado sem ambiguidade.

## 5. Efeitos

- [ ] Reverb responde sem gerar duplicação de notas.
- [ ] Delay responde ao tempo, feedback e mix configurados.
- [ ] Chorus, Drive, EQ e largura estéreo respondem aos controles disponíveis.
- [ ] Efeitos por camada não alteram camadas não selecionadas.
- [ ] Efeitos master atuam no conjunto conforme esperado.
- [ ] Bypass, cenas e sincronismo de BPM apresentam estado visual correto.

## 6. Drum pads e kits

- [ ] Os 16 pads aparecem na matriz.
- [ ] Cada pad físico aciona o pad correspondente no aplicativo.
- [ ] Cada pad virtual aciona o som correspondente no aplicativo.
- [ ] Os 16 pads físicos/virtuais apresentam feedback visual correto.
- [ ] Kits e packs carregam os samples esperados.
- [ ] É possível atribuir um WAV individual a um pad.
- [ ] Volume, trim, normalização e modo de reprodução funcionam.
- [ ] Pads sustentados/ambientes se comportam conforme o modo configurado.
- [ ] As configurações permanecem salvas ao reabrir o kit/cena.

## 7. RGB do controlador

- [ ] Os 16 LEDs físicos respondem aos comandos do aplicativo.
- [ ] Cores individuais correspondem aos pads selecionados.
- [ ] Animações enviam os padrões esperados ao hardware.
- [ ] Modos com intervalos apagados realmente produzem períodos escuros.
- [ ] Velocidade/BPM e seleção de animação são aplicados corretamente.
- [ ] O preview da tela corresponde ao comportamento observado no controlador.

## 8. Studio e gravação

- [ ] A permissão da câmera é solicitada apenas quando necessária.
- [ ] A prévia da câmera funciona no modo de vídeo.
- [ ] O modo de gravação selecionado fica claro.
- [ ] O vídeo, quando gravado, contém o áudio digital do aplicativo conforme anunciado.
- [ ] Áudio e vídeo permanecem sincronizados.
- [ ] Pausar, retomar, parar, salvar e compartilhar funcionam.
- [ ] O arquivo exportado abre em outro aplicativo/dispositivo.

Se alguma dessas opções não estiver implementada na compilação testada, marque como pendente e registre a versão — não como falha do aparelho.

## 9. Estabilidade

- [ ] Navegar entre áreas não interrompe notas ou deixa controles presos.
- [ ] Abrir/fechar menus e diálogos não bloqueia o áudio.
- [ ] Alternar entre retrato e paisagem não perde o estado de forma inesperada.
- [ ] Bloquear/desbloquear a tela não deixa o motor de áudio em estado inválido.
- [ ] Uma sessão prolongada não apresenta duplicações, travamentos ou aumento anormal de latência.
- [ ] Encerrar e reabrir o aplicativo restaura as configurações salvas.

## Registro de falhas

Para cada falha, registre:

- **Tela/recurso:**
- **Etapas para reproduzir:**
- **Resultado esperado:**
- **Resultado observado:**
- **Acontece sempre ou ocasionalmente?**
- **Mensagem de diagnóstico/log, se disponível:**

## Critério para considerar pronto para distribuição

A compilação automatizada deve estar verde, os principais caminhos devem ser testados nos fatores de forma suportados e os testes físicos de MIDI/áudio devem estar aprovados no SMK-37 Pro. Qualquer limitação conhecida deve aparecer nas notas da versão. Um teste pendente não deve ser anunciado como aprovado.
