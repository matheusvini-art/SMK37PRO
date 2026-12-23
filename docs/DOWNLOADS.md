# Guia de downloads — SMK37 Studio

## Android: baixar o APK de avaliação

1. Acesse [Compilações Android no GitHub Actions](https://github.com/matheusvini-art/SMK37PRO/actions/workflows/android.yml?query=branch%3Amain).
2. Abra a execução mais recente da branch `main` cujo resultado seja **Success**.
3. Na página da execução, encontre **Artifacts**.
4. Baixe o artefato `SMK37-Companion-<versão>-APK-Test`.
5. Abra o arquivo APK no Android. Caso o Android mostre um aviso, permita a instalação para o navegador ou gerenciador de arquivos que você usou para abrir o download.

### O que significa “APK de avaliação”?

É um pacote de teste produzido automaticamente pelo GitHub Actions. Ele serve para instalar e avaliar a compilação, mas não é a versão comercial destinada à Play Store. O artefato é mantido pelo GitHub por 30 dias.

A assinatura de depuração do ambiente de compilação pode ser diferente entre duas execuções. Por isso, uma atualização de teste pode não instalar por cima da versão anterior. Antes de desinstalar, exporte ou faça backup dos timbres, cenas e configurações que deseja preservar.

## Windows 10/11 x64: baixar o pacote ZIP

1. Acesse [Compilações Windows no GitHub Actions](https://github.com/matheusvini-art/SMK37PRO/actions/workflows/build-windows.yml?query=branch%3Amain).
2. Abra a execução mais recente da branch `main` com resultado **Success**.
3. Em **Artifacts**, baixe `SMK37Pro-Windows-x64`.
4. Extraia o ZIP para uma pasta. Não execute o aplicativo dentro do arquivo compactado.
5. Confira se `SMK37Pro.exe` e a pasta `assets` estão lado a lado.
6. Abra `SMK37Pro.exe`.

O pacote contém o executável, SoundFont e licença, áudio de inicialização, kits de bateria, créditos e avisos de terceiros. O artefato é mantido pelo GitHub por 30 dias.

## Versão oficial

Quando houver uma versão estável publicada, ela estará em [Releases](https://github.com/matheusvini-art/SMK37PRO/releases/latest). A página deverá apresentar:

- número da versão e data de publicação;
- notas com mudanças e correções;
- APK assinado com a chave permanente do projeto;
- instruções de atualização e limitações conhecidas.

Não trate artefatos de Actions como releases comerciais. Não instale um pacote de avaliação em um dispositivo de apresentação sem antes confirmar que você pode recuperar seus dados e reinstalar a versão anterior.

## Requisitos

- Android 7.0 ou superior (API 24), conforme o `minSdk` do projeto.
- Para utilizar o controlador físico, uma conexão USB compatível com o telefone/tablet e o SMK-37 Pro.
- A disponibilidade da saída USB de áudio depende do reconhecimento do dispositivo pelo Android e precisa ser confirmada no aparelho.

## O download não aparece?

- Confirme que abriu uma execução concluída com resultado **Success**. Execuções em andamento, canceladas ou com falha podem não ter o APK de avaliação.
- Confira a seção **Artifacts** no fim da página da execução.
- Artefatos expirados após o prazo de retenção deixam de estar disponíveis; abra uma execução de sucesso mais recente.
- Se não houver execução de sucesso para o commit atual, não use um APK antigo como se fosse a versão mais recente.

## Instalação ou atualização com problemas

Registre a versão do aplicativo, o modelo do aparelho, a versão Android e a mensagem apresentada pelo sistema. Para problemas do controlador, informe também se a conexão é USB, se o MIDI foi reconhecido e qual saída de áudio aparece no Android.

Consulte o [checklist de validação física](TESTE-FISICO-SMK37.md) antes de considerar a instalação pronta para uso ao vivo.
