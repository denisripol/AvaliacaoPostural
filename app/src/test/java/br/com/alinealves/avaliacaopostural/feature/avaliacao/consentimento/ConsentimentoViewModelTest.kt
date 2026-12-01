package br.com.alinealves.avaliacaopostural.feature.avaliacao.consentimento

import br.com.alinealves.avaliacaopostural.domain.fakes.FakeAlunoRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeAvaliacaoRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeProtocoloRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.RelogioFixo
import br.com.alinealves.avaliacaopostural.domain.fakes.alunoExemplo
import br.com.alinealves.avaliacaopostural.domain.usecase.aluno.ObterAluno
import br.com.alinealves.avaliacaopostural.domain.usecase.avaliacao.CriarAvaliacao
import br.com.alinealves.avaliacaopostural.testutil.MainDispatcherRule
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

class ConsentimentoViewModelTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    private val relogio = RelogioFixo()
    private val alunos = FakeAlunoRepository(
        listOf(
            alunoExemplo(id = 1, nome = "Ana Souza", dataNascimento = LocalDate.of(1990, 1, 1)),
            alunoExemplo(id = 2, nome = "Pedro", dataNascimento = LocalDate.of(2010, 1, 1)),
        )
    )
    private val avaliacoes = FakeAvaliacaoRepository()

    private fun viewModel(alunoId: Long) = ConsentimentoViewModel(
        alunoId = alunoId,
        obterAluno = ObterAluno(alunos),
        criarAvaliacao = CriarAvaliacao(alunos, avaliacoes, FakeProtocoloRepository(), relogio),
        relogio = relogio,
    )

    @Test
    fun `nao inicia sem aceite`() = runTest {
        val vm = viewModel(1)
        assertThat(vm.state.value.nomeAluno).isEqualTo("Ana Souza")
        assertThat(vm.state.value.podeIniciar).isFalse()
        vm.iniciar()
        assertThat(avaliacoes.avaliacoes.value).isEmpty()
        assertThat(vm.state.value.avaliacaoCriada).isNull()
    }

    @Test
    fun `aceite cria avaliacao com data do consentimento`() = runTest {
        val vm = viewModel(1)
        vm.onAceite(true)
        vm.iniciar()
        val id = vm.state.value.avaliacaoCriada
        assertThat(id).isNotNull()
        assertThat(avaliacoes.buscar(id!!)!!.consentimentoEm).isEqualTo(relogio.agora())
    }

    @Test
    fun `iniciar duas vezes cria uma avaliacao so`() = runTest {
        val vm = viewModel(1)
        vm.onAceite(true)
        vm.iniciar()
        vm.iniciar()
        assertThat(avaliacoes.avaliacoes.value).hasSize(1)
    }

    @Test
    fun `menor de idade mostra aviso de responsavel legal`() = runTest {
        assertThat(viewModel(2).state.value.menorDeIdade).isTrue()
        assertThat(viewModel(1).state.value.menorDeIdade).isFalse()
    }

    @Test
    fun `aluno inexistente`() = runTest {
        val vm = viewModel(99)
        assertThat(vm.state.value.alunoNaoEncontrado).isTrue()
        vm.onAceite(true)
        assertThat(vm.state.value.podeIniciar).isFalse()
    }
}
