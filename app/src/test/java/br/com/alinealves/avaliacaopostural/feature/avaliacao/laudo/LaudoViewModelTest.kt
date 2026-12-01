package br.com.alinealves.avaliacaopostural.feature.avaliacao.laudo

import br.com.alinealves.avaliacaopostural.domain.fakes.FakeAlunoRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeAvaliacaoRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeConclusaoRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeGeradorLaudo
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeProtocoloRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeRecorteRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.alunoExemplo
import br.com.alinealves.avaliacaopostural.domain.fakes.avaliacaoExemplo
import br.com.alinealves.avaliacaopostural.domain.laudo.OpcoesLaudo
import br.com.alinealves.avaliacaopostural.domain.model.StatusAvaliacao
import br.com.alinealves.avaliacaopostural.domain.usecase.laudo.GerarLaudo
import br.com.alinealves.avaliacaopostural.testutil.MainDispatcherRule
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test

class LaudoViewModelTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    private val avaliacoes = FakeAvaliacaoRepository(
        listOf(
            avaliacaoExemplo(id = 1, alunoId = 1, status = StatusAvaliacao.APROVADA),
            avaliacaoExemplo(id = 2, alunoId = 1, status = StatusAvaliacao.EM_REVISAO),
        )
    )
    private val gerador = FakeGeradorLaudo()

    private fun viewModel(id: Long) = LaudoViewModel(
        id,
        GerarLaudo(
            avaliacoes,
            FakeAlunoRepository(listOf(alunoExemplo(id = 1))),
            FakeProtocoloRepository(),
            FakeConclusaoRepository(avaliacoes),
            FakeRecorteRepository(),
            gerador,
        ),
    )

    @Test
    fun `gera o pdf da avaliacao aprovada com as opcoes escolhidas`() = runTest {
        val vm = viewModel(1)
        vm.alterarOpcoes(OpcoesLaudo(borrarRosto = false, incluirCapturas = true))
        vm.gerar()
        val s = vm.state.value
        assertThat(s.gerando).isFalse()
        assertThat(s.arquivo!!.caminhoAbsoluto).endsWith("laudo_1.pdf")
        assertThat(gerador.ultimasOpcoes!!.borrarRosto).isFalse()
    }

    @Test
    fun `mudar opcao invalida o pdf gerado`() = runTest {
        val vm = viewModel(1)
        vm.gerar()
        assertThat(vm.state.value.arquivo).isNotNull()
        vm.alterarOpcoes(OpcoesLaudo(borrarRosto = false))
        assertThat(vm.state.value.arquivo).isNull()
    }

    @Test
    fun `avaliacao nao aprovada nao gera laudo`() = runTest {
        val vm = viewModel(2)
        vm.gerar()
        assertThat(vm.state.value.erro).isEqualTo(ErroLaudo.NAO_APROVADA)
        assertThat(vm.state.value.arquivo).isNull()
        assertThat(gerador.ultimo).isNull()
    }

    @Test
    fun `falha ao gerar e ao exportar`() = runTest {
        gerador.falha = IllegalStateException("x")
        val vm = viewModel(1)
        vm.gerar()
        assertThat(vm.state.value.erro).isEqualTo(ErroLaudo.FALHA)
        vm.erroExibido()
        vm.exportado(false)
        assertThat(vm.state.value.erro).isEqualTo(ErroLaudo.EXPORTACAO)
        vm.exportado(true)
        assertThat(vm.state.value.salvo).isTrue()
    }
}
