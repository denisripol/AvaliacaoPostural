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
import androidx.compose.ui.unit.dp
import br.com.alinealves.avaliacaopostural.domain.geometry.Ponto
import br.com.alinealves.avaliacaopostural.domain.model.OrigemPonto
import br.com.alinealves.avaliacaopostural.domain.model.PontoAnatomico
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto.CALCANHAR_D
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto.CALCANHAR_E
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto.COTOVELO_D
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto.COTOVELO_E
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto.JOELHO_D
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto.JOELHO_E
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto.OLHO_D
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto.OLHO_E
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto.OMBRO_D_CENTRO_ARTICULAR
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto.OMBRO_E_CENTRO_ARTICULAR
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto.ORELHA_D
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto.ORELHA_E
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto.PONTA_PE_D
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto.PONTA_PE_E
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto.PUNHO_D
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto.PUNHO_E
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto.QUADRIL_D_CENTRO_ARTICULAR
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto.QUADRIL_E_CENTRO_ARTICULAR
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto.TORNOZELO_D
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto.TORNOZELO_E
import br.com.alinealves.avaliacaopostural.domain.pose.ControleQualidade

/** Cores fixas (não seguem o tema): são desenhadas sobre fotos e precisam de contraste em qualquer fundo. */
object CoresPontos {
    /** Estimado pela IA com confiança adequada. */
    val normal = Color(0xFF00E5FF)
    /** Estimado pela IA com confiança baixa: precisa ser revisado. */
    val alerta = Color(0xFFFFB300)
    /** Marcado, ajustado ou confirmado pelo profissional. */
    val revisado = Color(0xFF76FF03)
    val contorno = Color(0xCC000000)
    val esqueleto = Color(0xB3FFFFFF)
    val selecao = Color.White
    val guia = Color(0xFFFFFFFF)
}

fun corDoPonto(p: PontoAnatomico): Color = when {
    p.origem != OrigemPonto.IA -> CoresPontos.revisado
    ControleQualidade.pontoBaixaConfianca(p) -> CoresPontos.alerta
    else -> CoresPontos.normal
}

/** Ligações desenhadas entre pontos (apenas visual, para o profissional conferir a detecção). */
val LIGACOES_ESQUELETO: List<Pair<TipoPonto, TipoPonto>> = listOf(
    OLHO_D to OLHO_E,
    ORELHA_D to ORELHA_E,
    OMBRO_D_CENTRO_ARTICULAR to OMBRO_E_CENTRO_ARTICULAR,
    QUADRIL_D_CENTRO_ARTICULAR to QUADRIL_E_CENTRO_ARTICULAR,
    OMBRO_D_CENTRO_ARTICULAR to QUADRIL_D_CENTRO_ARTICULAR,
    OMBRO_E_CENTRO_ARTICULAR to QUADRIL_E_CENTRO_ARTICULAR,
    OMBRO_D_CENTRO_ARTICULAR to COTOVELO_D, COTOVELO_D to PUNHO_D,
    OMBRO_E_CENTRO_ARTICULAR to COTOVELO_E, COTOVELO_E to PUNHO_E,
    QUADRIL_D_CENTRO_ARTICULAR to JOELHO_D, JOELHO_D to TORNOZELO_D,
    QUADRIL_E_CENTRO_ARTICULAR to JOELHO_E, JOELHO_E to TORNOZELO_E,
    TORNOZELO_D to CALCANHAR_D, CALCANHAR_D to PONTA_PE_D, TORNOZELO_D to PONTA_PE_D,
    TORNOZELO_E to CALCANHAR_E, CALCANHAR_E to PONTA_PE_E, TORNOZELO_E to PONTA_PE_E,
)

/**
 * Camada desenhada EXATAMENTE sobre a área da imagem (o chamador garante a mesma proporção),
 * então ponto normalizado (x, y) → pixel (x * largura, y * altura), sem letterbox.
 *
 * @param pontos pontos EFETIVOS (um por tipo; coluna com vários)
 * @param escala 1/zoom: mantém o tamanho visual dos pontos constante ao ampliar a foto
 * @param guia onde o ponto em marcação costuma ficar (normalizado), ou null
 */
@Composable
fun SobreposicaoPontos(
    pontos: List<PontoAnatomico>,
    mostrarPontos: Boolean,
    mostrarEsqueleto: Boolean,
    selecionado: TipoPonto?,
    modifier: Modifier = Modifier,
    escala: Float = 1f,
    guia: Ponto? = null,
) {
    Canvas(modifier) {
        val porTipo = pontos.filterNot { it.tipo.multiplo }.associateBy { it.tipo }
        fun pos(p: PontoAnatomico) = Offset((p.x * size.width).toFloat(), (p.y * size.height).toFloat())

        if (mostrarEsqueleto) {
            LIGACOES_ESQUELETO.forEach { (a, b) ->
                val pa = porTipo[a] ?: return@forEach
                val pb = porTipo[b] ?: return@forEach
                drawLine(CoresPontos.esqueleto, pos(pa), pos(pb), strokeWidth = 2.dp.toPx() * escala, cap = StrokeCap.Round)
            }
            // Coluna: liga os processos espinhosos na ordem marcada.
            pontos.filter { it.tipo.multiplo }.sortedBy { it.ordem }.zipWithNext { a, b ->
                drawLine(CoresPontos.revisado, pos(a), pos(b), strokeWidth = 2.dp.toPx() * escala, cap = StrokeCap.Round)
            }
        }
        guia?.let { desenharGuia(Offset((it.x * size.width).toFloat(), (it.y * size.height).toFloat()), escala) }
        if (mostrarPontos) {
            pontos.forEach { p -> desenharPonto(pos(p), corDoPonto(p), p.tipo == selecionado, escala) }
        }
    }
}

private fun DrawScope.desenharPonto(centro: Offset, cor: Color, selecionado: Boolean, escala: Float) {
    val raio = (if (selecionado) 7 else 5).dp.toPx() * escala
    if (selecionado) {
        drawCircle(CoresPontos.selecao, radius = raio + 6.dp.toPx() * escala, center = centro, style = Stroke(2.dp.toPx() * escala))
    }
    drawCircle(CoresPontos.contorno, radius = raio + 1.5.dp.toPx() * escala, center = centro)
    drawCircle(cor, radius = raio, center = centro)
}

/** Círculo tracejado "costuma ficar aqui". */
private fun DrawScope.desenharGuia(centro: Offset, escala: Float) {
    val raio = 22.dp.toPx() * escala
    val tracejado = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx() * escala, 4.dp.toPx() * escala))
    drawCircle(CoresPontos.contorno, raio, centro, style = Stroke(4.dp.toPx() * escala))
    drawCircle(CoresPontos.guia, raio, centro, style = Stroke(2.dp.toPx() * escala, pathEffect = tracejado))
    val braco = 6.dp.toPx() * escala
    drawLine(CoresPontos.guia, centro - Offset(braco, 0f), centro + Offset(braco, 0f), 1.5.dp.toPx() * escala)
    drawLine(CoresPontos.guia, centro - Offset(0f, braco), centro + Offset(0f, braco), 1.5.dp.toPx() * escala)
}
