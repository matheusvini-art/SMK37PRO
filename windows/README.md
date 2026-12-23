# SMK37 STUDIO — WINDOWS 10 / 11

Aplicativo SMK37 Studio para Windows 10/11, parte do projeto SMK37 Companion Pro e desenvolvido para o controlador M-VAVE SMK-37 Pro. O nome identifica este projeto de software; não declara endosso comercial ou certificação da fabricante.

## Interface — mesma experiência do aplicativo mobile

O aplicativo Windows segue o **SMK37 Studio mobile-first**. A ordem, os nomes, a identidade visual, a hierarquia e a função das áreas são as mesmas do Android; no computador, a navegação usa uma barra lateral e os painéis aproveitam a largura maior. O layout muda de proporção, não de conceito.

A barra global mantém a marca, o estado MIDI, a cena ativa e o favorito. As ações de teste/parada pertencem ao **Palco**; a escolha da saída de áudio fica em **Sistema**, como no fluxo mobile.

As sete áreas oficiais são:

- **PALCO:** cena ativa, som principal, atalhos para os módulos, volume master, teste/parada e teclado virtual de 37 teclas.
- **TIMBRES:** banco SoundFont, seleção do timbre, transposição e teclado virtual.
- **PADS:** matriz de 16 pads, kit ativo, samples e efeitos de transição.
- **MIXER:** oito camadas reais de instrumento, com volume, pan, mute/solo, oitava, bancos 1–4/5–8 e quatro faders físicos mapeáveis.
- **EFEITOS:** insert independente por camada (delay, reverb, chorus, drive, largura estéreo e EQ) e barramento Master separado.
- **RGB:** preview físico 2×8, cor individual por pad, catálogo de animações, BPM e envio MIDI SysEx.
- **SISTEMA:** estado da conexão MIDI, seleção/teste da saída de áudio e preferências locais.

A paleta, as cores dos 16 pads e os estados selecionados seguem os tokens do tema Android. O Windows usa cards e grades mais largos, preservando a mesma ordem de leitura e as mesmas ações.

### Diferenças funcionais conhecidas em relação ao Android

A equivalência visual não deve esconder recursos que ainda não foram portados:

- O motor Windows agora implementa oito sintetizadores/camadas independentes e insert FX por instrumento; a validação automática de compilação está em andamento e o teste físico de áudio/MIDI ainda é necessário.
- O Studio de gravação de vídeo + áudio interno e o backup/importação completos ainda não estão disponíveis no Windows.
- O editor avançado de pads, catálogo completo de packs/favoritos SoundFont e todos os timbres/geradores exclusivos do Android ainda não foram portados integralmente.

Esses itens são lacunas funcionais, não mudanças de layout. Não devem aparecer como controles ativos até serem implementados e validados.

## Drum Pads — biblioteca de kits

A tela **PADS** agora oferece os 23 nomes de kits do catálogo Android, com seleção persistente no arquivo SMK37Pro.ini, rótulos específicos nos 16 pads e a mesma entrada MIDI do canal 10. A seleção também altera o banco/programa de percussão do SoundFont.

Os seguintes bancos acompanham o pacote Windows: **Virtuosity Jazz — Live**, **Urban 808 — CC0** e **House Core — CC0**, com 16 WAVs cada. Além deles, **Worship Atmos** e **Booms & Transitions Pro** agora usam os geradores de efeitos longos portados do aplicativo Android: booms cinematográficos, thunder, risers, reverse hits, swells, shimmer, build rolls e crash cymbal com cauda longa. O kit Worship Atmos oferece o **Eagle Call** e a versão **Eagle Echo** nos pads 11 e 12, e o **Wide Crash** no pad 15. Booms & Transitions também oferece o Eagle Call no pad 11 e o crash de abertura no pad 12. Os efeitos são disparados diretamente pelos pads virtuais ou físicos e não alteram o timbre das oito camadas de teclado.

Os kits **Worship FX**, **Trap 808**, **Stage Drums Pro**, **Chromatic Pads** e **Booms & Transitions Pro** aparecem no catálogo e usam o fallback de percussão SoundFont no Windows nesta versão. Os sons sintetizados internamente pelo motor Android ainda não foram portados integralmente para o Windows. **Worship · Morada WAV Pack** e **Estações · Dunamis WAVs** aparecem como slots de catálogo. A importação de um kit próprio com 16 arquivos WAV já está disponível na tela PADS.

## Importar um kit próprio de 16 pads

1. Prepare uma pasta com os arquivos `pad01.wav` até `pad16.wav`.
2. Use arquivos WAV PCM 16-bit, mono ou estéreo, com os 16 arquivos presentes.
3. Em **PADS**, clique em **IMPORTAR PACK WAV · 16 PADS**.
4. Selecione o arquivo `pad01.wav` dentro da pasta; os outros quinze arquivos serão carregados automaticamente.
5. O caminho e o nome do kit ficam salvos localmente. Depois, você pode reativá-lo pelo seletor de kits ou substituí-lo.

O banco é trocado sem invalidar samples que já estejam tocando. A edição individual de parâmetros por pad ainda é uma etapa separada de paridade.

## Layers e MIDI Learn físico

As oito camadas são independentes: **Piano Principal**, **Pad / Ambiência**, **Piano Elétrico**, **Baixo**, **Cordas**, **Coral**, **Órgão** e **Atmosfera**. Cada uma tem sintetizador, timbre/programa, volume, pan, mute/solo, oitava e insert FX próprios. Na tela **MIXER**, use os bancos **1–4** e **5–8**. Os quatro faders físicos podem ser vinculados a qualquer camada, com mapeamento MIDI CC persistido.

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
- Oito camadas independentes de timbre para cada nota do teclado, renderizadas em sintetizadores isolados.
- Sustain, pitch bend, modulação e mensagens CC encaminhados às oito camadas; volume/pan, mute/solo e FX insert permanecem independentes por instrumento.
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

**O contador MIDI aumenta, mas não há som:** confirme que o SoundFont foi carregado (por padrão, GeneralUser GS), que o volume geral e a camada Piano Principal não está zerada e que a saída selecionada é a do SMK-37 Pro.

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
