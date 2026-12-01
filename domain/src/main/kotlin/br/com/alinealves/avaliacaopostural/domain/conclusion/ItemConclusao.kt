package br.com.alinealves.avaliacaopostural.domain.conclusion

import br.com.alinealves.avaliacaopostural.domain.model.DecisaoAchado
import br.com.alinealves.avaliacaopostural.domain.model.StatusAchado
import br.com.alinealves.avaliacaopostural.domain.model.TipoAchado
import br.com.alinealves.avaliacaopostural.domain.rules.Achado
import br.com.alinealves.avaliacaopostural.domain.rules.AchadoPadrao
import br.com.alinealves.avaliacaopostural.domain.rules.ResultadoRegras

/**
 * Item da revisão: o achado sugerido agora (recalculado) + a decisão gravada do profissional.
 */
data class ItemConclusao(
    val chave: String,
    val tipo: TipoAchado,
    val textoSugerido: String,
    val achado: Achado? = null,
    val padrao: AchadoPadrao? = null,
    val decisao: DecisaoAchado? = null,
) {
    val bloqueado: Boolean get() = achado?.bloqueado ?: padrao?.bloqueado ?: false

    /** A sugestão mudou depois da decisão (ponto movido, regra trocada): a decisão não vale mais. */
    val desatualizado: Boolean
        get() = tipo != TipoAchado.OBSERVACAO && decisao != null && decisao.textoSugerido != textoSugerido

    val status: StatusAchado
        get() = if (decisao == null || desatualizado) StatusAchado.SUGERIDO else decisao.status

    /** Texto que vai para a conclusão. */
    val textoFinal: String
        get() = when {
            tipo == TipoAchado.OBSERVACAO -> decisao?.texto.orEmpty()
            status == StatusAchado.EDITADO -> decisao?.texto ?: textoSugerido
            else -> textoSugerido
        }

    /** Achado bloqueado (ponto com confiança baixa) nunca entra, mesmo que tenha sido aceito antes. */
    val entraNaConclusao: Boolean
        get() = (status == StatusAchado.ACEITO || status == StatusAchado.EDITADO) && !bloqueado

    /** Precisa de decisão do profissional antes da aprovação. */
    val pendente: Boolean
        get() = status == StatusAchado.SUGERIDO || (bloqueado && status != StatusAchado.REMOVIDO)

    companion object {
        const val PREFIXO_PADRAO = "P|"
        const val PREFIXO_OBSERVACAO = "O|"

        /**
         * Itens na ordem do relatório: achados (por foto), padrões, observações do profissional.
         * Decisões cujo achado deixou de existir (ex.: medida voltou ao normal) são ignoradas.
         */
        fun montar(resultado: ResultadoRegras, decisoes: List<DecisaoAchado>): List<ItemConclusao> {
            val porChave = decisoes.associateBy { it.chave }
            val achados = resultado.achados.map { a ->
                ItemConclusao(a.chave, TipoAchado.REGRA, a.texto, achado = a, decisao = porChave[a.chave])
            }
            val padroes = resultado.padroes.map { p ->
                val chave = PREFIXO_PADRAO + p.padrao.id
                ItemConclusao(chave, TipoAchado.PADRAO, p.texto, padrao = p, decisao = porChave[chave])
            }
            val observacoes = decisoes.filter { it.tipo == TipoAchado.OBSERVACAO }
                .sortedBy { it.ordem }
                .map { ItemConclusao(it.chave, TipoAchado.OBSERVACAO, textoSugerido = "", decisao = it) }
            return achados + padroes + observacoes
        }
    }
}
