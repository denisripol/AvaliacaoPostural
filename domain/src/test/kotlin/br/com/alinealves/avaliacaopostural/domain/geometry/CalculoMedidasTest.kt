package br.com.alinealves.avaliacaopostural.domain.geometry

import br.com.alinealves.avaliacaopostural.domain.model.CodigoMedida
import br.com.alinealves.avaliacaopostural.domain.model.ComponenteMedida
import br.com.alinealves.avaliacaopostural.domain.model.Direcao
import br.com.alinealves.avaliacaopostural.domain.model.Medida
import br.com.alinealves.avaliacaopostural.domain.model.MotivoIndisponivel
import br.com.alinealves.avaliacaopostural.domain.model.OrigemMedida
import br.com.alinealves.avaliacaopostural.domain.model.OrigemPonto
import br.com.alinealves.avaliacaopostural.domain.model.PontoAnatomico
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto.CALCANHAR_D
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto.CALCANHAR_E
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto.JOELHO_D
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto.JOELHO_E
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto.OMBRO_D_CENTRO_ARTICULAR
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto.OMBRO_E_CENTRO_ARTICULAR
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto.PONTA_PE_D
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto.PONTA_PE_E
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto.QUADRIL_D_CENTRO_ARTICULAR
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto.QUADRIL_E_CENTRO_ARTICULAR
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto.TORNOZELO_D
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto.TORNOZELO_E
import br.com.alinealves.avaliacaopostural.domain.model.UnidadeMedida
import br.com.alinealves.avaliacaopostural.domain.model.Vista
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import kotlin.math.atan
import kotlin.math.round

class CalculoMedidasTest {

    private val w = 1000
    private val h = 2000

    /** Simetrógrafo com prumo em x=500 e 10 px/cm (sem escala se [pxPorCm] = null). */
    private fun sim(rotacao: Double = 0.0, prumoX: Double = 500.0, pxPorCm: Double? = 10.0) = Simetrografo(
        larguraPx = w,
        alturaPx = h,
        rotacaoGraus = rotacao,
        prumoX = prumoX,
        origemPrumo = OrigemPrumo.MANUAL,
        topoCabecaY = 100.0,
        topoEstimado = false,
        baseY = 1900.0,
        baseEstimada = false,
        escala = pxPorCm?.let { Escala(it, 180.0) },
        tamanhoGrade = TamanhoGrade.CINCO_CM,
        ladoQuadradoPx = 50.0,
        linhasHorizontais = emptyList(),
    )

    /** Ponto dado em PIXELS da imagem. */
    private fun p(
        tipo: TipoPonto,
        x: Double,
        y: Double,
        origem: OrigemPonto = OrigemPonto.MANUAL,
        confianca: Double? = null,
    ) = PontoAnatomico(fotoId = 1, tipo = tipo, x = x / w, y = y / h, confianca = confianca, origem = origem)

    private fun medir(vista: Vista, codigo: CodigoMedida, vararg pontos: PontoAnatomico, s: Simetrografo = sim()): List<Medida> =
        CalculoMedidas.calcular(vista, listOf(codigo), pontos.toList(), s)

    private fun graus(rad: Double) = round(Math.toDegrees(rad) * 10) / 10

    // ---------- primitivas ----------

    @Test
    fun `angulo com a horizontal`() {
        assertThat(CalculoMedidas.anguloComHorizontal(Ponto(0.0, 0.0), Ponto(10.0, 0.0))).isEqualTo(0.0)
        assertThat(CalculoMedidas.anguloComHorizontal(Ponto(0.0, 0.0), Ponto(10.0, 10.0))).isWithin(1e-9).of(45.0)
        assertThat(CalculoMedidas.anguloComHorizontal(Ponto(10.0, 10.0), Ponto(0.0, 0.0))).isWithin(1e-9).of(45.0)
        assertThat(CalculoMedidas.anguloComHorizontal(Ponto(0.0, 0.0), Ponto(0.0, 5.0))).isWithin(1e-9).of(90.0)
        assertThat(CalculoMedidas.anguloComHorizontal(Ponto(3.0, 3.0), Ponto(3.0, 3.0))).isNull()
    }

    @Test
    fun `angulo no vertice`() {
        assertThat(CalculoMedidas.anguloNoVertice(Ponto(0.0, -1.0), Ponto(0.0, 0.0), Ponto(1.0, 0.0))).isWithin(1e-9).of(90.0)
        assertThat(CalculoMedidas.anguloNoVertice(Ponto(0.0, -1.0), Ponto(0.0, 0.0), Ponto(0.0, 1.0))).isWithin(1e-9).of(180.0)
        assertThat(CalculoMedidas.anguloNoVertice(Ponto(0.0, 0.0), Ponto(0.0, 0.0), Ponto(0.0, 1.0))).isNull()
    }

    @Test
    fun `desvio horizontal ate a reta`() {
        assertThat(CalculoMedidas.desvioHorizontalDaReta(Ponto(0.0, 0.0), Ponto(0.0, 10.0), Ponto(3.0, 5.0))).isWithin(1e-9).of(3.0)
        // Reta inclinada x = y: na altura 4 a reta está em x = 4.
        assertThat(CalculoMedidas.desvioHorizontalDaReta(Ponto(0.0, 0.0), Ponto(10.0, 10.0), Ponto(1.0, 4.0))).isWithin(1e-9).of(-3.0)
        assertThat(CalculoMedidas.desvioHorizontalDaReta(Ponto(0.0, 0.0), Ponto(10.0, 0.0), Ponto(1.0, 4.0))).isNull()
    }

    @Test
    fun `angulo craniovertebral`() {
        val c7 = Ponto(0.0, 100.0)
        assertThat(CalculoMedidas.anguloCraniovertebral(c7, Ponto(0.0, 0.0), 1.0)).isWithin(1e-9).of(90.0)
        assertThat(CalculoMedidas.anguloCraniovertebral(c7, Ponto(100.0, 0.0), 1.0)).isWithin(1e-9).of(45.0)
        // Aluno olhando para a esquerda da imagem: mesma postura espelhada.
        assertThat(CalculoMedidas.anguloCraniovertebral(c7, Ponto(-100.0, 0.0), -1.0)).isWithin(1e-9).of(45.0)
        assertThat(CalculoMedidas.anguloCraniovertebral(c7, c7, 1.0)).isNull()
    }

    @Test
    fun `uma casa decimal`() {
        assertThat(CalculoMedidas.umaCasa(2.86)).isEqualTo(2.9)
        assertThat(CalculoMedidas.umaCasa(2.84)).isEqualTo(2.8)
    }

    // ---------- desníveis ----------

    @Test
    fun `desnivel de ombros com lado mais baixo e cm`() {
        val m = medir(
            Vista.ANTERIOR, CodigoMedida.DESNIVEL_OMBROS,
            p(OMBRO_D_CENTRO_ARTICULAR, 400.0, 500.0), p(OMBRO_E_CENTRO_ARTICULAR, 600.0, 510.0),
        ).single()
        assertThat(m.valor).isEqualTo(graus(atan(10.0 / 200.0)))
        assertThat(m.direcao).isEqualTo(Direcao.ESQUERDA) // y maior = mais baixo
        assertThat(m.valorCm).isEqualTo(1.0)
        assertThat(m.unidade).isEqualTo(UnidadeMedida.GRAUS)
        assertThat(m.origem).isEqualTo(OrigemMedida.PROFISSIONAL)
    }

    @Test
    fun `ombros nivelados nao tem lado`() {
        val m = medir(
            Vista.ANTERIOR, CodigoMedida.DESNIVEL_OMBROS,
            p(OMBRO_D_CENTRO_ARTICULAR, 400.0, 500.0), p(OMBRO_E_CENTRO_ARTICULAR, 600.0, 500.0),
        ).single()
        assertThat(m.valor).isEqualTo(0.0)
        assertThat(m.direcao).isNull()
    }

    @Test
    fun `correcao de inclinacao e aplicada antes de medir`() {
        val s = sim(rotacao = 5.0)
        // Ombros nivelados no sistema CORRIGIDO, levados para a imagem (que está girada 5°).
        val d = Geometria.doCorrigido(Ponto(400.0, 500.0), s.centro, 5.0)
        val e = Geometria.doCorrigido(Ponto(600.0, 500.0), s.centro, 5.0)
        val m = medir(
            Vista.ANTERIOR, CodigoMedida.DESNIVEL_OMBROS,
            p(OMBRO_D_CENTRO_ARTICULAR, d.x, d.y), p(OMBRO_E_CENTRO_ARTICULAR, e.x, e.y), s = s,
        ).single()
        assertThat(m.valor).isEqualTo(0.0)
        // Sem a correção, os mesmos pontos dariam 5°.
        val semCorrecao = medir(
            Vista.ANTERIOR, CodigoMedida.DESNIVEL_OMBROS,
            p(OMBRO_D_CENTRO_ARTICULAR, d.x, d.y), p(OMBRO_E_CENTRO_ARTICULAR, e.x, e.y),
        ).single()
        assertThat(semCorrecao.valor).isEqualTo(5.0)
    }

    @Test
    fun `sem calibracao o desnivel sai so em graus`() {
        val m = medir(
            Vista.ANTERIOR, CodigoMedida.DESNIVEL_OMBROS,
            p(OMBRO_D_CENTRO_ARTICULAR, 400.0, 500.0), p(OMBRO_E_CENTRO_ARTICULAR, 600.0, 510.0),
            s = sim(pxPorCm = null),
        ).single()
        assertThat(m.valor).isNotNull()
        assertThat(m.valorCm).isNull()
    }

    @Test
    fun `desnivel pelvico usa EIAS quando marcadas e quadril como aproximacao`() {
        val quadris = arrayOf(p(QUADRIL_D_CENTRO_ARTICULAR, 420.0, 1000.0, OrigemPonto.IA, 0.9), p(QUADRIL_E_CENTRO_ARTICULAR, 580.0, 1000.0, OrigemPonto.IA, 0.9))
        val aprox = medir(Vista.ANTERIOR, CodigoMedida.DESNIVEL_PELVICO, *quadris).single()
        assertThat(aprox.aproximada).isTrue()
        assertThat(aprox.origem).isEqualTo(OrigemMedida.IA)

        val comEias = medir(
            Vista.ANTERIOR, CodigoMedida.DESNIVEL_PELVICO, *quadris,
            p(TipoPonto.EIAS_D, 430.0, 960.0), p(TipoPonto.EIAS_E, 570.0, 950.0),
        ).single()
        assertThat(comEias.aproximada).isFalse()
        assertThat(comEias.pontos.map { it.tipo }).containsExactly(TipoPonto.EIAS_D, TipoPonto.EIAS_E)
        assertThat(comEias.direcao).isEqualTo(Direcao.DIREITA)
    }

    @Test
    fun `inclinacao da cabeca usa orelhas e na falta os olhos`() {
        val olhos = medir(
            Vista.ANTERIOR, CodigoMedida.INCLINACAO_CABECA,
            p(TipoPonto.OLHO_D, 470.0, 300.0), p(TipoPonto.OLHO_E, 530.0, 290.0),
        ).single()
        assertThat(olhos.pontos.map { it.tipo }).containsExactly(TipoPonto.OLHO_D, TipoPonto.OLHO_E)
        assertThat(olhos.direcao).isEqualTo(Direcao.DIREITA)

        val nada = medir(Vista.ANTERIOR, CodigoMedida.INCLINACAO_CABECA).single()
        assertThat(nada.motivo).isEqualTo(MotivoIndisponivel.PONTOS_FALTANDO)
        assertThat(nada.faltando).containsExactly(TipoPonto.ORELHA_D, TipoPonto.ORELHA_E)
    }

    @Test
    fun `gibosidade informa o lado mais alto`() {
        val m = medir(
            Vista.ADAMS, CodigoMedida.GIBOSIDADE,
            p(TipoPonto.TRONCO_ADAMS_D, 600.0, 500.0), p(TipoPonto.TRONCO_ADAMS_E, 400.0, 530.0),
            s = sim(pxPorCm = null),
        ).single()
        assertThat(m.direcao).isEqualTo(Direcao.DIREITA)
        assertThat(m.valor).isEqualTo(graus(atan(30.0 / 200.0)))
    }

    @Test
    fun `desnivel de escapulas`() {
        val m = medir(
            Vista.POSTERIOR, CodigoMedida.DESNIVEL_ESCAPULAS,
            p(TipoPonto.ESCAPULA_ANGULO_INFERIOR_D, 600.0, 820.0), p(TipoPonto.ESCAPULA_ANGULO_INFERIOR_E, 400.0, 800.0),
        ).single()
        assertThat(m.direcao).isEqualTo(Direcao.DIREITA)
        assertThat(m.valorCm).isEqualTo(2.0)
    }

    // ---------- joelhos e retropé ----------

    /** Vista anterior: lado direito do aluno à esquerda da imagem; linha média em x = 500. */
    private fun pernaAnterior(joelhoDx: Double, joelhoEx: Double) = arrayOf(
        p(QUADRIL_D_CENTRO_ARTICULAR, 400.0, 1000.0), p(JOELHO_D, joelhoDx, 1400.0), p(TORNOZELO_D, 400.0, 1800.0),
        p(QUADRIL_E_CENTRO_ARTICULAR, 600.0, 1000.0), p(JOELHO_E, joelhoEx, 1400.0), p(TORNOZELO_E, 600.0, 1800.0),
    )

    @Test
    fun `joelhos para dentro sao valgo nos dois lados`() {
        val (d, e) = medir(Vista.ANTERIOR, CodigoMedida.ALINHAMENTO_JOELHOS, *pernaAnterior(420.0, 580.0))
        assertThat(d.componente).isEqualTo(ComponenteMedida.DIREITO)
        assertThat(d.direcao).isEqualTo(Direcao.VALGO)
        assertThat(e.componente).isEqualTo(ComponenteMedida.ESQUERDO)
        assertThat(e.direcao).isEqualTo(Direcao.VALGO)
        // 180 − ângulo: duas metades de atan(20/400).
        assertThat(d.valor).isEqualTo(graus(2 * atan(20.0 / 400.0)))
        assertThat(e.valor).isEqualTo(d.valor)
    }

    @Test
    fun `joelhos para fora sao varo e perna reta e zero`() {
        val (d, e) = medir(Vista.ANTERIOR, CodigoMedida.ALINHAMENTO_JOELHOS, *pernaAnterior(380.0, 600.0))
        assertThat(d.direcao).isEqualTo(Direcao.VARO)
        assertThat(e.valor).isEqualTo(0.0)
        assertThat(e.direcao).isNull()
    }

    @Test
    fun `valgo e varo nao dependem da vista anterior ou posterior`() {
        // Mesma imagem lida como posterior: o joelho continua mais perto da linha média.
        val (d, _) = medir(Vista.POSTERIOR, CodigoMedida.ALINHAMENTO_JOELHOS, *pernaAnterior(420.0, 580.0))
        assertThat(d.direcao).isEqualTo(Direcao.VALGO)
    }

    @Test
    fun `retrope com calcanhar para fora e valgo`() {
        // Posterior: lado direito do aluno à direita da imagem.
        val (d, e) = medir(
            Vista.POSTERIOR, CodigoMedida.RETROPE,
            p(JOELHO_D, 600.0, 1400.0), p(TORNOZELO_D, 600.0, 1800.0), p(CALCANHAR_D, 620.0, 1850.0),
            p(JOELHO_E, 400.0, 1400.0), p(TORNOZELO_E, 400.0, 1800.0), p(CALCANHAR_E, 410.0, 1850.0),
        )
        assertThat(d.direcao).isEqualTo(Direcao.VALGO)
        assertThat(d.valor).isEqualTo(graus(atan(20.0 / 50.0)))
        assertThat(d.aproximada).isTrue()
        // Calcanhar esquerdo deslocado para a DIREITA da imagem = em direção à linha média = varo.
        assertThat(e.direcao).isEqualTo(Direcao.VARO)
    }

    // ---------- prumo e desvio lateral ----------

    @Test
    fun `desvio lateral do corpo em cm e lado do aluno`() {
        val pontos = arrayOf(
            p(OMBRO_D_CENTRO_ARTICULAR, 380.0, 500.0), p(OMBRO_E_CENTRO_ARTICULAR, 580.0, 500.0), // meio = 480
            p(QUADRIL_D_CENTRO_ARTICULAR, 430.0, 1000.0), p(QUADRIL_E_CENTRO_ARTICULAR, 590.0, 1000.0), // meio = 510
        )
        val (ombros, pelve) = medir(Vista.ANTERIOR, CodigoMedida.DESVIO_LATERAL_CORPO, *pontos)
        assertThat(ombros.componente).isEqualTo(ComponenteMedida.OMBROS)
        assertThat(ombros.valor).isEqualTo(2.0)
        assertThat(ombros.unidade).isEqualTo(UnidadeMedida.CM)
        assertThat(ombros.direcao).isEqualTo(Direcao.DIREITA) // de frente: esquerda da imagem = direita do aluno
        assertThat(pelve.valor).isEqualTo(1.0)
        assertThat(pelve.direcao).isEqualTo(Direcao.ESQUERDA)

        val (ombrosCostas, _) = medir(Vista.POSTERIOR, CodigoMedida.DESVIO_LATERAL_CORPO, *pontos)
        assertThat(ombrosCostas.direcao).isEqualTo(Direcao.ESQUERDA)
    }

    @Test
    fun `medida em cm sem calibracao fica indisponivel`() {
        val m = medir(
            Vista.ANTERIOR, CodigoMedida.DESVIO_LATERAL_CORPO,
            p(OMBRO_D_CENTRO_ARTICULAR, 380.0, 500.0), p(OMBRO_E_CENTRO_ARTICULAR, 580.0, 500.0),
            s = sim(pxPorCm = null),
        ).first()
        assertThat(m.valor).isNull()
        assertThat(m.motivo).isEqualTo(MotivoIndisponivel.SEM_CALIBRACAO)
    }

    /** Lateral direita com o aluno olhando para a direita da imagem (pé apontando para x crescente). */
    private val pesOlhandoDireita = arrayOf(p(CALCANHAR_D, 480.0, 1880.0), p(PONTA_PE_D, 700.0, 1890.0))

    @Test
    fun `alinhamento com o prumo nas laterais`() {
        val medidas = medir(
            Vista.LATERAL_D, CodigoMedida.ALINHAMENTO_PRUMO, *pesOlhandoDireita,
            p(TipoPonto.ORELHA_D, 530.0, 300.0),
            p(OMBRO_D_CENTRO_ARTICULAR, 505.0, 500.0),
            p(QUADRIL_D_CENTRO_ARTICULAR, 480.0, 1000.0),
            p(TORNOZELO_D, 500.0, 1800.0),
        )
        assertThat(medidas.map { it.componente }).containsExactly(
            ComponenteMedida.ORELHA, ComponenteMedida.OMBRO, ComponenteMedida.QUADRIL,
            ComponenteMedida.JOELHO, ComponenteMedida.TORNOZELO,
        ).inOrder()
        val porComp = medidas.associateBy { it.componente }
        assertThat(porComp.getValue(ComponenteMedida.ORELHA).valor).isEqualTo(3.0)
        assertThat(porComp.getValue(ComponenteMedida.ORELHA).direcao).isEqualTo(Direcao.ANTERIOR)
        assertThat(porComp.getValue(ComponenteMedida.QUADRIL).direcao).isEqualTo(Direcao.POSTERIOR)
        assertThat(porComp.getValue(ComponenteMedida.TORNOZELO).valor).isEqualTo(0.0)
        assertThat(porComp.getValue(ComponenteMedida.JOELHO).faltando).containsExactly(JOELHO_D)
    }

    @Test
    fun `lateral esquerda usa os pontos do lado esquerdo e o sentido dos pes`() {
        // Aluno olhando para a ESQUERDA da imagem: x menor = à frente.
        val m = medir(
            Vista.LATERAL_E, CodigoMedida.ALINHAMENTO_PRUMO,
            p(CALCANHAR_E, 520.0, 1880.0), p(PONTA_PE_E, 300.0, 1890.0),
            p(TipoPonto.ORELHA_E, 470.0, 300.0),
            p(TipoPonto.ORELHA_D, 900.0, 300.0), // lado oculto: ignorado
        ).first()
        assertThat(m.pontos.single().tipo).isEqualTo(TipoPonto.ORELHA_E)
        assertThat(m.direcao).isEqualTo(Direcao.ANTERIOR)
    }

    // ---------- laterais: cabeça, joelho, pelve ----------

    @Test
    fun `angulo craniovertebral na lateral`() {
        val m = medir(
            Vista.LATERAL_D, CodigoMedida.ANTERIORIZACAO_CABECA, *pesOlhandoDireita,
            p(TipoPonto.C7, 500.0, 600.0), p(TipoPonto.ORELHA_D, 550.0, 550.0),
        ).single()
        assertThat(m.valor).isEqualTo(45.0)
        assertThat(m.direcao).isNull()
    }

    @Test
    fun `joelho na lateral - hiperextensao e flexo`() {
        fun joelho(x: Double) = medir(
            Vista.LATERAL_D, CodigoMedida.ANGULO_JOELHO_LATERAL, *pesOlhandoDireita,
            p(QUADRIL_D_CENTRO_ARTICULAR, 500.0, 1000.0), p(JOELHO_D, x, 1400.0), p(TORNOZELO_D, 500.0, 1800.0),
        ).single()
        assertThat(joelho(480.0).direcao).isEqualTo(Direcao.HIPEREXTENSAO) // atrás da reta
        assertThat(joelho(520.0).direcao).isEqualTo(Direcao.FLEXO)
        assertThat(joelho(520.0).valor).isEqualTo(graus(2 * atan(20.0 / 400.0)))
        assertThat(joelho(500.0).valor).isEqualTo(0.0)
    }

    @Test
    fun `joelho na lateral sem saber o sentido do olhar nao tem direcao`() {
        val m = medir(
            Vista.LATERAL_D, CodigoMedida.ANGULO_JOELHO_LATERAL,
            p(QUADRIL_D_CENTRO_ARTICULAR, 500.0, 1000.0), p(JOELHO_D, 480.0, 1400.0), p(TORNOZELO_D, 500.0, 1800.0),
        ).single()
        assertThat(m.valor).isGreaterThan(0.0)
        assertThat(m.direcao).isNull()
    }

    @Test
    fun `pelve na lateral - EIAS mais baixa e anteversao`() {
        val ante = medir(
            Vista.LATERAL_D, CodigoMedida.INCLINACAO_PELVE_LATERAL,
            p(TipoPonto.EIAS_D, 560.0, 1010.0), p(TipoPonto.EIPS_D, 440.0, 990.0),
        ).single()
        assertThat(ante.direcao).isEqualTo(Direcao.ANTEVERSAO)
        assertThat(ante.valor).isEqualTo(graus(atan(20.0 / 120.0)))

        val retro = medir(
            Vista.LATERAL_D, CodigoMedida.INCLINACAO_PELVE_LATERAL,
            p(TipoPonto.EIAS_D, 560.0, 980.0), p(TipoPonto.EIPS_D, 440.0, 990.0),
        ).single()
        assertThat(retro.direcao).isEqualTo(Direcao.RETROVERSAO)
    }

    // ---------- confiança e origem ----------

    @Test
    fun `ponto da IA com baixa confianca bloqueia a medida ate ser confirmado`() {
        val bloqueada = medir(
            Vista.ANTERIOR, CodigoMedida.DESNIVEL_OMBROS,
            p(OMBRO_D_CENTRO_ARTICULAR, 400.0, 500.0, OrigemPonto.IA, 0.4),
            p(OMBRO_E_CENTRO_ARTICULAR, 600.0, 510.0, OrigemPonto.IA, 0.9),
        ).single()
        assertThat(bloqueada.bloqueada).isTrue()
        assertThat(bloqueada.pontosBaixaConfianca.single().tipo).isEqualTo(OMBRO_D_CENTRO_ARTICULAR)

        val confirmada = medir(
            Vista.ANTERIOR, CodigoMedida.DESNIVEL_OMBROS,
            p(OMBRO_D_CENTRO_ARTICULAR, 400.0, 500.0, OrigemPonto.AJUSTADO, 0.4),
            p(OMBRO_E_CENTRO_ARTICULAR, 600.0, 510.0, OrigemPonto.IA, 0.9),
        ).single()
        assertThat(confirmada.bloqueada).isFalse()
        assertThat(confirmada.origem).isEqualTo(OrigemMedida.MISTA)
    }

    @Test
    fun `ponto do profissional tem prioridade sobre o da IA`() {
        val m = medir(
            Vista.ANTERIOR, CodigoMedida.DESNIVEL_OMBROS,
            p(OMBRO_D_CENTRO_ARTICULAR, 400.0, 560.0, OrigemPonto.IA, 0.9),
            p(OMBRO_D_CENTRO_ARTICULAR, 400.0, 500.0, OrigemPonto.MANUAL),
            p(OMBRO_E_CENTRO_ARTICULAR, 600.0, 500.0, OrigemPonto.MANUAL),
        ).single()
        assertThat(m.valor).isEqualTo(0.0)
    }

    @Test
    fun `todas as medidas do MVP sao calculadas e na ordem pedida`() {
        val codigos = CodigoMedida.entries
        val medidas = CalculoMedidas.calcular(Vista.ANTERIOR, codigos + codigos, emptyList(), sim())
        assertThat(medidas.map { it.codigo }.distinct()).containsExactlyElementsIn(codigos).inOrder()
        assertThat(medidas.all { it.valor == null && it.motivo == MotivoIndisponivel.PONTOS_FALTANDO }).isTrue()
    }

    @Test
    fun `pontos coincidentes nao geram angulo`() {
        val m = medir(
            Vista.ANTERIOR, CodigoMedida.DESNIVEL_OMBROS,
            p(OMBRO_D_CENTRO_ARTICULAR, 500.0, 500.0), p(OMBRO_E_CENTRO_ARTICULAR, 500.0, 500.0),
        ).single()
        assertThat(m.motivo).isEqualTo(MotivoIndisponivel.PONTOS_COINCIDENTES)
    }
}
