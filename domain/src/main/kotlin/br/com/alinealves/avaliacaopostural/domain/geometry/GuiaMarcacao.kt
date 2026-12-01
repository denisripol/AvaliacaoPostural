package br.com.alinealves.avaliacaopostural.domain.geometry

import br.com.alinealves.avaliacaopostural.domain.model.PontoAnatomico
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto.CALCANHAR_D
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto.CALCANHAR_E
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto.ORELHA_D
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto.ORELHA_E
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto.OMBRO_D_CENTRO_ARTICULAR
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto.OMBRO_E_CENTRO_ARTICULAR
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto.PONTA_PE_D
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto.PONTA_PE_E
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto.QUADRIL_D_CENTRO_ARTICULAR
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto.QUADRIL_E_CENTRO_ARTICULAR
import br.com.alinealves.avaliacaopostural.domain.model.Vista
import kotlin.math.sign

/**
 * Guia da marcação manual: estima ONDE COSTUMA FICAR um ponto que a IA não detecta, a partir
 * dos pontos detectados. É só uma sugestão visual (círculo tracejado): nunca é gravada como ponto.
 *
 * Proporções aproximadas (REVISAR com o profissional); o objetivo é só levar o olhar à região certa.
 */
object GuiaMarcacao {

    /** @return posição normalizada (0–1) sugerida, ou null se faltar referência. */
    fun estimar(tipo: TipoPonto, vista: Vista, pontos: List<PontoAnatomico>, larguraPx: Int, alturaPx: Int): Ponto? {
        val p = CalculoSimetrografo.pontosPreferidos(pontos).mapValues { Ponto(it.value.x * larguraPx, it.value.y * alturaPx) }
        val px = estimarPx(tipo, vista, p) ?: return null
        return Ponto((px.x / larguraPx).coerceIn(0.0, 1.0), (px.y / alturaPx).coerceIn(0.0, 1.0))
    }

    private fun estimarPx(tipo: TipoPonto, vista: Vista, p: Map<TipoPonto, Ponto>): Ponto? {
        val lateral = vista == Vista.LATERAL_D || vista == Vista.LATERAL_E
        // Nas laterais, usa o lado que está voltado para a câmera.
        val ladoVisivelD = vista != Vista.LATERAL_E
        val ombro = { d: Boolean -> p[if (d) OMBRO_D_CENTRO_ARTICULAR else OMBRO_E_CENTRO_ARTICULAR] }
        val quadril = { d: Boolean -> p[if (d) QUADRIL_D_CENTRO_ARTICULAR else QUADRIL_E_CENTRO_ARTICULAR] }
        val meioOmbros = medio(p[OMBRO_D_CENTRO_ARTICULAR], p[OMBRO_E_CENTRO_ARTICULAR])
        val meioQuadris = medio(p[QUADRIL_D_CENTRO_ARTICULAR], p[QUADRIL_E_CENTRO_ARTICULAR])

        return when (tipo) {
            TipoPonto.C7 -> {
                if (lateral) {
                    val o = ombro(ladoVisivelD) ?: return null
                    val orelha = p[if (ladoVisivelD) ORELHA_D else ORELHA_E] ?: return null
                    // Acima do ombro, em direção à orelha, e para trás (lado oposto aos dedos).
                    o + (orelha - o) * 0.3 + Ponto(-anterior(p, ladoVisivelD) * o.distancia(orelha) * 0.25, 0.0)
                } else {
                    val o = meioOmbros ?: return null
                    val orelhas = medio(p[ORELHA_D], p[ORELHA_E]) ?: return o
                    o + (orelhas - o) * 0.3
                }
            }
            TipoPonto.EIAS_D, TipoPonto.EIAS_E, TipoPonto.EIPS_D, TipoPonto.EIPS_E -> {
                val direito = tipo == TipoPonto.EIAS_D || tipo == TipoPonto.EIPS_D
                val q = quadril(direito) ?: return null
                val o = ombro(direito) ?: return q
                val acima = q + (o - q) * 0.15
                when {
                    lateral -> {
                        val sentido = if (tipo == TipoPonto.EIAS_D || tipo == TipoPonto.EIAS_E) 1.0 else -1.0
                        acima + Ponto(sentido * anterior(p, direito) * q.distancia(o) * 0.12, 0.0)
                    }
                    // EIPS fica mais perto da linha média que o centro articular do quadril.
                    tipo == TipoPonto.EIPS_D || tipo == TipoPonto.EIPS_E ->
                        meioQuadris?.let { acima + Ponto((it.x - acima.x) * 0.4, 0.0) } ?: acima
                    else -> acima
                }
            }
            TipoPonto.ESCAPULA_ANGULO_INFERIOR_D, TipoPonto.ESCAPULA_ANGULO_INFERIOR_E -> {
                val direito = tipo == TipoPonto.ESCAPULA_ANGULO_INFERIOR_D
                val o = ombro(direito) ?: return null
                val q = quadril(direito) ?: return null
                val base = o + (q - o) * 0.35
                meioOmbros?.let { base + Ponto((it.x - base.x) * 0.3, 0.0) } ?: base
            }
            TipoPonto.TRONCO_ADAMS_D, TipoPonto.TRONCO_ADAMS_E -> {
                val direito = tipo == TipoPonto.TRONCO_ADAMS_D
                val o = ombro(direito) ?: return null
                val q = quadril(direito) ?: return o
                o + (q - o) * 0.35
            }
            // Processos espinhosos: a linha média entre ombros e quadris.
            TipoPonto.PROCESSO_ESPINHOSO -> medio(meioOmbros, meioQuadris)
            else -> p[tipo] // pontos da IA: a própria posição detectada
        }
    }

    /** +1 se os dedos apontam para a direita da imagem, -1 se para a esquerda. */
    private fun anterior(p: Map<TipoPonto, Ponto>, direito: Boolean): Double {
        val calcanhar = p[if (direito) CALCANHAR_D else CALCANHAR_E] ?: return 1.0
        val ponta = p[if (direito) PONTA_PE_D else PONTA_PE_E] ?: return 1.0
        return sign(ponta.x - calcanhar.x).takeIf { it != 0.0 } ?: 1.0
    }

    private fun medio(a: Ponto?, b: Ponto?): Ponto? = if (a != null && b != null) a.medio(b) else a ?: b
}
