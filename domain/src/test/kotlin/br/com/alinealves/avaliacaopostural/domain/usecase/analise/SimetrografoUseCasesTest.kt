package br.com.alinealves.avaliacaopostural.domain.usecase.analise

import app.cash.turbine.test
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeAlunoRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeAnalisadorImagem
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeArmazenamentoFotos
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeAvaliacaoRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.FakePoseDetector
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeProtocoloRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.RelogioFixo
import br.com.alinealves.avaliacaopostural.domain.fakes.alunoExemplo
import br.com.alinealves.avaliacaopostural.domain.fakes.avaliacaoExemplo
import br.com.alinealves.avaliacaopostural.domain.geometry.AjustesSimetrografo
import br.com.alinealves.avaliacaopostural.domain.geometry.TamanhoGrade
import br.com.alinealves.avaliacaopostural.domain.model.StatusAvaliacao
import br.com.alinealves.avaliacaopostural.domain.usecase.foto.ImportarFoto
import br.com.alinealves.avaliacaopostural.domain.usecase.foto.ValidarFotoBasica
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Test

class SimetrografoUseCasesTest {

    private val relogio = RelogioFixo()
    private val alunos = FakeAlunoRepository(listOf(alunoExemplo(id = 1, alturaCm = 170.0)))
    private val avaliacoes = FakeAvaliacaoRepository(
        listOf(avaliacaoExemplo(id = 1, alunoId = 1), avaliacaoExemplo(id = 2, alunoId = 1, status = StatusAvaliacao.APROVADA))
    )
    private val protocolos = FakeProtocoloRepository()
    private val observar = ObservarAnaliseFoto(ObservarFotoComPontos(avaliacoes, protocolos), avaliacoes, alunos)
    private val salvar = SalvarAjustesSimetrografo(avaliacoes)

    private suspend fun fotoAnalisada(avaliacaoId: Long = 1) {
        ImportarFoto(avaliacoes, protocolos, FakeArmazenamentoFotos(), ValidarFotoBasica(), relogio)(avaliacaoId, 1, "content://a")
        AnalisarFoto(avaliacoes, protocolos, FakePoseDetector(), FakeAnalisadorImagem(), ValidarFotoBasica(), relogio)(avaliacaoId, 1)
    }

    @Test
    fun `analise traz altura do aluno e calcula o simetrografo`() = runTest {
        fotoAnalisada()
        observar(1, 1).test {
            val a = awaitItem()!!
            assertThat(a.alturaAlunoCm).isEqualTo(170.0)
            assertThat(a.editavel).isTrue()
            val s = a.simetrografo(a.fotoComPontos.foto.ajustes, TamanhoGrade.CINCO_CM)
            assertThat(s.calibrado).isTrue()
            assertThat(s.escala!!.alturaCm).isEqualTo(170.0)
        }
    }

    @Test
    fun `salvar ajustes e observar de novo`() = runTest {
        fotoAnalisada()
        val ok = salvar(1, 1, AjustesSimetrografo(rotacaoGraus = 3.0, prumoX = 0.48, topoCabecaY = 0.02, baseY = 0.96))
        assertThat(ok).isTrue()
        val foto = avaliacoes.buscarFoto(1, 1)!!
        assertThat(foto.ajustes).isEqualTo(AjustesSimetrografo(3.0, 0.48, 0.02, 0.96))
    }

    @Test
    fun `rotacao gravada e limitada`() = runTest {
        fotoAnalisada()
        salvar(1, 1, AjustesSimetrografo(rotacaoGraus = 30.0))
        assertThat(avaliacoes.buscarFoto(1, 1)!!.rotacaoCorrecao).isEqualTo(15.0)
    }

    @Test
    fun `avaliacao aprovada ou slot vazio nao grava`() = runTest {
        assertThat(salvar(1, 3, AjustesSimetrografo(prumoX = 0.5))).isFalse()
        assertThat(salvar(2, 1, AjustesSimetrografo(prumoX = 0.5))).isFalse()
    }

    @Test
    fun `restaurar automatico volta tudo para null`() = runTest {
        fotoAnalisada()
        salvar(1, 1, AjustesSimetrografo(prumoX = 0.4))
        salvar(1, 1, AjustesSimetrografo())
        assertThat(avaliacoes.buscarFoto(1, 1)!!.ajustes).isEqualTo(AjustesSimetrografo())
    }
}
