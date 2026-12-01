package br.com.alinealves.avaliacaopostural.data.protocolo

import br.com.alinealves.avaliacaopostural.domain.model.CodigoMedida
import br.com.alinealves.avaliacaopostural.domain.model.ProtocoloInvalidoException
import br.com.alinealves.avaliacaopostural.domain.model.RegraLinhaPrumo
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto
import br.com.alinealves.avaliacaopostural.domain.model.Vista
import com.google.common.truth.Truth.assertThat
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.File

class ProtocoloParserTest {

    /** O arquivo REAL que vai no APK. Se alguém editar e quebrar, este teste falha. */
    private val arquivoReal = File("src/main/assets/protocol/protocolo_padrao.json")

    @Test
    fun `protocolo padrao do app e valido`() {
        val p = ProtocoloParser.parse(arquivoReal.readText(Charsets.UTF_8))

        assertThat(p.versao).isEqualTo("1.0.0")
        assertThat(p.slots.map { it.id }).containsExactly(1, 2, 3, 4, 5, 6, 7, 8).inOrder()
        assertThat(p.slots.map { it.vista }).containsExactly(
            Vista.ANTERIOR, Vista.POSTERIOR, Vista.LATERAL_D, Vista.LATERAL_E,
            Vista.ADAMS, Vista.OUTRA, Vista.OUTRA, Vista.OUTRA,
        ).inOrder()

        val anterior = p.slot(1)!!
        assertThat(anterior.regraLinhaPrumo).isEqualTo(RegraLinhaPrumo.PONTO_MEDIO_MALEOLOS_MEDIAIS)
        assertThat(anterior.medidas).contains(CodigoMedida.DESNIVEL_OMBROS)
        assertThat(anterior.pontosNecessarios).containsAtLeast(TipoPonto.EIAS_D, TipoPonto.OMBRO_D_CENTRO_ARTICULAR)
        assertThat(p.slots.all { it.instrucoesDeFoto.isNotBlank() }).isTrue()
    }

    @Test
    fun `laterais usam os pontos do proprio lado`() {
        val p = ProtocoloParser.parse(arquivoReal.readText(Charsets.UTF_8))
        assertThat(p.slot(3)!!.pontosNecessarios).doesNotContain(TipoPonto.ORELHA_E)
        assertThat(p.slot(4)!!.pontosNecessarios).doesNotContain(TipoPonto.ORELHA_D)
    }

    @Test
    fun `codigo desconhecido e erro com mensagem clara`() {
        val quebrado = arquivoReal.readText(Charsets.UTF_8).replace("\"DESNIVEL_OMBROS\"", "\"DESNIVEL_OMBRO\"")
        val e = assertThrows(ProtocoloInvalidoException::class.java) { ProtocoloParser.parse(quebrado) }
        assertThat(e.problemas.joinToString()).contains("DESNIVEL_OMBRO")
    }

    @Test
    fun `vista desconhecida e erro`() {
        val quebrado = arquivoReal.readText(Charsets.UTF_8).replace("\"vista\": \"ADAMS\"", "\"vista\": \"FRENTE\"")
        assertThrows(ProtocoloInvalidoException::class.java) { ProtocoloParser.parse(quebrado) }
    }

    @Test
    fun `json malformado`() {
        val e = assertThrows(ProtocoloInvalidoException::class.java) { ProtocoloParser.parse("{ nao e json") }
        assertThat(e.problemas.single()).startsWith("JSON malformado")
    }

    @Test
    fun `menos de 8 slots e erro`() {
        val json = """{"versao":"x","slots":[{"id":1,"nome":"A","vista":"ANTERIOR"}]}"""
        assertThrows(ProtocoloInvalidoException::class.java) { ProtocoloParser.parse(json) }
    }
}
