package br.com.alinealves.avaliacaopostural.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import br.com.alinealves.avaliacaopostural.ui.theme.AvaliacaoPosturalTheme
import br.com.alinealves.avaliacaopostural.ui.theme.Paleta
import kotlin.math.ceil
import kotlin.math.min

/**
 * Fundo estático (sem animação) no estilo do simetrógrafo: grade, e opcionalmente a linha de prumo tracejada
 * com pontos de cabeça, ombros, quadril e pés ([comFigura], usado só na tela inicial). Puramente decorativo.
 *
 * A grade é alinhada para que uma linha vertical passe pelo centro (onde fica o prumo).
 */
fun Modifier.fundoSimetrografo(comFigura: Boolean = false): Modifier = drawWithCache {
    val celula = TAMANHO_CELULA.toPx()
    val linha = 1.dp.toPx()
    val corGrade = if (comFigura) Paleta.Grade else Paleta.Grade.copy(alpha = ALFA_GRADE_DISCRETA)
    val centroX = size.width / 2f
    val colunas = ceil(centroX / celula).toInt()
    val linhas = ceil(size.height / celula).toInt()

    // Figura: posições verticais em fração da altura; horizontais em fração de uma unidade que não cresce
    // demais em telas largas (tablet/paisagem).
    val u = min(size.width, size.height * 0.56f)
    val raio = u * 0.025f
    val raioCabeca = u * 0.034f
    val tracejado = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 5.dp.toPx()))
    fun p(dx: Float, fy: Float) = Offset(centroX + dx * u, size.height * fy)
    val cabeca = p(0f, 0.25f)
    val ombros = p(-0.165f, 0.322f) to p(0.17f, 0.316f)
    val quadril = p(-0.13f, 0.432f) to p(0.13f, 0.436f)
    val pes = p(-0.1f, 0.556f) to p(0.1f, 0.558f)

    onDrawBehind {
        for (i in -colunas..colunas) {
            val x = centroX + i * celula
            drawLine(corGrade, Offset(x, 0f), Offset(x, size.height), linha)
        }
        for (j in 0..linhas) {
            val y = j * celula
            drawLine(corGrade, Offset(0f, y), Offset(size.width, y), linha)
        }
        if (!comFigura) return@onDrawBehind

        drawLine(
            Paleta.Alerta,
            Offset(centroX, size.height * 0.16f),
            Offset(centroX, size.height * 0.84f),
            strokeWidth = 2.5.dp.toPx(),
            pathEffect = tracejado,
        )
        for ((a, b) in listOf(ombros, quadril)) {
            drawLine(Paleta.Destaque, a, b, strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Round)
        }
        drawCircle(Paleta.Destaque, raioCabeca, cabeca)
        for (ponto in listOf(ombros.first, ombros.second, quadril.first, quadril.second, pes.first, pes.second)) {
            drawCircle(Paleta.Destaque, raio, ponto)
        }
    }
}

private val TAMANHO_CELULA = 48.dp
private const val ALFA_GRADE_DISCRETA = 0.45f

@Preview(widthDp = 360, heightDp = 720)
@Composable
private fun FundoSimetrografoPreview() {
    AvaliacaoPosturalTheme {
        Box(Modifier.fillMaxSize().background(Paleta.Fundo).fundoSimetrografo(comFigura = true))
    }
}
