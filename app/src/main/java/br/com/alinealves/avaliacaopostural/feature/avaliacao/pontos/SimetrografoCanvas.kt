package br.com.alinealves.avaliacaopostural.feature.avaliacao.pontos

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import br.com.alinealves.avaliacaopostural.domain.geometry.Ponto
import br.com.alinealves.avaliacaopostural.domain.geometry.Simetrografo
import br.com.alinealves.avaliacaopostural.domain.model.PontoAnatomico
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot

/** Cores fixas do simetrógrafo: desenhadas sobre fotos, precisam de contraste em qualquer fundo. */
object CoresSimetrografo {
    val grade = Color(0x59FFFFFF)
    val prumo = Color(0xFFFF1744)
    val nivel = Color(0xFFFFEA00)
    val calibracao = Color(0xFFE040FB)
    val inclinacao = Color(0xFF00E676)
    val contorno = Color(0x99000000)
}

/**
 * Desenha o simetrógrafo numa área com a MESMA proporção da imagem.
 * Escala tela/imagem: k = largura da área / largura da imagem.
 *
 * Grade, prumo, níveis e calibração estão no sistema corrigido: desenhamos girando o canvas por
 * +rotação em torno do centro da imagem, então eles aparecem alinhados à vertical real da foto.
 */
@Composable
fun SimetrografoCanvas(
    sim: Simetrografo,
    pontos: List<PontoAnatomico>,
    mostrarGrade: Boolean,
    mostrarPrumo: Boolean,
    mostrarNiveis: Boolean,
    ferramenta: Ferramenta,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier) {
        val k = size.width / sim.larguraPx
        val centro = Offset((sim.centro.x * k).toFloat(), (sim.centro.y * k).toFloat())
        // Margem para cobrir a imagem inteira mesmo com o desenho girado.
        val margem = (hypot(sim.larguraPx.toDouble(), sim.alturaPx.toDouble()) * k).toFloat()

        clipRect {
            rotate(sim.rotacaoGraus.toFloat(), pivot = centro) {
                if (mostrarGrade) desenharGrade(sim, k, margem)
                if (mostrarNiveis) {
                    sim.linhasHorizontais.forEach { linha ->
                        val y = (linha.y * k).toFloat()
                        linhaTracejada(CoresSimetrografo.nivel, Offset(-margem, y), Offset(size.width + margem, y))
                    }
                }
                if (ferramenta == Ferramenta.Calibracao) {
                    listOfNotNull(sim.topoCabecaY, sim.baseY).forEach { yPx ->
                        val y = (yPx * k).toFloat()
                        linhaComContorno(CoresSimetrografo.calibracao, Offset(-margem, y), Offset(size.width + margem, y), 3f)
                    }
                }
                if (mostrarPrumo) {
                    val x = (sim.prumoX * k).toFloat()
                    linhaComContorno(CoresSimetrografo.prumo, Offset(x, -margem), Offset(x, size.height + margem), 3f)
                }
            }

            // Desnível real de cada par (sem girar: os pontos estão na foto original).
            if (mostrarNiveis) {
                val porTipo = pontos.associateBy { it.tipo }
                sim.linhasHorizontais.forEach { linha ->
                    val d = porTipo[linha.tipoD] ?: return@forEach
                    val e = porTipo[linha.tipoE] ?: return@forEach
                    linhaComContorno(CoresSimetrografo.nivel, naTela(d, size.width, size.height), naTela(e, size.width, size.height), 2.5f)
                }
            }

            if (ferramenta is Ferramenta.Inclinacao) {
                val t = Offset((ferramenta.topo.x * k).toFloat(), (ferramenta.topo.y * k).toFloat())
                val b = Offset((ferramenta.base.x * k).toFloat(), (ferramenta.base.y * k).toFloat())
                linhaComContorno(CoresSimetrografo.inclinacao, t, b, 3f)
                listOf(t, b).forEach { alca(it) }
            }
        }
    }
}

private fun naTela(p: PontoAnatomico, largura: Float, altura: Float) =
    Offset((p.x * largura).toFloat(), (p.y * altura).toFloat())

private fun DrawScope.desenharGrade(sim: Simetrografo, k: Float, margem: Float) {
    val lado = (sim.ladoQuadradoPx * k).toFloat()
    if (lado < MENOR_QUADRADO_DP.dp.toPx()) return // quadrados minúsculos viram ruído
    val origem = sim.origemGrade
    val ox = (origem.x * k).toFloat()
    val oy = (origem.y * k).toFloat()
    val espessura = 1.dp.toPx()

    val xIni = ox - ceil((ox + margem) / lado) * lado
    val xFim = size.width + margem
    var x = xIni
    while (x <= xFim) {
        drawLine(CoresSimetrografo.grade, Offset(x, -margem), Offset(x, size.height + margem), espessura)
        x += lado
    }
    val yIni = oy - ceil((oy + margem) / lado) * lado
    val yFim = oy + floor((size.height + margem - oy) / lado) * lado
    var y = yIni
    while (y <= yFim) {
        drawLine(CoresSimetrografo.grade, Offset(-margem, y), Offset(size.width + margem, y), espessura)
        y += lado
    }
}

private fun DrawScope.linhaComContorno(cor: Color, a: Offset, b: Offset, espessuraDp: Float) {
    drawLine(CoresSimetrografo.contorno, a, b, (espessuraDp + 2).dp.toPx(), cap = StrokeCap.Round)
    drawLine(cor, a, b, espessuraDp.dp.toPx(), cap = StrokeCap.Round)
}

private fun DrawScope.linhaTracejada(cor: Color, a: Offset, b: Offset) {
    drawLine(
        cor, a, b,
        strokeWidth = 1.5.dp.toPx(),
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx())),
    )
}

private fun DrawScope.alca(centro: Offset) {
    drawCircle(CoresSimetrografo.contorno, 13.dp.toPx(), centro)
    drawCircle(CoresSimetrografo.inclinacao, 11.dp.toPx(), centro, style = Stroke(3.dp.toPx()))
    drawCircle(CoresSimetrografo.inclinacao, 4.dp.toPx(), centro)
}

/** Converte toque na tela para pixels da imagem. */
fun telaParaImagem(toque: Offset, larguraTela: Float, larguraImagemPx: Int): Ponto {
    val k = larguraTela / larguraImagemPx
    return Ponto((toque.x / k).toDouble(), (toque.y / k).toDouble())
}

private const val MENOR_QUADRADO_DP = 4
