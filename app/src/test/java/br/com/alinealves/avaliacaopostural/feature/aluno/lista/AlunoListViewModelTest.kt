package br.com.alinealves.avaliacaopostural.feature.aluno.lista

import app.cash.turbine.test
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeAlunoRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeAvaliacaoRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.RelogioFixo
import br.com.alinealves.avaliacaopostural.domain.fakes.alunoExemplo
import br.com.alinealves.avaliacaopostural.domain.fakes.avaliacaoExemplo
import br.com.alinealves.avaliacaopostural.domain.usecase.aluno.ObservarAlunos
import br.com.alinealves.avaliacaopostural.domain.usecase.avaliacao.ObservarUltimaAvaliacaoPorAluno
import br.com.alinealves.avaliacaopostural.testutil.MainDispatcherRule
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class AlunoListViewModelTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    private val alunos = FakeAlunoRepository(
        listOf(
            alunoExemplo(id = 1, nome = "João Pereira", dataNascimento = LocalDate.of(1985, 6, 1)),
            alunoExemplo(id = 2, nome = "Ana Souza", dataNascimento = LocalDate.of(2000, 12, 2)),
        )
    )
    private val avaliacoes = FakeAvaliacaoRepository()

    private fun viewModel(repo: FakeAlunoRepository = alunos) =
        AlunoListViewModel(ObservarAlunos(repo), ObservarUltimaAvaliacaoPorAluno(avaliacoes), RelogioFixo())

    @Test
    fun `lista ordenada com idade calculada`() = runTest {
        viewModel().uiState.test {
            val s = expectMostRecentItem()
            assertThat(s.carregando).isFalse()
            assertThat(s.temAlunos).isTrue()
            assertThat(s.alunos.map { it.nome }).containsExactly("Ana Souza", "João Pereira").inOrder()
            // Ana faz aniversário em 02/12; hoje (relógio fixo) é 01/12/2026.
            assertThat(s.alunos.first().idade).isEqualTo(25)
            assertThat(s.alunos.last().idade).isEqualTo(41)
        }
    }

    @Test
    fun `busca filtra sem acento e mantem temAlunos`() = runTest {
        val vm = viewModel()
        vm.uiState.test {
            expectMostRecentItem()
            vm.onBuscaAlterada("joao")
            val s = expectMostRecentItem()
            assertThat(s.alunos.map { it.id }).containsExactly(1L)
            assertThat(vm.busca.value).isEqualTo("joao")

            vm.onBuscaAlterada("zzz")
            val vazio = expectMostRecentItem()
            assertThat(vazio.alunos).isEmpty()
            assertThat(vazio.temAlunos).isTrue()
        }
    }

    @Test
    fun `data da ultima avaliacao por aluno`() = runTest {
        val vm = viewModel()
        vm.uiState.test {
            assertThat(expectMostRecentItem().alunos.map { it.ultimaAvaliacao }).containsExactly(null, null)
            avaliacoes.criar(avaliacaoExemplo(alunoId = 1, data = Instant.parse("2026-11-20T14:00:00Z")))
            avaliacoes.criar(avaliacaoExemplo(alunoId = 1, data = Instant.parse("2026-12-10T09:00:00Z")))
            val s = expectMostRecentItem()
            // Ana (id 2) não tem avaliação; João (id 1) mostra a mais recente.
            assertThat(s.alunos.single { it.id == 2L }.ultimaAvaliacao).isNull()
            assertThat(s.alunos.single { it.id == 1L }.ultimaAvaliacao)
                .isEqualTo(Instant.parse("2026-12-10T09:00:00Z"))
        }
    }

    @Test
    fun `sem alunos`() = runTest {
        val vm = viewModel(FakeAlunoRepository())
        vm.uiState.test {
            val s = expectMostRecentItem()
            assertThat(s.carregando).isFalse()
            assertThat(s.temAlunos).isFalse()
        }
    }
}
