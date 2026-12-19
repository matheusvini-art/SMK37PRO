# SMK37 STUDIO — WINDOWS 10 / 11

Versão para Windows do SMK37 Companion Pro. Desenvolvida para o M-VAVE SMK-37 Pro conectado por um único cabo USB-C.

## Interface

A interface usa a nova organização SMK37 Studio, com navegação lateral, barra superior unificada e áreas de trabalho adaptáveis:

- **MIXER:** quatro canais de performance, volumes e transposição.
- **TIMBRES:** biblioteca SoundFont, seleção de preset, transposição e teclado virtual de 37 teclas.
- **EFEITOS:** equalizador, delay, reverb, chorus, drive e largura estéreo.
- **PADS:** matriz de 16 pads com mapeamento General MIDI.
- **RGB:** controle das 16 luzes do SMK-37, cor individual por pad, seletor de cor, aplicar cor a todos e efeitos Estático, Reativo ao Toque, Onda, Arco-íris e Pulso BPM. O envio usa MIDI SysEx com pacotes espaçados para respeitar a comunicação do teclado.

A barra superior concentra conexão, saída de áudio, preset ativo e teste de áudio. A faixa de presets rápidos oferece **Stage Default** e **Live Beat & Synth**. A navegação lateral mantém Mixer, Timbres, Efeitos, Pads e RGB acessíveis sem duplicar abas.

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

- Aplicativo Windows 10/11, arquitetura x64.\n- Layout redesenhado com barra superior, navegação lateral e área de trabalho principal.\n- A interface mantém o motor de áudio/MIDI separado da camada visual.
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
