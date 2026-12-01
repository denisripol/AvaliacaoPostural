package br.com.alinealves.avaliacaopostural.feature.aluno.detalhe

import app.cash.turbine.test
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeAlunoRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeAvaliacaoRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.RelogioFixo
import br.com.alinealves.avaliacaopostural.domain.fakes.alunoExemplo
import br.com.alinealves.avaliacaopostural.domain.fakes.avaliacaoExemplo
import br.com.alinealves.avaliacaopostural.domain.usecase.aluno.ObterAluno
import br.com.alinealves.avaliacaopostural.domain.usecase.avaliacao.ObservarAvaliacoesDoAluno
import br.com.alinealves.avaliacaopostural.testutil.MainDispatcherRule
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class AlunoDetalheViewModelTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    private val alunos = FakeAlunoRepository(listOf(alunoExemplo(id = 1, dataNascimento = LocalDate.of(2000, 1, 1))))
    private val avaliacoes = FakeAvaliacaoRepository(
        listOf(
            avaliacaoExemplo(id = 10, alunoId = 1, data = Instant.parse("2026-01-01T00:00:00Z")),
            avaliacaoExemplo(id = 11, alunoId = 1, data = Instant.parse("2026-11-01T00:00:00Z")),
            avaliacaoExemplo(id = 20, alunoId = 2),
        )
    )

    private fun viewModel(id: Long) =
        AlunoDetalheViewModel(id, ObterAluno(alunos), ObservarAvaliacoesDoAluno(avaliacoes), RelogioFixo())

    @Test
    fun `mostra aluno e suas avaliacoes mais recentes primeiro`() = runTest {
        viewModel(1).state.test {
            val s = expectMostRecentItem()
            assertThat(s.aluno!!.id).isEqualTo(1)
            assertThat(s.idade).isEqualTo(26)
            assertThat(s.avaliacoes.map { it.avaliacao.id }).containsExactly(11L, 10L).inOrder()
        }
    }

    @Test
    fun `aluno excluido vira nao encontrado`() = runTest {
        val vm = viewModel(1)
        vm.state.test {
            assertThat(expectMostRecentItem().naoEncontrado).isFalse()
            alunos.excluir(1)
            assertThat(expectMostRecentItem().naoEncontrado).isTrue()
        }
    }
}
