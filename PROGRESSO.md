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
- O importador Windows de packs WAV está implementado: seleciona `pad01.wav`, valida a pasta de `pad01.wav` até `pad16.wav` e restaura o kit personalizado na próxima inicialização.
- O catálogo de packs/favoritos, geradores de pads, editor avançado de pads, importação WAV, gravação e backup ainda não têm paridade funcional completa no Windows.
- Os oito insert FX independentes, os bancos de fader e o importador de WAV têm contratos automáticos; o carregamento de bancos é feito por troca atômica para não invalidar samples que estejam tocando.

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
- A compilação Windows anterior passou para a navegação e shell. A ampliação do Windows para oito camadas e FX independentes foi integrada à `main`. A branch `smk37-studio-product-parity-20261223` está fechando o importador de kits WAV e o alinhamento da identidade SMK37 Studio; as novas execuções de CI ainda precisam passar.

Consulte as execuções atuais:
- [Android CI](https://github.com/matheusvini-art/SMK37PRO/actions/workflows/android.yml?query=branch%3Asmk37-studio-product-parity-20261223)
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
