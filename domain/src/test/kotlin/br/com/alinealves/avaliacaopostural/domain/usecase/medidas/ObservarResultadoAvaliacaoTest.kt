package br.com.alinealves.avaliacaopostural.domain.usecase.medidas

import app.cash.turbine.test
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeAlunoRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeAvaliacaoRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeProtocoloRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeRegrasRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.alunoExemplo
import br.com.alinealves.avaliacaopostural.domain.fakes.avaliacaoExemplo
import br.com.alinealves.avaliacaopostural.domain.model.CodigoMedida
import br.com.alinealves.avaliacaopostural.domain.model.Direcao
import br.com.alinealves.avaliacaopostural.domain.model.FotoAvaliacao
import br.com.alinealves.avaliacaopostural.domain.model.OrigemPonto
import br.com.alinealves.avaliacaopostural.domain.model.PontoAnatomico
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto
import br.com.alinealves.avaliacaopostural.domain.rules.Classificacao
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.time.Instant

class ObservarResultadoAvaliacaoTest {

    private val avaliacoes = FakeAvaliacaoRepository(listOf(avaliacaoExemplo(id = 1, alunoId = 1)))
    private val observar = ObservarResultadoAvaliacao(
        avaliacoes,
        FakeProtocoloRepository(),
        FakeAlunoRepository(listOf(alunoExemplo(id = 1, alturaCm = 170.0))),
        FakeRegrasRepository(),
    )

    private suspend fun fotoComOmbros(yDireito: Double, slot: Int = 1): Long {
        val fotoId = avaliacoes.salvarFoto(
            FotoAvaliacao(
                avaliacaoId = 1, slot = slot, caminhoArquivo = "f$slot", larguraPx = 1000, alturaPx = 2000,
                importadaEm = Instant.EPOCH, analisadaEm = Instant.EPOCH,
            )
        )
        // Ombro E em (600, 1000) px; ombro D em (400, yDireito) px.
        avaliacoes.salvarPonto(ponto(fotoId, TipoPonto.OMBRO_D_CENTRO_ARTICULAR, 0.4, yDireito / 2000))
        avaliacoes.salvarPonto(ponto(fotoId, TipoPonto.OMBRO_E_CENTRO_ARTICULAR, 0.6, 0.5))
        return fotoId
    }

    private fun ponto(fotoId: Long, tipo: TipoPonto, x: Double, y: Double) =
        PontoAnatomico(fotoId = fotoId, tipo = tipo, x = x, y = y, confianca = 0.9, origem = OrigemPonto.IA)

    @Test
    fun `sem fotos nao ha medidas e o slot aparece como sem foto`() = runTest {
        observar(1).test {
            val r = awaitItem()!!
            assertThat(r.resultado.medidas).isEmpty()
            assertThat(r.slotsSemFoto.map { it.id }).containsExactly(1)
            assertThat(r.resultado.versaoRegras).isEqualTo("teste-1")
        }
    }

    @Test
    fun `mede a foto e gera achado pela regra`() = runTest {
        // tan(5°) × 200 px ≈ 17,5 px: ombro direito mais baixo ~5° → moderado (4–6).
        fotoComOmbros(yDireito = 1017.5)
        observar(1).test {
            val r = awaitItem()!!
            val m = r.resultado.medidas.single()
            assertThat(m.medida.codigo).isEqualTo(CodigoMedida.DESNIVEL_OMBROS)
            assertThat(m.medida.valor).isEqualTo(5.0)
            assertThat(m.medida.direcao).isEqualTo(Direcao.DIREITA)
            val achado = r.resultado.achados.single()
            assertThat(achado.classificacao).isEqualTo(Classificacao.MODERADO)
            assertThat(achado.texto).isEqualTo("Observa-se ombro direito mais baixo (5,0°, moderado).")
            assertThat(r.slotsSemFoto).isEmpty()
        }
    }

    @Test
    fun `mover o ponto recalcula os achados`() = runTest {
        val fotoId = fotoComOmbros(yDireito = 1017.5)
        observar(1).test {
            assertThat(awaitItem()!!.resultado.achados).hasSize(1)
            val ombro = avaliacoes.pontos.value.getValue(fotoId).first { it.tipo == TipoPonto.OMBRO_D_CENTRO_ARTICULAR }
            avaliacoes.salvarPonto(ombro.copy(y = 0.5, origem = OrigemPonto.AJUSTADO))
            val r = awaitItem()!!
            assertThat(r.resultado.medidas.single().medida.valor).isEqualTo(0.0)
            assertThat(r.resultado.achados).isEmpty()
        }
    }

    @Test
    fun `inclinacao corrigida no simetrografo entra nas medidas`() = runTest {
        fotoComOmbros(yDireito = 1017.5)
        val foto = avaliacoes.buscarFoto(1, 1)!!
        // Correção de −5°: a foto estava girada; no sistema corrigido os ombros ficam quase nivelados.
        avaliacoes.salvarAjustesSimetrografo(foto.copy(rotacaoCorrecao = -5.0))
        observar(1).test {
            val valor = awaitItem()!!.resultado.medidas.single().medida.valor!!
            assertThat(valor).isLessThan(0.5)
        }
    }

    @Test
    fun `slots sem medidas no protocolo sao ignorados`() = runTest {
        fotoComOmbros(yDireito = 1017.5, slot = 6)
        observar(1).test {
            assertThat(awaitItem()!!.resultado.medidas).isEmpty()
        }
    }

    @Test
    fun `avaliacao inexistente`() = runTest {
        observar(99).test {
            assertThat(awaitItem()).isNull()
        }
    }
}
