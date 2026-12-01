package br.com.alinealves.avaliacaopostural.domain.geometry

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * Máscara de recorte (equivalente a um bitmap ALPHA_8) na resolução da imagem original.
 * Cobre a região [x0, x0+largura) × [y0, y0+altura) da imagem; fora dela o valor é 0.
 * [alfa] guarda bytes sem sinal (0 = fora, 255 = dentro), linha por linha.
 */
class Mascara(
    val largura: Int,
    val altura: Int,
    val x0: Int = 0,
    val y0: Int = 0,
    val alfa: ByteArray = ByteArray(largura * altura),
) {
    init {
        require(largura >= 0 && altura >= 0 && alfa.size == largura * altura) { "Máscara inválida" }
    }

    /** Valor 0–255 na coordenada da IMAGEM. */
    fun valor(x: Int, y: Int): Int {
        val lx = x - x0
        val ly = y - y0
        if (lx < 0 || ly < 0 || lx >= largura || ly >= altura) return 0
        return alfa[ly * largura + lx].toInt() and 0xFF
    }

    fun contem(x: Double, y: Double): Boolean = valor(floor(x).toInt(), floor(y).toInt()) >= LIMIAR

    fun definir(x: Int, y: Int, v: Int) {
        val lx = x - x0
        val ly = y - y0
        if (lx < 0 || ly < 0 || lx >= largura || ly >= altura) return
        alfa[ly * largura + lx] = v.coerceIn(0, 255).toByte()
    }

    val pixelsDentro: Int get() = alfa.count { (it.toInt() and 0xFF) >= LIMIAR }
    val vazia: Boolean get() = pixelsDentro == 0

    fun copia() = Mascara(largura, altura, x0, y0, alfa.copyOf())

    /** Recorta à caixa envolvente dos pixels > 0 (mantém as coordenadas da imagem). Vazia → 0×0. */
    fun recortada(): Mascara {
        var minX = Int.MAX_VALUE
        var minY = Int.MAX_VALUE
        var maxX = -1
        var maxY = -1
        for (y in 0 until altura) for (x in 0 until largura) {
            if (alfa[y * largura + x].toInt() != 0) {
                minX = min(minX, x); maxX = max(maxX, x)
                minY = min(minY, y); maxY = max(maxY, y)
            }
        }
        if (maxX < 0) return Mascara(0, 0, x0, y0)
        val w = maxX - minX + 1
        val h = maxY - minY + 1
        val nova = ByteArray(w * h)
        for (y in 0 until h) System.arraycopy(alfa, (minY + y) * largura + minX, nova, y * w, w)
        return Mascara(w, h, x0 + minX, y0 + minY, nova)
    }

    /** Expande para cobrir a imagem inteira (útil para editar com o pincel). */
    fun naImagem(larguraImagem: Int, alturaImagem: Int): Mascara {
        val m = Mascara(larguraImagem, alturaImagem)
        for (y in 0 until altura) for (x in 0 until largura) {
            val v = alfa[y * largura + x]
            if (v.toInt() != 0) m.definir(x0 + x, y0 + y, v.toInt() and 0xFF)
        }
        return m
    }

    companion object {
        /** A partir deste valor o pixel conta como "dentro". */
        const val LIMIAR = 128

        /**
         * Rasteriza um polígono fechado (laço desenhado com o dedo), regra par-ímpar.
         * Vértices em pixels da imagem. O resultado já vem recortado à caixa envolvente.
         */
        fun doPoligono(vertices: List<Ponto>, larguraImagem: Int, alturaImagem: Int): Mascara {
            if (vertices.size < 3) return Mascara(0, 0)
            val minX = max(0, floor(vertices.minOf { it.x }).toInt())
            val maxX = min(larguraImagem - 1, ceil(vertices.maxOf { it.x }).toInt())
            val minY = max(0, floor(vertices.minOf { it.y }).toInt())
            val maxY = min(alturaImagem - 1, ceil(vertices.maxOf { it.y }).toInt())
            if (minX > maxX || minY > maxY) return Mascara(0, 0)
            val m = Mascara(maxX - minX + 1, maxY - minY + 1, minX, minY)
            val cruzamentos = ArrayList<Double>()
            for (y in minY..maxY) {
                val cy = y + 0.5 // centro do pixel
                cruzamentos.clear()
                for (i in vertices.indices) {
                    val a = vertices[i]
                    val b = vertices[(i + 1) % vertices.size]
                    if ((a.y <= cy && b.y > cy) || (b.y <= cy && a.y > cy)) {
                        cruzamentos += a.x + (cy - a.y) / (b.y - a.y) * (b.x - a.x)
                    }
                }
                cruzamentos.sort()
                var i = 0
                while (i + 1 < cruzamentos.size) {
                    val ini = max(minX, ceil(cruzamentos[i] - 0.5).toInt())
                    val fim = min(maxX, floor(cruzamentos[i + 1] - 0.5).toInt())
                    for (x in ini..fim) m.definir(x, y, 255)
                    i += 2
                }
            }
            return m.recortada()
        }
    }
}

/** Uma passada de pincel no ajuste do recorte (pontos em pixels da imagem). */
data class Pincelada(val pontos: List<Ponto>, val raio: Double, val adicionar: Boolean)

object Pincel {
    /**
     * Aplica as pinceladas, em ordem, sobre uma CÓPIA de [base] expandida para a imagem inteira
     * (adicionar pode sair da caixa original). Devolve a máscara recortada à nova caixa.
     */
    fun aplicar(base: Mascara, pinceladas: List<Pincelada>, larguraImagem: Int, alturaImagem: Int): Mascara {
        if (pinceladas.isEmpty()) return base.copia()
        val m = base.naImagem(larguraImagem, alturaImagem)
        pinceladas.forEach { p -> carimbar(m, p) }
        return m.recortada()
    }

    private fun carimbar(m: Mascara, p: Pincelada) {
        val valor = if (p.adicionar) 255 else 0
        val passo = max(1.0, p.raio / 3)
        val centros = if (p.pontos.size == 1) p.pontos else p.pontos.zipWithNext().flatMap { (a, b) ->
            val n = max(1, ceil(a.distancia(b) / passo).toInt())
            (0..n).map { i -> a + (b - a) * (i.toDouble() / n) }
        }
        val r2 = p.raio * p.raio
        centros.forEach { c ->
            for (y in floor(c.y - p.raio).toInt()..ceil(c.y + p.raio).toInt()) {
                for (x in floor(c.x - p.raio).toInt()..ceil(c.x + p.raio).toInt()) {
                    val dx = x + 0.5 - c.x
                    val dy = y + 0.5 - c.y
                    if (dx * dx + dy * dy <= r2) m.definir(x, y, valor)
                }
            }
        }
    }
}
