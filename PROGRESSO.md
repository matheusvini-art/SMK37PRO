# SMK37 Companion — progresso 4.1.4 candidato

## Implementado nesta revisão de código
- Oito instrumentos melódicos independentes no motor nativo; cada camada usa uma instância de reprodução TinySoundFont separada, compartilhando os dados do SoundFont.
- Volume, pan, mute, solo, programa e oitava por camada.
- Banco dos quatro faders alternando entre camadas 1–4 e 5–8.
- Insert FX por instrumento: Delay, Feedback/Tempo, Reverb, Chorus, Drive, Stereo Width e EQ de três bandas.
- Parâmetros de insert FX armazenados individualmente nos presets e reaplicados ao trocar de preset.
- FX por instrumento e FX master separados em áreas/subabas distintas; o editor de inserts foi dividido em Delay, Ambiência, Modulação e Timbre para reduzir a rolagem e a sobrecarga visual.
- Seleção de instrumento e categoria de FX preservada durante a navegação/recomposição.
- Drum Pads com área dedicada na navegação; a grade 4×4 original e a biblioteca de kits continuam no fluxo.
- Navegação Android separada em Palco, Timbres, Pads, Mixer, Efeitos e Sistema.
- Mixer e Central de Efeitos em destinos independentes; o Mixer não divide mais a tela com editores de FX.
- Central de Efeitos com seleção separada entre FX por camada e FX Master.
- Breakpoints distintos para telefone, tablet em retrato e telas em paisagem.
- QA do mixer corrigido: o teste anterior procurava assinaturas de métodos que não correspondiam aos nomes reais de parâmetro.

## Como esta revisão será validada
O GitHub Actions executa QA de contratos, testes unitários, lint, compilação Android/NDK e inspeção de alinhamento nativo 16 KB antes de disponibilizar os pacotes 4.1.4 (APK de teste, Release APK e AAB de avaliação).

## Ainda depende de validação visual e com hardware real
- Aprendizagem e controle físico dos quatro faders, oito knobs, teclas e botões especiais no SMK-37 Pro.
- Saída P2 do teclado, reconexão USB, fallback do áudio e troca de rota durante reprodução.
- Qualidade sonora dos oito layers e insert FX, equilíbrio de ganho e eventuais artefatos na saída do teclado.
- Latência medida em aparelho real, estabilidade em sessão longa, LEDs/RGB e compatibilidade do firmware.
- Capturas e revisão visual em Samsung M34 e tablet em retrato/paisagem; compilação sem erro não substitui essa validação.
- Teste da gravação de áudio/vídeo e sincronismo com o motor de áudio digital.
- Assinatura permanente, AAB de produção, auditoria completa de licenças, política de privacidade e Data Safety para publicação comercial.

## Limite de distribuição
Esta versão é candidata de avaliação, não uma versão comercial assinada. Não será anunciada como release comercial até passar a compilação e os testes físicos essenciais. O build de teste do GitHub Actions não substitui um APK assinado com a chave permanente de produção.
