# Política de Privacidade — SMK37 Studio

**Status:** minuta técnica para revisão do responsável pelo aplicativo. Esta minuta não deve ser publicada sem preencher os campos pendentes e conferir o comportamento da versão final distribuída.

**Última revisão técnica:** 22 de dezembro de 2026.

## 1. Visão geral

O SMK37 Studio é um aplicativo Android que transforma o telefone ou tablet em módulo de som e painel de controle para o teclado MIDI M-VAVE SMK-37 Pro.

Na versão Android analisada para esta minuta, o manifesto do aplicativo não declara permissão de acesso à Internet nem permissão de gravação de microfone (`RECORD_AUDIO`). Isso significa que a implementação analisada não contém um canal de envio de dados do aplicativo para um servidor remoto. Essa condição deve ser verificada novamente no APK/AAB de release e em todas as bibliotecas incluídas antes da publicação.

## 2. Permissões e finalidade

- **Câmera:** usada somente na área Studio para mostrar a prévia da câmera e gravar vídeo quando o usuário inicia essa função.
- **Bluetooth Scan / Connect:** usadas para localizar e conectar controladores MIDI Bluetooth compatíveis. A permissão de localização não é solicitada por essa implementação.
- **USB host / MIDI:** usados para detectar e comunicar com um controlador MIDI conectado por USB, conforme os diálogos do Android.
- **Arquivos escolhidos pelo usuário:** SoundFonts `.sf2` e samples `.wav` são selecionados por meio do seletor de documentos do Android e carregados para uso no instrumento.

O aplicativo não solicita acesso ao microfone. Na gravação de vídeo do Studio, a trilha sonora é capturada da mixagem digital gerada pelo próprio motor de áudio do SMK37 Studio; não é uma gravação de som ambiente pelo microfone.

## 3. Conteúdo criado pelo usuário

Gravações WAV e vídeos MP4 são criados no dispositivo. O usuário decide quando iniciar, salvar, exportar ou compartilhar esses arquivos usando os recursos do Android. O aplicativo analisado não envia esses arquivos para servidores próprios.

Configurações, mapeamentos MIDI, presets e referências de arquivos são mantidos localmente pelo aplicativo. O manifesto analisado permite o backup Android (`allowBackup=true`); portanto, dependendo das configurações do dispositivo e do serviço de backup do Android, parte dos dados privados do aplicativo pode fazer parte de um backup gerenciado pelo sistema. O responsável deve decidir e documentar se deseja manter esse comportamento na versão de produção.

## 4. Compartilhamento e publicidade

A implementação Android analisada não contém SDK de publicidade nem mecanismo próprio de analytics identificado na revisão de código. O compartilhamento de gravações ocorre somente quando o usuário aciona uma função de compartilhamento do Android e escolhe um destino.

## 5. Retenção e exclusão

Os arquivos criados permanecem no dispositivo até que o usuário os exclua ou utilize as ferramentas do Android para gerenciá-los. A exclusão de dados privados do aplicativo pode ser realizada pelas configurações do Android ao limpar os dados ou desinstalar o aplicativo, observadas as regras de backup do sistema e os arquivos exportados para áreas compartilhadas.

## 6. Segurança

O aplicativo usa os mecanismos de sandbox, permissões e armazenamento fornecidos pelo Android. O usuário deve manter o Android atualizado e proteger o acesso ao aparelho e aos arquivos exportados.

## 7. Crianças e adolescentes

O responsável pela publicação deve definir a faixa etária pretendida, a classificação indicativa e as respostas corretas no formulário de segurança de dados do Google Play. Não se deve declarar uma faixa etária ou prática de coleta sem revisar a política vigente e o funcionamento final do aplicativo.

## 8. Contato e alterações

**Responsável / desenvolvedor:** [PREENCHER NOME OU RAZÃO SOCIAL]

**E-mail de contato de privacidade:** [PREENCHER E-MAIL VÁLIDO]

Esta política deverá ser publicada em um endereço HTTPS acessível, informado no Google Play Console. O endereço, o contato e a data de vigência precisam ser preenchidos antes da publicação. Qualquer mudança em permissões, analytics, publicidade, armazenamento, backup ou serviços de rede exige nova revisão desta política e do formulário Data Safety.
