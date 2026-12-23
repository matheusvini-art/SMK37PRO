# SMK37 Companion 4.0.2

> **Única versão pública**
>
> [⬇️ BAIXAR APK — SMK37 COMPANION 4.0.2](https://github.com/matheusvini-art/SMK37PRO/releases/download/v4.0.2/SMK37-Companion.apk)

Baixe o arquivo APK pelo link acima. A página de Releases mantém uma única versão pública do aplicativo; não é necessário procurar em Actions, branches, ZIPs ou artefatos de compilação.

## Instalação

1. Toque em **Baixar APK** acima.
2. Abra o arquivo baixado no Android e autorize a instalação pelo navegador/gerenciador de arquivos, se o sistema solicitar.
3. Conecte o SMK-37 Pro por USB para MIDI e áudio. A saída USB é priorizada quando reconhecida; sem o dispositivo, o app usa a rota de mídia padrão do Android.

## Sobre esta versão

- **Versão:** 4.0.2
- **Version code:** 38
- **Pacote Android:** com.smk37.companion
- **Tecnologia:** Kotlin, Jetpack Compose, C++/NDK e Oboe.
- **Projeto:** aplicativo independente para usar o SMK-37 Pro como controlador MIDI.

## Compilação e publicação

A compilação oficial é feita pelo workflow **SMK37 Companion 4.0.2 — Android Release** na aba Actions. O workflow roda testes unitários, lint, build de depuração, build Release, valida alinhamento de 16 KB das bibliotecas nativas e publica somente um APK na página Releases.

O AAB da Play Store fica como artefato interno do Actions quando uma chave de produção está configurada; ele não aparece como uma segunda opção de download para os usuários.

### Assinatura de produção

Para publicar uma versão assinada e atualizável, configure em **Settings → Secrets and variables → Actions**:

- KEYSTORE_BASE64
- KEYSTORE_PASSWORD
- KEY_ALIAS
- KEY_PASSWORD

Nunca envie o arquivo de chave nem as senhas para o repositório. Sem esses quatro Secrets, o workflow publica um APK de teste assinado com a chave temporária do Android Debug; ele é instalável para avaliação, mas não é adequado à Play Store e pode exigir desinstalar uma versão anterior assinada com outra chave.

## Estado de validação

O relatório PROGRESSO.md separa o que foi confirmado no código, o que é coberto pelo CI e o que ainda precisa ser testado no teclado e em aparelhos Android reais. Não tratamos latência, compatibilidade física, fluidez ou sessões longas como comprovadas sem medição no equipamento.

## Documentação

- [Relatório de progresso e validação](PROGRESSO.md)
- [Licenças e créditos de áudio](LICENSES.md)
- [Checklist de publicação na Play Store](docs/PLAY-STORE-RELEASE-CHECKLIST.md)
- [Política de privacidade](docs/PRIVACY-POLICY-PT-BR.md)
