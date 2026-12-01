package br.com.alinealves.avaliacaopostural.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import br.com.alinealves.avaliacaopostural.data.local.db.entity.AvaliacaoComTotalFotos
import br.com.alinealves.avaliacaopostural.data.local.db.entity.AvaliacaoEntity
import br.com.alinealves.avaliacaopostural.data.local.db.entity.FotoAvaliacaoEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AvaliacaoDao {

    @Query(
        """
        SELECT a.*, (SELECT COUNT(*) FROM foto_avaliacao f WHERE f.avaliacao_id = a.id) AS total_fotos
        FROM avaliacao a
        WHERE a.aluno_id = :alunoId
        ORDER BY a.data DESC
        """
    )
    fun observarPorAluno(alunoId: Long): Flow<List<AvaliacaoComTotalFotos>>

    @Query("SELECT * FROM avaliacao WHERE id = :id")
    fun observar(id: Long): Flow<AvaliacaoEntity?>

    @Query("SELECT * FROM avaliacao WHERE id = :id")
    suspend fun buscar(id: Long): AvaliacaoEntity?

    @Insert
    suspend fun inserir(avaliacao: AvaliacaoEntity): Long

    @Query("DELETE FROM avaliacao WHERE id = :id")
    suspend fun excluir(id: Long)

    @Query("SELECT id FROM avaliacao WHERE aluno_id = :alunoId")
    suspend fun idsPorAluno(alunoId: Long): List<Long>

    @Query("SELECT * FROM foto_avaliacao WHERE avaliacao_id = :avaliacaoId ORDER BY slot")
    fun observarFotos(avaliacaoId: Long): Flow<List<FotoAvaliacaoEntity>>

    @Query("SELECT * FROM foto_avaliacao WHERE avaliacao_id = :avaliacaoId AND slot = :slot")
    suspend fun buscarFoto(avaliacaoId: Long, slot: Int): FotoAvaliacaoEntity?

    @Query("DELETE FROM foto_avaliacao WHERE avaliacao_id = :avaliacaoId AND slot = :slot")
    suspend fun removerFoto(avaliacaoId: Long, slot: Int)

    @Insert
    suspend fun inserirFoto(foto: FotoAvaliacaoEntity): Long

    /** Um slot tem no máximo uma foto (índice único avaliacao_id + slot). */
    @Transaction
    suspend fun substituirFoto(foto: FotoAvaliacaoEntity): Long {
        removerFoto(foto.avaliacaoId, foto.slot)
        return inserirFoto(foto.copy(id = 0))
    }
}
