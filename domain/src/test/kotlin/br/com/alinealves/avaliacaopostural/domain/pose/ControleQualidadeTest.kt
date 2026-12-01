package br.com.alinealves.avaliacaopostural.domain.pose

import br.com.alinealves.avaliacaopostural.domain.fakes.pessoaExemplo
import br.com.alinealves.avaliacaopostural.domain.fakes.protocoloExemplo
import br.com.alinealves.avaliacaopostural.domain.model.MotivoReprovacao
import br.com.alinealves.avaliacaopostural.domain.model.OrigemPonto
import br.com.alinealves.avaliacaopostural.domain.model.PontoAnatomico
import br.com.alinealves.avaliacaopostural.domain.model.SlotProtocolo
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto
import br.com.alinealves.avaliacaopostural.domain.model.Vista
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ControleQualidadeTest {

    private val boa = MetricasImagem(brilhoMedio = 0.5, nitidez = 200.0)
    private val anterior: SlotProtocolo = protocoloExemplo().slot(1)!!.copy(
        pontosNecessarios = listOf(
            TipoPonto.OMBRO_D_CENTRO_ARTICULAR, TipoPonto.OMBRO_E_CENTRO_ARTICULAR,
            TipoPonto.JOELHO_D, TipoPonto.JOELHO_E, TipoPonto.C7, // C7 é manual: não entra na média
        ),
    )
    private val adams = anterior.copy(vista = Vista.ADAMS)

    private fun avaliar(vararg pessoas: PessoaDetectada, metricas: MetricasImagem = boa, slot: SlotProtocolo = anterior) =
        ControleQualidade.avaliar(DeteccaoPose(pessoas.toList()), metricas, slot)

    @Test
    fun `foto boa passa sem motivos`() {
        assertThat(avaliar(pessoaExemplo())).isEmpty()
    }

    @Test
    fun `nenhuma pessoa`() {
        assertThat(avaliar()).containsExactly(MotivoReprovacao.NENHUMA_PESSOA)
    }

    @Test
    fun `duas pessoas separadas`() {
        val r = avaliar(pessoaExemplo(centroX = 0.25, escala = 0.45), pessoaExemplo(centroX = 0.75, escala = 0.45))
        assertThat(r).contains(MotivoReprovacao.MULTIPLAS_PESSOAS)
    }

    @Test
    fun `deteccao duplicada da mesma pessoa nao conta como duas`() {
        val r = avaliar(pessoaExemplo(), pessoaExemplo(centroX = 0.51))
        assertThat(r).doesNotContain(MotivoReprovacao.MULTIPLAS_PESSOAS)
    }

    @Test
    fun `pes cortados`() {
        // Desloca a pessoa para baixo: pés saem da foto.
        assertThat(avaliar(pessoaExemplo(deslocY = 0.1))).contains(MotivoReprovacao.PESSOA_INCOMPLETA)
    }

    @Test
    fun `cabeca cortada`() {
        assertThat(avaliar(pessoaExemplo(deslocY = -0.15))).contains(MotivoReprovacao.PESSOA_INCOMPLETA)
    }

    @Test
    fun `teste de Adams nao exige corpo inteiro`() {
        assertThat(avaliar(pessoaExemplo(deslocY = 0.1), slot = adams)).doesNotContain(MotivoReprovacao.PESSOA_INCOMPLETA)
    }

    @Test
    fun `confianca baixa considera so os pontos da vista`() {
        assertThat(avaliar(pessoaExemplo(confianca = 0.55))).contains(MotivoReprovacao.CONFIANCA_BAIXA)
        assertThat(avaliar(pessoaExemplo(confianca = 0.6))).doesNotContain(MotivoReprovacao.CONFIANCA_BAIXA)
    }

    @Test
    fun `lado oculto na lateral nao derruba a media`() {
        // Lateral direita: só pontos do lado direito importam; o esquerdo está oculto (confiança 0,1).
        val lateral = anterior.copy(
            vista = Vista.LATERAL_D,
            pontosNecessarios = listOf(TipoPonto.ORELHA_D, TipoPonto.OMBRO_D_CENTRO_ARTICULAR, TipoPonto.JOELHO_D),
        )
        val base = pessoaExemplo(confianca = 0.9)
        val ladoEsquerdoOculto = PessoaDetectada(
            base.landmarks.map { if (it.indice % 2 == 1 && it.indice >= 7) it.copy(visibilidade = 0.1) else it }
        )
        assertThat(avaliar(ladoEsquerdoOculto, slot = lateral)).doesNotContain(MotivoReprovacao.CONFIANCA_BAIXA)
    }

    @Test
    fun `sem pontos definidos usa o corpo todo`() {
        val outra = anterior.copy(vista = Vista.OUTRA, pontosNecessarios = emptyList())
        assertThat(ControleQualidade.confiancaMedia(pessoaExemplo(confianca = 0.7), outra)).isWithin(1e-9).of(0.7)
    }

    @Test
    fun `visibilidade ausente usa presenca`() {
        val l = LandmarkDetectado(0, 0.5, 0.5, visibilidade = null, presenca = 0.8)
        assertThat(l.confianca).isEqualTo(0.8)
        assertThat(l.copy(presenca = null).confianca).isEqualTo(0.0)
    }

    @Test
    fun `escura e borrada`() {
        val r = avaliar(pessoaExemplo(), metricas = MetricasImagem(brilhoMedio = 0.1, nitidez = 5.0))
        assertThat(r).containsExactly(MotivoReprovacao.IMAGEM_ESCURA, MotivoReprovacao.IMAGEM_BORRADA)
    }

    @Test
    fun `pessoa principal e a maior`() {
        val pequena = pessoaExemplo(centroX = 0.2, escala = 0.3)
        val grande = pessoaExemplo(centroX = 0.6, escala = 0.8)
        assertThat(ControleQualidade.principal(listOf(pequena, grande))).isEqualTo(grande)
        assertThat(ControleQualidade.principal(emptyList())).isNull()
    }

    @Test
    fun `sobreposicao de caixas`() {
        val a = ControleQualidade.Caixa(0.0, 0.0, 1.0, 1.0)
        assertThat(ControleQualidade.sobreposicao(a, a)).isWithin(1e-9).of(1.0)
        assertThat(ControleQualidade.sobreposicao(a, ControleQualidade.Caixa(2.0, 2.0, 3.0, 3.0))).isEqualTo(0.0)
        assertThat(ControleQualidade.sobreposicao(a, ControleQualidade.Caixa(0.5, 0.0, 1.5, 1.0)))
            .isWithin(1e-9).of(1.0 / 3.0)
    }

    @Test
    fun `conversao para pontos usa os nomes de centro articular`() {
        val pontos = ControleQualidade.paraPontos(pessoaExemplo(), fotoId = 7)
        assertThat(pontos.map { it.tipo }).containsExactlyElementsIn(TipoPonto.entries.filter { it.detectadoPorIa })
        val ombroD = pontos.single { it.tipo == TipoPonto.OMBRO_D_CENTRO_ARTICULAR }
        // Landmark 12 = ombro DIREITO do aluno, à esquerda da imagem na vista anterior.
        assertThat(ombroD.x).isWithin(1e-9).of(0.42)
        assertThat(ombroD.origem).isEqualTo(OrigemPonto.IA)
        assertThat(ombroD.fotoId).isEqualTo(7)
        assertThat(pontos.none { it.tipo == TipoPonto.C7 }).isTrue()
    }

    @Test
    fun `ponto de baixa confianca`() {
        val p = PontoAnatomico(fotoId = 1, tipo = TipoPonto.NARIZ, x = 0.5, y = 0.5, confianca = 0.59, origem = OrigemPonto.IA)
        assertThat(ControleQualidade.pontoBaixaConfianca(p)).isTrue()
        assertThat(ControleQualidade.pontoBaixaConfianca(p.copy(confianca = 0.6))).isFalse()
        // Ponto marcado pelo profissional nunca é "baixa confiança".
        assertThat(ControleQualidade.pontoBaixaConfianca(p.copy(origem = OrigemPonto.MANUAL, confianca = null))).isFalse()
    }
}
