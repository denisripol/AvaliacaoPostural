package br.com.alinealves.avaliacaopostural.data.local.db.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import br.com.alinealves.avaliacaopostural.data.local.db.entity.ProfissionalEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ProfissionalDao {
    @Query("SELECT * FROM profissional WHERE id = ${ProfissionalEntity.ID_UNICO}")
    fun observar(): Flow<ProfissionalEntity?>

    @Upsert
    suspend fun upsert(profissional: ProfissionalEntity)
}
