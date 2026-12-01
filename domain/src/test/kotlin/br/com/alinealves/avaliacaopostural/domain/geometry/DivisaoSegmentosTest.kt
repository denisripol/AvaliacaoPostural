package br.com.alinealves.avaliacaopostural.domain.geometry

import br.com.alinealves.avaliacaopostural.domain.fakes.pessoaExemplo
import br.com.alinealves.avaliacaopostural.domain.model.Segmento
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto
import br.com.alinealves.avaliacaopostural.domain.pose.ControleQualidade
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** Pessoa de exemplo numa imagem 400 x 800, com máscara "chapada" cobrindo o corpo inteiro. */
class DivisaoSegmentosTest {

    private val w = 400
    private val h = 800
    private val pontos = ControleQualidade.paraPontos(pessoaExemplo(), fotoId = 1)
        .associate { it.tipo to Ponto(it.x * w, it.y * h) }

    /** Máscara retangular do corpo: x 140..260, y 40..780 (todo pixel é "pessoa"). */
    private val pessoa = Mascara(120, 740, 140, 40, ByteArray(120 * 740) { 255.toByte() })

    private val segmentos = DivisaoSegmentos.dividir(pessoa, pontos)

    private fun segmentoEm(x: Double, y: Double) = segmentos.entries.single { it.value.contem(x, y) }.key

    @Test
    fun `gera os 9 segmentos`() {
        assertThat(segmentos.keys).containsExactlyElementsIn(Segmento.AUTOMATICOS)
    }

    @Test
    fun `cada pixel da pessoa vai para exatamente um segmento`() {
        val total = segmentos.values.sumOf { it.pixelsDentro }
        assertThat(total).isEqualTo(pessoa.pixelsDentro)
    }

    @Test
    fun `regioes caem nos lugares esperados`() {
        assertThat(segmentoEm(200.0, 70.0)).isEqualTo(Segmento.CABECA_PESCOCO)   // cabeça
        assertThat(segmentoEm(200.0, 260.0)).isEqualTo(Segmento.TRONCO)          // peito
        assertThat(segmentoEm(200.0, 410.0)).isEqualTo(Segmento.PELVE)           // logo acima do quadril
        assertThat(segmentoEm(176.0, 560.0)).isEqualTo(Segmento.PERNA_D)         // coxa direita (à esquerda da imagem)
        assertThat(segmentoEm(224.0, 560.0)).isEqualTo(Segmento.PERNA_E)
        assertThat(segmentoEm(178.0, 765.0)).isEqualTo(Segmento.PE_D)
        assertThat(segmentoEm(156.0, 400.0)).isEqualTo(Segmento.BRACO_D)         // punho direito
        assertThat(segmentoEm(244.0, 400.0)).isEqualTo(Segmento.BRACO_E)
    }

    @Test
    fun `segmento sem pontos de referencia fica de fora`() {
        val semPes = pontos - setOf(TipoPonto.CALCANHAR_D, TipoPonto.PONTA_PE_D)
        val r = DivisaoSegmentos.dividir(pessoa, semPes)
        assertThat(r.keys).doesNotContain(Segmento.PE_D)
        assertThat(r.keys).contains(Segmento.PE_E)
    }

    @Test
    fun `sem pontos nao ha segmentos e pixels transparentes sao ignorados`() {
        assertThat(DivisaoSegmentos.dividir(pessoa, emptyMap())).isEmpty()
        val vazia = Mascara(120, 740, 140, 40)
        assertThat(DivisaoSegmentos.dividir(vazia, pontos)).isEmpty()
    }

    @Test
    fun `caixa da pessoa com margem e limitada a imagem`() {
        val caixa = DivisaoSegmentos.caixaPessoa(pontos.values, w, h)!!
        val (x0, y0, cw, ch) = caixa.toList()
        assertThat(x0).isLessThan(156) // punho D em x = 156
        assertThat(y0).isLessThan(80)  // olhos em y = 80: margem para o topo da cabeça
        assertThat(x0 + cw).isAtMost(w)
        assertThat(y0 + ch).isAtMost(h)
        assertThat(DivisaoSegmentos.caixaPessoa(emptyList(), w, h)).isNull()
    }
}
