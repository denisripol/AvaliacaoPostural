package br.com.alinealves.avaliacaopostural.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Upsert
import br.com.alinealves.avaliacaopostural.data.local.db.entity.CamadaRecorteEntity
import br.com.alinealves.avaliacaopostural.data.local.db.entity.CapturaAnaliseEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RecorteDao {
    @Query("SELECT * FROM camada_recorte WHERE foto_id = :fotoId ORDER BY ordem")
    fun observarCamadas(fotoId: Long): Flow<List<CamadaRecorteEntity>>

    @Upsert
    suspend fun upsertCamada(camada: CamadaRecorteEntity): Long

    @Query("DELETE FROM camada_recorte WHERE id = :id")
    suspend fun removerCamada(id: Long)

    @Query("SELECT * FROM captura_analise WHERE avaliacao_id = :avaliacaoId ORDER BY criada_em")
    fun observarCapturas(avaliacaoId: Long): Flow<List<CapturaAnaliseEntity>>

    @Insert
    suspend fun inserirCaptura(captura: CapturaAnaliseEntity): Long
}
