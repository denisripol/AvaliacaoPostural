package br.com.alinealves.avaliacaopostural.feature.profissional

import br.com.alinealves.avaliacaopostural.domain.fakes.FakeProfissionalRepository
import br.com.alinealves.avaliacaopostural.domain.model.Profissional
import br.com.alinealves.avaliacaopostural.domain.usecase.profissional.CampoProfissional
import br.com.alinealves.avaliacaopostural.domain.usecase.profissional.ObservarProfissional
import br.com.alinealves.avaliacaopostural.domain.usecase.profissional.SalvarProfissional
import br.com.alinealves.avaliacaopostural.testutil.MainDispatcherRule
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test

class PerfilProfissionalViewModelTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    private fun viewModel(repo: FakeProfissionalRepository) =
        PerfilProfissionalViewModel(ObservarProfissional(repo), SalvarProfissional(repo))

    @Test
    fun `carrega perfil existente`() = runTest {
        val s = viewModel(FakeProfissionalRepository(Profissional("Paula", "CREF 1"))).state.value
        assertThat(s.carregando).isFalse()
        assertThat(s.nome).isEqualTo("Paula")
        assertThat(s.numeroRegistro).isEqualTo("CREF 1")
    }

    @Test
    fun `campos vazios mostram erro e edicao limpa`() = runTest {
        val vm = viewModel(FakeProfissionalRepository())
        vm.salvar()
        assertThat(vm.state.value.camposComErro)
            .containsExactly(CampoProfissional.NOME, CampoProfissional.REGISTRO)
        vm.onNome("Paula")
        assertThat(vm.state.value.camposComErro).containsExactly(CampoProfissional.REGISTRO)
    }

    @Test
    fun `salvar grava e conclui`() = runTest {
        val repo = FakeProfissionalRepository()
        val vm = viewModel(repo)
        vm.onNome("Paula Reis")
        vm.onRegistro("CREFITO 12345-F")
        vm.salvar()
        assertThat(vm.state.value.concluido).isTrue()
        assertThat(repo.atual.value).isEqualTo(Profissional("Paula Reis", "CREFITO 12345-F"))
    }

    @Test
    fun `recarregar descarta edicao e libera nova gravacao`() = runTest {
        val repo = FakeProfissionalRepository(Profissional("Paula", "CREF 1"))
        val vm = viewModel(repo)
        vm.onNome("Rascunho não salvo")
        vm.recarregar()
        assertThat(vm.state.value.nome).isEqualTo("Paula")

        vm.onRegistro("CREF 2")
        vm.salvar()
        assertThat(vm.state.value.concluido).isTrue()
        // Painel fechado e reaberto: começa do gravado e pode salvar de novo.
        vm.recarregar()
        assertThat(vm.state.value.concluido).isFalse()
        assertThat(vm.state.value.numeroRegistro).isEqualTo("CREF 2")
        vm.onNome("Paula Reis")
        vm.salvar()
        assertThat(repo.atual.value).isEqualTo(Profissional("Paula Reis", "CREF 2"))
    }
}
