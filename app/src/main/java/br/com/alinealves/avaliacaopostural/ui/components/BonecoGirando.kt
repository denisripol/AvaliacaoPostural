package br.com.alinealves.avaliacaopostural.ui.components

import android.provider.Settings
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import br.com.alinealves.avaliacaopostural.ui.theme.Paleta
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Boneco do simetrógrafo (cabeça, ombros, quadril, pés) girando sem parar em torno da linha de prumo
 * (docs/bonequinho_girando.gif): uma volta a cada [DURACAO_VOLTA_MS], x = centro + offsetX·cos(ângulo), y fixo.
 * Pontos "atrás" (offsetX·sin(ângulo) < 0) ficam mais escuros e menores e são desenhados primeiro.
 * O prumo fica parado. Com animações desligadas no sistema, o boneco fica parado de frente.
 *
 * O ângulo é lido só na fase de desenho: a animação não recompõe a tela.
 * O boneco ocupa o maior retângulo de proporção ~1:1,3 que cabe no espaço (encolhe primeiro em telas pequenas).
 */
@Composable
fun BonecoGirando(modifier: Modifier = Modifier) {
    val angulo = anguloGiro()
    Canvas(modifier) {
        val altura = min(size.height, size.width * 1.3f)
        val topo = (size.height - altura) / 2f
        val cx = size.width / 2f
        val a = angulo.value
        val cosA = cos(a)
        val sinA = sin(a)

        // Prumo tracejado, parado.
        val traco = (altura * 0.007f).coerceAtLeast(2.dp.toPx())
        drawLine(
            Paleta.Plumb,
            Offset(cx, topo),
            Offset(cx, topo + altura),
            strokeWidth = traco,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(altura * 0.022f, altura * 0.014f)),
        )

        fun projetar(p: PontoBoneco) = Offset(cx + p.dx * altura * cosA, topo + p.y * altura)
        fun atras(p: PontoBoneco) = p.dx * sinA < 0f

        val barra = altura * 0.009f
        // Pontos de trás primeiro; barras (ligando pares) no meio; frente por cima.
        val ordenados = PONTOS.sortedBy { if (atras(it)) 0 else 1 }
        ordenados.filter(::atras).forEach { p ->
            drawCircle(Paleta.FigureDotBack, p.raio * altura * ESCALA_ATRAS, projetar(p))
        }
        BARRAS.forEach { (i, j) ->
            drawLine(Paleta.FigureDot, projetar(PONTOS[i]), projetar(PONTOS[j]), barra, cap = StrokeCap.Round)
        }
        ordenados.filterNot(::atras).forEach { p ->
            drawCircle(Paleta.FigureDot, p.raio * altura, projetar(p))
        }
    }
}

/** Ponto do boneco: deslocamento lateral e altura em frações da altura do boneco (proporções da tela 2). */
private data class PontoBoneco(val dx: Float, val y: Float, val raio: Float)

private val PONTOS = listOf(
    PontoBoneco(0f, 0.195f, 0.058f),       // 0 cabeça
    PontoBoneco(-0.164f, 0.408f, 0.0435f), // 1 ombro esquerdo (na tela)
    PontoBoneco(0.164f, 0.394f, 0.0435f),  // 2 ombro direito
    PontoBoneco(-0.133f, 0.638f, 0.0435f), // 3 quadril
    PontoBoneco(0.136f, 0.645f, 0.0435f),  // 4 quadril
    PontoBoneco(-0.098f, 0.886f, 0.0435f), // 5 pé
    PontoBoneco(0.101f, 0.890f, 0.0435f),  // 6 pé
)
private val BARRAS = listOf(1 to 2, 3 to 4)
private const val ESCALA_ATRAS = 0.88f
private const val DURACAO_VOLTA_MS = 3_000

@Composable
private fun anguloGiro(): State<Float> {
    val context = LocalContext.current
    val animacoesLigadas = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
    }
    if (!animacoesLigadas) return remember { mutableFloatStateOf(0f) }
    return rememberInfiniteTransition(label = "boneco").animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(DURACAO_VOLTA_MS, easing = LinearEasing), RepeatMode.Restart),
        label = "angulo",
    )
}

/** Medalha dourada (aro, estrela e fitas), desenhada em código. */
@Composable
fun MedalhaDourada(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val s = size.minDimension
        val ox = (size.width - s) / 2f
        val oy = (size.height - s) / 2f
        val centro = Offset(ox + s * 0.5f, oy + s * 0.38f)
        val traco = s * 0.075f
        val estiloFita = Stroke(traco, cap = StrokeCap.Round, join = StrokeJoin.Round)
        // Fitas: dois "V" saindo de baixo do aro.
        listOf(-1f, 1f).forEach { lado ->
            val fita = Path().apply {
                moveTo(centro.x + lado * s * 0.17f, centro.y + s * 0.24f)
                lineTo(centro.x + lado * s * 0.27f, oy + s * 0.95f)
                lineTo(centro.x + lado * s * 0.14f, oy + s * 0.86f)
                lineTo(centro.x + lado * s * 0.03f, oy + s * 0.97f)
                lineTo(centro.x - lado * s * 0.02f, centro.y + s * 0.3f)
            }
            drawPath(fita, Paleta.Gold, style = estiloFita)
        }
        drawCircle(Paleta.BgMid, s * 0.3f, centro)
        drawCircle(Paleta.Gold, s * 0.3f, centro, style = Stroke(traco))
        // Estrela de 5 pontas.
        val estrela = Path()
        for (i in 0 until 10) {
            val r = if (i % 2 == 0) s * 0.16f else s * 0.068f
            val ang = -PI / 2 + i * PI / 5
            val p = Offset(centro.x + (r * cos(ang)).toFloat(), centro.y + (r * sin(ang)).toFloat())
            if (i == 0) estrela.moveTo(p.x, p.y) else estrela.lineTo(p.x, p.y)
        }
        estrela.close()
        drawPath(estrela, Paleta.Gold)
    }
}
