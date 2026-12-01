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
import br.com.alinealves.avaliacaopostural.domain.model.MotivoReprovacao
import br.com.alinealves.avaliacaopostural.domain.model.OrigemPonto
import br.com.alinealves.avaliacaopostural.domain.model.PontoAnatomico
import br.com.alinealves.avaliacaopostural.domain.model.StatusAvaliacao
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto
import br.com.alinealves.avaliacaopostural.domain.pose.DeteccaoPose
import br.com.alinealves.avaliacaopostural.domain.pose.MetricasImagem
import br.com.alinealves.avaliacaopostural.domain.usecase.foto.ImportarFoto
import br.com.alinealves.avaliacaopostural.domain.usecase.foto.ValidarFotoBasica
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Test

class AnaliseUseCasesTest {

    private val relogio = RelogioFixo()
    private val avaliacoes = FakeAvaliacaoRepository(
        listOf(avaliacaoExemplo(id = 1), avaliacaoExemplo(id = 2, status = StatusAvaliacao.APROVADA))
    )
    private val protocolos = FakeProtocoloRepository()
    private val armazenamento = FakeArmazenamentoFotos()
    private val detector = FakePoseDetector()
    private val analisador = FakeAnalisadorImagem()

    private val importar = ImportarFoto(avaliacoes, protocolos, armazenamento, ValidarFotoBasica(), relogio)
    private val analisar = AnalisarFoto(avaliacoes, protocolos, detector, analisador, ValidarFotoBasica(), relogio)

    @Test
    fun `analise grava pontos da IA, qualidade e versao do modelo`() = runTest {
        importar(1, 1, "content://a")

        val r = analisar(1, 1) as AnalisarFoto.Resultado.Sucesso

        assertThat(r.foto.qualidadeOk).isTrue()
        assertThat(r.foto.analisadaEm).isEqualTo(relogio.agora())
        assertThat(r.foto.modeloPose).isEqualTo("modelo-teste v1")
        val salva = avaliacoes.buscarFoto(1, 1)!!
        assertThat(salva.analisada).isTrue()
        assertThat(avaliacoes.pontos.value[salva.id]).hasSize(TipoPonto.entries.count { it.detectadoPorIa })
    }

    @Test
    fun `motivos basicos e da pose se somam`() = runTest {
        armazenamento.largura = 1920
        armazenamento.altura = 1080
        importar(1, 1, "content://a")
        analisador.metricas = MetricasImagem(brilhoMedio = 0.1, nitidez = 200.0)

        val r = analisar(1, 1) as AnalisarFoto.Resultado.Sucesso

        assertThat(r.foto.qualidadeOk).isFalse()
        assertThat(r.foto.motivosReprovacao)
            .containsExactly(MotivoReprovacao.ORIENTACAO_PAISAGEM, MotivoReprovacao.IMAGEM_ESCURA)
    }

    @Test
    fun `sem pessoa grava a analise sem pontos`() = runTest {
        importar(1, 1, "content://a")
        detector.deteccao = DeteccaoPose(emptyList())

        val r = analisar(1, 1) as AnalisarFoto.Resultado.Sucesso

        assertThat(r.pontos).isEmpty()
        assertThat(r.foto.motivosReprovacao).contains(MotivoReprovacao.NENHUMA_PESSOA)
    }

    @Test
    fun `reanalisar preserva pontos marcados pelo profissional`() = runTest {
        importar(1, 1, "content://a")
        analisar(1, 1)
        val foto = avaliacoes.buscarFoto(1, 1)!!
        val manual = PontoAnatomico(fotoId = foto.id, tipo = TipoPonto.C7, x = 0.5, y = 0.2, confianca = null, origem = OrigemPonto.MANUAL)
        avaliacoes.pontos.value = mapOf(foto.id to (avaliacoes.pontos.value[foto.id].orEmpty() + manual))

        analisar(1, 1)

        val pontos = avaliacoes.pontos.value[foto.id]!!
        assertThat(pontos).contains(manual)
        assertThat(pontos.count { it.tipo == TipoPonto.NARIZ }).isEqualTo(1)
    }

    @Test
    fun `falha do detector nao marca como analisada`() = runTest {
        importar(1, 1, "content://a")
        detector.falha = "modelo não carregou"

        assertThat(analisar(1, 1)).isEqualTo(AnalisarFoto.Resultado.Falha("modelo não carregou"))
        assertThat(avaliacoes.buscarFoto(1, 1)!!.analisada).isFalse()
    }

    @Test
    fun `foto trocada durante a analise nao recebe pontos antigos`() = runTest {
        importar(1, 1, "content://a")
        val antiga = avaliacoes.buscarFoto(1, 1)!!
        importar(1, 1, "content://b") // troca

        assertThat(avaliacoes.salvarAnalise(antiga.copy(qualidadeOk = true), emptyList())).isFalse()
        assertThat(avaliacoes.buscarFoto(1, 1)!!.caminhoArquivo).isNotEqualTo(antiga.caminhoArquivo)
    }

    @Test
    fun `trocar a foto apaga os pontos da anterior`() = runTest {
        importar(1, 1, "content://a")
        analisar(1, 1)
        val antiga = avaliacoes.buscarFoto(1, 1)!!
        importar(1, 1, "content://b")
        assertThat(avaliacoes.pontos.value).doesNotContainKey(antiga.id)
        assertThat(avaliacoes.buscarFoto(1, 1)!!.analisada).isFalse()
    }

    @Test
    fun `avaliacao aprovada ou slot vazio sao ignorados`() = runTest {
        assertThat(analisar(2, 1)).isEqualTo(AnalisarFoto.Resultado.Ignorada)
        assertThat(analisar(1, 3)).isEqualTo(AnalisarFoto.Resultado.Ignorada)
        assertThat(detector.chamadas).isEqualTo(0)
    }

    @Test
    fun `slots pendentes de analise`() = runTest {
        importar(1, 1, "content://a")
        importar(1, 5, "content://b")
        importar(1, 7, "content://c")
        analisar(1, 5)
        assertThat(SlotsPendentesDeAnalise(avaliacoes)(1)).containsExactly(1, 7).inOrder()
        assertThat(SlotsPendentesDeAnalise(avaliacoes)(2)).isEmpty()
    }

    @Test
    fun `foto com pontos lista pendencias manuais e pontos da vista`() = runTest {
        val slotAnterior = protocoloExemplo().slot(1)!!.copy(
            pontosNecessarios = listOf(TipoPonto.OMBRO_D_CENTRO_ARTICULAR, TipoPonto.EIAS_D, TipoPonto.C7),
        )
        protocolos.protocolo = protocoloExemplo().let { p ->
            p.copy(slots = p.slots.map { if (it.id == 1) slotAnterior else it })
        }
        importar(1, 1, "content://a")
        detector.deteccao = DeteccaoPose(listOf(pessoaExemplo()))
        analisar(1, 1)

        ObservarFotoComPontos(avaliacoes, protocolos)(1, 1).test {
            val f = awaitItem()!!
            assertThat(f.pontosManuaisPendentes).containsExactly(TipoPonto.EIAS_D, TipoPonto.C7).inOrder()
            assertThat(f.pontosIaDaVista.map { it.tipo }).containsExactly(TipoPonto.OMBRO_D_CENTRO_ARTICULAR)
            assertThat(f.pontos.size).isGreaterThan(1) // desenha o esqueleto todo
        }
    }

    @Test
    fun `slot sem foto emite null`() = runTest {
        ObservarFotoComPontos(avaliacoes, protocolos)(1, 2).test {
            assertThat(awaitItem()).isNull()
        }
    }
}
