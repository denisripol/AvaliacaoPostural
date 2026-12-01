package br.com.alinealves.avaliacaopostural.feature.aluno.comparacao

import app.cash.turbine.test
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeAvaliacaoRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeConclusaoRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.avaliacaoExemplo
import br.com.alinealves.avaliacaopostural.domain.model.CodigoMedida
import br.com.alinealves.avaliacaopostural.domain.model.ComponenteMedida
import br.com.alinealves.avaliacaopostural.domain.model.MedidaRegistrada
import br.com.alinealves.avaliacaopostural.domain.model.StatusAvaliacao
import br.com.alinealves.avaliacaopostural.domain.model.UnidadeMedida
import br.com.alinealves.avaliacaopostural.domain.model.Vista
import br.com.alinealves.avaliacaopostural.domain.usecase.laudo.CompararAvaliacoes
import br.com.alinealves.avaliacaopostural.domain.usecase.laudo.ObservarAvaliacoesAprovadas
import br.com.alinealves.avaliacaopostural.testutil.MainDispatcherRule
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import java.time.Instant

class ComparacaoViewModelTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    private fun aprovada(id: Long, data: String) =
        avaliacaoExemplo(id = id, alunoId = 1, data = Instant.parse(data), status = StatusAvaliacao.APROVADA)

    private val avaliacoes = FakeAvaliacaoRepository(
        listOf(
            aprovada(1, "2026-01-10T12:00:00Z"),
            aprovada(2, "2026-03-10T12:00:00Z"),
            aprovada(3, "2026-06-10T12:00:00Z"),
            avaliacaoExemplo(id = 4, alunoId = 1, data = Instant.parse("2026-07-10T12:00:00Z")), // rascunho: fora
        )
    )
    private val conclusoes = FakeConclusaoRepository(avaliacoes).apply {
        medidas.value = listOf(1L to 6.0, 2L to 4.0, 3L to 1.0).map { (id, v) ->
            MedidaRegistrada(
                avaliacaoId = id, slot = 1, vista = Vista.ANTERIOR, codigo = CodigoMedida.DESNIVEL_OMBROS,
                componente = ComponenteMedida.UNICO, unidade = UnidadeMedida.GRAUS, valor = v, direcao = null,
                valorCm = null, classificacao = null, regraId = null, origem = null, aproximada = false, motivo = null,
            )
        }
    }

    private fun viewModel(alunoId: Long = 1) =
        ComparacaoViewModel(alunoId, ObservarAvaliacoesAprovadas(avaliacoes), CompararAvaliacoes(avaliacoes, conclusoes))

    @Test
    fun `por padrao compara as duas aprovadas mais recentes`() = runTest {
        viewModel().state.test {
            val s = expectMostRecentItem()
            assertThat(s.aprovadas.map { it.id }).containsExactly(3L, 2L, 1L).inOrder()
            assertThat(s.idA to s.idB).isEqualTo(2L to 3L)
            assertThat(s.comparacao!!.linhas.single().diferenca).isEqualTo(-3.0)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `escolher outra avaliacao e trocar de lugar`() = runTest {
        val vm = viewModel()
        vm.state.test {
            expectMostRecentItem()
            vm.escolherA(1)
            val s = expectMostRecentItem()
            assertThat(s.idA to s.idB).isEqualTo(1L to 3L)
            assertThat(s.comparacao!!.linhas.single().diferenca).isEqualTo(-5.0)

            vm.escolherA(3) // já está no seletor 2: troca
            assertThat(expectMostRecentItem().let { it.idA to it.idB }).isEqualTo(3L to 1L)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `menos de duas aprovadas`() = runTest {
        avaliacoes.avaliacoes.value = mapOf(1L to aprovada(1, "2026-01-10T12:00:00Z"))
        viewModel().state.test {
            val s = expectMostRecentItem()
            assertThat(s.insuficiente).isTrue()
            assertThat(s.comparacao).isNull()
            cancelAndIgnoreRemainingEvents()
        }
    }
}
