package br.com.alinealves.avaliacaopostural.feature.aluno.lista

import app.cash.turbine.test
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeAlunoRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeProfissionalRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.RelogioFixo
import br.com.alinealves.avaliacaopostural.domain.fakes.alunoExemplo
import br.com.alinealves.avaliacaopostural.domain.model.Profissional
import br.com.alinealves.avaliacaopostural.domain.usecase.aluno.ObservarAlunos
import br.com.alinealves.avaliacaopostural.domain.usecase.profissional.ObservarProfissional
import br.com.alinealves.avaliacaopostural.testutil.MainDispatcherRule
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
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
    private val profissional = FakeProfissionalRepository()

    private fun viewModel() =
        AlunoListViewModel(ObservarAlunos(alunos), ObservarProfissional(profissional), RelogioFixo())

    @Test
    fun `lista ordenada com idade calculada e aviso de perfil pendente`() = runTest {
        viewModel().uiState.test {
            val s = expectMostRecentItem()
            assertThat(s.carregando).isFalse()
            assertThat(s.temAlunos).isTrue()
            assertThat(s.perfilConfigurado).isFalse()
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
    fun `perfil configurado remove o aviso`() = runTest {
        val vm = viewModel()
        vm.uiState.test {
            assertThat(expectMostRecentItem().perfilConfigurado).isFalse()
            profissional.salvar(Profissional("Paula", "CREFITO 1"))
            assertThat(expectMostRecentItem().perfilConfigurado).isTrue()
        }
    }

    @Test
    fun `sem alunos`() = runTest {
        val vm = AlunoListViewModel(
            ObservarAlunos(FakeAlunoRepository()),
            ObservarProfissional(profissional),
            RelogioFixo(),
        )
        vm.uiState.test {
            val s = expectMostRecentItem()
            assertThat(s.carregando).isFalse()
            assertThat(s.temAlunos).isFalse()
        }
    }
}
