package br.com.alinealves.avaliacaopostural.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import br.com.alinealves.avaliacaopostural.ui.theme.Paleta
import kotlin.math.ceil

/**
 * Fundo estático das telas de cadastro (lista, detalhe e formulário do aluno): grade discreta no estilo do
 * simetrógrafo, alinhada para que uma linha vertical passe pelo centro. Puramente decorativo.
 */
fun Modifier.fundoSimetrografo(): Modifier = drawWithCache {
    val celula = TAMANHO_CELULA.toPx()
    val linha = 1.dp.toPx()
    val corGrade = Paleta.Grade.copy(alpha = ALFA_GRADE)
    val centroX = size.width / 2f
    val colunas = ceil(centroX / celula).toInt()
    val linhas = ceil(size.height / celula).toInt()
    onDrawBehind {
        for (i in -colunas..colunas) {
            val x = centroX + i * celula
            drawLine(corGrade, Offset(x, 0f), Offset(x, size.height), linha)
        }
        for (j in 0..linhas) {
            val y = j * celula
            drawLine(corGrade, Offset(0f, y), Offset(size.width, y), linha)
        }
    }
}

private val TAMANHO_CELULA = 48.dp
private const val ALFA_GRADE = 0.45f
