package br.com.alinealves.avaliacaopostural.domain.model

import br.com.alinealves.avaliacaopostural.domain.pose.ControleQualidade

enum class UnidadeMedida { GRAUS, CM }

/**
 * Parte de uma medida que tem mais de um valor (ex.: joelho direito e esquerdo; distância de cada
 * ponto até o prumo). Medidas de um valor só usam [UNICO].
 */
enum class ComponenteMedida {
    UNICO,
    DIREITO,
    ESQUERDO,
    /** Ponto médio dos ombros. */
    OMBROS,
    /** Ponto médio dos quadris. */
    PELVE,
    ORELHA,
    OMBRO,
    QUADRIL,
    JOELHO,
    TORNOZELO,
}

/**
 * Sentido do desvio. O significado depende da medida:
 * - desníveis (cabeça, ombros, pelve, escápulas): lado do ALUNO que está mais BAIXO;
 * - gibosidade (Adams): lado do aluno que está mais ALTO;
 * - desvio lateral do corpo: para qual lado do aluno o tronco está deslocado;
 * - alinhamento com o prumo: ponto à frente (ANTERIOR) ou atrás (POSTERIOR) da linha;
 * - joelhos (frontal) e retropé: VALGO/VARO; joelho na lateral: FLEXO/HIPEREXTENSAO;
 * - pelve na lateral: ANTEVERSAO (EIAS mais baixa que a EIPS) / RETROVERSAO.
 */
enum class Direcao { DIREITA, ESQUERDA, ANTERIOR, POSTERIOR, VALGO, VARO, FLEXO, HIPEREXTENSAO, ANTEVERSAO, RETROVERSAO }

enum class MotivoIndisponivel {
    /** Algum ponto exigido não foi detectado nem marcado. */
    PONTOS_FALTANDO,
    /** Medida em cm sem escala (altura do aluno ou topo/base do simetrógrafo indisponíveis). */
    SEM_CALIBRACAO,
    /** Pontos sobrepostos ou alinhados de forma que o ângulo não existe. */
    PONTOS_COINCIDENTES,
}

/** De onde vieram os pontos da medida (vai para o relatório: "aproximado por IA" vs "marcado pelo profissional"). */
enum class OrigemMedida { IA, PROFISSIONAL, MISTA }

/**
 * Resultado de uma medida da seção 7 numa foto. Sempre calculada sobre a foto ORIGINAL
 * (pontos efetivos, sistema corrigido do simetrógrafo), nunca sobre segmentos recortados.
 */
data class Medida(
    val codigo: CodigoMedida,
    val componente: ComponenteMedida = ComponenteMedida.UNICO,
    val unidade: UnidadeMedida,
    /**
     * Valor com 1 casa decimal; null = indisponível (ver [motivo]).
     * É a MAGNITUDE do desvio (≥ 0, sentido em [direcao]), exceto em ANTERIORIZACAO_CABECA,
     * que guarda o próprio ângulo craniovertebral (quanto MENOR, mais anteriorizada a cabeça).
     */
    val valor: Double?,
    val direcao: Direcao? = null,
    /** Diferença de altura em cm entre os pontos D e E (desníveis), quando a foto está calibrada. */
    val valorCm: Double? = null,
    /** Pontos usados no cálculo. */
    val pontos: List<PontoAnatomico> = emptyList(),
    /** Ponto anatômico de referência substituído por aproximação da IA (ex.: centro articular do quadril no lugar da EIAS). */
    val aproximada: Boolean = false,
    val motivo: MotivoIndisponivel? = null,
    val faltando: List<TipoPonto> = emptyList(),
) {
    val disponivel: Boolean get() = valor != null

    val origem: OrigemMedida
        get() = when {
            pontos.all { it.origem == OrigemPonto.IA } -> OrigemMedida.IA
            pontos.none { it.origem == OrigemPonto.IA } -> OrigemMedida.PROFISSIONAL
            else -> OrigemMedida.MISTA
        }

    /** Pontos da IA com confiança < 0,6 que o profissional ainda não confirmou. */
    val pontosBaixaConfianca: List<PontoAnatomico> get() = pontos.filter(ControleQualidade::pontoBaixaConfianca)

    /** Seção 8: achado que depende de ponto pouco confiável fica bloqueado até o profissional confirmar o ponto. */
    val bloqueada: Boolean get() = pontosBaixaConfianca.isNotEmpty()
}
