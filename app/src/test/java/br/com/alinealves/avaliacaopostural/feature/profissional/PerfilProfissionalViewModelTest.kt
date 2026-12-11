package br.com.alinealves.avaliacaopostural.feature.profissional

import br.com.alinealves.avaliacaopostural.domain.fakes.FakeProfissionalRepository
import br.com.alinealves.avaliacaopostural.domain.model.Conselho
import br.com.alinealves.avaliacaopostural.domain.model.Profissao
import br.com.alinealves.avaliacaopostural.domain.model.Profissional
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

    private fun PerfilProfissionalViewModel.preencher() {
        onNome("Marina Costa")
        onProfissao(Profissao.EDUCADOR_FISICO)
        onRegistro("000000-G/MT")
    }

    @Test
    fun `carrega perfil existente`() = runTest {
        val repo = FakeProfissionalRepository(
            Profissional("Paula Reis", "12345-F", apelido = "Paulinha", profissao = Profissao.FISIOTERAPEUTA,
                conselho = Conselho.CREFITO)
        )
        val s = viewModel(repo).state.value
        assertThat(s.carregando).isFalse()
        assertThat(s.dados.nome).isEqualTo("Paula Reis")
        assertThat(s.dados.apelido).isEqualTo("Paulinha")
        assertThat(s.apelidoEditado).isTrue()
        assertThat(s.podeConcluir).isTrue()
    }

    @Test
    fun `apelido acompanha o primeiro nome ate ser editado`() = runTest {
        val vm = viewModel(FakeProfissionalRepository())
        vm.onNome("Marina")
        vm.onNome("Marina Costa")
        assertThat(vm.state.value.dados.apelido).isEqualTo("Marina")

        vm.onApelido("Mari")
        vm.onNome("Mariana Costa")
        assertThat(vm.state.value.dados.apelido).isEqualTo("Mari")

        // Apagar o apelido religa o preenchimento automático.
        vm.onApelido("")
        vm.onNome("Mariana Costa")
        assertThat(vm.state.value.dados.apelido).isEqualTo("Mariana")
    }

    @Test
    fun `profissao escolhe o conselho`() = runTest {
        val vm = viewModel(FakeProfissionalRepository())
        vm.onProfissao(Profissao.FISIOTERAPEUTA)
        assertThat(vm.state.value.dados.conselho).isEqualTo(Conselho.CREFITO)
        vm.onProfissao(Profissao.EDUCADOR_FISICO)
        assertThat(vm.state.value.dados.conselho).isEqualTo(Conselho.CREF)
        // O profissional pode trocar o conselho depois.
        vm.onConselho(Conselho.OUTRO)
        assertThat(vm.state.value.dados.conselho).isEqualTo(Conselho.OUTRO)
    }

    @Test
    fun `concluir so habilita com obrigatorios`() = runTest {
        val vm = viewModel(FakeProfissionalRepository())
        assertThat(vm.state.value.podeConcluir).isFalse()
        vm.onNome("Marina Costa")
        vm.onProfissao(Profissao.EDUCADOR_FISICO)
        assertThat(vm.state.value.podeConcluir).isFalse()
        vm.onRegistro("000000-G/MT")
        assertThat(vm.state.value.podeConcluir).isTrue()
        vm.onProfissao(Profissao.OUTRA)
        assertThat(vm.state.value.podeConcluir).isFalse()
        vm.onProfissaoOutra("Personal trainer")
        vm.onConselhoOutro("CRX")
        assertThat(vm.state.value.podeConcluir).isTrue()
    }

    @Test
    fun `salvar grava e conclui`() = runTest {
        val repo = FakeProfissionalRepository()
        val vm = viewModel(repo)
        vm.preencher()
        vm.onContato("marina@email.com")
        vm.salvar()
        assertThat(vm.state.value.concluido).isTrue()
        val salvo = repo.atual.value!!
        assertThat(salvo.apelido).isEqualTo("Marina")
        assertThat(salvo.registroCompleto).isEqualTo("CREF 000000-G/MT")
        assertThat(salvo.contato).isEqualTo("marina@email.com")
    }

    @Test
    fun `recarregar descarta edicao e libera nova gravacao`() = runTest {
        val repo = FakeProfissionalRepository()
        val vm = viewModel(repo)
        vm.preencher()
        vm.salvar()
        vm.onNome("Rascunho não salvo")
        vm.recarregar()
        assertThat(vm.state.value.concluido).isFalse()
        assertThat(vm.state.value.dados.nome).isEqualTo("Marina Costa")

        vm.onRegistro("111111-G/MT")
        vm.salvar()
        assertThat(repo.atual.value!!.numeroRegistro).isEqualTo("111111-G/MT")
    }
}
