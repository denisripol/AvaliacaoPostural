package br.com.alinealves.avaliacaopostural.domain.geometry

import br.com.alinealves.avaliacaopostural.domain.fakes.pessoaExemplo
import br.com.alinealves.avaliacaopostural.domain.model.OrigemPonto
import br.com.alinealves.avaliacaopostural.domain.model.PontoAnatomico
import br.com.alinealves.avaliacaopostural.domain.model.RegraLinhaPrumo
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto
import br.com.alinealves.avaliacaopostural.domain.model.Vista
import br.com.alinealves.avaliacaopostural.domain.pose.ControleQualidade
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * Pessoa de exemplo numa imagem 1000 x 2000 px:
 * olhos y=200, ombros y=500, tornozelos x=450/550, calcanhares y=1860, pontas y=1900.
 */
class CalculoSimetrografoTest {

    private val w = 1000
    private val h = 2000
    private val pontos = ControleQualidade.paraPontos(pessoaExemplo(), fotoId = 1)

    private fun calcular(
        vista: Vista = Vista.ANTERIOR,
        regra: RegraLinhaPrumo = RegraLinhaPrumo.PONTO_MEDIO_MALEOLOS_MEDIAIS,
        pts: List<PontoAnatomico> = pontos,
        altura: Double? = 185.0,
        ajustes: AjustesSimetrografo = AjustesSimetrografo(),
        tamanho: TamanhoGrade = TamanhoGrade.CINCO_CM,
    ) = CalculoSimetrografo.calcular(w, h, vista, regra, pts, altura, ajustes, tamanho)

    @Test
    fun `prumo anterior no ponto medio dos tornozelos`() {
        val s = calcular()
        assertThat(s.prumoX).isWithin(1e-9).of(500.0)
        assertThat(s.origemPrumo).isEqualTo(OrigemPrumo.REGRA_DA_VISTA)
    }

    @Test
    fun `prumo posterior no ponto medio dos calcanhares`() {
        val deslocado = pontos.map { if (it.tipo == TipoPonto.CALCANHAR_E) it.copy(x = 0.65) else it }
        val s = calcular(Vista.POSTERIOR, RegraLinhaPrumo.PONTO_MEDIO_CALCANHARES, deslocado)
        assertThat(s.prumoX).isWithin(1e-9).of(550.0) // (450 + 650) / 2
    }

    @Test
    fun `prumo lateral fica a frente do tornozelo, para o lado dos dedos`() {
        // Lateral direita olhando para a direita da imagem: calcanhar 400, ponta 600, tornozelo 420.
        fun pt(t: TipoPonto, x: Double, y: Double) =
            PontoAnatomico(fotoId = 1, tipo = t, x = x / w, y = y / h, confianca = 0.9, origem = OrigemPonto.IA)
        val lateral = listOf(
            pt(TipoPonto.TORNOZELO_D, 420.0, 1850.0),
            pt(TipoPonto.CALCANHAR_D, 400.0, 1880.0),
            pt(TipoPonto.PONTA_PE_D, 600.0, 1900.0),
        )
        val s = calcular(Vista.LATERAL_D, RegraLinhaPrumo.ANTERIOR_MALEOLO_LATERAL, lateral)
        assertThat(s.prumoX).isWithin(1e-9).of(420.0 + 200.0 * CalculoSimetrografo.FATOR_ANTERIOR_MALEOLO)

        // Olhando para a esquerda: o deslocamento inverte.
        val espelho = lateral.map { it.copy(x = 1.0 - it.x) }
        val s2 = calcular(Vista.LATERAL_D, RegraLinhaPrumo.ANTERIOR_MALEOLO_LATERAL, espelho)
        assertThat(s2.prumoX).isWithin(1e-9).of(580.0 - 200.0 * CalculoSimetrografo.FATOR_ANTERIOR_MALEOLO)
    }

    @Test
    fun `lateral esquerda usa os pontos do lado esquerdo`() {
        val s = calcular(Vista.LATERAL_E, RegraLinhaPrumo.ANTERIOR_MALEOLO_LATERAL)
        // Tornozelo E = 550; pé E de 550 (calcanhar) a 560 (ponta) -> desloca +1.
        assertThat(s.prumoX).isWithin(1e-9).of(550.0 + 10.0 * CalculoSimetrografo.FATOR_ANTERIOR_MALEOLO)
    }

    @Test
    fun `adams usa a linha media entre quadris e ombros`() {
        val s = calcular(Vista.ADAMS, RegraLinhaPrumo.LINHA_MEDIA_COLUNA)
        assertThat(s.prumoX).isWithin(1e-9).of(500.0)
    }

    @Test
    fun `sem regra ou sem pontos o prumo vai para o centro`() {
        assertThat(calcular(Vista.OUTRA, RegraLinhaPrumo.NENHUMA).origemPrumo).isEqualTo(OrigemPrumo.CENTRO_DA_IMAGEM)
        val s = calcular(pts = emptyList())
        assertThat(s.prumoX).isEqualTo(500.0)
        assertThat(s.origemPrumo).isEqualTo(OrigemPrumo.CENTRO_DA_IMAGEM)
    }

    @Test
    fun `prumo ajustado pelo profissional prevalece`() {
        val s = calcular(ajustes = AjustesSimetrografo(prumoX = 0.42))
        assertThat(s.prumoX).isWithin(1e-9).of(420.0)
        assertThat(s.origemPrumo).isEqualTo(OrigemPrumo.MANUAL)
    }

    @Test
    fun `calibracao pela altura do aluno`() {
        val s = calcular()
        // topo = olhos 200 - (ombros 500 - 200) * 0,5 = 50 ; base = pontas 1900 ; corpo = 1850 px
        assertThat(s.topoCabecaY!!).isWithin(1e-9).of(50.0)
        assertThat(s.baseY!!).isWithin(1e-9).of(1900.0)
        assertThat(s.topoEstimado).isTrue()
        assertThat(s.escala!!.pixelsPorCm).isWithin(1e-9).of(10.0) // 1850 / 185
        assertThat(s.ladoQuadradoPx).isWithin(1e-9).of(50.0) // 5 cm
        assertThat(calcular(tamanho = TamanhoGrade.DEZ_CM).ladoQuadradoPx).isWithin(1e-9).of(100.0)
    }

    @Test
    fun `topo e base ajustados mudam a escala`() {
        val s = calcular(ajustes = AjustesSimetrografo(topoCabecaY = 0.0, baseY = 0.925))
        assertThat(s.escala!!.pixelsPorCm).isWithin(1e-9).of(10.0) // (1850 - 0) / 185
        assertThat(s.topoEstimado).isFalse()
        assertThat(s.baseEstimada).isFalse()
    }

    @Test
    fun `sem altura do aluno a grade usa tamanho fixo`() {
        val s = calcular(altura = null)
        assertThat(s.calibrado).isFalse()
        assertThat(s.ladoQuadradoPx).isWithin(1e-9).of(h / CalculoSimetrografo.DIVISOR_GRADE_SEM_ESCALA)
        assertThat(calcular(altura = null, tamanho = TamanhoGrade.DEZ_CM).ladoQuadradoPx)
            .isWithin(1e-9).of(2 * h / CalculoSimetrografo.DIVISOR_GRADE_SEM_ESCALA)
    }

    @Test
    fun `adams e outras vistas nao calibram`() {
        assertThat(calcular(Vista.ADAMS, RegraLinhaPrumo.LINHA_MEDIA_COLUNA).calibrado).isFalse()
        assertThat(calcular(Vista.OUTRA, RegraLinhaPrumo.NENHUMA).calibrado).isFalse()
    }

    @Test
    fun `calibracao implausivel e recusada`() {
        assertThat(CalculoSimetrografo.calibrar(100.0, 300.0, 170.0, 2000)).isNull() // corpo < 20% da imagem
        assertThat(CalculoSimetrografo.calibrar(900.0, 100.0, 170.0, 2000)).isNull() // base acima do topo
        assertThat(CalculoSimetrografo.calibrar(100.0, 1800.0, 0.0, 2000)).isNull()
        assertThat(CalculoSimetrografo.calibrar(null, 1800.0, 170.0, 2000)).isNull()
        assertThat(CalculoSimetrografo.calibrar(100.0, 1800.0, 170.0, 2000)!!.pixelsPorCm).isWithin(1e-9).of(10.0)
    }

    @Test
    fun `linhas horizontais nas vistas frontais`() {
        val s = calcular()
        assertThat(s.linhasHorizontais.map { it.referencia }).containsExactly(
            ReferenciaHorizontal.OMBROS, ReferenciaHorizontal.PELVE,
            ReferenciaHorizontal.JOELHOS, ReferenciaHorizontal.TORNOZELOS,
        ).inOrder()
        val ombros = s.linhasHorizontais.first()
        assertThat(ombros.y).isWithin(1e-9).of(500.0)
        assertThat(ombros.pontoD.x).isWithin(1e-9).of(420.0) // ombro direito do aluno à esquerda da imagem
        assertThat(calcular(Vista.LATERAL_D, RegraLinhaPrumo.ANTERIOR_MALEOLO_LATERAL).linhasHorizontais).isEmpty()
    }

    @Test
    fun `pelve usa EIAS marcadas pelo profissional quando existem`() {
        fun manual(t: TipoPonto, x: Double, y: Double) =
            PontoAnatomico(fotoId = 1, tipo = t, x = x, y = y, confianca = null, origem = OrigemPonto.MANUAL)
        val s = calcular(pts = pontos + manual(TipoPonto.EIAS_D, 0.44, 0.49) + manual(TipoPonto.EIAS_E, 0.56, 0.50))
        val pelve = s.linhasHorizontais.single { it.referencia == ReferenciaHorizontal.PELVE }
        assertThat(pelve.tipoD).isEqualTo(TipoPonto.EIAS_D)
        assertThat(pelve.y).isWithin(1e-9).of(990.0)
    }

    @Test
    fun `ponto ajustado pelo profissional prevalece sobre o da IA`() {
        val ajustado = pontos.first { it.tipo == TipoPonto.TORNOZELO_D }.copy(id = 99, x = 0.35, origem = OrigemPonto.AJUSTADO)
        val s = calcular(pts = pontos + ajustado)
        assertThat(s.prumoX).isWithin(1e-9).of(450.0) // (350 + 550) / 2
    }

    @Test
    fun `inclinacao corrigida - pessoa girada volta ao prumo`() {
        // Gira a pessoa inteira 5° em torno do centro, como se a câmera estivesse torta.
        val centro = Ponto(w / 2.0, h / 2.0)
        val girados = pontos.map {
            val g = Geometria.girar(Ponto(it.x * w, it.y * h), centro, 5.0)
            it.copy(x = g.x / w, y = g.y / h)
        }
        val semCorrecao = calcular(pts = girados)
        val comCorrecao = calcular(pts = girados, ajustes = AjustesSimetrografo(rotacaoGraus = 5.0))
        // Com a correção, as linhas horizontais voltam a ficar niveladas (D e E na mesma altura).
        val ombrosSem = semCorrecao.linhasHorizontais.first()
        val ombrosCom = comCorrecao.linhasHorizontais.first()
        assertThat(kotlin.math.abs(ombrosSem.pontoD.y - ombrosSem.pontoE.y)).isGreaterThan(5.0)
        assertThat(ombrosCom.pontoD.y).isWithin(1e-6).of(ombrosCom.pontoE.y)
        assertThat(comCorrecao.prumoX).isWithin(1e-6).of(500.0)
    }

    @Test
    fun `inclinacao e limitada a 15 graus`() {
        assertThat(calcular(ajustes = AjustesSimetrografo(rotacaoGraus = 40.0)).rotacaoGraus).isEqualTo(15.0)
        assertThat(calcular(ajustes = AjustesSimetrografo(rotacaoGraus = -40.0)).rotacaoGraus).isEqualTo(-15.0)
    }

    @Test
    fun `grade alinhada ao prumo e a base`() {
        val s = calcular()
        assertThat(s.origemGrade).isEqualTo(Ponto(500.0, 1900.0))
    }
}
