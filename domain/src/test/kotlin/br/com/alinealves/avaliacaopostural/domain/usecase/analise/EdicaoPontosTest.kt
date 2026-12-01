package br.com.alinealves.avaliacaopostural.domain.usecase.analise

import app.cash.turbine.test
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeAnalisadorImagem
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeArmazenamentoFotos
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeAvaliacaoRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.FakePoseDetector
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeProtocoloRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.RelogioFixo
import br.com.alinealves.avaliacaopostural.domain.fakes.avaliacaoExemplo
import br.com.alinealves.avaliacaopostural.domain.fakes.pessoaExemplo
import br.com.alinealves.avaliacaopostural.domain.fakes.protocoloExemplo
import br.com.alinealves.avaliacaopostural.domain.model.OrigemPonto
import br.com.alinealves.avaliacaopostural.domain.model.PontoAnatomico
import br.com.alinealves.avaliacaopostural.domain.model.StatusAvaliacao
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto
import br.com.alinealves.avaliacaopostural.domain.pose.DeteccaoPose
import br.com.alinealves.avaliacaopostural.domain.pose.PessoaDetectada
import br.com.alinealves.avaliacaopostural.domain.usecase.foto.ImportarFoto
import br.com.alinealves.avaliacaopostural.domain.usecase.foto.ValidarFotoBasica
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Test

class EdicaoPontosTest {

    private val relogio = RelogioFixo()
    private val avaliacoes = FakeAvaliacaoRepository(listOf(avaliacaoExemplo(id = 1)))
    private val protocolos = FakeProtocoloRepository(
        protocoloExemplo().let { p ->
            p.copy(slots = p.slots.map {
                if (it.id == 1) it.copy(
                    pontosNecessarios = listOf(TipoPonto.OMBRO_D_CENTRO_ARTICULAR, TipoPonto.NARIZ, TipoPonto.C7, TipoPonto.PROCESSO_ESPINHOSO),
                ) else it
            })
        }
    )
    private val detector = FakePoseDetector()
    private val editar = EditarPontos(avaliacoes)
    private val analisar = AnalisarFoto(avaliacoes, protocolos, detector, FakeAnalisadorImagem(), ValidarFotoBasica(), relogio)

    private suspend fun preparar(): Long {
        ImportarFoto(avaliacoes, protocolos, FakeArmazenamentoFotos(), ValidarFotoBasica(), relogio)(1, 1, "content://a")
        analisar(1, 1)
        return avaliacoes.buscarFoto(1, 1)!!.id
    }

    private fun pontos(fotoId: Long) = avaliacoes.pontos.value[fotoId].orEmpty()
    private fun ponto(fotoId: Long, t: TipoPonto) = pontos(fotoId).single { it.tipo == t }

    @Test
    fun `mover ponto da IA vira AJUSTADO e limita a imagem`() = runTest {
        val fotoId = preparar()
        val nariz = ponto(fotoId, TipoPonto.NARIZ)
        val movido = editar.mover(1, nariz, 0.6, 1.4)!!
        assertThat(movido.origem).isEqualTo(OrigemPonto.AJUSTADO)
        assertThat(movido.y).isEqualTo(1.0)
        assertThat(ponto(fotoId, TipoPonto.NARIZ)).isEqualTo(movido)
    }

    @Test
    fun `confirmar ponto da IA sem mover`() = runTest {
        val fotoId = preparar()
        val nariz = ponto(fotoId, TipoPonto.NARIZ)
        val confirmado = editar.confirmar(1, nariz)!!
        assertThat(confirmado.origem).isEqualTo(OrigemPonto.AJUSTADO)
        assertThat(confirmado.x).isEqualTo(nariz.x)
        // Só pontos da IA podem ser "confirmados".
        assertThat(editar.confirmar(1, confirmado)).isNull()
    }

    @Test
    fun `marcar ponto manual e marcar de novo move em vez de duplicar`() = runTest {
        val fotoId = preparar()
        val c7 = editar.marcar(1, 1, TipoPonto.C7, 0.5, 0.2, pontos(fotoId))!!
        assertThat(c7.origem).isEqualTo(OrigemPonto.MANUAL)
        assertThat(c7.confianca).isNull()
        editar.marcar(1, 1, TipoPonto.C7, 0.52, 0.21, pontos(fotoId))
        assertThat(pontos(fotoId).filter { it.tipo == TipoPonto.C7 }.map { it.x }).containsExactly(0.52)
    }

    @Test
    fun `marcar tipo da IA move o ponto existente`() = runTest {
        val fotoId = preparar()
        editar.marcar(1, 1, TipoPonto.NARIZ, 0.3, 0.3, pontos(fotoId))
        val narizes = pontos(fotoId).filter { it.tipo == TipoPonto.NARIZ }
        assertThat(narizes).hasSize(1)
        assertThat(narizes.single().origem).isEqualTo(OrigemPonto.AJUSTADO)
    }

    @Test
    fun `processos espinhosos acumulam em sequencia`() = runTest {
        val fotoId = preparar()
        repeat(3) { i -> editar.marcar(1, 1, TipoPonto.PROCESSO_ESPINHOSO, 0.5, 0.3 + i * 0.1, pontos(fotoId)) }
        val coluna = pontos(fotoId).filter { it.tipo == TipoPonto.PROCESSO_ESPINHOSO }
        assertThat(coluna.map { it.ordem }).containsExactly(0, 1, 2)
    }

    @Test
    fun `remover so pontos manuais`() = runTest {
        val fotoId = preparar()
        val c7 = editar.marcar(1, 1, TipoPonto.C7, 0.5, 0.2, pontos(fotoId))!!
        assertThat(editar.remover(1, ponto(fotoId, TipoPonto.NARIZ))).isFalse()
        assertThat(editar.remover(1, c7)).isTrue()
        assertThat(pontos(fotoId).none { it.tipo == TipoPonto.C7 }).isTrue()
    }

    @Test
    fun `avaliacao aprovada bloqueia edicao`() = runTest {
        val fotoId = preparar()
        avaliacoes.avaliacoes.value = mapOf(1L to avaliacaoExemplo(id = 1, status = StatusAvaliacao.APROVADA))
        val nariz = ponto(fotoId, TipoPonto.NARIZ)
        assertThat(editar.mover(1, nariz, 0.1, 0.1)).isNull()
        assertThat(editar.confirmar(1, nariz)).isNull()
        assertThat(editar.marcar(1, 1, TipoPonto.C7, 0.5, 0.5, pontos(fotoId))).isNull()
        assertThat(ponto(fotoId, TipoPonto.NARIZ)).isEqualTo(nariz)
    }

    @Test
    fun `reanalise nao duplica ponto ja revisado`() = runTest {
        val fotoId = preparar()
        editar.mover(1, ponto(fotoId, TipoPonto.NARIZ), 0.4, 0.1)
        analisar(1, 1)
        val narizes = pontos(fotoId).filter { it.tipo == TipoPonto.NARIZ }
        assertThat(narizes).hasSize(1)
        assertThat(narizes.single().origem).isEqualTo(OrigemPonto.AJUSTADO)
    }

    @Test
    fun `itens de revisao mostram pendencias e baixa confianca`() = runTest {
        // Nariz com confiança baixa.
        val base = pessoaExemplo()
        detector.deteccao = DeteccaoPose(
            listOf(PessoaDetectada(base.landmarks.map { if (it.indice == 0) it.copy(visibilidade = 0.3) else it }))
        )
        val fotoId = preparar()
        ObservarFotoComPontos(avaliacoes, protocolos)(1, 1).test {
            val f = awaitItem()!!
            val itens = f.itensRevisao.associateBy { it.tipo }
            assertThat(itens.keys).containsExactly(
                TipoPonto.OMBRO_D_CENTRO_ARTICULAR, TipoPonto.NARIZ, TipoPonto.C7, TipoPonto.PROCESSO_ESPINHOSO,
            ).inOrder()
            assertThat(itens.getValue(TipoPonto.OMBRO_D_CENTRO_ARTICULAR).precisaRevisao).isFalse()
            assertThat(itens.getValue(TipoPonto.NARIZ).baixaConfianca).isTrue()
            assertThat(itens.getValue(TipoPonto.C7).marcado).isFalse()
            assertThat(f.pendenciasRevisao).isEqualTo(3)

            editar.confirmar(1, ponto(fotoId, TipoPonto.NARIZ))
            editar.marcar(1, 1, TipoPonto.C7, 0.5, 0.2, pontos(fotoId))
            editar.marcar(1, 1, TipoPonto.PROCESSO_ESPINHOSO, 0.5, 0.3, pontos(fotoId))
            assertThat(expectMostRecentItem()!!.pendenciasRevisao).isEqualTo(0)
        }
    }

    @Test
    fun `pontos efetivos preferem o do profissional`() {
        val ia = PontoAnatomico(1, 7, TipoPonto.NARIZ, 0.5, 0.1, 0.9, OrigemPonto.IA)
        val ajustado = ia.copy(id = 2, x = 0.55, origem = OrigemPonto.AJUSTADO)
        val f = FotoComPontos(protocoloExemplo().slot(1)!!, br.com.alinealves.avaliacaopostural.domain.model.FotoAvaliacao(
            id = 7, avaliacaoId = 1, slot = 1, caminhoArquivo = "x", larguraPx = 10, alturaPx = 10, importadaEm = relogio.agora(),
        ), listOf(ia, ajustado))
        assertThat(f.pontosEfetivos).containsExactly(ajustado)
    }
}
