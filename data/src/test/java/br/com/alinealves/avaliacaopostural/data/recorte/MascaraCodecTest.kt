package br.com.alinealves.avaliacaopostural.data.recorte

import br.com.alinealves.avaliacaopostural.domain.geometry.Mascara
import com.google.common.truth.Truth.assertThat
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException

class MascaraCodecTest {

    @Test
    fun `ida e volta preserva tamanho, posicao e valores`() {
        val m = Mascara(300, 200, x0 = 40, y0 = 70)
        for (y in 80 until 200) for (x in 60 until 250) m.definir(x, y, 255)
        m.definir(41, 71, 37) // borda suave
        val volta = MascaraCodec.decodificar(MascaraCodec.codificar(m))
        assertThat(listOf(volta.largura, volta.altura, volta.x0, volta.y0)).containsExactly(300, 200, 40, 70).inOrder()
        assertThat(volta.alfa).isEqualTo(m.alfa)
    }

    @Test
    fun `mascara tipica comprime muito`() {
        val m = Mascara(1000, 1000)
        for (y in 100 until 900) for (x in 300 until 700) m.definir(x, y, 255)
        assertThat(MascaraCodec.codificar(m).size).isLessThan(20_000) // 1 MB cru
    }

    @Test
    fun `mascara vazia`() {
        val volta = MascaraCodec.decodificar(MascaraCodec.codificar(Mascara(0, 0)))
        assertThat(volta.vazia).isTrue()
    }

    @Test
    fun `conteudo invalido`() {
        assertThrows(IOException::class.java) { MascaraCodec.decodificar("qualquer coisa aqui".toByteArray()) }
        val truncado = MascaraCodec.codificar(Mascara(50, 50, alfa = ByteArray(2500) { 1 })).copyOf(30)
        assertThrows(Exception::class.java) { MascaraCodec.decodificar(truncado) }
    }
}
