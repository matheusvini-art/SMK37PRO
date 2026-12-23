# LICENSES.md — licenças e créditos

Este arquivo registra as fontes de áudio identificadas no fluxo de compilação do SMK37 Companion. A redistribuição deve respeitar a licença original e os créditos abaixo.

## SoundFont

**GeneralUser GS SoundFont** — projeto GeneralUser GS, versão obtida do commit fixo 684543d5e5efaef08d02be50dcda8d552478fa60.

Fonte: https://github.com/mrbumpy409/GeneralUser-GS

O workflow inclui junto do arquivo GeneralUser-GS.sf2 o texto de licença publicado pelo próprio projeto em documentation/LICENSE.txt. Esse arquivo deve permanecer incluído no pacote e disponível na tela/área de créditos. Consulte o texto de licença incluído para as condições exatas de redistribuição.

## Amostras de áudio dos Drum Pads

### Golden Eagle

- Gravação original: “Golden eagle.ogg”.
- Autor: **Bubulcus**.
- Fonte: https://commons.wikimedia.org/wiki/File:Golden_eagle.ogg
- Licença declarada pelo workflow: **Creative Commons Attribution 3.0 Unported (CC BY 3.0)**.
- Alterações: conversão para WAV mono, 48 kHz; segunda cópia processada com eco/reverb e cauda estendida.

Atribuição: Golden eagle recording by Bubulcus, via Wikimedia Commons, CC BY 3.0. Modified for SMK37 Companion.

### Urban 808 e House Core

- Fonte: https://github.com/octalmusic/octal-samples
- Licença declarada no repositório-fonte e no workflow: **CC0-1.0**.
- Processamento: conversão para WAV mono, 48 kHz, 16-bit PCM, com duração e ganho ajustados.

### Virtuosity Jazz

- Fonte espelhada: https://github.com/backmeupplz/drumkit-kits/tree/main/virtuosity-jazz
- Biblioteca original: Virtuosity Drums, Versilian Studios / Karoryfer Samples.
- Licença declarada pelo repositório-fonte: **CC0**.
- Processamento: conversão para WAV mono, 48 kHz, 16-bit PCM e limite de duração por pad.

## Dependências de software

As bibliotecas Android, Oboe, TinySoundFont e bibliotecas nativas devem manter seus avisos e licenças originais. Antes de uma publicação comercial, gerar/atualizar o inventário completo de dependências a partir dos artefatos efetivamente incluídos no APK/AAB e anexá-lo à versão distribuída.

## Regra de publicação

Não incluir samples com licença NC, origem desconhecida ou extraídos de outro teclado/app. Qualquer novo pack precisa registrar origem, autor, licença, alterações e atribuição antes de ser incluído em uma Release.
