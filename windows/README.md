# SMK37 STUDIO — WINDOWS 10 / 11

Versão para Windows do SMK37 Companion Pro. Desenvolvida para o M-VAVE SMK-37 Pro conectado por um único cabo USB-C.

## Interface — mesma experiência do aplicativo mobile

O aplicativo Windows segue o **SMK37 Studio mobile-first**. A ordem, os nomes, a identidade visual, a hierarquia e a função das áreas são as mesmas do Android; no computador, a navegação usa uma barra lateral e os painéis aproveitam a largura maior. O layout muda de proporção, não de conceito.

A barra global mantém a marca, o estado MIDI, a cena ativa e o favorito. As ações de teste/parada pertencem ao **Palco**; a escolha da saída de áudio fica em **Sistema**, como no fluxo mobile.

As sete áreas oficiais são:

- **PALCO:** cena ativa, som principal, atalhos para os módulos, volume master, teste/parada e teclado virtual de 37 teclas.
- **TIMBRES:** banco SoundFont, seleção do timbre, transposição e teclado virtual.
- **PADS:** matriz de 16 pads, kit ativo, samples e efeitos de transição.
- **MIXER:** quatro canais de som disponíveis nesta versão Windows, com volume e MIDI Learn de faders.
- **EFEITOS:** equalizador, delay, reverb, chorus, drive e largura estéreo.
- **RGB:** preview físico 2×8, cor individual por pad, catálogo de animações, BPM e envio MIDI SysEx.
- **SISTEMA:** estado da conexão MIDI, seleção/teste da saída de áudio e preferências locais.

A paleta, as cores dos 16 pads e os estados selecionados seguem os tokens do tema Android. O Windows usa cards e grades mais largos, preservando a mesma ordem de leitura e as mesmas ações.

### Diferenças funcionais conhecidas em relação ao Android

A equivalência visual não deve esconder recursos que ainda não foram portados:

- O Android possui oito camadas de performance; esta versão Windows oferece quatro camadas independentes.
- O Studio de gravação de vídeo + áudio interno e o backup/importação completos ainda não estão disponíveis no Windows.
- O importador de packs WAV por pasta também não está disponível; os kits que já acompanham o ZIP continuam utilizáveis.
- Os sons e efeitos construídos apenas no motor Android não estão todos disponíveis na versão Windows.

Esses itens são lacunas funcionais, não mudanças de layout. Não devem aparecer como controles ativos até serem implementados e validados.

## Drum Pads — biblioteca de kits

A tela **PADS** agora oferece os 23 nomes de kits do catálogo Android, com seleção persistente no arquivo SMK37Pro.ini, rótulos específicos nos 16 pads e a mesma entrada MIDI do canal 10. A seleção também altera o banco/programa de percussão do SoundFont.

Os seguintes bancos acompanham o pacote Windows: **Virtuosity Jazz — Live**, **Urban 808 — CC0** e **House Core — CC0**, com 16 WAVs cada. Além deles, **Worship Atmos** e **Booms & Transitions Pro** agora usam os geradores de efeitos longos portados do aplicativo Android: booms cinematográficos, thunder, risers, reverse hits, swells, shimmer, build rolls e crash cymbal com cauda longa. O kit Worship Atmos oferece o **Eagle Call** e a versão **Eagle Echo** nos pads 11 e 12, e o **Wide Crash** no pad 15. Booms & Transitions também oferece o Eagle Call no pad 11 e o crash de abertura no pad 12. Os efeitos são disparados diretamente pelos pads virtuais ou físicos e não alteram o timbre dos quatro camadas de teclado.

Os kits **Worship FX**, **Trap 808**, **Stage Drums Pro**, **Chromatic Pads** e **Booms & Transitions Pro** aparecem no catálogo e usam o fallback de percussão SoundFont no Windows nesta versão. Os sons sintetizados internamente pelo motor Android ainda não foram portados integralmente para o Windows. **Worship · Morada WAV Pack** e **Estações · Dunamis WAVs** aparecem como slots de catálogo; os WAVs personalizados desses packs precisam ser adicionados pelo usuário e ainda não existe importador de pastas dedicado na versão Windows.

## Layers e MIDI Learn físico

As quatro camadas são independentes: **Piano Principal**, **Pad / Ambiência**, **Piano Elétrico** e **Baixo / Camada**. Na tela **MIXER**, selecione o botão de instrumento de cada layer para escolher seu preset. O áudio das teclas físicas é enviado às quatro camadas, com volumes, oitavas e timbres independentes.

Para vincular um fader físico do SMK-37 a um layer:

1. Abra **MIXER** e localize a camada desejada, por exemplo **Piano Principal**.
2. Clique em **APRENDER FADER FÍSICO** nessa camada.
3. Mova o fader físico do SMK-37. O programa captura o MIDI CC recebido.
4. O vínculo fica salvo no arquivo SMK37Pro.ini. Ao mover esse controle novamente, o volume do layer escolhido acompanha o valor MIDI recebido.

Um mesmo CC não fica atribuído a dois layers simultaneamente. A captura usa CCs de 0 a 119, exceto CC64 (sustain), para evitar conflito com a função de pedal.

## Áudio e MIDI

- Entrada MIDI USB por WinMM.
- Saída de áudio USB por WASAPI compartilhado.
- Configuração inicial de 48 kHz com pedido de buffer de 128 frames; o Windows e o endpoint definem o período efetivo.
- Quatro camadas independentes de timbre para cada nota do teclado.
- Sustain, pitch bend, modulação e mensagens CC encaminhados às camadas.
- Pads no canal MIDI 10, com mapeamento General MIDI de 16 posições.
- Indicadores inferiores de atividade MIDI e áudio.
- Botão **TESTAR ÁUDIO** para emitir um tom de referência sem depender das teclas.
- Melodia original de boas-vindas reproduzida uma vez ao iniciar o aplicativo, pela saída WASAPI selecionada. A opção pode ser ligada/desligada na aba **RGB** e fica salva no `SMK37Pro.ini`.

O **GeneralUser GS SoundFont** já acompanha o pacote e é carregado automaticamente na inicialização. Você não precisa procurar um arquivo SF2 para começar. O botão **CARREGAR SF2** permite trocar por outro arquivo compatível.

## Instalação e primeiro uso

1. Extraia todo o conteúdo do ZIP para uma pasta. Não execute o EXE de dentro do arquivo compactado.
2. Ligue o SMK-37 Pro e conecte o cabo USB-C ao computador.
3. Abra SMK37Pro.exe.
4. No topo, clique em **USB MIDI · CONECTAR** e selecione **SMK-37 Pro**. Se não aparecer, use **Atualizar dispositivos** e tente novamente.
5. Clique em **SAÍDA DE ÁUDIO USB** e selecione **SMK-37 Pro**. Se o Windows mostrar outro nome para o endpoint USB do teclado, selecione esse endpoint.
6. Clique em **TESTAR ÁUDIO**. O tom deve sair pelo conector P2 do SMK-37 Pro.
7. Toque uma tecla física. O contador MIDI no rodapé deve aumentar e o som deve sair pelo P2 do teclado.
8. Use as abas **MIXER**, **TIMBRES**, **EFEITOS** e **PADS** para configurar a performance.

## Diagnóstico

**O tom de teste não sai pelo P2:** abra o menu de saída e confira se escolheu o endpoint de áudio do SMK-37 Pro. O Windows precisa listar o teclado também como dispositivo de áudio, não apenas como MIDI.

**O tom de teste funciona, mas as teclas não tocam:** confira se a entrada MIDI está conectada e observe o contador MIDI no rodapé. Se ele permanecer parado, atualize a lista de dispositivos e conecte a entrada correta.

**O contador MIDI aumenta, mas não há som:** confirme que o SoundFont foi carregado (por padrão, GeneralUser GS), que o volume geral e a camada MAIN PIANO não estão zerados e que a saída selecionada é a do SMK-37 Pro.

## RGB e compatibilidade do protocolo

O controle RGB utiliza os campos SysEx capturados para o SMK-37 Pro v15 e reproduz os 60 modos e padrões do aplicativo Android, incluindo efeitos reativos aos pads físicos do canal 10. O formato não é publicado pelo fabricante; por isso, a compatibilidade com outros firmwares, revisões Elite e configurações modificadas não está confirmada. Conecte a saída MIDI correspondente ao SMK-37 Pro e use **ENVIAR MIDI RGB** para aplicar as cores atuais. O Windows pode enumerar a entrada e a saída MIDI com nomes diferentes.

## Compatibilidade e observações

- Aplicativo Windows 10/11, arquitetura x64.
- Layout redesenhado com barra superior, navegação lateral e área de trabalho principal.\n- A interface mantém o motor de áudio/MIDI separado da camada visual.
- A conexão USB MIDI class-compliant do SMK-37 Pro não exige driver MIDI adicional.
- O caminho de áudio depende do endpoint de áudio USB do teclado estar enumerado pelo Windows.
- Não existe promessa de latência zero. O resultado depende do driver, do período de áudio negociado pelo Windows, do dispositivo e do estado do sistema.
- A compilação automatizada valida o executável e o pacote, mas a latência e o áudio físico precisam ser conferidos no computador e no teclado reais.
- Para obter o som pelo P2 do SMK-37 Pro, mantenha a saída de áudio do aplicativo selecionada no próprio teclado.

## Conteúdo do pacote

- SMK37Pro.exe
- assets/smk37-studio.jpg — imagem da tela inicial
- assets/SoundFonts/GeneralUser-GS.sf2 — SoundFont incluído
- assets/SoundFonts/GeneralUser-GS-LICENSE.txt
- THIRD-PARTY-NOTICES.txt
- PHOTO-CREDIT.txt
