package br.com.alinealves.avaliacaopostural.domain.geometry

import br.com.alinealves.avaliacaopostural.domain.model.OrigemPonto
import br.com.alinealves.avaliacaopostural.domain.model.PontoAnatomico
import br.com.alinealves.avaliacaopostural.domain.model.RegraLinhaPrumo
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto
import br.com.alinealves.avaliacaopostural.domain.model.Vista
import kotlin.math.abs
import kotlin.math.sign

/**
 * Ajustes do simetrógrafo feitos pelo profissional numa foto (persistidos).
 * Posições em coordenadas NORMALIZADAS do sistema corrigido; null = usar o valor automático.
 */
data class AjustesSimetrografo(
    /** Correção de inclinação em graus (horário positivo). */
    val rotacaoGraus: Double = 0.0,
    val prumoX: Double? = null,
    val topoCabecaY: Double? = null,
    val baseY: Double? = null,
)

enum class TamanhoGrade(val cm: Int) { CINCO_CM(5), DEZ_CM(10) }

enum class OrigemPrumo { REGRA_DA_VISTA, MANUAL, CENTRO_DA_IMAGEM }

enum class ReferenciaHorizontal { OMBROS, PELVE, JOELHOS, TORNOZELOS }

/** Linha horizontal de referência passando por um par de pontos (lado D e lado E), no sistema corrigido. */
data class LinhaHorizontal(
    val referencia: ReferenciaHorizontal,
    val tipoD: TipoPonto,
    val tipoE: TipoPonto,
    val pontoD: Ponto,
    val pontoE: Ponto,
) {
    /** A linha horizontal é desenhada na altura média do par. */
    val y: Double get() = (pontoD.y + pontoE.y) / 2
}

/** Escala px/cm a partir da altura do aluno: `(y_base - y_topo) / altura_cm`. */
data class Escala(val pixelsPorCm: Double, val alturaCm: Double)

/**
 * Simetrógrafo calculado para uma foto. Tudo em PIXELS do sistema CORRIGIDO
 * (a imagem girada por -[rotacaoGraus] em torno de [centro]): nele a vertical real é o eixo y.
 * Para desenhar sobre a foto original: girar o desenho por +[rotacaoGraus] em torno de [centro].
 */
data class Simetrografo(
    val larguraPx: Int,
    val alturaPx: Int,
    val rotacaoGraus: Double,
    val prumoX: Double,
    val origemPrumo: OrigemPrumo,
    val topoCabecaY: Double?,
    val topoEstimado: Boolean,
    val baseY: Double?,
    val baseEstimada: Boolean,
    val escala: Escala?,
    val tamanhoGrade: TamanhoGrade,
    /** Lado do quadrado da grade em px. Calibrado: tamanhoGrade.cm × px/cm. */
    val ladoQuadradoPx: Double,
    val linhasHorizontais: List<LinhaHorizontal>,
) {
    val centro: Ponto get() = Ponto(larguraPx / 2.0, alturaPx / 2.0)
    val calibrado: Boolean get() = escala != null

    /** Origem da grade: uma linha vertical coincide com o prumo e uma horizontal com a base (chão). */
    val origemGrade: Ponto get() = Ponto(prumoX, baseY ?: alturaPx.toDouble())
}

/**
 * Cálculo do simetrógrafo digital (seção 5 do PROMPT). Funções puras, testadas.
 *
 * Valores marcados REVISAR são estimativas técnicas iniciais, a confirmar pelo profissional;
 * em todos os casos ele pode arrastar a linha correspondente.
 */
object CalculoSimetrografo {

    /** Maior correção de inclinação aceita (graus). Fotos mais tortas devem ser refeitas. */
    const val ROTACAO_MAXIMA = 15.0

    /**
     * REVISAR. Topo da cabeça (vértex) estimado acima dos olhos, como fração da distância olhos→ombros.
     * Antropometria aproximada: vértex–olhos ≈ 11–12 cm; olhos–centro articular do ombro ≈ 22–24 cm.
     */
    const val FATOR_TOPO_CABECA = 0.5

    /** REVISAR. Vista lateral: prumo deslocado para a frente do tornozelo, em fração do comprimento do pé. */
    const val FATOR_ANTERIOR_MALEOLO = 0.1

    /** Sem calibração: quadrado = altura da imagem / este divisor (5 cm) ou metade dele (10 cm). */
    const val DIVISOR_GRADE_SEM_ESCALA = 40.0

    /** Calibração exige o corpo ocupando pelo menos esta fração da altura da imagem. */
    const val FRACAO_MINIMA_CORPO = 0.2

    private val VISTAS_EM_PE = setOf(Vista.ANTERIOR, Vista.POSTERIOR, Vista.LATERAL_D, Vista.LATERAL_E)
    private val VISTAS_FRONTAIS = setOf(Vista.ANTERIOR, Vista.POSTERIOR)

    fun calcular(
        larguraPx: Int,
        alturaPx: Int,
        vista: Vista,
        regra: RegraLinhaPrumo,
        pontos: List<PontoAnatomico>,
        alturaAlunoCm: Double?,
        ajustes: AjustesSimetrografo,
        tamanhoGrade: TamanhoGrade,
    ): Simetrografo {
        val centro = Ponto(larguraPx / 2.0, alturaPx / 2.0)
        val rotacao = ajustes.rotacaoGraus.coerceIn(-ROTACAO_MAXIMA, ROTACAO_MAXIMA)
        // Pontos no sistema corrigido, em pixels. Prefere o ponto do profissional quando existir.
        val p: Map<TipoPonto, Ponto> = pontosPreferidos(pontos).mapValues { (_, pt) ->
            Geometria.paraCorrigido(Ponto(pt.x * larguraPx, pt.y * alturaPx), centro, rotacao)
        }

        val prumoAuto = prumoDaRegra(regra, vista, p)
        val (prumoX, origemPrumo) = when {
            ajustes.prumoX != null -> ajustes.prumoX * larguraPx to OrigemPrumo.MANUAL
            prumoAuto != null -> prumoAuto to OrigemPrumo.REGRA_DA_VISTA
            else -> centro.x to OrigemPrumo.CENTRO_DA_IMAGEM
        }

        val emPe = vista in VISTAS_EM_PE
        val topoAuto = if (emPe) estimarTopoCabeca(p) else null
        val baseAuto = estimarBase(p)
        val topo = ajustes.topoCabecaY?.times(alturaPx) ?: topoAuto
        val base = ajustes.baseY?.times(alturaPx) ?: baseAuto

        val escala = if (emPe) calibrar(topo, base, alturaAlunoCm, alturaPx) else null
        val lado = escala?.let { it.pixelsPorCm * tamanhoGrade.cm }
            ?: (alturaPx / DIVISOR_GRADE_SEM_ESCALA * tamanhoGrade.cm / TamanhoGrade.CINCO_CM.cm)

        return Simetrografo(
            larguraPx = larguraPx,
            alturaPx = alturaPx,
            rotacaoGraus = rotacao,
            prumoX = prumoX,
            origemPrumo = origemPrumo,
            topoCabecaY = topo,
            topoEstimado = ajustes.topoCabecaY == null,
            baseY = base,
            baseEstimada = ajustes.baseY == null,
            escala = escala,
            tamanhoGrade = tamanhoGrade,
            ladoQuadradoPx = lado,
            linhasHorizontais = if (vista in VISTAS_FRONTAIS) linhasHorizontais(vista, p) else emptyList(),
        )
    }

    /** `pixels_por_cm = (y_base - y_topo) / altura_cm`. null se faltar dado ou o resultado for implausível. */
    fun calibrar(topoY: Double?, baseY: Double?, alturaCm: Double?, alturaImagemPx: Int): Escala? {
        if (topoY == null || baseY == null || alturaCm == null || alturaCm <= 0) return null
        val corpoPx = baseY - topoY
        if (corpoPx < alturaImagemPx * FRACAO_MINIMA_CORPO) return null
        return Escala(corpoPx / alturaCm, alturaCm)
    }

    fun prumoDaRegra(regra: RegraLinhaPrumo, vista: Vista, p: Map<TipoPonto, Ponto>): Double? = when (regra) {
        // MediaPipe não detecta o maléolo medial: aproximado pelo ponto médio dos tornozelos.
        RegraLinhaPrumo.PONTO_MEDIO_MALEOLOS_MEDIAIS -> medioX(p, TipoPonto.TORNOZELO_D, TipoPonto.TORNOZELO_E)
        RegraLinhaPrumo.PONTO_MEDIO_CALCANHARES -> medioX(p, TipoPonto.CALCANHAR_D, TipoPonto.CALCANHAR_E)
        RegraLinhaPrumo.ANTERIOR_MALEOLO_LATERAL -> anteriorAoMaleolo(vista, p)
        RegraLinhaPrumo.LINHA_MEDIA_COLUNA -> {
            val quadris = medioX(p, TipoPonto.QUADRIL_D_CENTRO_ARTICULAR, TipoPonto.QUADRIL_E_CENTRO_ARTICULAR)
            val ombros = medioX(p, TipoPonto.OMBRO_D_CENTRO_ARTICULAR, TipoPonto.OMBRO_E_CENTRO_ARTICULAR)
            listOfNotNull(quadris, ombros).takeIf { it.isNotEmpty() }?.average()
        }
        RegraLinhaPrumo.NENHUMA -> null
    }

    private fun anteriorAoMaleolo(vista: Vista, p: Map<TipoPonto, Ponto>): Double? {
        val direito = vista != Vista.LATERAL_E
        val tornozelo = p[if (direito) TipoPonto.TORNOZELO_D else TipoPonto.TORNOZELO_E] ?: return null
        val calcanhar = p[if (direito) TipoPonto.CALCANHAR_D else TipoPonto.CALCANHAR_E]
        val ponta = p[if (direito) TipoPonto.PONTA_PE_D else TipoPonto.PONTA_PE_E]
        if (calcanhar == null || ponta == null) return tornozelo.x
        // "Anterior" = para o lado para onde os dedos apontam.
        val comprimentoPe = ponta.x - calcanhar.x
        return tornozelo.x + sign(comprimentoPe) * abs(comprimentoPe) * FATOR_ANTERIOR_MALEOLO
    }

    /** Topo da cabeça estimado: acima dos olhos (ou orelhas, nas laterais) proporcionalmente à distância até os ombros. */
    fun estimarTopoCabeca(p: Map<TipoPonto, Ponto>): Double? {
        val olhos = mediaY(p, TipoPonto.OLHO_D, TipoPonto.OLHO_E) ?: mediaY(p, TipoPonto.ORELHA_D, TipoPonto.ORELHA_E)
        val ombros = mediaY(p, TipoPonto.OMBRO_D_CENTRO_ARTICULAR, TipoPonto.OMBRO_E_CENTRO_ARTICULAR)
        if (olhos == null || ombros == null || ombros <= olhos) return null
        return olhos - (ombros - olhos) * FATOR_TOPO_CABECA
    }

    /** Base (chão) = ponto mais baixo entre calcanhares e pontas dos pés. */
    fun estimarBase(p: Map<TipoPonto, Ponto>): Double? =
        listOf(TipoPonto.CALCANHAR_D, TipoPonto.CALCANHAR_E, TipoPonto.PONTA_PE_D, TipoPonto.PONTA_PE_E)
            .mapNotNull { p[it]?.y }
            .maxOrNull()

    fun linhasHorizontais(vista: Vista, p: Map<TipoPonto, Ponto>): List<LinhaHorizontal> {
        // Pelve: usa as espinhas ilíacas marcadas pelo profissional quando houver; senão o centro articular do quadril.
        val pelve = if (vista == Vista.POSTERIOR) TipoPonto.EIPS_D to TipoPonto.EIPS_E else TipoPonto.EIAS_D to TipoPonto.EIAS_E
        val pares = listOf(
            ReferenciaHorizontal.OMBROS to (TipoPonto.OMBRO_D_CENTRO_ARTICULAR to TipoPonto.OMBRO_E_CENTRO_ARTICULAR),
            ReferenciaHorizontal.PELVE to (
                if (p[pelve.first] != null && p[pelve.second] != null) pelve
                else TipoPonto.QUADRIL_D_CENTRO_ARTICULAR to TipoPonto.QUADRIL_E_CENTRO_ARTICULAR
                ),
            ReferenciaHorizontal.JOELHOS to (TipoPonto.JOELHO_D to TipoPonto.JOELHO_E),
            ReferenciaHorizontal.TORNOZELOS to (TipoPonto.TORNOZELO_D to TipoPonto.TORNOZELO_E),
        )
        return pares.mapNotNull { (ref, par) ->
            val d = p[par.first] ?: return@mapNotNull null
            val e = p[par.second] ?: return@mapNotNull null
            LinhaHorizontal(ref, par.first, par.second, d, e)
        }
    }

    /** Um ponto por tipo, preferindo o do profissional (MANUAL/AJUSTADO) ao da IA. */
    fun pontosPreferidos(pontos: List<PontoAnatomico>): Map<TipoPonto, PontoAnatomico> =
        pontos.filter { !it.tipo.multiplo }
            .groupBy { it.tipo }
            .mapValues { (_, lista) -> lista.firstOrNull { it.origem != OrigemPonto.IA } ?: lista.first() }

    /** Valores para gravar em [AjustesSimetrografo] (normalizados). */
    fun normalizarX(xPx: Double, larguraPx: Int) = xPx / larguraPx
    fun normalizarY(yPx: Double, alturaPx: Int) = yPx / alturaPx

    private fun medioX(p: Map<TipoPonto, Ponto>, a: TipoPonto, b: TipoPonto): Double? {
        val pa = p[a] ?: return null
        val pb = p[b] ?: return null
        return (pa.x + pb.x) / 2
    }

    private fun mediaY(p: Map<TipoPonto, Ponto>, a: TipoPonto, b: TipoPonto): Double? =
        listOfNotNull(p[a]?.y, p[b]?.y).takeIf { it.isNotEmpty() }?.average()
}
