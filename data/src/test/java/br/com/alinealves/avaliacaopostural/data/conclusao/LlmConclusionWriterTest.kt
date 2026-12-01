package br.com.alinealves.avaliacaopostural.data.conclusao

import br.com.alinealves.avaliacaopostural.domain.conclusion.AchadoEstruturado
import br.com.alinealves.avaliacaopostural.domain.conclusion.EntradaConclusao
import br.com.alinealves.avaliacaopostural.domain.model.CodigoMedida
import br.com.alinealves.avaliacaopostural.domain.model.ComponenteMedida
import br.com.alinealves.avaliacaopostural.domain.model.Direcao
import br.com.alinealves.avaliacaopostural.domain.model.OrigemMedida
import br.com.alinealves.avaliacaopostural.domain.model.UnidadeMedida
import br.com.alinealves.avaliacaopostural.domain.model.Vista
import br.com.alinealves.avaliacaopostural.domain.rules.Classificacao
import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertThrows
import org.junit.Test

class LlmConclusionWriterTest {

    private val entrada = EntradaConclusao(
        achados = listOf(
            AchadoEstruturado(
                slot = 1, vista = Vista.ANTERIOR, regraId = "R_OMBROS", medida = CodigoMedida.DESNIVEL_OMBROS,
                componente = ComponenteMedida.UNICO, valor = 4.5, unidade = UnidadeMedida.GRAUS, valorCm = 1.2,
                direcao = Direcao.DIREITA, classificacao = Classificacao.MODERADO, origem = OrigemMedida.IA,
                aproximada = false, texto = "Observa-se ombro direito mais baixo.",
            )
        ),
        padroes = emptyList(),
        observacoes = listOf("Relata dor."),
    )

    @Test
    fun `corpo da requisicao leva so achados estruturados`() {
        val json = Json.parseToJsonElement(LlmConclusionWriter().corpoRequisicao(entrada)).jsonObject
        assertThat(json.keys).containsExactly("achados", "padroes", "observacoes")
        val achado = json.getValue("achados").jsonArray.single().jsonObject
        assertThat(achado.keys).containsExactly(
            "vista", "regra", "medida", "componente", "valor", "unidade", "direcao", "classificacao", "origem", "texto",
        )
    }

    @Test
    fun `fora do MVP`() {
        assertThrows(UnsupportedOperationException::class.java) {
            kotlinx.coroutines.runBlocking { LlmConclusionWriter().redigir(entrada) }
        }
    }
}
