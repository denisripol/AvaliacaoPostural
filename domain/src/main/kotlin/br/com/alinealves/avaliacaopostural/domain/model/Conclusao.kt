package br.com.alinealves.avaliacaopostural.domain.model

import br.com.alinealves.avaliacaopostural.domain.rules.Classificacao

/** Seção 9: SUGERIDO (pela regra, sem decisão) | ACEITO | EDITADO | REMOVIDO. */
enum class StatusAchado { SUGERIDO, ACEITO, EDITADO, REMOVIDO }

/** De onde vem o item da conclusão. */
enum class TipoAchado {
    /** Achado de uma regra sobre uma medida. */
    REGRA,
    /** Padrão combinando achados (ex.: síndrome cruzada). */
    PADRAO,
    /** Texto livre escrito pelo profissional. */
    OBSERVACAO,
}

/**
 * Decisão do profissional sobre um item da conclusão (tabela `achado`).
 *
 * Os achados são recalculados a cada mudança de ponto; a decisão se liga a eles pela [chave].
 * [textoSugerido] guarda a sugestão que o profissional viu ao decidir: se ela mudar depois
 * (ex.: ponto movido mudou a classificação), a decisão deixa de valer e o item volta a ser pendente.
 *
 * [regraId], [slot] e [classificacao] são preenchidos na aprovação (registro do que foi aprovado).
 */
data class DecisaoAchado(
    val id: Long = 0,
    val avaliacaoId: Long,
    val chave: String,
    val tipo: TipoAchado,
    val status: StatusAchado,
    /** Texto editado (EDITADO) ou da observação (OBSERVACAO). */
    val texto: String? = null,
    val textoSugerido: String? = null,
    val ordem: Int = 0,
    val regraId: String? = null,
    val slot: Int? = null,
    val classificacao: Classificacao? = null,
)

/** Medida como estava no momento da aprovação (para o laudo e o histórico, Etapa 8). */
data class MedidaRegistrada(
    val id: Long = 0,
    val avaliacaoId: Long,
    val slot: Int,
    val vista: Vista,
    val codigo: CodigoMedida,
    val componente: ComponenteMedida,
    val unidade: UnidadeMedida,
    val valor: Double?,
    val direcao: Direcao?,
    val valorCm: Double?,
    val classificacao: Classificacao?,
    val regraId: String?,
    val origem: OrigemMedida?,
    val aproximada: Boolean,
    val motivo: MotivoIndisponivel?,
)

/** Tudo o que é gravado de uma vez ao aprovar. */
data class Aprovacao(
    /** Já com status APROVADA, profissional, conclusão, versões e data. */
    val avaliacao: Avaliacao,
    val decisoes: List<DecisaoAchado>,
    val medidas: List<MedidaRegistrada>,
)
