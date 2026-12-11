# Cadastro do profissional (1º acesso) + abertura em 2 páginas — DOXA Posture

Referências na pasta `docs/` (uma imagem por tela, no tamanho de um celular):
- `tela0_cadastro.png`: cadastro do profissional.
- `tela1_ola_profissional.png`: abertura, página 1.
- `tela2_iniciar_avaliacao.png`: abertura, página 2.
- `bonequinho_girando.gif`: o movimento esperado do boneco na página 2.

## 0. Visual comum às 3 telas

- **Fundo:** base quase preta azulada, em gradiente vertical `#05242B` → `#031A20` → `#04232A`. Por cima, brilhos verde-azulados suaves (radial, `rgba(18,110,118,.5)`): um à esquerda na parte de baixo, outro à direita no alto e outro centralizado no rodapé. Desenhar com `Brush.radialGradient` em camadas.
- **Arcos dourados nas laterais:** dois arcos finos e paralelos saindo do canto superior esquerdo e outros dois no canto inferior direito. As pontas esmaecem (gradiente transparente → `#FFD46A` → transparente) e eles têm um brilho leve (blur de cerca de 2 dp). O arco principal tem 2,4 dp e o secundário 1,2 dp, com 70% de opacidade. Os arcos nunca passam sobre textos ou campos. Desenhar em `Canvas` com `drawPath` e `Brush.linearGradient`.
- **Cabeçalho centralizado:** logo "DOXA" (extra-bold, branco, com o último "A" dourado `#F2B632`) + "POSTURE" (light, com espaçamento entre letras). Em seguida, uma barra vertical dourada de 2 dp com as pontas esmaecidas e o botão circular de perfil (48 dp, borda `#1F8A8F`, ponto dourado quando o perfil está incompleto). No cadastro aparece só o logo, sem a barra e sem o perfil.
- **Linhas divisórias:** douradas, com as pontas transparentes e um brilho suave (sombra dourada).
- **Destaques de texto:** dourado `#F7C548`, em negrito.
- **Botão principal:** pílula de 60 dp, gradiente vertical `#FFD467` → `#E9A92C`, texto `#0B2E36` extra-bold com espaçamento de letras, e um brilho dourado ao redor.

Esta especificação substitui a tela de abertura do `PROMPT_TELA_ABERTURA.md`. O símbolo `simbolo.png` não é mais usado na abertura e continua só como ícone do app.

## 1. Fluxo

```
1º acesso:   Cadastro do profissional → Abertura (página 1) ⇄ (arrastar) ⇄ página 2 → [Iniciar avaliação] → Avaliações
Demais:      Abertura (página 1) ⇄ página 2 → [Iniciar avaliação] → Avaliações
```

- O app sabe que é o primeiro acesso porque ainda não existe perfil profissional salvo. Usar o perfil que já existe no app (Room ou DataStore), sem criar uma flag separada que possa ficar inconsistente com ele.
- Ao concluir o cadastro, ir para a Abertura com `popUpTo(cadastro) { inclusive = true }`. O botão voltar nunca retorna ao cadastro.
- Em "Avaliações", o voltar retorna à Abertura, na página 2.
- O ícone de perfil (páginas 1 e 2) abre a edição dos mesmos dados do cadastro, no bottom sheet que já existe.

## 2. Tela 0 — Cadastro do profissional

**Fundo e arcos:** os da seção 0.

**Conteúdo, de cima para baixo:**
- Logo "DOXA POSTURE" centralizado.
- Título "Vamos **começar!**" (com "começar!" em dourado), uma linha dourada e o texto "Cadastre seus dados profissionais. Eles aparecem na saudação e nos laudos."
- Linha dourada com as pontas esmaecidas.

**Campos** (fundo `#0F3F4C`, borda `#2C5C68`, borda dourada quando em foco):

| Campo | Obrigatório | Observação |
|---|---|---|
| Nome completo | sim | Vai no laudo |
| Como prefere ser chamado(a) | sim | Usado na saudação "Olá, {nome}!". Preencher automaticamente com o primeiro nome digitado, editável |
| Profissão | sim | Chips: Educador(a) físico(a) / Fisioterapeuta / Outra. "Outra" mostra um campo de texto |
| Conselho | sim | Lista: CREF, CREFITO, Outro. Escolher automaticamente pela profissão |
| Nº de registro | sim | Texto livre (ex.: 000000-G/MT) |
| E-mail ou telefone | não | — |

- Texto de apoio: "Você pode alterar esses dados depois pelo ícone de perfil."
- Botão "CONCLUIR CADASTRO ›": formato pílula, gradiente `#F6C24B` → `#E0A22A`, texto `#0B3C49` em negrito com espaçamento entre letras. Fica desabilitado até os campos obrigatórios estarem preenchidos.
- Teclado: a tela rola e o botão continua acessível (`imePadding`).

## 3. Tela 1 — Abertura, página 1 (boas-vindas)

- Fundo, arcos e cabeçalho da seção 0. O bloco de texto fica **centralizado na vertical** no espaço abaixo do cabeçalho.
- "Olá, **{nome}!**", com o nome em dourado, vindo do campo "Como prefere ser chamado(a)".
- Linha dourada e o texto "Seja bem-vindo(a) à **DOXA POSTURE**."
- O texto: "Uma plataforma inteligente desenvolvida para transformar a avaliação postural em uma experiência de **precisão, tecnologia e excelência.**" O trecho em negrito fica dourado.
- Linha dourada e o texto: "Nosso compromisso é oferecer ferramentas que elevam a qualidade das suas análises e contribuem para **resultados cada vez mais precisos.**" O trecho em negrito fica dourado.
- No rodapé, só o indicador de páginas. A página atual aparece como uma pílula dourada e a outra como um ponto `#2C6670`.

## 4. Tela 2 — Abertura, página 2 (Iniciar avaliação)

- **Fundo:** o mesmo da seção 0, com os arcos, e por cima uma **grade quadriculada** de linhas `rgba(60,130,140,.35)` com 1,5 dp, a cada 46 dp. A grade fica parada.
- Cabeçalho igual ao da página 1.
- Nada de texto ou anotação entre o boneco e a linha com a medalha.
- **Centro:** o bonequinho atual do app, com cabeça, barra dos ombros, barra do quadril e dois pontos dos joelhos/pés na cor `#BFE6E3`, e a linha de prumo tracejada coral `#DD6854` passando pelo centro. **Ele gira sem parar em torno da linha de prumo**, como em `bonequinho_girando.gif`:
  - `rememberInfiniteTransition`, ângulo de 0 a 360° em cerca de 3 s, `LinearEasing`, repetição infinita;
  - desenho em `Canvas`: para cada ponto, `x = centroX + offsetX * cos(ângulo)`, com o `y` fixo;
  - pontos que estão "atrás" (`offsetX * sin(ângulo) < 0`) ficam um pouco mais escuros (`#9FC9C7`) e um pouco menores; os da frente são desenhados por cima;
  - a linha de prumo e a grade ficam paradas;
  - se o usuário desativou as animações do sistema (`Settings.Global.ANIMATOR_DURATION_SCALE == 0`), mostrar o boneco parado de frente.
- Abaixo do boneco: duas linhas douradas com um ícone de medalha ou selo dourado no meio.
- O texto, centralizado na horizontal e com espaçamento igual acima e abaixo: "Tecnologia em cada análise." / "Precisão em cada detalhe." / "**Excelência em cada resultado.**" A última linha fica dourada e em negrito.
- Botão "INICIAR AVALIAÇÃO ›", no mesmo estilo do botão do cadastro, leva para a tela **Avaliações** (Novo aluno / Alunos cadastrados).
- Indicador de páginas com a segunda página ativa.

## 5. Virada de página "como livro"

- Usar `HorizontalPager` com 2 páginas.
- Efeito de folha virando: em cada página, `graphicsLayer` com
  - `transformOrigin` na borda esquerda para a página que sai e na borda direita para a que entra;
  - `rotationY` proporcional ao `pageOffset` (até cerca de 90°);
  - `cameraDistance = 12 * density`;
  - uma sombra/escurecimento leve na página que está virando.
- O movimento acompanha o dedo e completa com snap ao soltar. Tocar no indicador também troca de página.

## 6. Regras gerais

- Cores no tema (`Color.kt`): `BgTop #05242B`, `BgMid #031A20`, `BgBottom #04232A`, `Glow #126E76`, `GridLine #3C828C (35%)`, `ProfileBorder #1F8A8F`, `GoldText #F7C548`, `GoldArc #FFD46A`, `FigureDot #BFE6E3`, `FigureDotBack #9FC9C7`, `Plumb #DD6854`, `Gold #F2B632`, `GoldLight #F6C24B`, `GoldDark #E0A22A`, `Field #0F3F4C`.
- Todos os textos em `strings.xml`.
- Edge-to-edge respeitando status bar e barra de navegação.
- Em telas pequenas, reduzir primeiro o tamanho do boneco, depois os espaçamentos, e só por último os textos.
- Testes:
  - unitário: sem perfil, o destino inicial é o cadastro; com perfil, é a abertura;
  - unitário: o botão de concluir só fica habilitado com os obrigatórios preenchidos;
  - Compose: concluir o cadastro leva à abertura com o nome na saudação.

Mostre o plano das mudanças antes de alterar o código.
