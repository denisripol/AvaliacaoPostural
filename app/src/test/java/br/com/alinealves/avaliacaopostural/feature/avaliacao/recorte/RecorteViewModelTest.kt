package br.com.alinealves.avaliacaopostural.feature.avaliacao.recorte

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeAlunoRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeAnalisadorImagem
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeArmazenamentoFotos
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeArmazenamentoRecortes
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeAvaliacaoRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.FakePoseDetector
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeProtocoloRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeRecorteRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeSegmentador
import br.com.alinealves.avaliacaopostural.domain.fakes.RelogioFixo
import br.com.alinealves.avaliacaopostural.domain.fakes.alunoExemplo
import br.com.alinealves.avaliacaopostural.domain.fakes.avaliacaoExemplo
import br.com.alinealves.avaliacaopostural.domain.geometry.Ponto
import br.com.alinealves.avaliacaopostural.domain.model.Segmento
import br.com.alinealves.avaliacaopostural.domain.model.StatusAvaliacao
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto
import br.com.alinealves.avaliacaopostural.domain.usecase.analise.AnalisarFoto
import br.com.alinealves.avaliacaopostural.domain.usecase.analise.ObservarAnaliseFoto
import br.com.alinealves.avaliacaopostural.domain.usecase.analise.ObservarFotoComPontos
import br.com.alinealves.avaliacaopostural.domain.usecase.foto.ImportarFoto
import br.com.alinealves.avaliacaopostural.domain.usecase.foto.ValidarFotoBasica
import br.com.alinealves.avaliacaopostural.domain.usecase.recorte.EditarCamadas
import br.com.alinealves.avaliacaopostural.domain.usecase.recorte.ObservarCamadas
import br.com.alinealves.avaliacaopostural.domain.usecase.recorte.ObterSegmentos
import br.com.alinealves.avaliacaopostural.domain.usecase.recorte.SalvarCaptura
import br.com.alinealves.avaliacaopostural.testutil.MainDispatcherRule
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test

/** Foto 1080 x 1920 com a pessoa de exemplo; segmentador fake = retângulo em volta dos pontos. */
class RecorteViewModelTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    private val relogio = RelogioFixo()
    private val alunos = FakeAlunoRepository(listOf(alunoExemplo(id = 1)))
    private val avaliacoes = FakeAvaliacaoRepository(listOf(avaliacaoExemplo(id = 1, alunoId = 1)))
    private val protocolos = FakeProtocoloRepository()
    private val recortes = FakeRecorteRepository()
    private val armazenamento = FakeArmazenamentoRecortes()
    private val segmentador = FakeSegmentador()

    private suspend fun fotoAnalisada() {
        ImportarFoto(avaliacoes, protocolos, FakeArmazenamentoFotos(), ValidarFotoBasica(), relogio)(1, 1, "content://a")
        AnalisarFoto(avaliacoes, protocolos, FakePoseDetector(), FakeAnalisadorImagem(), ValidarFotoBasica(), relogio)(1, 1)
    }

    private fun viewModel() = RecorteViewModel(
        1, 1,
        ObservarAnaliseFoto(ObservarFotoComPontos(avaliacoes, protocolos), avaliacoes, alunos),
        ObservarCamadas(recortes),
        ObterSegmentos(avaliacoes, armazenamento, segmentador),
        EditarCamadas(avaliacoes, recortes, armazenamento, relogio),
        SalvarCaptura(avaliacoes, recortes, armazenamento, relogio),
    )

    /** Espera até o estado satisfazer [condicao] (há trabalho em Dispatchers.Default). */
    private suspend fun ReceiveTurbine<RecorteUiState>.ate(condicao: (RecorteUiState) -> Boolean): RecorteUiState {
        while (true) {
            val s = awaitItem()
            if (condicao(s)) return s
        }
    }

    private suspend fun RecorteViewModel.criarSegmento(t: ReceiveTurbine<RecorteUiState>, s: Segmento) {
        carregarSegmentos()
        t.ate { it.segmentos != null }
        escolherSegmento(s)
        confirmarAjuste()
        t.ate { st -> st.camadas.any { it.camada.segmento == s } }
    }

    @Test
    fun `recorte automatico vira camada com os pontos da regiao`() = runTest {
        fotoAnalisada()
        val vm = viewModel()
        vm.state.test {
            ate { !it.carregando }
            vm.carregarSegmentos()
            val comSegmentos = ate { it.segmentos != null }
            assertThat(comSegmentos.segmentos!!.keys).containsExactlyElementsIn(Segmento.AUTOMATICOS)

            vm.escolherSegmento(Segmento.PERNA_D)
            assertThat(ate { it.modo is ModoRecorte.Ajuste }.modo).isInstanceOf(ModoRecorte.Ajuste::class.java)
            vm.confirmarAjuste()
            val s = ate { it.camadas.isNotEmpty() }
            val camada = s.camadas.single()
            assertThat(camada.camada.segmento).isEqualTo(Segmento.PERNA_D)
            assertThat(s.selecionada).isEqualTo(camada.camada.id)
            assertThat(s.modo).isEqualTo(ModoRecorte.Normal)
            assertThat(camada.contorno).isNotEmpty()
            // A peça carrega os pontos dela: joelho direito sim, joelho esquerdo não.
            assertThat(camada.pontos.map { it.tipo }).contains(TipoPonto.JOELHO_D)
            assertThat(camada.pontos.map { it.tipo }).doesNotContain(TipoPonto.JOELHO_E)
            cancelAndIgnoreRemainingEvents()
        }
        assertThat(segmentador.chamadas).isEqualTo(1)
    }

    @Test
    fun `laco desenhado e ajustado com o pincel`() = runTest {
        fotoAnalisada()
        val vm = viewModel()
        vm.state.test {
            ate { !it.carregando }
            vm.iniciarLaco()
            assertThat(vm.iniciarGesto(Ponto(100.0, 100.0))).isTrue()
            listOf(Ponto(300.0, 100.0), Ponto(300.0, 300.0), Ponto(100.0, 300.0)).forEach(vm::moverGesto)
            vm.finalizarGesto()
            val ajuste = ate { it.modo is ModoRecorte.Ajuste }.modo as ModoRecorte.Ajuste
            assertThat(ajuste.segmento).isEqualTo(Segmento.LIVRE)
            assertThat(ajuste.base.contem(200.0, 200.0)).isTrue()

            // Remove um furo no meio com o pincel.
            vm.pincelAdicionar(false)
            vm.raioPincel(20.0)
            vm.iniciarGesto(Ponto(200.0, 200.0))
            vm.finalizarGesto()
            assertThat((ate { (it.modo as? ModoRecorte.Ajuste)?.pinceladas?.size == 1 }.modo as ModoRecorte.Ajuste).pinceladas.single().adicionar).isFalse()
            vm.confirmarAjuste()
            val camada = ate { it.camadas.isNotEmpty() }.camadas.single()
            assertThat(camada.camada.numero).isEqualTo(1)
            assertThat(camada.mascara.contem(200.0, 200.0)).isFalse()
            assertThat(camada.mascara.contem(110.0, 110.0)).isTrue()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `laco sem area vira aviso`() = runTest {
        fotoAnalisada()
        val vm = viewModel()
        vm.state.test {
            ate { !it.carregando }
            vm.iniciarLaco()
            vm.iniciarGesto(Ponto(10.0, 10.0))
            vm.finalizarGesto()
            assertThat(ate { it.mensagem != null }.mensagem).isEqualTo(MensagemRecorte.RECORTE_VAZIO)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `arrastar a peca, tocar nela no lugar novo e voltar ao original`() = runTest {
        fotoAnalisada()
        val vm = viewModel()
        vm.state.test {
            ate { !it.carregando }
            vm.criarSegmento(this, Segmento.TRONCO)
            val c = vm.state.value.camadas.single().camada
            val dentro = Ponto(c.pivoX, c.pivoY)

            assertThat(vm.iniciarGesto(dentro)).isTrue()
            vm.moverGesto(Ponto(dentro.x + 50, dentro.y + 20))
            vm.moverGesto(Ponto(dentro.x + 300, dentro.y + 20))
            vm.finalizarGesto()
            val movida = ate { it.camadas.single().camada.transformacao.dx == 300.0 }.camadas.single().camada
            assertThat(movida.transformacao.dy).isEqualTo(20.0)
            assertThat(recortes.camadas.value.getValue(c.id).transformacao.dx).isEqualTo(300.0)

            // Tocar no lugar antigo não acha a peça; no novo, acha.
            vm.tocar(dentro)
            assertThat(ate { it.selecionada == null }.selecionada).isNull()
            vm.tocar(Ponto(dentro.x + 300, dentro.y + 20))
            assertThat(ate { it.selecionada != null }.selecionada).isEqualTo(c.id)

            vm.voltarAoOriginal(c.id)
            assertThat(ate { it.camadas.single().camada.transformacao.original }.camadas.single().camada.transformacao.dx).isEqualTo(0.0)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `girar, ampliar, espelhar e transparencia`() = runTest {
        fotoAnalisada()
        val vm = viewModel()
        vm.state.test {
            ate { !it.carregando }
            vm.criarSegmento(this, Segmento.BRACO_E)
            val id = vm.state.value.selecionada!!

            vm.transformar(Ponto(10.0, 0.0), fatorEscala = 1.5, rotacaoGraus = 30.0)
            vm.transformar(Ponto(10.0, 0.0), fatorEscala = 10.0, rotacaoGraus = 170.0)
            vm.finalizarGesto()
            val t = ate { it.camadas.single().camada.transformacao.escala == EditarCamadas.ESCALA_MAX }.camadas.single().camada.transformacao
            assertThat(t.rotacaoGraus).isWithin(1e-9).of(-160.0) // 200° normalizado
            assertThat(t.dx).isEqualTo(20.0)

            vm.espelhar(id)
            vm.definirTransparencia(id, 0.6)
            vm.finalizarTransparencia()
            val c = ate { it.camadas.single().camada.opacidade < 0.5 }.camadas.single().camada
            assertThat(c.transformacao.espelhado).isTrue()
            assertThat(c.opacidade).isWithin(1e-9).of(0.4)
            assertThat(recortes.camadas.value.getValue(id).opacidade).isWithin(1e-9).of(0.4)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `ocultar e remover camada`() = runTest {
        fotoAnalisada()
        val vm = viewModel()
        vm.state.test {
            ate { !it.carregando }
            vm.criarSegmento(this, Segmento.PE_D)
            val id = vm.state.value.camadas.single().camada.id
            vm.alternarVisibilidade(id)
            assertThat(ate { !it.camadas.single().camada.visivel }.camadas.single().camada.visivel).isFalse()
            // Camada oculta não é "pega" pelo toque.
            vm.tocar(Ponto(500.0, 1800.0))
            vm.remover(id)
            assertThat(ate { it.camadas.isEmpty() }.camadas).isEmpty()
            cancelAndIgnoreRemainingEvents()
        }
        assertThat(armazenamento.arquivos.keys.none { it.contains("camada_") }).isTrue()
    }

    @Test
    fun `captura salva com legenda`() = runTest {
        fotoAnalisada()
        val vm = viewModel()
        vm.state.test {
            ate { !it.carregando }
            vm.salvarCaptura(byteArrayOf(1, 2), "Ombros sobrepostos")
            assertThat(ate { it.mensagem != null }.mensagem).isEqualTo(MensagemRecorte.CAPTURA_SALVA)
            cancelAndIgnoreRemainingEvents()
        }
        assertThat(recortes.capturas.value.single().legenda).isEqualTo("Ombros sobrepostos")
    }

    @Test
    fun `avaliacao aprovada so visualiza`() = runTest {
        fotoAnalisada()
        avaliacoes.avaliacoes.value = mapOf(1L to avaliacaoExemplo(id = 1, alunoId = 1, status = StatusAvaliacao.APROVADA))
        val vm = viewModel()
        vm.state.test {
            val s = ate { !it.carregando }
            assertThat(s.editavel).isFalse()
            vm.iniciarLaco()
            vm.carregarSegmentos()
            assertThat(vm.iniciarGesto(Ponto(10.0, 10.0))).isFalse()
            assertThat(vm.state.value.modo).isEqualTo(ModoRecorte.Normal)
            cancelAndIgnoreRemainingEvents()
        }
        assertThat(segmentador.chamadas).isEqualTo(0)
    }

    @Test
    fun `falha na segmentacao avisa`() = runTest {
        fotoAnalisada()
        segmentador.falha = "erro"
        val vm = viewModel()
        vm.state.test {
            ate { !it.carregando }
            vm.carregarSegmentos()
            val s = ate { it.mensagem != null }
            assertThat(s.mensagem).isEqualTo(MensagemRecorte.FALHA_SEGMENTACAO)
            assertThat(s.segmentando).isFalse()
            cancelAndIgnoreRemainingEvents()
        }
    }
}
