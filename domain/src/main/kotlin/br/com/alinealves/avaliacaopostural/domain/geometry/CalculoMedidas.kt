package br.com.alinealves.avaliacaopostural.domain.geometry

import br.com.alinealves.avaliacaopostural.domain.model.CodigoMedida
import br.com.alinealves.avaliacaopostural.domain.model.ComponenteMedida
import br.com.alinealves.avaliacaopostural.domain.model.Direcao
import br.com.alinealves.avaliacaopostural.domain.model.Medida
import br.com.alinealves.avaliacaopostural.domain.model.MotivoIndisponivel
import br.com.alinealves.avaliacaopostural.domain.model.PontoAnatomico
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto
import br.com.alinealves.avaliacaopostural.domain.model.UnidadeMedida
import br.com.alinealves.avaliacaopostural.domain.model.Vista
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.round
import kotlin.math.sign

/**
 * Medidas da seção 7 do PROMPT. Funções puras, testadas.
 *
 * Tudo é calculado em PIXELS do sistema CORRIGIDO do simetrógrafo (vertical real = eixo y; y para
 * baixo), com os pontos efetivos (profissional > IA). Distâncias em cm só com a foto calibrada.
 * Lados D/E são sempre do aluno.
 */
object CalculoMedidas {

    /** Abaixo disso (px) dois valores são considerados iguais (sem lado/sentido). */
    private const val EPS = 1e-6

    fun calcular(
        vista: Vista,
        codigos: List<CodigoMedida>,
        pontos: List<PontoAnatomico>,
        simetrografo: Simetrografo,
    ): List<Medida> {
        val c = Contexto(vista, pontos, simetrografo)
        return codigos.distinct().flatMap { c.medir(it) }
    }

    // ---------- primitivas geométricas (públicas para teste) ----------

    /** Ângulo (0–90°) da reta a–b com a horizontal, sem sinal. null se os pontos coincidem. */
    fun anguloComHorizontal(a: Ponto, b: Ponto): Double? {
        val dx = abs(b.x - a.x)
        val dy = abs(b.y - a.y)
        if (dx < EPS && dy < EPS) return null
        return Math.toDegrees(atan2(dy, dx))
    }

    /** Ângulo interno (0–180°) no [vertice] formado por a–vértice–c. null se algum segmento tem comprimento zero. */
    fun anguloNoVertice(a: Ponto, vertice: Ponto, c: Ponto): Double? {
        val u = a - vertice
        val v = c - vertice
        val nu = hypot(u.x, u.y)
        val nv = hypot(v.x, v.y)
        if (nu < EPS || nv < EPS) return null
        val cos = ((u.x * v.x + u.y * v.y) / (nu * nv)).coerceIn(-1.0, 1.0)
        return Math.toDegrees(acos(cos))
    }

    /**
     * Distância horizontal assinada de [p] até a reta que passa por a e b, medida na altura de [p]
     * (p.x − x da reta). Positivo = p à direita da reta na imagem. null se a reta é horizontal.
     */
    fun desvioHorizontalDaReta(a: Ponto, b: Ponto, p: Ponto): Double? {
        val dy = b.y - a.y
        if (abs(dy) < EPS) return null
        val xReta = a.x + (p.y - a.y) / dy * (b.x - a.x)
        return p.x - xReta
    }

    /**
     * Ângulo craniovertebral: entre a horizontal que passa por C7 e a reta C7→orelha (trágus),
     * medido para a frente do aluno. ~90° = orelha sobre C7; quanto menor, mais anteriorizada a cabeça.
     * @param frente sentido do olhar do aluno no eixo x da imagem (+1 ou −1).
     */
    fun anguloCraniovertebral(c7: Ponto, orelha: Ponto, frente: Double): Double? {
        val paraFrente = (orelha.x - c7.x) * frente
        val paraCima = c7.y - orelha.y
        if (abs(paraFrente) < EPS && abs(paraCima) < EPS) return null
        return Math.toDegrees(atan2(paraCima, paraFrente))
    }

    fun umaCasa(v: Double): Double = round(v * 10) / 10

    // ---------- cálculo por medida ----------

    private class Valor(val valor: Double, val direcao: Direcao?, val valorCm: Double? = null)

    private class Contexto(val vista: Vista, pontos: List<PontoAnatomico>, val sim: Simetrografo) {
        val originais: Map<TipoPonto, PontoAnatomico> = CalculoSimetrografo.pontosPreferidos(pontos)

        fun tem(t: TipoPonto) = originais.containsKey(t)

        fun px(t: TipoPonto): Ponto {
            val p = originais.getValue(t)
            return Geometria.paraCorrigido(Ponto(p.x * sim.larguraPx, p.y * sim.alturaPx), sim.centro, sim.rotacaoGraus)
        }

        fun cm(px: Double): Double? = sim.escala?.let { px / it.pixelsPorCm }

        /** Lado visível nas laterais. */
        val direito: Boolean get() = vista != Vista.LATERAL_E

        fun doLado(d: TipoPonto, e: TipoPonto) = if (direito) d else e

        /** Sentido para onde o aluno olha (eixo x da imagem): pelos pés, senão nariz × orelha. */
        val frente: Double? by lazy {
            val calcanhar = doLado(TipoPonto.CALCANHAR_D, TipoPonto.CALCANHAR_E)
            val ponta = doLado(TipoPonto.PONTA_PE_D, TipoPonto.PONTA_PE_E)
            val orelha = doLado(TipoPonto.ORELHA_D, TipoPonto.ORELHA_E)
            val dx = when {
                tem(calcanhar) && tem(ponta) -> px(ponta).x - px(calcanhar).x
                tem(TipoPonto.NARIZ) && tem(orelha) -> px(TipoPonto.NARIZ).x - px(orelha).x
                else -> 0.0
            }
            if (abs(dx) < EPS) null else sign(dx)
        }

        fun medir(codigo: CodigoMedida): List<Medida> = when (codigo) {
            CodigoMedida.INCLINACAO_CABECA -> listOf(
                if (tem(TipoPonto.ORELHA_D) && tem(TipoPonto.ORELHA_E)) desnivel(codigo, TipoPonto.ORELHA_D, TipoPonto.ORELHA_E)
                else if (tem(TipoPonto.OLHO_D) && tem(TipoPonto.OLHO_E)) desnivel(codigo, TipoPonto.OLHO_D, TipoPonto.OLHO_E)
                else desnivel(codigo, TipoPonto.ORELHA_D, TipoPonto.ORELHA_E)
            )
            CodigoMedida.DESNIVEL_OMBROS ->
                listOf(desnivel(codigo, TipoPonto.OMBRO_D_CENTRO_ARTICULAR, TipoPonto.OMBRO_E_CENTRO_ARTICULAR))
            CodigoMedida.DESNIVEL_PELVICO -> {
                val (d, e) = if (vista == Vista.POSTERIOR) TipoPonto.EIPS_D to TipoPonto.EIPS_E else TipoPonto.EIAS_D to TipoPonto.EIAS_E
                listOf(
                    if (tem(d) && tem(e)) desnivel(codigo, d, e)
                    else desnivel(codigo, TipoPonto.QUADRIL_D_CENTRO_ARTICULAR, TipoPonto.QUADRIL_E_CENTRO_ARTICULAR, aproximada = true)
                )
            }
            CodigoMedida.DESNIVEL_ESCAPULAS ->
                listOf(desnivel(codigo, TipoPonto.ESCAPULA_ANGULO_INFERIOR_D, TipoPonto.ESCAPULA_ANGULO_INFERIOR_E))
            CodigoMedida.GIBOSIDADE ->
                listOf(desnivel(codigo, TipoPonto.TRONCO_ADAMS_D, TipoPonto.TRONCO_ADAMS_E, ladoMaisAlto = true))
            CodigoMedida.ALINHAMENTO_JOELHOS -> listOf(joelhoFrontal(true), joelhoFrontal(false))
            CodigoMedida.DESVIO_LATERAL_CORPO -> listOf(
                desvioLateral(ComponenteMedida.OMBROS, TipoPonto.OMBRO_D_CENTRO_ARTICULAR, TipoPonto.OMBRO_E_CENTRO_ARTICULAR),
                desvioLateral(ComponenteMedida.PELVE, TipoPonto.QUADRIL_D_CENTRO_ARTICULAR, TipoPonto.QUADRIL_E_CENTRO_ARTICULAR),
            )
            CodigoMedida.RETROPE -> listOf(retrope(true), retrope(false))
            CodigoMedida.ALINHAMENTO_PRUMO -> listOf(
                ComponenteMedida.ORELHA to doLado(TipoPonto.ORELHA_D, TipoPonto.ORELHA_E),
                ComponenteMedida.OMBRO to doLado(TipoPonto.OMBRO_D_CENTRO_ARTICULAR, TipoPonto.OMBRO_E_CENTRO_ARTICULAR),
                ComponenteMedida.QUADRIL to doLado(TipoPonto.QUADRIL_D_CENTRO_ARTICULAR, TipoPonto.QUADRIL_E_CENTRO_ARTICULAR),
                ComponenteMedida.JOELHO to doLado(TipoPonto.JOELHO_D, TipoPonto.JOELHO_E),
                ComponenteMedida.TORNOZELO to doLado(TipoPonto.TORNOZELO_D, TipoPonto.TORNOZELO_E),
            ).map { (comp, tipo) -> distanciaAoPrumo(comp, tipo) }
            CodigoMedida.ANTERIORIZACAO_CABECA -> listOf(craniovertebral())
            CodigoMedida.ANGULO_JOELHO_LATERAL -> listOf(joelhoLateral())
            CodigoMedida.INCLINACAO_PELVE_LATERAL -> listOf(pelveLateral())
        }

        /** Executa [calc] se todos os pontos existem (e a escala, se exigida); senão, medida indisponível. */
        fun calcular(
            codigo: CodigoMedida,
            componente: ComponenteMedida,
            unidade: UnidadeMedida,
            tipos: List<TipoPonto>,
            aproximada: Boolean = false,
            exigeEscala: Boolean = false,
            calc: (List<Ponto>) -> Valor?,
        ): Medida {
            val faltando = tipos.filterNot(::tem)
            fun indisponivel(m: MotivoIndisponivel) =
                Medida(codigo, componente, unidade, valor = null, aproximada = aproximada, motivo = m, faltando = faltando)
            if (faltando.isNotEmpty()) return indisponivel(MotivoIndisponivel.PONTOS_FALTANDO)
            if (exigeEscala && sim.escala == null) return indisponivel(MotivoIndisponivel.SEM_CALIBRACAO)
            val v = calc(tipos.map(::px)) ?: return indisponivel(MotivoIndisponivel.PONTOS_COINCIDENTES)
            return Medida(
                codigo = codigo,
                componente = componente,
                unidade = unidade,
                valor = umaCasa(v.valor),
                direcao = v.direcao,
                valorCm = v.valorCm?.let(::umaCasa),
                pontos = tipos.map(originais::getValue),
                aproximada = aproximada,
            )
        }

        /** Inclinação da reta D–E com a horizontal + lado mais baixo (ou mais alto) + diferença em cm. */
        fun desnivel(codigo: CodigoMedida, d: TipoPonto, e: TipoPonto, aproximada: Boolean = false, ladoMaisAlto: Boolean = false) =
            calcular(codigo, ComponenteMedida.UNICO, UnidadeMedida.GRAUS, listOf(d, e), aproximada) { (pd, pe) ->
                val angulo = anguloComHorizontal(pd, pe) ?: return@calcular null
                val dy = pd.y - pe.y // > 0: D mais baixo (y para baixo)
                val direcao = when {
                    abs(dy) < EPS -> null
                    (dy > 0) != ladoMaisAlto -> Direcao.DIREITA
                    else -> Direcao.ESQUERDA
                }
                Valor(angulo, direcao, cm(abs(dy)))
            }

        /** Linha média do corpo: entre os dois pontos do par; sem o par, a linha de prumo. */
        fun linhaMedia(d: TipoPonto, e: TipoPonto): Double =
            if (tem(d) && tem(e)) (px(d).x + px(e).x) / 2 else sim.prumoX

        /**
         * Valgo/varo no plano frontal. Desvio = 180° − ângulo quadril–joelho–tornozelo.
         * Joelho deslocado para DENTRO da reta quadril–tornozelo (em direção à linha média) = valgo.
         */
        fun joelhoFrontal(direito: Boolean): Medida {
            val tipos = if (direito) {
                listOf(TipoPonto.QUADRIL_D_CENTRO_ARTICULAR, TipoPonto.JOELHO_D, TipoPonto.TORNOZELO_D)
            } else {
                listOf(TipoPonto.QUADRIL_E_CENTRO_ARTICULAR, TipoPonto.JOELHO_E, TipoPonto.TORNOZELO_E)
            }
            val comp = if (direito) ComponenteMedida.DIREITO else ComponenteMedida.ESQUERDO
            return calcular(CodigoMedida.ALINHAMENTO_JOELHOS, comp, UnidadeMedida.GRAUS, tipos) { (q, j, t) ->
                val angulo = anguloNoVertice(q, j, t) ?: return@calcular null
                val desvio = desvioHorizontalDaReta(q, t, j) ?: return@calcular null
                val meio = linhaMedia(TipoPonto.QUADRIL_D_CENTRO_ARTICULAR, TipoPonto.QUADRIL_E_CENTRO_ARTICULAR)
                val medial = sign(meio - (j.x - desvio))
                val direcao = when {
                    abs(desvio) < EPS || medial == 0.0 -> null
                    sign(desvio) == medial -> Direcao.VALGO
                    else -> Direcao.VARO
                }
                Valor(180.0 - angulo, direcao)
            }
        }

        /**
         * Retropé (vista posterior): desvio = 180° − ângulo joelho–tornozelo–calcanhar.
         * Calcanhar deslocado para FORA do prolongamento da perna (longe da linha média) = valgo.
         * Aproximação: o MediaPipe não marca a bissetriz do calcâneo, só o calcanhar.
         */
        fun retrope(direito: Boolean): Medida {
            val tipos = if (direito) {
                listOf(TipoPonto.JOELHO_D, TipoPonto.TORNOZELO_D, TipoPonto.CALCANHAR_D)
            } else {
                listOf(TipoPonto.JOELHO_E, TipoPonto.TORNOZELO_E, TipoPonto.CALCANHAR_E)
            }
            val comp = if (direito) ComponenteMedida.DIREITO else ComponenteMedida.ESQUERDO
            return calcular(CodigoMedida.RETROPE, comp, UnidadeMedida.GRAUS, tipos, aproximada = true) { (j, t, c) ->
                val angulo = anguloNoVertice(j, t, c) ?: return@calcular null
                val desvio = desvioHorizontalDaReta(j, t, c) ?: return@calcular null
                val meio = linhaMedia(TipoPonto.TORNOZELO_D, TipoPonto.TORNOZELO_E)
                val lateral = sign((c.x - desvio) - meio)
                val direcao = when {
                    abs(desvio) < EPS || lateral == 0.0 -> null
                    sign(desvio) == lateral -> Direcao.VALGO
                    else -> Direcao.VARO
                }
                Valor(180.0 - angulo, direcao)
            }
        }

        /** Distância horizontal (cm) do ponto médio do par até a linha de prumo, e para qual lado do aluno. */
        fun desvioLateral(comp: ComponenteMedida, d: TipoPonto, e: TipoPonto) =
            calcular(CodigoMedida.DESVIO_LATERAL_CORPO, comp, UnidadeMedida.CM, listOf(d, e), exigeEscala = true) { (pd, pe) ->
                val dx = (pd.x + pe.x) / 2 - sim.prumoX
                Valor(cm(abs(dx))!!, ladoDoAluno(dx))
            }

        /** Na imagem, o lado direito do aluno fica à ESQUERDA na vista anterior e à DIREITA de costas. */
        fun ladoDoAluno(dx: Double): Direcao? = when {
            abs(dx) < EPS -> null
            vista == Vista.ANTERIOR -> if (dx < 0) Direcao.DIREITA else Direcao.ESQUERDA
            vista == Vista.POSTERIOR || vista == Vista.ADAMS -> if (dx > 0) Direcao.DIREITA else Direcao.ESQUERDA
            else -> null
        }

        /** Vistas laterais: distância horizontal (cm) do ponto até o prumo; à frente = ANTERIOR. */
        fun distanciaAoPrumo(comp: ComponenteMedida, tipo: TipoPonto) =
            calcular(CodigoMedida.ALINHAMENTO_PRUMO, comp, UnidadeMedida.CM, listOf(tipo), exigeEscala = true) { (p) ->
                val dx = p.x - sim.prumoX
                val f = frente
                val direcao = when {
                    abs(dx) < EPS || f == null -> null
                    dx * f > 0 -> Direcao.ANTERIOR
                    else -> Direcao.POSTERIOR
                }
                Valor(cm(abs(dx))!!, direcao)
            }

        fun craniovertebral() = calcular(
            CodigoMedida.ANTERIORIZACAO_CABECA,
            ComponenteMedida.UNICO,
            UnidadeMedida.GRAUS,
            listOf(TipoPonto.C7, doLado(TipoPonto.ORELHA_D, TipoPonto.ORELHA_E)),
        ) { (c7, orelha) ->
            // Sem os pés/nariz para saber o sentido do olhar, assume a orelha à frente de C7 (o habitual).
            val f = frente ?: sign(orelha.x - c7.x).takeIf { it != 0.0 } ?: 1.0
            anguloCraniovertebral(c7, orelha, f)?.let { Valor(it, null) }
        }

        /** Plano sagital: desvio = 180° − ângulo quadril–joelho–tornozelo; joelho atrás da reta = hiperextensão. */
        fun joelhoLateral() = calcular(
            CodigoMedida.ANGULO_JOELHO_LATERAL,
            ComponenteMedida.UNICO,
            UnidadeMedida.GRAUS,
            listOf(
                doLado(TipoPonto.QUADRIL_D_CENTRO_ARTICULAR, TipoPonto.QUADRIL_E_CENTRO_ARTICULAR),
                doLado(TipoPonto.JOELHO_D, TipoPonto.JOELHO_E),
                doLado(TipoPonto.TORNOZELO_D, TipoPonto.TORNOZELO_E),
            ),
        ) { (q, j, t) ->
            val angulo = anguloNoVertice(q, j, t) ?: return@calcular null
            val desvio = desvioHorizontalDaReta(q, t, j) ?: return@calcular null
            val f = frente
            val direcao = when {
                abs(desvio) < EPS || f == null -> null
                desvio * f > 0 -> Direcao.FLEXO
                else -> Direcao.HIPEREXTENSAO
            }
            Valor(180.0 - angulo, direcao)
        }

        /** Inclinação da reta EIAS–EIPS com a horizontal; EIAS mais baixa = anteversão. */
        fun pelveLateral() = calcular(
            CodigoMedida.INCLINACAO_PELVE_LATERAL,
            ComponenteMedida.UNICO,
            UnidadeMedida.GRAUS,
            listOf(doLado(TipoPonto.EIAS_D, TipoPonto.EIAS_E), doLado(TipoPonto.EIPS_D, TipoPonto.EIPS_E)),
        ) { (eias, eips) ->
            val angulo = anguloComHorizontal(eias, eips) ?: return@calcular null
            val dy = eias.y - eips.y
            val direcao = when {
                abs(dy) < EPS -> null
                dy > 0 -> Direcao.ANTEVERSAO
                else -> Direcao.RETROVERSAO
            }
            Valor(angulo, direcao)
        }
    }
}
