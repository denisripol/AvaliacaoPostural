# Nova tela de abertura — DOXA Posture

Referência visual: `docs/layout_abertura_doxa_posture.png` (2 telas numeradas, com notas embaixo).
Símbolo central: `docs/simbolo.png` (PNG transparente, o mesmo desenho do ícone do app).

## O que fazer

1. Criar a tela **Abertura** como primeira tela do app (start destination da navegação).
2. A tela inicial atual (botões "Novo aluno" e "Alunos cadastrados") passa a ser a tela **Avaliações**, aberta pelo botão "Iniciar avaliação". Ela ganha seta de voltar para a Abertura.
3. O restante do fluxo continua igual: Avaliações → Alunos cadastrados → Avaliações do aluno.

## Layout da Abertura (de cima para baixo)

- **Fundo:** gradiente radial do centro `#0F4655` para `#0B3C49` e as bordas `#08313C`. Por cima, uma grade quadriculada estática, com linhas `#1E5868` de 1 dp a cada 40 dp. Sem animação.
- **Topo:** à esquerda, o logo em texto "DOXA" (bold, branco, com o último "A" em dourado `#F2B632`), seguido de "POSTURE" (light, branco). À direita, o botão circular de perfil profissional: 50 dp, borda `#2C6670`, ícone de pessoa. Mostra um ponto dourado `#F2B632` quando o perfil está incompleto e abre o bottom sheet de perfil que já existe.
- **Saudação centralizada:** "Olá, profissional" (25 sp, bold). Embaixo: "Seja bem-vindo à nossa plataforma de avaliação postural." (15–16 sp, cor `#D6E7E7`). Se o perfil tiver nome, usar "Olá, {primeiro nome}".
- **Área central:** quatro cantoneiras (cantos em L) de 3 dp, cor `#7FB4B8`, cantos arredondados, formando um quadro. No centro do quadro fica a imagem `simbolo.png`, estática e ocupando a maior parte do quadro. Não desenhar outro boneco: usar só essa imagem.
- **Botão principal:** "Iniciar avaliação →", largura total com margem de 24 dp, 62 dp de altura, cantos de 18 dp, gradiente horizontal `#F6C24B` → `#E0A22A`, texto `#0B3C49` (19 sp, bold) e sombra dourada suave. Ao tocar, navega para a tela **Avaliações**.
- **Rodapé:** duas linhas douradas horizontais com um ícone de troféu dourado no meio. Embaixo, "Excelência e qualidade em cada avaliação," (`#D6E7E7`, 14–15 sp) e, na linha seguinte, "para resultados ainda melhores." (dourado `#F2B632`, bold).

## Tela Avaliações (a antiga tela inicial)

- Mesmo fundo da Abertura, com a grade mais suave (cerca de 35% de opacidade).
- Barra superior com seta de voltar, título "Avaliações" e o mesmo botão de perfil.
- Texto de apoio: "Cadastre um aluno novo ou escolha um aluno já cadastrado para ver e criar avaliações."
- Os dois botões no rodapé continuam como estão: "Novo aluno" e "Alunos cadastrados (N alunos)".

## Regras

- Colocar todas as cores no tema (`Color.kt`/`Theme.kt`), sem cor fixa espalhada pelas telas. Acrescentar `Gold = #F2B632`, `GoldLight = #F6C24B`, `GoldDark = #E0A22A` e `Background = #0B3C49`.
- Importar `simbolo.png` como recurso `drawable-nodpi/simbolo_postural.png`.
- Todos os textos em `strings.xml`.
- Respeitar as áreas seguras (status bar e barra de navegação) com edge-to-edge.
- Testar em telas pequenas: se não couber, reduzir o quadro central antes de reduzir textos ou botão.

Mostre o plano das mudanças antes de alterar o código.
