package br.com.alinealves.avaliacaopostural.domain.geometry

import br.com.alinealves.avaliacaopostural.domain.model.Segmento
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto
import br.com.alinealves.avaliacaopostural.domain.model.TransformacaoCamada
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto.CALCANHAR_D
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto.CALCANHAR_E
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto.COTOVELO_D
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto.COTOVELO_E
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto.JOELHO_D
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto.JOELHO_E
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto.NARIZ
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
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Divide a máscara da pessoa nos 9 segmentos corporais (seção 5A), cruzando-a com os pontos da pose.
 *
 * Cada segmento é uma região-guia construída sobre os pontos: tronco e pelve são polígonos entre
 * ombros e quadris; cabeça, braços, pernas e pés são "ossos" (polilinhas). Cada pixel da pessoa
 * vai para a região mais próxima (distância 0 dentro dos polígonos). O resultado é aproximado e
 * pode ser ajustado com o pincel antes de confirmar.
 */
object DivisaoSegmentos {

    /** REVISAR. Fração do tronco (ombro→quadril) acima do quadril que já conta como pelve. */
    const val FRACAO_PELVE_ACIMA = 0.25

    /** Fração do tronco abaixo do quadril incluída na pelve (até a raiz da coxa). */
    const val FRACAO_PELVE_ABAIXO = 0.15

    /** A mão continua além do punho nesta fração do antebraço. */
    const val FRACAO_MAO = 0.4

    private sealed interface Regiao {
        fun distancia(p: Ponto): Double
    }

    private class Osso(val pontos: List<Ponto>) : Regiao {
        override fun distancia(p: Ponto): Double =
            if (pontos.size == 1) p.distancia(pontos[0]) else pontos.zipWithNext().minOf { (a, b) -> distSegmento(p, a, b) }
    }

    private class Poligono(val vertices: List<Ponto>) : Regiao {
        override fun distancia(p: Ponto): Double =
            if (dentro(p, vertices)) 0.0
            else vertices.indices.minOf { distSegmento(p, vertices[it], vertices[(it + 1) % vertices.size]) }
    }

    /**
     * @param pessoa máscara da pessoa (qualquer caixa, coordenadas da imagem)
     * @param pontos pontos efetivos em PIXELS da imagem
     * @return um recorte por segmento possível (segmentos sem pontos de referência ficam de fora)
     */
    fun dividir(pessoa: Mascara, pontos: Map<TipoPonto, Ponto>): Map<Segmento, Mascara> {
        val regioes = regioes(pontos)
        if (regioes.isEmpty() || pessoa.largura == 0) return emptyMap()
        val ordem = regioes.keys.toList()
        val lista = ordem.map { regioes.getValue(it) }
        val saidas = ordem.associateWith { Mascara(pessoa.largura, pessoa.altura, pessoa.x0, pessoa.y0) }
        val alvos = ordem.map { saidas.getValue(it) }

        for (ly in 0 until pessoa.altura) {
            for (lx in 0 until pessoa.largura) {
                val v = pessoa.alfa[ly * pessoa.largura + lx].toInt() and 0xFF
                if (v == 0) continue
                val p = Ponto(pessoa.x0 + lx + 0.5, pessoa.y0 + ly + 0.5)
                var melhor = 0
                var menor = Double.MAX_VALUE
                for (i in lista.indices) {
                    val d = lista[i].distancia(p)
                    if (d < menor) {
                        menor = d
                        melhor = i
                    }
                }
                alvos[melhor].alfa[ly * pessoa.largura + lx] = v.toByte()
            }
        }
        return saidas.mapValues { it.value.recortada() }.filterValues { !it.vazia }
    }

    private fun regioes(p: Map<TipoPonto, Ponto>): Map<Segmento, Regiao> = buildMap {
        val oD = p[OMBRO_D_CENTRO_ARTICULAR]
        val oE = p[OMBRO_E_CENTRO_ARTICULAR]
        val qD = p[QUADRIL_D_CENTRO_ARTICULAR]
        val qE = p[QUADRIL_E_CENTRO_ARTICULAR]

        if (oD != null && oE != null && qD != null && qE != null) {
            val topoPelveD = qD + (oD - qD) * FRACAO_PELVE_ACIMA
            val topoPelveE = qE + (oE - qE) * FRACAO_PELVE_ACIMA
            val basePelveD = qD + (qD - oD) * FRACAO_PELVE_ABAIXO
            val basePelveE = qE + (qE - oE) * FRACAO_PELVE_ABAIXO
            put(Segmento.TRONCO, Poligono(listOf(oD, oE, topoPelveE, topoPelveD)))
            put(Segmento.PELVE, Poligono(listOf(topoPelveD, topoPelveE, basePelveE, basePelveD)))
        }

        val cabeca = listOfNotNull(p[NARIZ], p[OLHO_D], p[OLHO_E], p[ORELHA_D], p[ORELHA_E])
            .takeIf { it.isNotEmpty() }
            ?.let { pts -> Ponto(pts.map { it.x }.average(), pts.map { it.y }.average()) }
        val pescoco = if (oD != null && oE != null) oD.medio(oE) else null
        when {
            cabeca != null && pescoco != null -> put(Segmento.CABECA_PESCOCO, Osso(listOf(cabeca, cabeca + (pescoco - cabeca) * 0.7)))
            cabeca != null -> put(Segmento.CABECA_PESCOCO, Osso(listOf(cabeca)))
        }

        fun braco(seg: Segmento, ombro: TipoPonto, cotovelo: TipoPonto, punho: TipoPonto) {
            val pts = listOfNotNull(p[ombro], p[cotovelo], p[punho])
            if (pts.size < 2) return
            val mao = p[punho]?.let { pu -> p[cotovelo]?.let { co -> pu + (pu - co) * FRACAO_MAO } }
            put(seg, Osso(pts + listOfNotNull(mao)))
        }
        braco(Segmento.BRACO_D, OMBRO_D_CENTRO_ARTICULAR, COTOVELO_D, PUNHO_D)
        braco(Segmento.BRACO_E, OMBRO_E_CENTRO_ARTICULAR, COTOVELO_E, PUNHO_E)

        fun perna(seg: Segmento, quadril: TipoPonto, joelho: TipoPonto, tornozelo: TipoPonto) {
            val pts = listOfNotNull(p[quadril], p[joelho], p[tornozelo])
            if (pts.size >= 2) put(seg, Osso(pts))
        }
        perna(Segmento.PERNA_D, QUADRIL_D_CENTRO_ARTICULAR, JOELHO_D, TORNOZELO_D)
        perna(Segmento.PERNA_E, QUADRIL_E_CENTRO_ARTICULAR, JOELHO_E, TORNOZELO_E)

        fun pe(seg: Segmento, calcanhar: TipoPonto, ponta: TipoPonto) {
            val pts = listOfNotNull(p[calcanhar], p[ponta])
            if (pts.size == 2) put(seg, Osso(pts))
        }
        pe(Segmento.PE_D, CALCANHAR_D, PONTA_PE_D)
        pe(Segmento.PE_E, CALCANHAR_E, PONTA_PE_E)
    }

    private fun distSegmento(p: Ponto, a: Ponto, b: Ponto): Double {
        val abx = b.x - a.x
        val aby = b.y - a.y
        val l2 = abx * abx + aby * aby
        if (l2 == 0.0) return p.distancia(a)
        val t = (((p.x - a.x) * abx + (p.y - a.y) * aby) / l2).coerceIn(0.0, 1.0)
        return hypot(p.x - (a.x + t * abx), p.y - (a.y + t * aby))
    }

    private fun dentro(p: Ponto, v: List<Ponto>): Boolean {
        var dentro = false
        var j = v.size - 1
        for (i in v.indices) {
            if ((v[i].y > p.y) != (v[j].y > p.y) &&
                p.x < (v[j].x - v[i].x) * (p.y - v[i].y) / (v[j].y - v[i].y) + v[i].x
            ) dentro = !dentro
            j = i
        }
        return dentro
    }

    /** Caixa envolvente da pessoa a partir dos pontos (px), com margem, limitada à imagem. */
    fun caixaPessoa(pontos: Collection<Ponto>, larguraImagem: Int, alturaImagem: Int): IntArray? {
        if (pontos.isEmpty()) return null
        val minX = pontos.minOf { it.x }
        val maxX = pontos.maxOf { it.x }
        val minY = pontos.minOf { it.y }
        val maxY = pontos.maxOf { it.y }
        val h = maxY - minY
        val margemX = max(maxX - minX, h * 0.3) * 0.25
        // Topo da cabeça fica acima dos olhos: margem maior em cima.
        val x0 = max(0.0, minX - margemX).toInt()
        val x1 = min(larguraImagem.toDouble(), maxX + margemX).toInt()
        val y0 = max(0.0, minY - h * 0.12).toInt()
        val y1 = min(alturaImagem.toDouble(), maxY + h * 0.05).toInt()
        if (x1 <= x0 || y1 <= y0) return null
        return intArrayOf(x0, y0, x1 - x0, y1 - y0)
    }
}

/** Posição da peça: aplica e desfaz a transformação de uma camada (escala/espelho → rotação → translação). */
object TransformacaoPeca {

    fun aplicar(p: Ponto, t: TransformacaoCamada, pivo: Ponto): Ponto {
        val d = p - pivo
        val escalado = Ponto(d.x * t.escala * (if (t.espelhado) -1 else 1), d.y * t.escala)
        val girado = Geometria.girar(escalado, Ponto(0.0, 0.0), t.rotacaoGraus)
        return pivo + girado + Ponto(t.dx, t.dy)
    }

    fun inverter(p: Ponto, t: TransformacaoCamada, pivo: Ponto): Ponto {
        val d = p - pivo - Ponto(t.dx, t.dy)
        val desgirado = Geometria.girar(d, Ponto(0.0, 0.0), -t.rotacaoGraus)
        val sx = t.escala * (if (t.espelhado) -1 else 1)
        return pivo + Ponto(desgirado.x / sx, desgirado.y / t.escala)
    }
}
