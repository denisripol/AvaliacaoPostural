package br.com.alinealves.avaliacaopostural.feature.avaliacao.pontos

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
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
    val normal = Color(0xFF00E5FF)
    val alerta = Color(0xFFFFB300)
    val contorno = Color(0xCC000000)
    val esqueleto = Color(0xB3FFFFFF)
    val selecao = Color.White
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
 */
@Composable
fun SobreposicaoPontos(
    pontos: List<PontoAnatomico>,
    mostrarPontos: Boolean,
    mostrarEsqueleto: Boolean,
    selecionado: TipoPonto?,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier) {
        val porTipo = pontos.associateBy { it.tipo }
        fun pos(p: PontoAnatomico) = Offset((p.x * size.width).toFloat(), (p.y * size.height).toFloat())

        if (mostrarEsqueleto) {
            LIGACOES_ESQUELETO.forEach { (a, b) ->
                val pa = porTipo[a] ?: return@forEach
                val pb = porTipo[b] ?: return@forEach
                drawLine(CoresPontos.esqueleto, pos(pa), pos(pb), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
            }
        }
        if (mostrarPontos) {
            pontos.forEach { p -> desenharPonto(pos(p), ControleQualidade.pontoBaixaConfianca(p), p.tipo == selecionado) }
        }
    }
}

private fun DrawScope.desenharPonto(centro: Offset, alerta: Boolean, selecionado: Boolean) {
    val raio = (if (selecionado) 7 else 5).dp.toPx()
    if (selecionado) drawCircle(CoresPontos.selecao, radius = raio + 6.dp.toPx(), center = centro, style = Stroke(2.dp.toPx()))
    drawCircle(CoresPontos.contorno, radius = raio + 1.5.dp.toPx(), center = centro)
    drawCircle(if (alerta) CoresPontos.alerta else CoresPontos.normal, radius = raio, center = centro)
}
