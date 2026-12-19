# SMK-37 PRO Studio — Windows

Aplicativo Windows 10 x64 independente da versão Android.

## O que esta primeira compilação implementa

- Entrada MIDI USB via API nativa WinMM, com detecção do dispositivo SMK-37 Pro.
- Saída de áudio USB via WASAPI usando o endpoint de áudio do Windows. O app procura automaticamente por SMK-37 Pro e permite escolher outra saída na lista.
- Motor de síntese polifônico com SoundFont 2 (SF2) usando TinySoundFont.
- Som de teste interno simples enquanto nenhum SF2 é carregado.
- 16 pads (notas MIDI 36–51 no canal 10).
- Teclado virtual de três oitavas para testar o motor sem o controlador.
- Sustain, pitch bend, volume MIDI e troca de programa MIDI encaminhados ao sintetizador.
- Buffer solicitado inicialmente em 128 frames a 48 kHz, em WASAPI compartilhado. O tamanho real é negociado pelo Windows e pelo driver.
- Botão **Testar áudio** para emitir um tom de referência independente do teclado.
- Indicadores de diagnóstico: total de mensagens MIDI, notas recebidas, callbacks de áudio e pico de saída.
- Foto de destaque na tela inicial do aplicativo.

## Instalação e uso

1. Conecte o SMK-37 Pro ao PC pelo cabo USB-C.
2. No Windows, confirme que aparecem os dispositivos MIDI e de áudio SMK-37 Pro.
3. Extraia o ZIP e execute SMK37Pro.exe.
4. Na seção Saída de áudio USB, escolha SMK-37 Pro e clique em Aplicar saída. O áudio deve sair pelo conector P2 do teclado.
5. Clique em **Testar áudio**. Você deve ouvir um tom no P2 do SMK-37 e ver o contador de blocos de áudio aumentar.
6. Toque uma tecla física. O contador de mensagens/notas MIDI deve aumentar; se aumentar mas não houver som, confira se o SoundFont está carregado e se a saída selecionada é o SMK-37.
7. Em Entrada MIDI, escolha SMK-37 Pro e clique em Conectar (o app também tenta conectar automaticamente).
8. Clique em Carregar SoundFont (.SF2) e selecione um arquivo SF2 de sua propriedade.

### Diagnóstico rápido
- Clique em **Testar áudio**. O contador de blocos de áudio deve aumentar e o tom de referência deve sair pela saída selecionada.
- Toque uma tecla do SMK-37. O contador de eventos/notas MIDI deve aumentar.
- Se o contador MIDI não mudar, confira a entrada selecionada e clique em Atualizar/Conectar.
- Se o contador MIDI aumentar, mas não houver som, use Testar áudio para validar a saída USB e confirme que um SF2 foi carregado para obter timbres musicais.

## Importante

- O aplicativo não inclui SoundFonts comerciais ou arquivos de timbre de terceiros. Para timbres realistas, carregue um SF2 que você tenha direito de usar.
- O som de teste interno serve para verificar o caminho MIDI/áudio; não substitui um piano SF2 de qualidade.
- Não é correto prometer latência zero: a latência depende do driver, do endpoint USB de áudio do SMK-37, do Windows e do buffer. A meta é baixa latência e estabilidade; é necessário validar tocando no seu PC.
- Se o SMK-37 Pro não aparecer como saída de áudio, verifique o cabo USB, o reconhecimento do dispositivo no Windows e a seleção de saída do sistema.
- A troca de SoundFont mantém o sintetizador anterior vivo até o encerramento do app para evitar liberar memória enquanto o callback de áudio o utiliza. Fechar e reabrir o app libera os SF2 carregados durante a sessão.

## Build

Requer Visual Studio 2022 Build Tools e CMake 3.24+. O CMake baixa miniaudio.h e tsf.h no momento da compilação.

    cmake -S . -B build -G "Visual Studio 17 2022" -A x64
    cmake --build build --config Release

## Licenças de dependências

- miniaudio: domínio público / MIT-0.
- TinySoundFont: MIT.
- Os avisos e textos de licença acompanham o pacote em THIRD-PARTY-NOTICES.txt.


Interface and functionality parity with the current Android Companion is being aligned in a dedicated Windows build.
