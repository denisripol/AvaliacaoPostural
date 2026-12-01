package br.com.alinealves.avaliacaopostural.data.local.db

import br.com.alinealves.avaliacaopostural.domain.model.MotivoReprovacao
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class ConvertersTest {

    private val c = Converters()

    @Test
    fun `datas ida e volta`() {
        val data = LocalDate.of(1990, 2, 28)
        assertThat(c.longParaLocalDate(c.localDateParaLong(data))).isEqualTo(data)
        val instante = Instant.parse("2026-12-01T12:34:56.789Z")
        assertThat(c.longParaInstant(c.instantParaLong(instante))).isEqualTo(instante)
    }

    @Test
    fun `motivos ida e volta`() {
        val motivos = listOf(MotivoReprovacao.RESOLUCAO_BAIXA, MotivoReprovacao.ORIENTACAO_PAISAGEM)
        val texto = c.motivosParaTexto(motivos)
        assertThat(texto).isEqualTo("RESOLUCAO_BAIXA,ORIENTACAO_PAISAGEM")
        assertThat(c.textoParaMotivos(texto)).isEqualTo(motivos)
    }

    @Test
    fun `lista vazia, nulo e codigo desconhecido`() {
        assertThat(c.textoParaMotivos(c.motivosParaTexto(emptyList()))).isEmpty()
        assertThat(c.textoParaMotivos(null)).isEmpty()
        assertThat(c.textoParaMotivos("CODIGO_ANTIGO,IMAGEM_ESCURA")).containsExactly(MotivoReprovacao.IMAGEM_ESCURA)
    }
}
