# SMK37 Companion — revisão de UX/UI 4.1.5

## Conceito do produto
O SMK-37 Pro funciona como controlador MIDI físico; o aplicativo gera os timbres, camadas, efeitos e sons dos pads. O objetivo é uma estação musical digital para apresentações, com saída preferencial pelo áudio USB do SMK e fallback de áudio do Android.

## Estrutura de navegação
- Palco: áreas distintas para Apresentação e Ferramentas Musicais.
- Timbres: subáreas Biblioteca, Packs de Estilo e Teclado Virtual.
- Pads: subáreas Matriz de Performance 4×4 e Kits e Samples.
- Mixer: oito camadas com bancos físicos de faders e controles individuais.
- Efeitos: área independente do Mixer, com FX por camada e FX Master.
- Sistema: quatro áreas — Áudio, MIDI, RGB e Dados/Licenças.

## Refinamento visual
- Navegação Material 3 adaptativa, com item selecionado, rótulos e alvos de toque maiores.
- Hierarquia tipográfica, títulos de tela e introduções de seção padronizados.
- Paleta de superfícies azul-marinho/grafite com acentos de ação consistentes.
- Cartões, bordas, raios e espaçamentos revisados para todas as áreas.
- Mixer com grades responsivas de uma, duas ou quatro colunas conforme a largura.
- Seleções e filtros de subáreas preservados com rememberSaveable.
- RGB separado entre catálogo de animações e editor de cores dos pads; editor visual em matriz 4×4.

## Recursos musicais preservados
- Oito camadas independentes, com volume, pan, mute, solo, programa e oitava.
- Quatro faders com bancos 1–4 e 5–8.
- Insert FX por camada e processamento master.
- Drum Pads 4×4 com biblioteca de kits, WAVs personalizados e controles individuais.
- Aprendizado MIDI, recuperação da rota USB de áudio, diagnóstico e backup.

## Validação automatizada
A execução 4.1.5 deverá realizar QA de contratos, testes unitários, lint, build Android/NDK para APK instalável e Release APK/AAB, além das verificações de alinhamento nativo e metadados do pacote. Os contratos incluem a separação de áreas, preservação dos 16 pads e layout responsivo do mixer.

## Validação ainda necessária em aparelhos reais
- Revisão visual renderizada em Samsung M34 e tablet, em retrato e paisagem.
- Teste com o SMK-37 Pro: teclas, faders, knobs, MIDI Learn, pads e RGB.
- Confirmar som na saída P2 do SMK, reconexão USB, fallback Android e latência real.
- Confirmar ausência de notas duplicadas e artefatos em sessões longas.
- Testar gravação de vídeo com áudio digital interno e sincronismo.
- Auditoria de licenças, política de privacidade, Data Safety e assinatura permanente para distribuição comercial.

## Limite da entrega
Build verde e APK/AAB gerados não provam, isoladamente, a experiência visual nos aparelhos nem o funcionamento elétrico do hardware. Sem os quatro GitHub Actions Secrets `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` e `KEY_PASSWORD`, o Release APK/AAB são pacotes de avaliação sem assinatura permanente, e não arquivos prontos para Play Store.
