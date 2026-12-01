package br.com.alinealves.avaliacaopostural.domain.geometry

import br.com.alinealves.avaliacaopostural.domain.fakes.pessoaExemplo
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto
import br.com.alinealves.avaliacaopostural.domain.model.Vista
import br.com.alinealves.avaliacaopostural.domain.pose.ControleQualidade
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** Pessoa de exemplo: ombros y=0,25 (D x=0,42 / E x=0,58), quadris y=0,52 (D 0,45 / E 0,55), orelhas y=0,11. */
class GuiaMarcacaoTest {

    private val pontos = ControleQualidade.paraPontos(pessoaExemplo(), fotoId = 1)
    private fun estimar(t: TipoPonto, v: Vista = Vista.POSTERIOR) = GuiaMarcacao.estimar(t, v, pontos, 1000, 2000)!!

    @Test
    fun `C7 fica acima do meio dos ombros, em direcao as orelhas`() {
        val c7 = estimar(TipoPonto.C7)
        assertThat(c7.x).isWithin(1e-9).of(0.5)
        assertThat(c7.y).isLessThan(0.25)
        assertThat(c7.y).isGreaterThan(0.11)
    }

    @Test
    fun `EIAS logo acima do quadril do mesmo lado`() {
        val eiasD = estimar(TipoPonto.EIAS_D, Vista.ANTERIOR)
        val eiasE = estimar(TipoPonto.EIAS_E, Vista.ANTERIOR)
        assertThat(eiasD.y).isLessThan(0.52)
        assertThat(eiasD.y).isGreaterThan(0.25)
        assertThat(eiasD.x).isLessThan(eiasE.x) // lado direito do aluno à esquerda da imagem
    }

    @Test
    fun `EIPS mais perto da linha media que o quadril`() {
        val eipsD = estimar(TipoPonto.EIPS_D)
        assertThat(eipsD.x).isGreaterThan(0.45)
        assertThat(eipsD.x).isLessThan(0.5)
    }

    @Test
    fun `angulo inferior da escapula entre ombro e quadril, puxado para o meio`() {
        val esc = estimar(TipoPonto.ESCAPULA_ANGULO_INFERIOR_E)
        assertThat(esc.y).isGreaterThan(0.25)
        assertThat(esc.y).isLessThan(0.52)
        assertThat(esc.x).isGreaterThan(0.5)
        assertThat(esc.x).isLessThan(0.58)
    }

    @Test
    fun `coluna na linha media do tronco`() {
        val coluna = estimar(TipoPonto.PROCESSO_ESPINHOSO, Vista.ADAMS)
        assertThat(coluna.x).isWithin(1e-9).of(0.5)
    }

    @Test
    fun `ponto da IA devolve a propria posicao e sem referencia devolve null`() {
        assertThat(estimar(TipoPonto.NARIZ, Vista.ANTERIOR).y).isWithin(1e-9).of(0.12)
        assertThat(GuiaMarcacao.estimar(TipoPonto.C7, Vista.POSTERIOR, emptyList(), 1000, 2000)).isNull()
    }

    @Test
    fun `C7 na lateral fica atras do ombro`() {
        // Pessoa de exemplo: dedos do lado D apontam para a esquerda (ponta 0,44 < calcanhar 0,45).
        val c7 = estimar(TipoPonto.C7, Vista.LATERAL_D)
        assertThat(c7.x).isGreaterThan(0.42) // atrás = para a direita, oposto aos dedos
    }
}
