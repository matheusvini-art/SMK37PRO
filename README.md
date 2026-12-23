# SMK37 Companion 4.0.2

> **Estado atual: build de avaliação técnica. Ainda não é uma Release comercial.**

O código-fonte e as compilações ficam no repositório. O APK de teste mais recente pode ser encontrado no artefato **SMK37-Companion-4.0.2-APK-Test** da execução de CI:

[⬇️ ABRIR COMPILAÇÕES E BAIXAR O APK DE TESTE](https://github.com/matheusvini-art/SMK37PRO/actions)

A página de Releases só deve ser anunciada quando existir um APK assinado com a chave estável de produção e os testes físicos essenciais tiverem sido concluídos.

## Instalação de avaliação

1. Abra a aba **Actions** no link acima.
2. Escolha a execução mais recente concluída com sucesso.
3. Na seção **Artifacts**, baixe **SMK37-Companion-4.0.2-APK-Test**.
4. Extraia o APK e abra-o no Android. Autorize a instalação pelo navegador/gerenciador de arquivos, se o sistema solicitar.
5. Conecte o SMK-37 Pro por USB para MIDI e áudio. A rota USB é priorizada quando o Android identifica um dispositivo compatível; a saída P2 e o fallback após desconexão precisam ser confirmados no aparelho utilizado.

## Sobre esta versão

- **Versão:** 4.0.2
- **Version code:** 38
- **Pacote Android:** com.smk37.companion
- **Tecnologia:** Kotlin, Jetpack Compose, C++/NDK e Oboe.
- **Projeto:** aplicativo independente para usar o SMK-37 Pro como controlador MIDI.

## Assinatura de teste e produção

O APK de avaliação é assinado com a chave de depuração do GitHub Actions. Ele serve para testes, mas não é adequado à Play Store. Uma futura versão assinada com outra chave pode exigir desinstalar o APK anterior e poderá apagar os dados locais.

Para gerar APK/AAB de produção, configure em **Settings → Secrets and variables → Actions**:

- KEYSTORE_BASE64
- KEYSTORE_PASSWORD
- KEY_ALIAS
- KEY_PASSWORD

Nunca envie o arquivo de chave nem as senhas para o repositório.

## Estado de validação

Consulte [PROGRESSO.md](PROGRESSO.md) para distinguir recursos presentes no código, verificações automatizadas e testes que ainda exigem o SMK-37 Pro e aparelhos Android reais. Latência, compatibilidade física, fluidez e sessões longas não são declaradas como comprovadas sem medição no equipamento.

## Documentação

- [Relatório de progresso e validação](PROGRESSO.md)
- [Licenças e créditos de áudio](LICENSES.md)
- [Checklist de publicação na Play Store](docs/PLAY-STORE-RELEASE-CHECKLIST.md)
- [Política de privacidade](docs/PRIVACY-POLICY-PT-BR.md)
