package br.com.alinealves.avaliacaopostural.feature.avaliacao.achados

import app.cash.turbine.test
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeAlunoRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeAvaliacaoRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeProtocoloRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeRegrasRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.alunoExemplo
import br.com.alinealves.avaliacaopostural.domain.fakes.avaliacaoExemplo
import br.com.alinealves.avaliacaopostural.domain.model.FotoAvaliacao
import br.com.alinealves.avaliacaopostural.domain.model.OrigemPonto
import br.com.alinealves.avaliacaopostural.domain.model.PontoAnatomico
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto
import br.com.alinealves.avaliacaopostural.domain.rules.Classificacao
import br.com.alinealves.avaliacaopostural.domain.rules.RegrasInvalidasException
import br.com.alinealves.avaliacaopostural.domain.usecase.medidas.ObservarResultadoAvaliacao
import br.com.alinealves.avaliacaopostural.testutil.MainDispatcherRule
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import java.time.Instant

class AchadosViewModelTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    private val avaliacoes = FakeAvaliacaoRepository(listOf(avaliacaoExemplo(id = 1, alunoId = 1)))
    private val regras = FakeRegrasRepository()

    private fun viewModel(id: Long = 1) = AchadosViewModel(
        id,
        ObservarResultadoAvaliacao(avaliacoes, FakeProtocoloRepository(), FakeAlunoRepository(listOf(alunoExemplo(id = 1))), regras),
    )

    /** Ombro D 10 px abaixo do E, a 100 px de distância: ~5,7° → moderado nas regras de exemplo. */
    private suspend fun fotoComDesnivel(confiancaOmbroD: Double = 0.9) {
        val fotoId = avaliacoes.salvarFoto(
            FotoAvaliacao(avaliacaoId = 1, slot = 1, caminhoArquivo = "f", larguraPx = 1000, alturaPx = 1000, importadaEm = Instant.EPOCH)
        )
        avaliacoes.salvarPonto(PontoAnatomico(fotoId = fotoId, tipo = TipoPonto.OMBRO_D_CENTRO_ARTICULAR, x = 0.45, y = 0.31, confianca = confiancaOmbroD, origem = OrigemPonto.IA))
        avaliacoes.salvarPonto(PontoAnatomico(fotoId = fotoId, tipo = TipoPonto.OMBRO_E_CENTRO_ARTICULAR, x = 0.55, y = 0.30, confianca = 0.9, origem = OrigemPonto.IA))
    }

    @Test
    fun `lista achados da avaliacao`() = runTest {
        fotoComDesnivel()
        viewModel().state.test {
            val s = expectMostRecentItem()
            assertThat(s.carregando).isFalse()
            val achado = s.resultado!!.resultado.achados.single()
            assertThat(achado.classificacao).isEqualTo(Classificacao.MODERADO)
            assertThat(achado.bloqueado).isFalse()
        }
    }

    @Test
    fun `achado com ponto de baixa confianca vem bloqueado`() = runTest {
        fotoComDesnivel(confiancaOmbroD = 0.4)
        viewModel().state.test {
            val r = expectMostRecentItem().resultado!!.resultado
            assertThat(r.achados.single().bloqueado).isTrue()
            assertThat(r.bloqueados).isEqualTo(1)
        }
    }

    @Test
    fun `erro no arquivo de regras vira estado de erro`() = runTest {
        regras.falha = RegrasInvalidasException(listOf("teste"))
        viewModel().state.test {
            val s = expectMostRecentItem()
            assertThat(s.erro).isTrue()
            assertThat(s.carregando).isFalse()
        }
    }

    @Test
    fun `avaliacao inexistente`() = runTest {
        viewModel(id = 99).state.test {
            assertThat(expectMostRecentItem().naoEncontrada).isTrue()
        }
    }
}
