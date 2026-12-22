# SMK37 Studio — checklist de preparação comercial para Google Play

**Estado:** checklist de release; não representa aprovação ou publicação na Google Play.

## Já preparado nesta atualização

- [x] Pacote Android com `applicationId` estável (`com.smk37.companion`).
- [x] `compileSdk` e `targetSdk` configurados para API 36.
- [x] AGP 8.9.1 e Gradle 8.11.1.
- [x] Código nativo compilado com NDK r28c e opções explícitas de alinhamento ELF a 16 KiB.
- [x] Layout responsivo por classes de largura: celular, tablet em retrato e tablet em paisagem.
- [x] Navegação visual unificada, hierarquia de controles e identidade visual SMK37 Studio.
- [x] Área Stage preserva as 16 Drum Pads e seus callbacks.
- [x] Quatro faders físicos têm mapeamento independente, MIDI Learn e função de teste.
- [x] Modulação permite aprender o CC enviado pela roda e encaminhar o valor ao CC1 do sintetizador.
- [x] Modo Patch recebe MIDI Program Change e direciona a troca para a camada escolhida.
- [x] Ação de recuperação reabre o stream Oboe preservando o objeto do sintetizador e os samples já carregados.
- [x] Prévia RGB usa a mesma sequência de quadros preparada para o envio ao hardware; o tempo visual continua sendo uma aproximação da fila USB real.
- [x] Seis processadores de efeitos continuam acessíveis com filtro por grupo.
- [x] Minuta de política de privacidade criada para revisão.

## Testes que exigem aparelhos físicos

- [ ] Testar no SMK-37 Pro real: nota, sustain, aftertouch, pitch bend e latência.
- [ ] Testar Fader 1 → Piano acústico, Fader 2 → Synth/Pad, Fader 3 → Piano elétrico e Fader 4 → Baixo; alterar os destinos e confirmar persistência após reiniciar.
- [ ] Testar botão **TESTAR** e **MIDI LEARN** de cada fader com o SMK conectado; verificar que um CC não fica duplicado em outro controle.
- [ ] Testar a roda MOD, valor visual, habilitar/desabilitar e aprender CC alternativo.
- [ ] Testar o botão PATCH físico e confirmar se o firmware envia Program Change ao Android; testar todos os canais e a camada escolhida.
- [ ] Testar áudio no P2 do SMK-37, alto-falante do celular e reconexão USB, incluindo o botão **REABRIR ÁUDIO**.
- [ ] Testar os 16 pads físicos/virtuais, kits, importação WAV, hold/loop, trim, normalização, níveis e troca de kit.
- [ ] Conferir os modos RGB no firmware específico do teclado. A validação do protocolo existente é restrita ao SMK-37 Pro v15; outros firmwares precisam de teste separado.
- [ ] Testar gravação WAV e vídeo MP4 com áudio digital do sintetizador, sincronização, pausa, finalização e exportação; verificar que nenhum áudio de microfone é capturado.
- [ ] Testar ausência de som duplicado ao tocar, ao mexer em knobs e ao alterar efeitos.

## Matriz visual e acessibilidade

- [ ] Android: 360×800, 390×844 e 430×932 dp, retrato.
- [ ] Tablet: 768×1024 dp, retrato; 1024×768 e 1280×800 dp, paisagem.
- [ ] Confirmar que não há texto cortado, sobreposição, rolagem horizontal inesperada ou controles fora da área acessível.
- [ ] Confirmar alvos de toque de no mínimo 48 dp para ações principais, contraste, nomes consistentes e feedback de estados.
- [ ] Testar com tamanho de fonte maior e escala de exibição do Android.

## Google Play — itens ainda dependentes do responsável pela publicação

- [ ] Criar e configurar uma conta de desenvolvedor Google Play Console e concluir as verificações de identidade/conta exigidas pelo Google.
- [ ] Definir nome legal do desenvolvedor, e-mail de suporte, país e informações de contato.
- [ ] Hospedar a política de privacidade em URL HTTPS pública e substituir os campos pendentes em `PRIVACY-POLICY-PT-BR.md`.
- [ ] Revisar permissões, backup Android, bibliotecas e comportamento final; preencher o formulário Data Safety de acordo com o APK/AAB de release.
- [ ] Preencher classificação indicativa, público-alvo, declaração de anúncios (se aplicável) e demais declarações do Console.
- [ ] Criar ícone de loja, screenshots reais de celular e tablet, descrição curta/longa e material promocional sem prometer recursos não validados.
- [ ] Gerar **Android App Bundle (AAB) de release**, assinado com a chave de upload do responsável. O APK `debug` de teste não é artefato de publicação.
- [ ] Configurar Play App Signing, testar o AAB e fazer o teste interno/fechado exigido para a conta.
- [ ] Confirmar compatibilidade de páginas de memória de 16 KiB em todas as bibliotecas nativas incluídas no pacote final, incluindo dependências pré-compiladas.
- [ ] Preparar suporte, política de atualização, changelog, plano de rollback e atendimento a relatos de falhas.

## Critério de liberação

Não anunciar o aplicativo como pronto para produção enquanto os testes físicos de MIDI/áudio, a revisão visual em aparelhos reais, a verificação de 16 KiB, a política de privacidade publicada, o formulário Data Safety e o AAB assinado não estiverem concluídos.
