package br.com.alinealves.avaliacaopostural.data.pose

import br.com.alinealves.avaliacaopostural.domain.pose.MetricasImagem

/** Cálculo de brilho e nitidez sobre pixels ARGB. Puro (sem Android), testado na JVM. */
object MetricasImagemCalc {

    /** Luminância 0–255 (ITU-R BT.601) de cada pixel ARGB. */
    fun luminancia(argb: IntArray): IntArray = IntArray(argb.size) { i ->
        val p = argb[i]
        val r = (p shr 16) and 0xFF
        val g = (p shr 8) and 0xFF
        val b = p and 0xFF
        (299 * r + 587 * g + 114 * b) / 1000
    }

    fun brilhoMedio(lum: IntArray): Double = if (lum.isEmpty()) 0.0 else lum.average() / 255.0

    /**
     * Variância do Laplaciano (kernel 4-vizinhos). Medida clássica de foco: bordas nítidas geram
     * respostas fortes e variadas; imagens borradas, respostas fracas e uniformes.
     */
    fun varianciaLaplaciano(lum: IntArray, largura: Int, altura: Int): Double {
        require(lum.size == largura * altura)
        if (largura < 3 || altura < 3) return 0.0
        var soma = 0.0
        var somaQuadrados = 0.0
        var n = 0
        for (y in 1 until altura - 1) {
            val linha = y * largura
            for (x in 1 until largura - 1) {
                val i = linha + x
                val v = (lum[i - 1] + lum[i + 1] + lum[i - largura] + lum[i + largura] - 4 * lum[i]).toDouble()
                soma += v
                somaQuadrados += v * v
                n++
            }
        }
        val media = soma / n
        return somaQuadrados / n - media * media
    }

    fun calcular(argb: IntArray, largura: Int, altura: Int): MetricasImagem {
        val lum = luminancia(argb)
        return MetricasImagem(brilhoMedio(lum), varianciaLaplaciano(lum, largura, altura))
    }
}
