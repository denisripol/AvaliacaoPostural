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

    /** Cantoneiras do quadro central. */
    val Cantoneira = Color(0xFF7FB4B8)

    /** Texto claro da saudação e do rodapé. */
    val TextoClaro = Color(0xFFD6E7E7)
}
