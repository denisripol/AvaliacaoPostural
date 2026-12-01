package br.com.alinealves.avaliacaopostural.data.pose

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class MetricasImagemCalcTest {

    private fun cinza(v: Int): Int = (0xFF shl 24) or (v shl 16) or (v shl 8) or v

    @Test
    fun `luminancia de cores puras`() {
        val lum = MetricasImagemCalc.luminancia(intArrayOf(cinza(0), cinza(255), 0xFFFF0000.toInt(), 0xFF00FF00.toInt()))
        assertThat(lum.toList()).containsExactly(0, 255, 76, 149).inOrder()
    }

    @Test
    fun `brilho medio`() {
        assertThat(MetricasImagemCalc.brilhoMedio(intArrayOf(0, 255))).isWithin(1e-9).of(0.5)
        assertThat(MetricasImagemCalc.brilhoMedio(IntArray(0))).isEqualTo(0.0)
    }

    @Test
    fun `imagem lisa tem nitidez zero`() {
        val lisa = IntArray(20 * 20) { 128 }
        assertThat(MetricasImagemCalc.varianciaLaplaciano(lisa, 20, 20)).isWithin(1e-9).of(0.0)
    }

    @Test
    fun `xadrez nitido tem mais nitidez que degrade suave`() {
        val l = 32
        val xadrez = IntArray(l * l) { i -> if (((i % l) / 4 + (i / l) / 4) % 2 == 0) 0 else 255 }
        val degrade = IntArray(l * l) { i -> (i % l) * 255 / (l - 1) }
        val nitido = MetricasImagemCalc.varianciaLaplaciano(xadrez, l, l)
        val suave = MetricasImagemCalc.varianciaLaplaciano(degrade, l, l)
        assertThat(nitido).isGreaterThan(1000.0)
        assertThat(suave).isLessThan(5.0)
    }

    @Test
    fun `imagem minuscula nao quebra`() {
        assertThat(MetricasImagemCalc.varianciaLaplaciano(IntArray(4), 2, 2)).isEqualTo(0.0)
    }

    @Test
    fun `calcular junta as duas metricas`() {
        val m = MetricasImagemCalc.calcular(IntArray(9) { cinza(51) }, 3, 3)
        assertThat(m.brilhoMedio).isWithin(1e-9).of(0.2)
        assertThat(m.nitidez).isWithin(1e-9).of(0.0)
    }
}
