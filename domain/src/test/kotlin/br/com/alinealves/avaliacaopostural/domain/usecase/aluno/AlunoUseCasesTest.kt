package br.com.alinealves.avaliacaopostural.domain.usecase.aluno

import app.cash.turbine.test
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeAlunoRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeArmazenamentoFotos
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeAvaliacaoRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.avaliacaoExemplo
import br.com.alinealves.avaliacaopostural.domain.fakes.RelogioFixo
import br.com.alinealves.avaliacaopostural.domain.fakes.alunoExemplo
import br.com.alinealves.avaliacaopostural.domain.model.Lateralidade
import br.com.alinealves.avaliacaopostural.domain.model.Sexo
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class AlunoUseCasesTest {

    private val relogio = RelogioFixo()

    private val input = AlunoInput(
        nome = "Ana Souza",
        dataNascimento = LocalDate.of(2000, 1, 1),
        sexo = Sexo.FEMININO,
        alturaCm = "160",
        pesoKg = "55,5",
        lateralidade = Lateralidade.CANHOTO,
        observacoes = "",
    )

    @Test
    fun `salvar novo aluno usa o relogio para criadoEm`() = runTest {
        val repo = FakeAlunoRepository()
        val salvar = SalvarAluno(repo, ValidarAluno(), relogio)

        val r = salvar(null, input)

        assertThat(r).isInstanceOf(SalvarAluno.Resultado.Sucesso::class.java)
        val id = (r as SalvarAluno.Resultado.Sucesso).id
        val salvo = repo.buscarPorId(id)!!
        assertThat(salvo.criadoEm).isEqualTo(relogio.agora())
        assertThat(salvo.pesoKg).isEqualTo(55.5)
        assertThat(salvo.lateralidade).isEqualTo(Lateralidade.CANHOTO)
    }

    @Test
    fun `editar aluno preserva criadoEm`() = runTest {
        val original = alunoExemplo(id = 7, criadoEm = Instant.parse("2025-03-03T00:00:00Z"))
        val repo = FakeAlunoRepository(listOf(original))
        val salvar = SalvarAluno(repo, ValidarAluno(), relogio)

        val r = salvar(7, input)

        assertThat(r).isEqualTo(SalvarAluno.Resultado.Sucesso(7))
        val editado = repo.buscarPorId(7)!!
        assertThat(editado.nome).isEqualTo("Ana Souza")
        assertThat(editado.criadoEm).isEqualTo(original.criadoEm)
    }

    @Test
    fun `editar aluno inexistente`() = runTest {
        val salvar = SalvarAluno(FakeAlunoRepository(), ValidarAluno(), relogio)
        assertThat(salvar(99, input)).isEqualTo(SalvarAluno.Resultado.NaoEncontrado)
    }

    @Test
    fun `entrada invalida nao salva`() = runTest {
        val repo = FakeAlunoRepository()
        val r = SalvarAluno(repo, ValidarAluno(), relogio)(null, input.copy(nome = ""))
        assertThat(r).isInstanceOf(SalvarAluno.Resultado.Invalido::class.java)
        assertThat(repo.alunos.value).isEmpty()
    }

    @Test
    fun `excluir remove o aluno e os arquivos de todas as avaliacoes dele`() = runTest {
        val repo = FakeAlunoRepository(listOf(alunoExemplo(id = 1), alunoExemplo(id = 2)))
        val avaliacoes = FakeAvaliacaoRepository(
            listOf(avaliacaoExemplo(id = 10, alunoId = 1), avaliacaoExemplo(id = 11, alunoId = 1), avaliacaoExemplo(id = 20, alunoId = 2))
        )
        val armazenamento = FakeArmazenamentoFotos()

        ExcluirAluno(repo, avaliacoes, armazenamento)(1)

        assertThat(repo.alunos.value.keys).containsExactly(2L)
        assertThat(armazenamento.avaliacoesExcluidas).containsExactly(10L, 11L)
    }

    @Test
    fun `busca ignora acentos e maiusculas`() {
        val alunos = listOf(
            alunoExemplo(id = 1, nome = "João Pereira"),
            alunoExemplo(id = 2, nome = "Ângela Costa"),
            alunoExemplo(id = 3, nome = "Bruno Lima"),
        )
        assertThat(ObservarAlunos.filtrar(alunos, "joao").map { it.id }).containsExactly(1L)
        assertThat(ObservarAlunos.filtrar(alunos, "ANGE").map { it.id }).containsExactly(2L)
        assertThat(ObservarAlunos.filtrar(alunos, "  ").map { it.id }).containsExactly(1L, 2L, 3L)
        assertThat(ObservarAlunos.filtrar(alunos, "xyz")).isEmpty()
    }

    @Test
    fun `observar alunos reage a mudancas no repositorio`() = runTest {
        val repo = FakeAlunoRepository(listOf(alunoExemplo(id = 1, nome = "Carla")))

        ObservarAlunos(repo)().test {
            assertThat(awaitItem().map { it.nome }).containsExactly("Carla")
            repo.salvar(alunoExemplo(nome = "Bianca"))
            assertThat(awaitItem().map { it.nome }).containsExactly("Bianca", "Carla").inOrder()
        }
    }

    @Test
    fun `idade considera o aniversario`() {
        val aluno = alunoExemplo(dataNascimento = LocalDate.of(1990, 12, 2))
        assertThat(aluno.idadeEm(LocalDate.of(2026, 12, 1))).isEqualTo(35)
        assertThat(aluno.idadeEm(LocalDate.of(2026, 12, 2))).isEqualTo(36)
    }
}
