package br.com.alinealves.avaliacaopostural.feature.avaliacao.pontos

import app.cash.turbine.test
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeAnalisadorImagem
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeArmazenamentoFotos
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeAvaliacaoRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.FakePoseDetector
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeProtocoloRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.RelogioFixo
import br.com.alinealves.avaliacaopostural.domain.fakes.avaliacaoExemplo
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto
import br.com.alinealves.avaliacaopostural.domain.usecase.analise.AnalisarFoto
import br.com.alinealves.avaliacaopostural.domain.usecase.analise.ObservarFotoComPontos
import br.com.alinealves.avaliacaopostural.domain.usecase.foto.ImportarFoto
import br.com.alinealves.avaliacaopostural.domain.usecase.foto.ValidarFotoBasica
import br.com.alinealves.avaliacaopostural.testutil.MainDispatcherRule
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test

class FotoPontosViewModelTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    private val avaliacoes = FakeAvaliacaoRepository(listOf(avaliacaoExemplo(id = 1)))
    private val protocolos = FakeProtocoloRepository()
    private val relogio = RelogioFixo()

    private suspend fun prepararFotoAnalisada() {
        ImportarFoto(avaliacoes, protocolos, FakeArmazenamentoFotos(), ValidarFotoBasica(), relogio)(1, 1, "content://a")
        AnalisarFoto(avaliacoes, protocolos, FakePoseDetector(), FakeAnalisadorImagem(), ValidarFotoBasica(), relogio)(1, 1)
    }

    private fun viewModel(slot: Int = 1) = FotoPontosViewModel(1, slot, ObservarFotoComPontos(avaliacoes, protocolos))

    @Test
    fun `mostra foto com pontos`() = runTest {
        prepararFotoAnalisada()
        viewModel().state.test {
            val s = expectMostRecentItem()
            assertThat(s.dados!!.pontos).isNotEmpty()
            assertThat(s.mostrarPontos).isTrue()
            assertThat(s.mostrarEsqueleto).isTrue()
        }
    }

    @Test
    fun `alternar camadas e selecionar ponto`() = runTest {
        prepararFotoAnalisada()
        val vm = viewModel()
        vm.state.test {
            expectMostRecentItem()
            vm.alternarPontos()
            vm.alternarEsqueleto()
            expectMostRecentItem().let {
                assertThat(it.mostrarPontos).isFalse()
                assertThat(it.mostrarEsqueleto).isFalse()
            }
            // Selecionar um ponto volta a mostrar os pontos.
            vm.selecionar(TipoPonto.NARIZ)
            expectMostRecentItem().let {
                assertThat(it.selecionado).isEqualTo(TipoPonto.NARIZ)
                assertThat(it.mostrarPontos).isTrue()
            }
            vm.selecionar(TipoPonto.NARIZ)
            assertThat(expectMostRecentItem().selecionado).isNull()
        }
    }

    @Test
    fun `slot sem foto`() = runTest {
        viewModel(slot = 4).state.test {
            assertThat(expectMostRecentItem().naoEncontrada).isTrue()
        }
    }
}
