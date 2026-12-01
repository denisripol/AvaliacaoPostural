package br.com.alinealves.avaliacaopostural.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import br.com.alinealves.avaliacaopostural.data.local.db.entity.AchadoEntity
import br.com.alinealves.avaliacaopostural.data.local.db.entity.AvaliacaoEntity
import br.com.alinealves.avaliacaopostural.data.local.db.entity.MedidaEntity
import br.com.alinealves.avaliacaopostural.domain.model.StatusAvaliacao
import kotlinx.coroutines.flow.Flow

@Dao
interface ConclusaoDao {
    @Query("SELECT * FROM achado WHERE avaliacao_id = :avaliacaoId ORDER BY ordem, id")
    fun observarAchados(avaliacaoId: Long): Flow<List<AchadoEntity>>

    /** Substitui a decisão de mesma (avaliação, chave) pelo índice único. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun salvarAchado(achado: AchadoEntity): Long

    @Query("DELETE FROM achado WHERE avaliacao_id = :avaliacaoId AND chave = :chave")
    suspend fun removerAchado(avaliacaoId: Long, chave: String)

    @Query("UPDATE avaliacao SET conclusao_final = :texto WHERE id = :avaliacaoId AND status != 'APROVADA'")
    suspend fun salvarTexto(avaliacaoId: Long, texto: String): Int

    @Query("UPDATE avaliacao SET status = 'EM_REVISAO' WHERE id = :avaliacaoId AND status = 'RASCUNHO'")
    suspend fun marcarEmRevisao(avaliacaoId: Long)

    @Query("SELECT status FROM avaliacao WHERE id = :avaliacaoId")
    suspend fun status(avaliacaoId: Long): StatusAvaliacao?

    @Update
    suspend fun atualizarAvaliacao(avaliacao: AvaliacaoEntity)

    @Query("DELETE FROM achado WHERE avaliacao_id = :avaliacaoId")
    suspend fun removerAchados(avaliacaoId: Long)

    @Insert
    suspend fun inserirAchados(achados: List<AchadoEntity>)

    @Query("DELETE FROM medida WHERE avaliacao_id = :avaliacaoId")
    suspend fun removerMedidas(avaliacaoId: Long)

    @Insert
    suspend fun inserirMedidas(medidas: List<MedidaEntity>)

    @Query("SELECT * FROM medida WHERE avaliacao_id = :avaliacaoId ORDER BY slot, id")
    fun observarMedidas(avaliacaoId: Long): Flow<List<MedidaEntity>>

    /** Tudo ou nada; recusa se a avaliação já estava aprovada (ou não existe). */
    @Transaction
    suspend fun aprovar(avaliacao: AvaliacaoEntity, achados: List<AchadoEntity>, medidas: List<MedidaEntity>): Boolean {
        val atual = status(avaliacao.id) ?: return false
        if (atual == StatusAvaliacao.APROVADA) return false
        atualizarAvaliacao(avaliacao)
        removerAchados(avaliacao.id)
        inserirAchados(achados)
        removerMedidas(avaliacao.id)
        inserirMedidas(medidas)
        return true
    }
}
