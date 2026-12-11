package br.com.alinealves.avaliacaopostural.feature.inicio

import app.cash.turbine.test
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeAlunoRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeProfissionalRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.alunoExemplo
import br.com.alinealves.avaliacaopostural.domain.model.Profissional
import br.com.alinealves.avaliacaopostural.domain.usecase.aluno.ObservarAlunos
import br.com.alinealves.avaliacaopostural.domain.usecase.profissional.ObservarProfissional
import br.com.alinealves.avaliacaopostural.testutil.MainDispatcherRule
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test

class InicioViewModelTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    private val alunos = FakeAlunoRepository(listOf(alunoExemplo(id = 1), alunoExemplo(id = 2, nome = "Ana")))
    private val profissional = FakeProfissionalRepository()

    private fun viewModel() = InicioViewModel(ObservarAlunos(alunos), ObservarProfissional(profissional))

    @Test
    fun `sem perfil mostra aviso e conta alunos`() = runTest {
        viewModel().state.test {
            val s = expectMostRecentItem()
            assertThat(s.carregando).isFalse()
            assertThat(s.totalAlunos).isEqualTo(2)
            assertThat(s.perfilCompleto).isFalse()
            assertThat(s.primeiroNome).isNull()
        }
    }

    @Test
    fun `perfil salvo remove o aviso e usa o primeiro nome`() = runTest {
        val vm = viewModel()
        vm.state.test {
            expectMostRecentItem()
            profissional.salvar(Profissional("  Paula Reis Costa", "CREFITO 1"))
            val s = expectMostRecentItem()
            assertThat(s.perfilCompleto).isTrue()
            assertThat(s.primeiroNome).isEqualTo("Paula")
        }
    }

    @Test
    fun `contagem acompanha cadastro`() = runTest {
        val vm = viewModel()
        vm.state.test {
            assertThat(expectMostRecentItem().totalAlunos).isEqualTo(2)
            alunos.salvar(alunoExemplo(nome = "Novo"))
            assertThat(expectMostRecentItem().totalAlunos).isEqualTo(3)
        }
    }
}
