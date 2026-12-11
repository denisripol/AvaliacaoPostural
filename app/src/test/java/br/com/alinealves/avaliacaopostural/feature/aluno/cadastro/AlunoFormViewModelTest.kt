package br.com.alinealves.avaliacaopostural.feature.aluno.cadastro

import br.com.alinealves.avaliacaopostural.domain.fakes.FakeAlunoRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeArmazenamentoFotos
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeAvaliacaoRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.RelogioFixo
import br.com.alinealves.avaliacaopostural.domain.fakes.alunoExemplo
import br.com.alinealves.avaliacaopostural.domain.model.Lateralidade
import br.com.alinealves.avaliacaopostural.domain.model.Sexo
import br.com.alinealves.avaliacaopostural.domain.usecase.aluno.CampoAluno
import br.com.alinealves.avaliacaopostural.domain.usecase.aluno.ErroAluno
import br.com.alinealves.avaliacaopostural.domain.usecase.aluno.ExcluirAluno
import br.com.alinealves.avaliacaopostural.domain.usecase.aluno.ObterAluno
import br.com.alinealves.avaliacaopostural.domain.usecase.aluno.SalvarAluno
import br.com.alinealves.avaliacaopostural.domain.usecase.aluno.ValidarAluno
import br.com.alinealves.avaliacaopostural.testutil.MainDispatcherRule
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

class AlunoFormViewModelTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    private val relogio = RelogioFixo()

    private fun viewModel(repo: FakeAlunoRepository, id: Long? = null) = AlunoFormViewModel(
        alunoId = id,
        obterAluno = ObterAluno(repo),
        salvarAluno = SalvarAluno(repo, ValidarAluno(), relogio),
        excluirAluno = ExcluirAluno(repo, FakeAvaliacaoRepository(), FakeArmazenamentoFotos()),
        relogio = relogio,
    )

    @Test
    fun `salvar formulario vazio mostra erros e nao conclui`() = runTest {
        val repo = FakeAlunoRepository()
        val vm = viewModel(repo)

        vm.salvar()

        val s = vm.state.value
        assertThat(s.concluido).isNull()
        assertThat(s.erros.keys).containsAtLeast(CampoAluno.NOME, CampoAluno.ALTURA, CampoAluno.PESO)
        assertThat(repo.alunos.value).isEmpty()
    }

    @Test
    fun `editar campo limpa o erro daquele campo`() = runTest {
        val vm = viewModel(FakeAlunoRepository())
        vm.salvar()
        vm.onNome("Carlos")
        assertThat(vm.state.value.erros).doesNotContainKey(CampoAluno.NOME)
        assertThat(vm.state.value.erros).containsKey(CampoAluno.PESO)
    }

    @Test
    fun `cadastro completo salva e conclui`() = runTest {
        val repo = FakeAlunoRepository()
        val vm = viewModel(repo)

        vm.onNome("Carlos Mendes")
        vm.onDataNascimento(LocalDate.of(1992, 8, 10))
        vm.onSexo(Sexo.MASCULINO)
        vm.onAltura("181,5")
        vm.onPeso("90")
        vm.onLateralidade(Lateralidade.AMBIDESTRO)
        vm.salvar()

        assertThat(vm.state.value.concluido).isEqualTo(Conclusao.SALVO)
        val salvo = repo.alunos.value.values.single()
        // Cadastro novo segue para as avaliações do aluno criado.
        assertThat(vm.state.value.salvoId).isEqualTo(salvo.id)
        assertThat(salvo.alturaCm).isEqualTo(181.5)
        assertThat(salvo.criadoEm).isEqualTo(relogio.agora())
    }

    @Test
    fun `edicao carrega dados formatados em pt-BR`() = runTest {
        val repo = FakeAlunoRepository(listOf(alunoExemplo(id = 3, alturaCm = 172.0, pesoKg = 68.5)))
        val s = viewModel(repo, 3).state.value
        assertThat(s.edicao).isTrue()
        assertThat(s.carregando).isFalse()
        assertThat(s.alturaCm).isEqualTo("172")
        assertThat(s.pesoKg).isEqualTo("68,5")
    }

    @Test
    fun `edicao de aluno inexistente`() = runTest {
        assertThat(viewModel(FakeAlunoRepository(), 42).state.value.naoEncontrado).isTrue()
    }

    @Test
    fun `altura fora da faixa`() = runTest {
        val repo = FakeAlunoRepository(listOf(alunoExemplo(id = 3)))
        val vm = viewModel(repo, 3)
        vm.onAltura("1,72")
        vm.salvar()
        assertThat(vm.state.value.erros[CampoAluno.ALTURA]).isEqualTo(ErroAluno.ALTURA_FORA_DA_FAIXA)
        assertThat(repo.alunos.value[3]!!.alturaCm).isEqualTo(165.0)
    }

    @Test
    fun `exclusao exige confirmacao`() = runTest {
        val repo = FakeAlunoRepository(listOf(alunoExemplo(id = 5)))
        val vm = viewModel(repo, 5)

        vm.pedirExclusao()
        assertThat(vm.state.value.confirmandoExclusao).isTrue()
        vm.cancelarExclusao()
        assertThat(repo.alunos.value).containsKey(5L)

        vm.pedirExclusao()
        vm.confirmarExclusao()
        assertThat(repo.alunos.value).isEmpty()
        assertThat(vm.state.value.concluido).isEqualTo(Conclusao.EXCLUIDO)
    }

    @Test
    fun `novo aluno nao pode ser excluido`() = runTest {
        val vm = viewModel(FakeAlunoRepository())
        vm.pedirExclusao()
        assertThat(vm.state.value.confirmandoExclusao).isFalse()
    }
}
