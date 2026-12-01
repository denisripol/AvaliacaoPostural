package br.com.alinealves.avaliacaopostural.domain.usecase.avaliacao

import app.cash.turbine.test
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeAlunoRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeArmazenamentoFotos
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeAvaliacaoRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeProtocoloRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.RelogioFixo
import br.com.alinealves.avaliacaopostural.domain.fakes.alunoExemplo
import br.com.alinealves.avaliacaopostural.domain.fakes.avaliacaoExemplo
import br.com.alinealves.avaliacaopostural.domain.model.StatusAvaliacao
import br.com.alinealves.avaliacaopostural.domain.usecase.foto.ImportarFoto
import br.com.alinealves.avaliacaopostural.domain.usecase.foto.ValidarFotoBasica
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.time.Instant

class AvaliacaoUseCasesTest {

    private val relogio = RelogioFixo()
    private val alunos = FakeAlunoRepository(listOf(alunoExemplo(id = 1)))
    private val avaliacoes = FakeAvaliacaoRepository()
    private val protocolos = FakeProtocoloRepository()
    private val armazenamento = FakeArmazenamentoFotos()

    private val criar = CriarAvaliacao(alunos, avaliacoes, protocolos, relogio)

    @Test
    fun `sem consentimento nao cria avaliacao`() = runTest {
        assertThat(criar(1, consentimentoAceito = false)).isEqualTo(CriarAvaliacao.Resultado.SemConsentimento)
        assertThat(avaliacoes.avaliacoes.value).isEmpty()
    }

    @Test
    fun `aluno inexistente`() = runTest {
        assertThat(criar(99, true)).isEqualTo(CriarAvaliacao.Resultado.AlunoNaoEncontrado)
    }

    @Test
    fun `cria rascunho com consentimento e versoes registradas`() = runTest {
        val r = criar(1, true) as CriarAvaliacao.Resultado.Sucesso
        val a = avaliacoes.buscar(r.avaliacaoId)!!
        assertThat(a.status).isEqualTo(StatusAvaliacao.RASCUNHO)
        assertThat(a.consentimentoEm).isEqualTo(relogio.agora())
        assertThat(a.consentimentoVersao).isEqualTo(TERMO_CONSENTIMENTO_VERSAO)
        assertThat(a.protocoloVersao).isEqualTo("1.0.0-teste")
        assertThat(a.editavel).isTrue()
    }

    @Test
    fun `avaliacao com fotos monta os 8 slots em ordem`() = runTest {
        val id = (criar(1, true) as CriarAvaliacao.Resultado.Sucesso).avaliacaoId
        val importar = ImportarFoto(avaliacoes, protocolos, armazenamento, ValidarFotoBasica(), relogio)

        ObservarAvaliacaoComFotos(avaliacoes, protocolos)(id).test {
            val vazio = awaitItem()!!
            assertThat(vazio.slots.map { it.slot.id }).containsExactly(1, 2, 3, 4, 5, 6, 7, 8).inOrder()
            assertThat(vazio.totalFotos).isEqualTo(0)
            assertThat(vazio.completa).isFalse()

            importar(id, 3, "content://foto3")
            val comUma = awaitItem()!!
            assertThat(comUma.totalFotos).isEqualTo(1)
            assertThat(comUma.slots[2].foto).isNotNull()
            assertThat(comUma.slotsVazios).containsExactly(1, 2, 4, 5, 6, 7, 8).inOrder()
        }
    }

    @Test
    fun `avaliacao inexistente emite null`() = runTest {
        ObservarAvaliacaoComFotos(avaliacoes, protocolos)(42).test {
            assertThat(awaitItem()).isNull()
        }
    }

    @Test
    fun `lista do aluno mais recente primeiro com total de fotos`() = runTest {
        avaliacoes.criar(avaliacaoExemplo(alunoId = 1, data = Instant.parse("2026-01-01T00:00:00Z")))
        val recente = avaliacoes.criar(avaliacaoExemplo(alunoId = 1, data = Instant.parse("2026-06-01T00:00:00Z")))
        avaliacoes.criar(avaliacaoExemplo(alunoId = 2))
        ImportarFoto(avaliacoes, protocolos, armazenamento, ValidarFotoBasica(), relogio)(recente, 1, "content://x")

        ObservarAvaliacoesDoAluno(avaliacoes)(1).test {
            val lista = awaitItem()
            assertThat(lista.map { it.avaliacao.id }.first()).isEqualTo(recente)
            assertThat(lista).hasSize(2)
            assertThat(lista.first().totalFotos).isEqualTo(1)
        }
    }

    @Test
    fun `excluir avaliacao apaga banco e arquivos`() = runTest {
        val id = (criar(1, true) as CriarAvaliacao.Resultado.Sucesso).avaliacaoId
        ImportarFoto(avaliacoes, protocolos, armazenamento, ValidarFotoBasica(), relogio)(id, 1, "content://x")

        ExcluirAvaliacao(avaliacoes, armazenamento)(id)

        assertThat(avaliacoes.avaliacoes.value).isEmpty()
        assertThat(avaliacoes.fotos.value).isEmpty()
        assertThat(armazenamento.arquivos).isEmpty()
    }
}
