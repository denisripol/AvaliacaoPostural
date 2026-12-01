package br.com.alinealves.avaliacaopostural.data.local.db.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import br.com.alinealves.avaliacaopostural.data.local.db.entity.AlunoEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AlunoDao {
    /** A ordenação final (com acentos do português) é feita no repositório. */
    @Query("SELECT * FROM aluno")
    fun observarTodos(): Flow<List<AlunoEntity>>

    @Query("SELECT * FROM aluno WHERE id = :id")
    fun observarPorId(id: Long): Flow<AlunoEntity?>

    @Query("SELECT * FROM aluno WHERE id = :id")
    suspend fun buscarPorId(id: Long): AlunoEntity?

    @Upsert
    suspend fun upsert(aluno: AlunoEntity): Long

    /** As tabelas filhas (avaliações etc., a partir da Etapa 2) usam ON DELETE CASCADE. */
    @Query("DELETE FROM aluno WHERE id = :id")
    suspend fun excluir(id: Long)
}
