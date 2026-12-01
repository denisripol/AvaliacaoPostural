package br.com.alinealves.avaliacaopostural.domain.repository

import br.com.alinealves.avaliacaopostural.domain.model.Aprovacao
import br.com.alinealves.avaliacaopostural.domain.model.DecisaoAchado
import br.com.alinealves.avaliacaopostural.domain.model.MedidaRegistrada
import kotlinx.coroutines.flow.Flow

/** Revisão dos achados, texto da conclusão e aprovação (Etapa 7). */
interface ConclusaoRepository {
    fun observarDecisoes(avaliacaoId: Long): Flow<List<DecisaoAchado>>

    /** Insere ou substitui a decisão da mesma (avaliação, chave). */
    suspend fun salvarDecisao(decisao: DecisaoAchado)

    suspend fun removerDecisao(avaliacaoId: Long, chave: String)

    /** Grava o rascunho do texto. @return false se a avaliação já foi aprovada (ou não existe). */
    suspend fun salvarTextoConclusao(avaliacaoId: Long, texto: String): Boolean

    /** RASCUNHO → EM_REVISAO (não faz nada nos outros status). */
    suspend fun marcarEmRevisao(avaliacaoId: Long)

    /**
     * Grava a aprovação numa transação: avaliação, decisões (substitui todas) e medidas.
     * @return false se a avaliação já estava aprovada.
     */
    suspend fun aprovar(aprovacao: Aprovacao): Boolean

    fun observarMedidasRegistradas(avaliacaoId: Long): Flow<List<MedidaRegistrada>>
}
