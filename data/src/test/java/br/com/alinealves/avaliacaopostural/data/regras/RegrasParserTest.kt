package br.com.alinealves.avaliacaopostural.data.regras

import br.com.alinealves.avaliacaopostural.data.protocolo.ProtocoloParser
import br.com.alinealves.avaliacaopostural.domain.model.CodigoMedida
import br.com.alinealves.avaliacaopostural.domain.model.Direcao
import br.com.alinealves.avaliacaopostural.domain.rules.Classificacao
import br.com.alinealves.avaliacaopostural.domain.rules.RegrasInvalidasException
import com.google.common.truth.Truth.assertThat
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.File

class RegrasParserTest {

    /** O arquivo REAL que vai no APK. */
    private val arquivoReal = File("src/main/assets/rules/regras_v1.json")
    private val texto get() = arquivoReal.readText(Charsets.UTF_8)

    @Test
    fun `arquivo de regras do app e valido`() {
        val r = RegrasParser.parse(texto)
        assertThat(r.versao).isEqualTo("1.0.0")
        assertThat(r.regras).isNotEmpty()
        assertThat(r.padroes.map { it.id }).containsExactly("P_CRUZADA_SUPERIOR", "P_CRUZADA_INFERIOR")
    }

    @Test
    fun `valores clinicos iniciais estao marcados para revisao`() {
        val r = RegrasParser.parse(texto)
        assertThat(r.revisar).isTrue()
        assertThat(r.regras.all { it.revisar }).isTrue()
        assertThat(r.padroes.all { it.revisar }).isTrue()
    }

    @Test
    fun `toda medida do protocolo tem regra`() {
        val r = RegrasParser.parse(texto)
        val protocolo = ProtocoloParser.parse(File("src/main/assets/protocol/protocolo_padrao.json").readText(Charsets.UTF_8))
        val medidasDoProtocolo = protocolo.slots.flatMap { it.medidas }.toSet()
        assertThat(r.regras.map { it.medida }.toSet()).containsAtLeastElementsIn(medidasDoProtocolo)
        assertThat(r.regras.map { it.medida }.toSet()).containsExactlyElementsIn(CodigoMedida.entries)
    }

    @Test
    fun `regras separadas por direcao cobrem os dois sentidos`() {
        val r = RegrasParser.parse(texto)
        val retrope = r.regras.filter { it.medida == CodigoMedida.RETROPE }.flatMap { it.direcoes }
        assertThat(retrope).containsExactly(Direcao.VALGO, Direcao.VARO)
        val pelve = r.regras.filter { it.medida == CodigoMedida.INCLINACAO_PELVE_LATERAL }.flatMap { it.direcoes }
        assertThat(pelve).containsExactly(Direcao.ANTEVERSAO, Direcao.RETROVERSAO)
    }

    @Test
    fun `toda regra tem as quatro classificacoes`() {
        val r = RegrasParser.parse(texto)
        r.regras.forEach { regra ->
            assertThat(regra.faixas.map { it.classificacao }).containsExactlyElementsIn(Classificacao.entries)
        }
    }

    @Test
    fun `medida desconhecida e erro`() {
        val quebrado = texto.replace("\"medida\": \"GIBOSIDADE\"", "\"medida\": \"GIBOSIDADES\"")
        val e = assertThrows(RegrasInvalidasException::class.java) { RegrasParser.parse(quebrado) }
        assertThat(e.problemas.joinToString()).contains("GIBOSIDADES")
    }

    @Test
    fun `texto com diagnostico e recusado`() {
        val quebrado = texto.replace("Observa-se desnível de ombros", "Diagnóstico de desnível de ombros")
        val e = assertThrows(RegrasInvalidasException::class.java) { RegrasParser.parse(quebrado) }
        assertThat(e.problemas.joinToString()).contains("diagnóstico")
    }

    @Test
    fun `json malformado`() {
        val e = assertThrows(RegrasInvalidasException::class.java) { RegrasParser.parse("{ nada") }
        assertThat(e.problemas.single()).startsWith("JSON malformado")
    }
}
