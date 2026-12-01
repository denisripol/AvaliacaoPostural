package br.com.alinealves.avaliacaopostural.domain.repository

import br.com.alinealves.avaliacaopostural.domain.model.Avaliacao
import br.com.alinealves.avaliacaopostural.domain.model.FotoAvaliacao
import br.com.alinealves.avaliacaopostural.domain.model.ResumoAvaliacao
import kotlinx.coroutines.flow.Flow

interface AvaliacaoRepository {
    /** Mais recentes primeiro. */
    fun observarPorAluno(alunoId: Long): Flow<List<ResumoAvaliacao>>

    fun observar(id: Long): Flow<Avaliacao?>

    suspend fun buscar(id: Long): Avaliacao?

    suspend fun criar(avaliacao: Avaliacao): Long

    /** Remove a avaliação e, em cascata, suas fotos no banco. Arquivos: ver [ArmazenamentoFotos]. */
    suspend fun excluir(id: Long)

    suspend fun idsPorAluno(alunoId: Long): List<Long>

    /** Ordenadas por slot. */
    fun observarFotos(avaliacaoId: Long): Flow<List<FotoAvaliacao>>

    suspend fun buscarFoto(avaliacaoId: Long, slot: Int): FotoAvaliacao?

    /** Insere ou substitui a foto do slot. */
    suspend fun salvarFoto(foto: FotoAvaliacao): Long

    suspend fun removerFoto(avaliacaoId: Long, slot: Int)
}
