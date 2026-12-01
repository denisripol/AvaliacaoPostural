package br.com.alinealves.avaliacaopostural.feature.avaliacao.pontos

import app.cash.turbine.ReceiveTurbine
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
import br.com.alinealves.avaliacaopostural.domain.fakes.protocoloExemplo
import br.com.alinealves.avaliacaopostural.domain.geometry.OrigemPrumo
import br.com.alinealves.avaliacaopostural.domain.geometry.Ponto
import br.com.alinealves.avaliacaopostural.domain.geometry.TamanhoGrade
import br.com.alinealves.avaliacaopostural.domain.model.RegraLinhaPrumo
import br.com.alinealves.avaliacaopostural.domain.model.StatusAvaliacao
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto
import br.com.alinealves.avaliacaopostural.domain.usecase.analise.AnalisarFoto
import br.com.alinealves.avaliacaopostural.domain.usecase.analise.ObservarAnaliseFoto
import br.com.alinealves.avaliacaopostural.domain.usecase.analise.ObservarFotoComPontos
import br.com.alinealves.avaliacaopostural.domain.usecase.analise.SalvarAjustesSimetrografo
import br.com.alinealves.avaliacaopostural.domain.usecase.foto.ImportarFoto
import br.com.alinealves.avaliacaopostural.domain.usecase.foto.ValidarFotoBasica
import br.com.alinealves.avaliacaopostural.testutil.MainDispatcherRule
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import kotlin.math.tan

/** Foto 1080 x 1920 (padrão do fake), pessoa de exemplo: prumo anterior em x = 540. */
class FotoPontosViewModelTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    private val alunos = FakeAlunoRepository(listOf(alunoExemplo(id = 1, alturaCm = 170.0)))
    private val avaliacoes = FakeAvaliacaoRepository(
        listOf(avaliacaoExemplo(id = 1, alunoId = 1), avaliacaoExemplo(id = 2, alunoId = 1, status = StatusAvaliacao.APROVADA))
    )
    private val protocolos = FakeProtocoloRepository(
        protocoloExemplo().let { p ->
            p.copy(slots = p.slots.map { if (it.id == 1) it.copy(regraLinhaPrumo = RegraLinhaPrumo.PONTO_MEDIO_MALEOLOS_MEDIAIS) else it })
        }
    )
    private val relogio = RelogioFixo()

    private suspend fun fotoAnalisada(avaliacaoId: Long = 1) {
        // Para a avaliação aprovada, importa como rascunho e aprova depois.
        val status = avaliacoes.buscar(avaliacaoId)!!.status
        avaliacoes.avaliacoes.value = avaliacoes.avaliacoes.value +
            (avaliacaoId to avaliacoes.buscar(avaliacaoId)!!.copy(status = StatusAvaliacao.RASCUNHO))
        ImportarFoto(avaliacoes, protocolos, FakeArmazenamentoFotos(), ValidarFotoBasica(), relogio)(avaliacaoId, 1, "content://a")
        AnalisarFoto(avaliacoes, protocolos, FakePoseDetector(), FakeAnalisadorImagem(), ValidarFotoBasica(), relogio)(avaliacaoId, 1)
        avaliacoes.avaliacoes.value = avaliacoes.avaliacoes.value +
            (avaliacaoId to avaliacoes.buscar(avaliacaoId)!!.copy(status = status))
    }

    private fun viewModel(avaliacaoId: Long = 1, slot: Int = 1) = FotoPontosViewModel(
        avaliacaoId,
        slot,
        ObservarAnaliseFoto(ObservarFotoComPontos(avaliacoes, protocolos), avaliacoes, alunos),
        SalvarAjustesSimetrografo(avaliacoes),
    )

    private suspend fun ReceiveTurbine<FotoPontosUiState>.atual() = expectMostRecentItem()

    @Test
    fun `simetrografo calibrado pela altura do aluno`() = runTest {
        fotoAnalisada()
        viewModel().state.test {
            val s = atual()
            val sim = s.simetrografo!!
            assertThat(sim.calibrado).isTrue()
            assertThat(sim.escala!!.alturaCm).isEqualTo(170.0)
            assertThat(sim.prumoX).isWithin(1e-6).of(540.0)
            assertThat(sim.origemPrumo).isEqualTo(OrigemPrumo.REGRA_DA_VISTA)
            assertThat(s.camadas).containsExactlyElementsIn(Camada.entries)
        }
    }

    @Test
    fun `arrastar o prumo grava a nova posicao`() = runTest {
        fotoAnalisada()
        val vm = viewModel()
        vm.state.test {
            atual()
            assertThat(vm.iniciarArraste(Ponto(548.0, 900.0), toleranciaPx = 20.0)).isTrue()
            vm.arrastar(Ponto(600.0, 950.0))
            assertThat(atual().simetrografo!!.prumoX).isWithin(1e-6).of(600.0)
            vm.finalizarArraste()
            val s = atual()
            assertThat(s.arrastando).isNull()
            assertThat(s.simetrografo!!.origemPrumo).isEqualTo(OrigemPrumo.MANUAL)
        }
        assertThat(avaliacoes.buscarFoto(1, 1)!!.linhaPrumoX).isWithin(1e-9).of(600.0 / 1080)
    }

    @Test
    fun `toque longe da linha nao pega nada`() = runTest {
        fotoAnalisada()
        val vm = viewModel()
        vm.state.test {
            atual()
            assertThat(vm.iniciarArraste(Ponto(800.0, 900.0), toleranciaPx = 20.0)).isFalse()
            vm.arrastar(Ponto(900.0, 900.0))
            assertThat(vm.state.value.simetrografo!!.prumoX).isWithin(1e-6).of(540.0)
        }
    }

    @Test
    fun `prumo oculto nao pode ser arrastado`() = runTest {
        fotoAnalisada()
        val vm = viewModel()
        vm.state.test {
            atual()
            vm.alternar(Camada.PRUMO)
            assertThat(atual().visivel(Camada.PRUMO)).isFalse()
            assertThat(vm.iniciarArraste(Ponto(540.0, 900.0), 20.0)).isFalse()
        }
    }

    @Test
    fun `restaurar prumo automatico`() = runTest {
        fotoAnalisada()
        val vm = viewModel()
        vm.state.test {
            atual()
            vm.iniciarArraste(Ponto(540.0, 900.0), 20.0)
            vm.arrastar(Ponto(300.0, 900.0))
            vm.finalizarArraste()
            vm.restaurarPrumo()
            assertThat(atual().simetrografo!!.origemPrumo).isEqualTo(OrigemPrumo.REGRA_DA_VISTA)
        }
        assertThat(avaliacoes.buscarFoto(1, 1)!!.linhaPrumoX).isNull()
    }

    @Test
    fun `corrigir inclinacao alinhando a linha a uma vertical real`() = runTest {
        fotoAnalisada()
        val vm = viewModel()
        vm.state.test {
            atual()
            vm.iniciarInclinacao()
            val f = atual().ferramenta as Ferramenta.Inclinacao
            assertThat(f.angulo).isWithin(1e-9).of(0.0)

            // Move a ponta de baixo para a esquerda: batente inclinado 4° no sentido horário.
            val comprimento = f.base.y - f.topo.y
            val novaBase = Ponto(f.topo.x - comprimento * tan(Math.toRadians(4.0)), f.base.y)
            assertThat(vm.iniciarArraste(f.base, 20.0)).isTrue()
            vm.arrastar(novaBase)
            vm.finalizarArraste()
            assertThat((atual().ferramenta as Ferramenta.Inclinacao).angulo).isWithin(1e-6).of(4.0)

            vm.aplicarInclinacao()
            val s = atual()
            assertThat(s.ferramenta).isEqualTo(Ferramenta.Nenhuma)
            assertThat(s.simetrografo!!.rotacaoGraus).isWithin(1e-6).of(4.0)
        }
        assertThat(avaliacoes.buscarFoto(1, 1)!!.rotacaoCorrecao).isWithin(1e-6).of(4.0)
    }

    @Test
    fun `inclinacao acima do limite e limitada e avisa`() = runTest {
        fotoAnalisada()
        val vm = viewModel()
        vm.state.test {
            atual()
            vm.iniciarInclinacao()
            val f = atual().ferramenta as Ferramenta.Inclinacao
            vm.iniciarArraste(f.base, 20.0)
            vm.arrastar(Ponto(0.0, f.base.y)) // muito inclinado
            vm.finalizarArraste()
            vm.aplicarInclinacao()
            val s = atual()
            assertThat(s.simetrografo!!.rotacaoGraus).isEqualTo(15.0)
            assertThat(s.aviso).isEqualTo(AvisoSimetrografo.INCLINACAO_LIMITADA)
            vm.avisoExibido()
            assertThat(atual().aviso).isNull()
            vm.zerarInclinacao()
            assertThat(atual().simetrografo!!.rotacaoGraus).isEqualTo(0.0)
        }
    }

    @Test
    fun `calibrar arrastando o topo da cabeca`() = runTest {
        fotoAnalisada()
        val vm = viewModel()
        vm.state.test {
            val antes = atual().simetrografo!!
            vm.iniciarCalibracao()
            atual()
            assertThat(vm.iniciarArraste(Ponto(540.0, antes.topoCabecaY!!), 20.0)).isTrue()
            vm.arrastar(Ponto(540.0, antes.topoCabecaY!! - 50))
            vm.finalizarArraste()
            val depois = atual().simetrografo!!
            assertThat(depois.topoEstimado).isFalse()
            assertThat(depois.escala!!.pixelsPorCm).isGreaterThan(antes.escala!!.pixelsPorCm)

            vm.restaurarCalibracao()
            assertThat(atual().simetrografo!!.topoEstimado).isTrue()
            vm.fecharFerramenta()
            assertThat(atual().ferramenta).isEqualTo(Ferramenta.Nenhuma)
        }
    }

    @Test
    fun `topo nao passa da base`() = runTest {
        fotoAnalisada()
        val vm = viewModel()
        vm.state.test {
            val sim = atual().simetrografo!!
            vm.iniciarCalibracao()
            atual()
            vm.iniciarArraste(Ponto(540.0, sim.topoCabecaY!!), 20.0)
            vm.arrastar(Ponto(540.0, 5000.0))
            val depois = atual().simetrografo!!
            assertThat(depois.topoCabecaY!!).isLessThan(depois.baseY!!)
        }
    }

    @Test
    fun `tamanho da grade`() = runTest {
        fotoAnalisada()
        val vm = viewModel()
        vm.state.test {
            val cinco = atual().simetrografo!!.ladoQuadradoPx
            vm.definirTamanhoGrade(TamanhoGrade.DEZ_CM)
            assertThat(atual().simetrografo!!.ladoQuadradoPx).isWithin(1e-9).of(cinco * 2)
        }
    }

    @Test
    fun `avaliacao aprovada e somente leitura`() = runTest {
        fotoAnalisada(avaliacaoId = 2)
        val vm = viewModel(avaliacaoId = 2)
        vm.state.test {
            assertThat(atual().editavel).isFalse()
            assertThat(vm.iniciarArraste(Ponto(540.0, 900.0), 20.0)).isFalse()
            vm.iniciarInclinacao()
            assertThat(vm.state.value.ferramenta).isEqualTo(Ferramenta.Nenhuma)
        }
    }

    @Test
    fun `selecionar ponto liga a camada de pontos`() = runTest {
        fotoAnalisada()
        val vm = viewModel()
        vm.state.test {
            atual()
            vm.alternar(Camada.PONTOS)
            vm.selecionar(TipoPonto.NARIZ)
            val s = atual()
            assertThat(s.selecionado).isEqualTo(TipoPonto.NARIZ)
            assertThat(s.visivel(Camada.PONTOS)).isTrue()
            vm.selecionar(TipoPonto.NARIZ)
            assertThat(atual().selecionado).isNull()
        }
    }

    @Test
    fun `slot sem foto`() = runTest {
        viewModel(slot = 4).state.test {
            assertThat(atual().naoEncontrada).isTrue()
        }
    }
}
