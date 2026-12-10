package br.com.alinealves.avaliacaopostural.ui.components

import android.provider.Settings
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import br.com.alinealves.avaliacaopostural.ui.theme.AvaliacaoPosturalTheme
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Fundo decorativo das telas de cadastro (modificador): corpo humano de braços abertos girando em 3D sobre uma grade
 * de simetrógrafo com linha de prumo. Desenhado em código (sem arquivo de imagem) e só no Canvas: o ângulo
 * é lido na fase de desenho, então a animação não recompõe a tela. Com animações desligadas no sistema,
 * a figura fica parada.
 */
@Composable
fun Modifier.fundoCorpoGirando(): Modifier {
    val cor = MaterialTheme.colorScheme.primary
    val angulo = anguloDeRotacao()
    return drawBehind { desenharFundo(angulo.value, cor) }
}

@Composable
private fun anguloDeRotacao(): State<Float> {
    val context = LocalContext.current
    val animacoesLigadas = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
    }
    if (!animacoesLigadas) return remember { mutableFloatStateOf(ANGULO_PARADO) }
    val transicao = rememberInfiniteTransition(label = "corpoGirando")
    return transicao.animateFloat(
        initialValue = 0f,
        targetValue = (2 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(DURACAO_VOLTA_MS, easing = LinearEasing), RepeatMode.Restart),
        label = "angulo",
    )
}

private const val DURACAO_VOLTA_MS = 12_000
private const val ANGULO_PARADO = 0.5f
private const val DISTANCIA_CAMERA = 3.2f

/** Ponto do modelo em unidades de altura: x lateral (+ = esquerda do aluno), y para cima (0 = chão), z para a frente. */
private data class P3(val x: Float, val y: Float, val z: Float)

private data class Segmento(val a: Int, val b: Int, val espessura: Float)

// Pose em "T" levemente aberta (braços abertos, pés afastados), proporções aproximadas de um adulto.
private val JUNTAS = listOf(
    P3(0f, 0.925f, 0f),        // 0 cabeça (centro)
    P3(0f, 0.845f, 0f),        // 1 pescoço
    P3(0.115f, 0.815f, 0f),    // 2 ombro E
    P3(-0.115f, 0.815f, 0f),   // 3 ombro D
    P3(0.27f, 0.835f, 0.01f),  // 4 cotovelo E
    P3(-0.27f, 0.835f, 0.01f), // 5 cotovelo D
    P3(0.42f, 0.865f, 0.02f),  // 6 punho E
    P3(-0.42f, 0.865f, 0.02f), // 7 punho D
    P3(0f, 0.66f, -0.01f),     // 8 meio do tronco
    P3(0.085f, 0.52f, 0f),     // 9 quadril E
    P3(-0.085f, 0.52f, 0f),    // 10 quadril D
    P3(0.11f, 0.285f, 0.015f), // 11 joelho E
    P3(-0.11f, 0.285f, 0.015f),// 12 joelho D
    P3(0.13f, 0.045f, 0f),     // 13 tornozelo E
    P3(-0.13f, 0.045f, 0f),    // 14 tornozelo D
    P3(0.14f, 0.005f, 0.1f),   // 15 ponta do pé E
    P3(-0.14f, 0.005f, 0.1f),  // 16 ponta do pé D
)

private val SEGMENTOS = listOf(
    Segmento(1, 8, 0.15f), Segmento(8, 9, 0.12f), Segmento(8, 10, 0.12f), // tronco
    Segmento(2, 3, 0.06f), Segmento(9, 10, 0.07f),
    Segmento(2, 4, 0.05f), Segmento(4, 6, 0.042f),
    Segmento(3, 5, 0.05f), Segmento(5, 7, 0.042f),
    Segmento(9, 11, 0.07f), Segmento(11, 13, 0.055f), Segmento(13, 15, 0.035f),
    Segmento(10, 12, 0.07f), Segmento(12, 14, 0.055f), Segmento(14, 16, 0.035f),
    Segmento(0, 1, 0.05f),
)

private const val RAIO_CABECA = 0.068f
private const val ALFA_SILHUETA = 0.12f

private fun DrawScope.desenharFundo(angulo: Float, cor: Color) {
    val escala = min(size.height * 0.62f, size.width * 1.15f)
    val centroX = size.width / 2f
    val chaoY = size.height * 0.5f + escala * 0.5f

    desenharGrade(escala, centroX, chaoY, cor)

    val c = cos(angulo)
    val s = sin(angulo)
    // Gira em torno do eixo vertical e projeta com perspectiva leve.
    val projetados = JUNTAS.map { p ->
        val x = p.x * c + p.z * s
        val z = -p.x * s + p.z * c
        val f = DISTANCIA_CAMERA / (DISTANCIA_CAMERA - z)
        Triple(Offset(centroX + x * escala * f, chaoY - escala * (0.5f + (p.y - 0.5f) * f)), z, f)
    }

    // Sombra no chão.
    drawOval(
        cor.copy(alpha = 0.06f),
        topLeft = Offset(centroX - escala * 0.3f, chaoY - escala * 0.03f),
        size = Size(escala * 0.6f, escala * 0.06f),
    )

    // Silhueta: desenhada opaca numa camada e aplicada com uma única transparência,
    // para as sobreposições nas articulações não ficarem mais escuras.
    val ordenados = SEGMENTOS.sortedBy { (projetados[it.a].second + projetados[it.b].second) / 2f }
    drawIntoCanvas { it.saveLayer(Rect(Offset.Zero, size), Paint().apply { alpha = ALFA_SILHUETA }) }
    for (seg in ordenados) {
        val (a, _, fa) = projetados[seg.a]
        drawLine(cor, a, projetados[seg.b].first, strokeWidth = seg.espessura * escala * fa, cap = StrokeCap.Round)
    }
    val (cabeca, _, fc) = projetados[0]
    drawCircle(cor, radius = RAIO_CABECA * escala * fc, center = cabeca)
    drawIntoCanvas { it.restore() }

    // Esqueleto fino + pontos, como os pontos anatômicos do app.
    for (seg in ordenados) {
        drawLine(cor.copy(alpha = 0.3f), projetados[seg.a].first, projetados[seg.b].first, strokeWidth = 1.5.dp.toPx())
    }
    for ((ponto, z, _) in projetados) {
        val frente = ((z + 0.45f) / 0.9f).coerceIn(0f, 1f)
        drawCircle(cor.copy(alpha = 0.25f + 0.3f * frente), radius = 3.5.dp.toPx(), center = ponto)
    }
}

private fun DrawScope.desenharGrade(escala: Float, centroX: Float, chaoY: Float, cor: Color) {
    val passo = escala / 10f
    val linha = cor.copy(alpha = 0.06f)
    var x = centroX % passo
    while (x < size.width) {
        drawLine(linha, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.dp.toPx())
        x += passo
    }
    var y = chaoY % passo
    while (y < size.height) {
        drawLine(linha, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
        y += passo
    }
    // Linha de prumo.
    drawPath(
        Path().apply { moveTo(centroX, 0f); lineTo(centroX, size.height) },
        cor.copy(alpha = 0.18f),
        style = androidx.compose.ui.graphics.drawscope.Stroke(
            width = 1.5.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx())),
        ),
    )
}

@Preview(showBackground = true, heightDp = 640)
@Composable
private fun FundoCorpoGirandoPreview() {
    AvaliacaoPosturalTheme(dynamicColor = false) { Box(Modifier.fillMaxSize().fundoCorpoGirando()) }
}
