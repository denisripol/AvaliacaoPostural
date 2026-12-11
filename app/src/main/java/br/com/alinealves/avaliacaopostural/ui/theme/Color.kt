package br.com.alinealves.avaliacaopostural.ui.theme

import androidx.compose.ui.graphics.Color

/** Paleta do tema escuro fixo (azul-petróleo), conforme docs/novo_layout.png. */
object Paleta {
    /** Fundo das telas. */
    val Fundo = Color(0xFF0E3A47)

    /** Cartões, campos e painéis. */
    val Cartao = Color(0xFF14495A)

    /** Linhas da grade do simetrógrafo e contornos. */
    val Grade = Color(0xFF2C6670)

    /** Pontos e botão principal. */
    val Destaque = Color(0xFFBFE6E3)

    /** Linha de prumo e alertas. */
    val Alerta = Color(0xFFE2674F)

    /** Texto principal. */
    val Texto = Color(0xFFE8F4F3)

    /** Texto secundário. */
    val TextoSecundario = Color(0xFF9DC3C4)

    // --- Abertura e Avaliações (docs/PROMPT_TELA_ABERTURA.md) ---

    /** Dourado da marca: "A" do logo, ponto de perfil incompleto, rodapé. */
    val Gold = Color(0xFFF2B632)

    /** Início do gradiente do botão "Iniciar avaliação". */
    val GoldLight = Color(0xFFF6C24B)

    /** Fim do gradiente do botão "Iniciar avaliação". */
    val GoldDark = Color(0xFFE0A22A)

    /** Fundo da Abertura e de Avaliações; texto sobre o botão dourado. */
    val Background = Color(0xFF0B3C49)

    /** Centro do gradiente radial do fundo. */
    val BackgroundCentro = Color(0xFF0F4655)

    /** Bordas do gradiente radial do fundo. */
    val BackgroundBorda = Color(0xFF08313C)

    /** Linhas da grade quadriculada da Abertura. */
    val GradeAbertura = Color(0xFF1E5868)

    /** Texto claro da saudação e do rodapé. */
    val TextoClaro = Color(0xFFD6E7E7)

    // --- Cadastro e Abertura em 2 páginas (docs/PROMPT_CADASTRO_E_ABERTURA.md) ---

    /** Gradiente vertical do fundo: topo, meio e base. */
    val BgTop = Color(0xFF05242B)
    val BgMid = Color(0xFF031A20)
    val BgBottom = Color(0xFF04232A)

    /** Brilhos verde-azulados do fundo (usado com 50% de opacidade). */
    val Glow = Color(0xFF126E76)

    /** Grade da página 2 da abertura (35%). */
    val GridLine = Color(0xFF3C828C).copy(alpha = 0.35f)

    /** Borda do botão de perfil no cabeçalho. */
    val ProfileBorder = Color(0xFF1F8A8F)

    /** Destaques de texto em dourado. */
    val GoldText = Color(0xFFF7C548)

    /** Arcos dourados das laterais. */
    val GoldArc = Color(0xFFFFD46A)

    /** Pontos do boneco: frente e "atrás" do prumo durante o giro. */
    val FigureDot = Color(0xFFBFE6E3)
    val FigureDotBack = Color(0xFF9FC9C7)

    /** Linha de prumo do boneco. */
    val Plumb = Color(0xFFDD6854)

    /** Campos do cadastro: fundo e borda (a borda fica dourada em foco). */
    val Field = Color(0xFF0F3F4C)
    val FieldBorder = Color(0xFF2C5C68)

    /** Botão dourado principal: gradiente vertical e texto. */
    val BotaoTopo = Color(0xFFFFD467)
    val BotaoBase = Color(0xFFE9A92C)
    val BotaoTexto = Color(0xFF0B2E36)
}
