package br.com.alinealves.avaliacaopostural.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import br.com.alinealves.avaliacaopostural.data.local.db.entity.AvaliacaoComTotalFotos
import br.com.alinealves.avaliacaopostural.data.local.db.entity.AvaliacaoEntity
import br.com.alinealves.avaliacaopostural.data.local.db.entity.FotoAvaliacaoEntity
import br.com.alinealves.avaliacaopostural.data.local.db.entity.PontoAnatomicoEntity
import br.com.alinealves.avaliacaopostural.data.local.db.entity.UltimaAvaliacaoAluno
import kotlinx.coroutines.flow.Flow

@Dao
interface AvaliacaoDao {

    @Query(
        """
        SELECT a.*,
            (SELECT COUNT(*) FROM foto_avaliacao f WHERE f.avaliacao_id = a.id) AS total_fotos,
            (SELECT COUNT(*) FROM achado c WHERE c.avaliacao_id = a.id
                AND c.status IN ('ACEITO', 'EDITADO') AND c.tipo != 'OBSERVACAO') AS total_achados
        FROM avaliacao a
        WHERE a.aluno_id = :alunoId
        ORDER BY a.data DESC
        """
    )
    fun observarPorAluno(alunoId: Long): Flow<List<AvaliacaoComTotalFotos>>

    @Query("SELECT aluno_id, MAX(data) AS ultima FROM avaliacao GROUP BY aluno_id")
    fun observarUltimaPorAluno(): Flow<List<UltimaAvaliacaoAluno>>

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

    /** Um slot tem no máximo uma foto (índice único avaliacao_id + slot). Pontos da anterior caem em cascata. */
    @Transaction
    suspend fun substituirFoto(foto: FotoAvaliacaoEntity): Long {
        removerFoto(foto.avaliacaoId, foto.slot)
        return inserirFoto(foto.copy(id = 0))
    }

    @Query("SELECT * FROM foto_avaliacao WHERE avaliacao_id = :avaliacaoId AND slot = :slot")
    fun observarFoto(avaliacaoId: Long, slot: Int): Flow<FotoAvaliacaoEntity?>

    @Query("SELECT * FROM ponto_anatomico WHERE foto_id = :fotoId ORDER BY tipo, ordem")
    fun observarPontos(fotoId: Long): Flow<List<PontoAnatomicoEntity>>

    /** Atualiza a análise só se a foto ainda é a mesma (mesmo id e mesmo arquivo). Retorna linhas afetadas. */
    @Query(
        """
        UPDATE foto_avaliacao
        SET qualidade_ok = :qualidadeOk, motivos_reprovacao = :motivos, analisada_em = :analisadaEm, modelo_pose = :modeloPose
        WHERE id = :fotoId AND caminho_arquivo = :caminho
        """
    )
    suspend fun atualizarAnalise(
        fotoId: Long,
        caminho: String,
        qualidadeOk: Boolean?,
        motivos: String?,
        analisadaEm: Long?,
        modeloPose: String?,
    ): Int

    /** Só grava se a foto ainda é a mesma (mesmo id e mesmo arquivo). Retorna linhas afetadas. */
    @Query(
        """
        UPDATE foto_avaliacao
        SET rotacao_correcao = :rotacao, linha_prumo_x = :prumoX, topo_cabeca_y = :topoY, base_y = :baseY
        WHERE id = :fotoId AND caminho_arquivo = :caminho
        """
    )
    suspend fun atualizarSimetrografo(
        fotoId: Long,
        caminho: String,
        rotacao: Double,
        prumoX: Double?,
        topoY: Double?,
        baseY: Double?,
    ): Int

    @Query("DELETE FROM ponto_anatomico WHERE foto_id = :fotoId AND origem = 'IA'")
    suspend fun removerPontosIa(fotoId: Long)

    @Insert
    suspend fun inserirPontos(pontos: List<PontoAnatomicoEntity>)

    @Upsert
    suspend fun upsertPonto(ponto: PontoAnatomicoEntity): Long

    @Query("DELETE FROM ponto_anatomico WHERE id = :pontoId")
    suspend fun removerPonto(pontoId: Long)

    @Transaction
    suspend fun salvarAnalise(
        foto: FotoAvaliacaoEntity,
        motivos: String?,
        analisadaEm: Long?,
        pontosIa: List<PontoAnatomicoEntity>,
    ): Boolean {
        val linhas = atualizarAnalise(foto.id, foto.caminhoArquivo, foto.qualidadeOk, motivos, analisadaEm, foto.modeloPose)
        if (linhas == 0) return false
        removerPontosIa(foto.id)
        inserirPontos(pontosIa.map { it.copy(id = 0, fotoId = foto.id) })
        return true
    }
}
