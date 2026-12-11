package br.com.alinealves.avaliacaopostural.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import br.com.alinealves.avaliacaopostural.ui.theme.Paleta
import kotlin.math.max

/**
 * Fundo estático da Abertura e de Avaliações: gradiente radial (centro #0F4655 → #0B3C49 → bordas #08313C)
 * com grade quadriculada de 1 dp a cada 40 dp por cima. [alfaGrade] = opacidade da grade
 * (1 na Abertura; ~0,35 em Avaliações).
 */
fun Modifier.fundoAbertura(alfaGrade: Float = 1f): Modifier = drawWithCache {
    val gradiente = Brush.radialGradient(
        0f to Paleta.BackgroundCentro,
        0.55f to Paleta.Background,
        1f to Paleta.BackgroundBorda,
        center = Offset(size.width / 2f, size.height / 2f),
        radius = max(size.width, size.height) * 0.75f,
    )
    val passo = 40.dp.toPx()
    val linha = 1.dp.toPx()
    val cor = Paleta.GradeAbertura.copy(alpha = alfaGrade)
    onDrawBehind {
        drawRect(gradiente)
        var x = 0f
        while (x <= size.width) {
            drawLine(cor, Offset(x, 0f), Offset(x, size.height), linha)
            x += passo
        }
        var y = 0f
        while (y <= size.height) {
            drawLine(cor, Offset(0f, y), Offset(size.width, y), linha)
            y += passo
        }
    }
}
