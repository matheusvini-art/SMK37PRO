# SMK37 Studio

**Estação musical digital para o controlador M-VAVE SMK-37 Pro.**

O SMK37 Studio é o aplicativo oficial deste projeto de software para o M-VAVE SMK-37 Pro, com versões Android e Windows e foco em performance MIDI, instrumentos, camadas, efeitos, pads e RGB. A designação oficial refere-se ao projeto SMK37 Studio; não significa parceria, endosso ou certificação da M-VAVE.

[![Android CI](https://github.com/matheusvini-art/SMK37PRO/actions/workflows/android.yml/badge.svg?branch=main)](https://github.com/matheusvini-art/SMK37PRO/actions/workflows/android.yml)
[![Windows Build](https://github.com/matheusvini-art/SMK37PRO/actions/workflows/build-windows.yml/badge.svg?branch=main)](https://github.com/matheusvini-art/SMK37PRO/actions/workflows/build-windows.yml)

---

## Baixar o aplicativo

<details open>
<summary><strong>Android — APK de avaliação</strong></summary>

**[ABRIR COMPILAÇÕES ANDROID E BAIXAR O APK](https://github.com/matheusvini-art/SMK37PRO/actions/workflows/android.yml?query=branch%3Amain)**

1. Abra o link e selecione a execução mais recente da branch `main` com resultado **Success**.
2. Na página da execução, localize a área **Artifacts**.
3. Baixe o arquivo com o nome `SMK37-Companion-<versão>-APK-Test`.
4. Abra o arquivo `.apk` no Android e autorize a instalação quando o sistema solicitar.

O artefato de avaliação é gerado pelo GitHub Actions e fica disponível por **30 dias**. Ele é assinado com uma chave de depuração temporária do ambiente de compilação. Não é uma versão comercial nem um pacote para a Play Store. Como a chave temporária pode mudar entre compilações, talvez seja necessário remover uma instalação de teste anterior antes de instalar outra. Faça backup dos dados locais antes de desinstalar.

</details>

<details>
<summary><strong>Windows 10/11 — pacote x64</strong></summary>

**[ABRIR COMPILAÇÕES WINDOWS E BAIXAR O ZIP](https://github.com/matheusvini-art/SMK37PRO/actions/workflows/build-windows.yml?query=branch%3Amain)**

1. Abra a execução mais recente da branch `main` com resultado **Success**.
2. Em **Artifacts**, baixe `SMK37Pro-Windows-x64`.
3. Extraia o ZIP inteiro para uma pasta.
4. Mantenha a pasta `assets` ao lado do executável.
5. Abra `SMK37Pro.exe`.

O pacote é destinado ao Windows 10/11 x64 e fica disponível por 30 dias como artefato do GitHub Actions. Consulte o [guia de downloads](docs/DOWNLOADS.md) para os primeiros passos e diagnóstico.

</details>

<details>
<summary><strong>Versão oficial — quando publicada</strong></summary>

**[ABRIR A PÁGINA DE RELEASES](https://github.com/matheusvini-art/SMK37PRO/releases/latest)**

Uma versão oficial só será anunciada depois da configuração da chave permanente de assinatura e da confirmação dos testes físicos essenciais. A página de Releases é o local indicado para baixar versões estáveis, com notas de versão e um APK de nome fixo.

</details>

**Estado do código na branch `main`:** versão Android `4.1.8` · `versionCode 48`. O número do pacote pode mudar conforme novas compilações.

Para instruções passo a passo sobre downloads, instalação, atualização e solução de problemas, consulte [Guia de downloads](docs/DOWNLOADS.md).

## O que o projeto oferece

- **Timbres:** biblioteca de instrumentos SoundFont, categorias, favoritos e teclado virtual.
- **Performance:** oito camadas independentes e controle de volume, oitava e atribuição de faders.
- **Pads:** matriz 4×4 com 16 pads, kits, samples WAV e ajustes individuais.
- **Mixer e efeitos:** controles por camada e processamento master.
- **MIDI e hardware:** conexão USB, aprendizado de controles e comunicação com os LEDs RGB do controlador.
- **Áudio:** motor nativo C++/NDK com Oboe, seleção de saída e recuperação da sessão.
- **Studio:** recursos de gravação de mídia integrados ao aplicativo.

A presença de uma tela ou de uma rotina no código não significa que a função já foi aprovada em todos os aparelhos. Compatibilidade USB, saída P2 do controlador, latência, reconexão e comportamento em apresentações precisam ser validados no hardware real.

## Compatibilidade e tecnologia

| Item | Informação |
|---|---|
| Plataforma principal | Android |
| Android mínimo declarado | 7.0 (API 24) |
| Pacote | `com.smk37.companion` |
| Arquitetura | Kotlin, Jetpack Compose e Material 3 |
| Áudio nativo | C++/NDK e Oboe |
| ABIs configuradas | `arm64-v8a` e `x86_64` |
| Build Android | GitHub Actions |

O SMK-37 Pro é tratado como controlador MIDI. O SMK37 Studio gera os sons. Quando conectado, o sistema tenta utilizar a saída de áudio USB compatível; a rota efetiva e a saída P2 precisam ser conferidas no próprio aparelho.

## Teste antes de usar ao vivo

Use o [checklist de validação física](docs/TESTE-FISICO-SMK37.md) para testar separadamente:

- teclas, notas simultâneas e ausência de notas duplicadas;
- faders, knobs, MIDI Learn e oito camadas;
- áudio USB, saída P2, reconexão e fallback para o Android;
- os 16 pads, kits e samples personalizados;
- efeitos e iluminação RGB;
- gravação, salvamento e sincronismo de áudio/vídeo;
- celular em retrato e tablet em retrato e paisagem.

Consulte também [PROGRESSO.md](PROGRESSO.md) para distinguir recursos implementados, verificações automatizadas e validações ainda pendentes.

## Desenvolvimento e qualidade

O fluxo Android executa verificações de contratos do projeto, testes unitários, lint, compilação do APK instalável e validações do pacote nativo. O fluxo Windows é separado. Um build verde comprova a execução das verificações automatizadas daquele commit — não substitui o teste com teclado, cabo, celular ou tablet.

Antes de publicar uma versão comercial:

1. conclua o checklist físico;
2. configure os quatro segredos de assinatura em **Settings → Secrets and variables → Actions**: `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` e `KEY_PASSWORD`;
3. execute o workflow Android manualmente e solicite a publicação somente depois de confirmar os testes físicos.

**Nunca** envie keystores, senhas ou certificados privados para o repositório.

## Documentação

- [Guia de downloads e instalação](docs/DOWNLOADS.md)
- [Checklist de validação física](docs/TESTE-FISICO-SMK37.md)
- [Relatório de progresso](PROGRESSO.md)
- [Especificação de UX/UI](DESIGN-SPEC-SMK37-STUDIO.md)
- [Refinamento de experiência](UX-REFINEMENT-SMK37-STUDIO.md)
- [Licenças e créditos de áudio](LICENSES.md)
- [Política de privacidade — PT-BR](docs/PRIVACY-POLICY-PT-BR.md)
- [Checklist de publicação na Play Store](docs/PLAY-STORE-RELEASE-CHECKLIST.md)

## Problemas, sugestões e contribuições

Relate falhas com o modelo do aparelho, versão Android, versão do aplicativo, forma de conexão e etapas para reproduzir. Não publique dados pessoais, arquivos privados ou chaves de assinatura em issues.

- [Abrir uma issue](https://github.com/matheusvini-art/SMK37PRO/issues)
- [Ver o código-fonte](https://github.com/matheusvini-art/SMK37PRO)
