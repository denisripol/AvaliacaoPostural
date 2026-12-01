package br.com.alinealves.avaliacaopostural.feature.avaliacao.recorte

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import br.com.alinealves.avaliacaopostural.domain.geometry.Mascara
import br.com.alinealves.avaliacaopostural.domain.geometry.Pincelada
import br.com.alinealves.avaliacaopostural.domain.geometry.Ponto
import br.com.alinealves.avaliacaopostural.feature.avaliacao.pontos.SobreposicaoPontos
import br.com.alinealves.avaliacaopostural.ui.components.carregadorRecortes
import kotlin.math.roundToInt

object CoresRecorte {
    val fantasma = Color(0xFFFFFFFF)
    val selecao = Color(0xFF40C4FF)
    val rascunho = Color(0xFF00E676)
    val laco = Color(0xFFFFEA00)
    val contorno = Color(0x99000000)
}

/**
 * Uma peça recortada como camada própria, desenhada numa área com a proporção da imagem.
 * A posição (mover, girar, ampliar, espelhar) e a transparência vêm de `graphicsLayer`;
 * os pontos anatômicos da peça são desenhados DENTRO da camada, então se movem com ela.
 */
@Composable
fun PecaCamada(
    camada: CamadaUi,
    caminhoFoto: String,
    larguraFoto: Int,
    alturaFoto: Int,
    selecionada: Boolean,
    modifier: Modifier = Modifier,
) {
    val c = camada.camada
    val t = c.transformacao
    val bitmap = pecaBitmap(caminhoFoto, larguraFoto, alturaFoto, camada.mascara, c.caminhoMascara)
    Box(
        modifier
            .fillMaxSize()
            .graphicsLayer {
                val k = size.width / larguraFoto
                transformOrigin = TransformOrigin((c.pivoX / larguraFoto).toFloat(), (c.pivoY / alturaFoto).toFloat())
                translationX = (t.dx * k).toFloat()
                translationY = (t.dy * k).toFloat()
                rotationZ = t.rotacaoGraus.toFloat()
                scaleX = (t.escala * if (t.espelhado) -1 else 1).toFloat()
                scaleY = t.escala.toFloat()
                alpha = c.opacidade.toFloat()
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val k = size.width / larguraFoto
            bitmap?.let {
                drawImage(
                    it,
                    dstOffset = IntOffset((c.mascaraX0 * k).roundToInt(), (c.mascaraY0 * k).roundToInt()),
                    dstSize = IntSize((c.mascaraLargura * k).roundToInt().coerceAtLeast(1), (c.mascaraAltura * k).roundToInt().coerceAtLeast(1)),
                )
            }
            if (selecionada) desenharContorno(camada.contorno, k, CoresRecorte.selecao, tracejado = false)
        }
        SobreposicaoPontos(
            pontos = camada.pontos,
            mostrarPontos = true,
            mostrarEsqueleto = true,
            selecionado = null,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

/** Contorno tracejado do lugar de onde as peças saíram (só das que foram movidas). */
@Composable
fun ContornosFantasma(camadas: List<CamadaUi>, larguraFoto: Int, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val k = size.width / larguraFoto
        camadas.filter { it.camada.visivel && !it.camada.transformacao.original }.forEach {
            desenharContorno(it.contorno, k, CoresRecorte.fantasma, tracejado = true)
        }
    }
}

/**
 * Pré-visualização do recorte em ajuste: máscara base + pinceladas (adicionar pinta,
 * remover apaga), numa camada fora da tela para o "apagar" funcionar, com transparência.
 */
@Composable
fun RascunhoRecorte(
    base: Mascara,
    pinceladas: List<Pincelada>,
    larguraFoto: Int,
    modifier: Modifier = Modifier,
) {
    val bitmap = mascaraBitmap(base)
    Canvas(
        modifier.graphicsLayer {
            alpha = 0.55f
            compositingStrategy = CompositingStrategy.Offscreen
        }
    ) {
        val k = size.width / larguraFoto
        bitmap?.let {
            drawImage(
                it,
                dstOffset = IntOffset((base.x0 * k).roundToInt(), (base.y0 * k).roundToInt()),
                dstSize = IntSize((base.largura * k).roundToInt().coerceAtLeast(1), (base.altura * k).roundToInt().coerceAtLeast(1)),
                colorFilter = ColorFilter.tint(CoresRecorte.rascunho),
            )
        }
        pinceladas.forEach { p ->
            val largura = (p.raio * 2 * k).toFloat()
            val blend = if (p.adicionar) BlendMode.SrcOver else BlendMode.Clear
            if (p.pontos.size == 1) {
                drawCircle(CoresRecorte.rascunho, largura / 2, Offset((p.pontos[0].x * k).toFloat(), (p.pontos[0].y * k).toFloat()), blendMode = blend)
            } else {
                drawPath(
                    caminho(p.pontos, k),
                    CoresRecorte.rascunho,
                    style = Stroke(largura, cap = StrokeCap.Round, join = StrokeJoin.Round),
                    blendMode = blend,
                )
            }
        }
    }
}

/** Laço sendo desenhado. */
@Composable
fun LacoEmDesenho(pontos: List<Ponto>, larguraFoto: Int, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        if (pontos.size < 2) return@Canvas
        val k = size.width / larguraFoto
        val path = caminho(pontos, k)
        drawPath(path, CoresRecorte.contorno, style = Stroke(4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(path, CoresRecorte.laco, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

private fun caminho(pontos: List<Ponto>, k: Float) = Path().apply {
    pontos.forEachIndexed { i, p ->
        val x = (p.x * k).toFloat()
        val y = (p.y * k).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
}

private fun DrawScope.desenharContorno(linhas: List<List<Ponto>>, k: Float, cor: Color, tracejado: Boolean) {
    val efeito = if (tracejado) PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 5.dp.toPx())) else null
    linhas.forEach { linha ->
        if (linha.size < 2) return@forEach
        val path = caminho(linha, k)
        drawPath(path, CoresRecorte.contorno, style = Stroke(3.5.dp.toPx(), pathEffect = efeito))
        drawPath(path, cor, style = Stroke(1.5.dp.toPx(), pathEffect = efeito))
    }
}

@Composable
private fun pecaBitmap(caminhoFoto: String, w: Int, h: Int, mascara: Mascara, chave: String): ImageBitmap? {
    if (LocalInspectionMode.current) return null
    val context = LocalContext.current
    val carregador = remember(context) { carregadorRecortes(context) }
    val bitmap by produceState<ImageBitmap?>(null, chave) {
        value = carregador.peca(caminhoFoto, w, h, mascara, chave)?.asImageBitmap()
    }
    return bitmap
}

@Composable
private fun mascaraBitmap(mascara: Mascara): ImageBitmap? {
    if (LocalInspectionMode.current) return null
    val context = LocalContext.current
    val carregador = remember(context) { carregadorRecortes(context) }
    val bitmap by produceState<ImageBitmap?>(null, mascara) {
        value = carregador.bitmapMascara(mascara)?.asImageBitmap()
    }
    return bitmap
}
