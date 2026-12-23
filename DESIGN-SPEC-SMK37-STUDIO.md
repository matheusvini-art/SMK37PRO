# SMK37 Studio — contrato visual multiplataforma (mobile-first)

Este documento define o layout de referência do produto. **O Android mobile é a fonte de verdade visual e de experiência.** Tablet e Windows devem conservar a mesma identidade, navegação, nomes, hierarquia, estados e composição de cada área; somente a disposição, a densidade e os tamanhos mudam para aproveitar o espaço disponível.

## Princípio central

Não são dois aplicativos com ideias diferentes. É o mesmo SMK37 Studio em três formatos:

- **Celular:** fluxo de tarefa em uma coluna, navegação inferior compacta e controles de performance priorizados.
- **Tablet:** as mesmas telas e elementos; em paisagem pode separar área de trabalho e inspetor. Em retrato volta a uma coluna sem comprimir os controles.
- **Windows:** as mesmas telas, seções, rótulos, cores, ordem de navegação e feedback, com navegação lateral, cabeçalho e painéis mais largos. A interface pode usar mais colunas, mas não pode inventar uma segunda arquitetura.

## Ordem oficial das áreas

1. **Palco** — cena ativa, estado da conexão, controles rápidos de performance, teclado e acesso às áreas.
2. **Timbres** — biblioteca, packs, favoritos, atribuição por camada e teclado virtual de 37 teclas.
3. **Pads** — matriz 4×4, kit ativo, edição individual e importação de WAV.
4. **Mixer** — camadas, volumes, pan, mute/solo, oitavas, bancos de fader e MIDI Learn.
5. **Efeitos** — cenas de efeito, processamento por camada e FX master.
6. **RGB** — matriz física 2×8, catálogo de animações, cores por pad, BPM e envio ao controlador.
7. **Sistema** — conexão/áudio, controladores MIDI, backup e licenças.

**Studio/Gravação** é aberto a partir do Palco no Android. A tela e os fluxos de gravação não devem ser anunciados como disponíveis no Windows até a implementação equivalente estar concluída.

## Casca do aplicativo

A ordem é igual em todas as plataformas:

1. **Barra global:** marca SMK37 Studio, estado MIDI/USB e seletor da cena ativa. A cena e a conexão são apresentadas uma única vez.
2. **Navegação principal:** Palco, Timbres, Pads, Mixer e Efeitos. RGB e Sistema ficam no grupo “Mais” no celular e aparecem diretamente no rail do tablet/Windows.
3. **Cabeçalho da área:** título, descrição curta e ícone da seção.
4. **Área de trabalho:** conteúdo principal da seção, sempre com o mesmo agrupamento e a mesma ordem.
5. **Estado/feedback:** seleção, atividade, erros e carregamento devem usar as mesmas cores e significados.

Não repetir cartões de cena, badges de conexão ou navegações concorrentes dentro das páginas.

## Tokens visuais de referência

Os valores abaixo vêm do tema Android atual e devem ser copiados para as implementações de tablet e Windows.

| Token | Cor |
|---|---|
| Fundo principal | `#080B10` |
| Superfície global | `#101721` |
| Cartão elevado | `#171F2B` |
| Superfície interativa | `#202D3A` |
| Borda | `#283545` |
| Ação/seleção principal (âmbar) | `#E2B66F` |
| Sinal/acento secundário | `#62D8D2` |
| Texto principal | `#F4F6F8` |
| Texto secundário | `#98A6B7` |
| Estado positivo | `#5CD6A3` |
| Alerta | `#FF7185` |

Tipografia sans-serif consistente; títulos e rótulos com hierarquia clara; valores numéricos tabulares; texto normal em 14–16 sp no Android e equivalência proporcional no desktop. Alvos primários de toque de 48 dp; controles compactos de mouse/teclado com hit area mínima prática de 44 px. Raios: 12–16 dp em controles e 18–24 dp em painéis principais.

## Composição comum das telas

### Palco
Um cartão dominante de cena/son principal, estado de áudio e MIDI sem repetição, métricas reais, atalhos para Timbres/Pads/Mixer/Efeitos, transporte/stop e teclado virtual utilizável. O Windows deve seguir a mesma ordem; não substituir por uma tela promocional com banner grande.

### Timbres
Biblioteca pesquisável no primeiro plano; categoria/favoritos e atribuição às camadas; controles de transposição/oitava; teclado de 37 teclas com feedback. Não usar o teclado como miniatura decorativa.

### Pads
Matriz 4×4 sempre presente e com todos os 16 pads. Kit, seleção e ações de importação/edição ficam em um inspetor contextual ao lado em telas largas e abaixo/em painel no celular. Não ocultar pads por causa de um cabeçalho fixo nem reservar alturas vazias.

### Mixer
Canais alinhados em ordem fixa, nomes consistentes, valor atual e controles diretos. Uma coluna no celular estreito; duas no tablet retrato/compacto; quatro ou mais quando houver largura. O desktop pode distribuir em grid maior, mas mantém os mesmos grupos e ordem.

### Efeitos
Cenas rápidas primeiro; depois FX por camada e FX master. No celular, seções recolhíveis; em tablet/Windows, grid de processadores. Não trocar o conjunto nem a ordem dos processadores entre plataformas.

### RGB
Preview exato da disposição física 2×8, catálogo por grupos, seleção, swatches, cor personalizada, aplicar a todos, BPM e ação de envio. Os estados de preview devem derivar dos mesmos dados do controlador.

### Sistema
Três grupos: Áudio/Conexão, MIDI/Controladores, Dados/Licenças. Controles de MIDI Learn pertencem à área de controladores e o gerenciamento de WAV/SoundFont permanece em Timbres/Pads, respectivamente.

## Regras responsivas

| Formato | Navegação | Composição |
|---|---|---|
| Celular retrato | Barra inferior com cinco áreas frequentes + Mais | Uma coluna; sheets para inspetores |
| Celular paisagem | Rail compacto ou barra superior, sem sobrepor instrumentos | Duas áreas apenas quando houver largura real |
| Tablet retrato | Rail compacto ou navegação superior | Uma coluna, controles maiores |
| Tablet paisagem | Rail lateral | Área de trabalho + inspetor quando fizer sentido |
| Windows | Rail lateral, barra global fixa | Grid adaptativo e rolagem por área; nunca coordenadas fixas que cortem conteúdo |

Breakpoints Android de referência: largura inferior a 600 dp = telefone; 600–899 dp = tablet compacto/retrato; 900 dp ou mais = workspace largo. O layout deve usar altura disponível para teclado e pads, evitando alturas fixas que empurrem controles para fora da tela.

## Linguagem e paridade

- Português do Brasil como idioma padrão.
- Usar sempre **Timbre** para um som individual, **Cena** para um conjunto de performance e **Kit** para coleção de pads.
- A mesma ação tem o mesmo rótulo e o mesmo estado em todas as plataformas.
- Recursos exclusivos de uma plataforma devem ser identificados como lacuna de paridade; nunca desenhar um botão que pareça funcional quando não há implementação.
- A revisão de UI não pode alterar MIDI, SysEx, thread de áudio, roteamento de notas ou estabilidade do motor.

## Plano de execução

1. Consolidar primeiro Android mobile e tablet, incluindo navegação, tamanhos e hierarquia.
2. Usar essas telas Android como referência para adaptar a shell e as páginas Windows.
3. Validar lado a lado as mesmas áreas nas três proporções antes de chamar o redesign de concluído.
4. Manter uma lista de paridade funcional separada da paridade visual.

## Validação visual obrigatória

- Android: 360×800, 390×844, 430×932 dp.
- Tablet: 768×1024 dp, 1024×768 dp e 1280×800 dp.
- Windows: 1280×720, 1366×768 e 1920×1080; escalas de 100%, 125%, 150% e 200%.

Aprovação: sem texto cortado, sobreposição, rolagem horizontal não intencional, áreas de toque pequenas, estados ambíguos, nem controles fora do cartão. Build verde não substitui captura visual nem teste físico.


## Estado de implementação multiplataforma — revisão 2026-12-23

O Windows está recebendo uma implementação real de oito camadas: sintetizadores isolados por instrumento, volume/pan/mute/solo/oitava, quatro faders físicos atribuíveis a oito layers e insert FX independente com barramento Master separado. Esta revisão não deve ser considerada concluída até o build x64, os testes de MIDI/áudio e a verificação visual em resoluções desktop passarem.

A paridade total ainda depende de levar ao Windows os fluxos completos de biblioteca/packs/favoritos, editor e importação WAV dos pads, gravação de áudio/vídeo e backup/importação de dados. Nenhuma função deve ser anunciada como equivalente antes de estar implementada e validada.


## Identidade do produto e biblioteca de Pads — 2026-12-23

O nome de produto exibido no Android e a identidade principal da experiência passam a ser **SMK37 Studio**. “Oficial” descreve o aplicativo oficial deste repositório/projeto independente; não representa autorização, parceria ou certificação da M-VAVE.

O Windows agora oferece importação de um kit personalizado com 16 WAVs PCM 16-bit. O usuário seleciona `pad01.wav` dentro da pasta e o mecanismo valida/carrega `pad01.wav` até `pad16.wav`. O banco é imutável após publicação; novas versões são trocadas atomicamente, e cada voz ativa mantém referência ao banco original até terminar de tocar.

Ainda não existe equivalência completa do editor individual de pads, da gravação mobile, do backup/importação e dos filtros/favoritos completos do browser SoundFont.
