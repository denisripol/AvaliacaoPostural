package br.com.alinealves.avaliacaopostural.data.local.db.entity

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import br.com.alinealves.avaliacaopostural.domain.model.MotivoReprovacao
import br.com.alinealves.avaliacaopostural.domain.model.OrigemPonto
import br.com.alinealves.avaliacaopostural.domain.model.StatusAvaliacao
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto
import java.time.Instant

@Entity(
    tableName = "avaliacao",
    foreignKeys = [
        ForeignKey(
            entity = AlunoEntity::class,
            parentColumns = ["id"],
            childColumns = ["aluno_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("aluno_id")],
)
data class AvaliacaoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "aluno_id") val alunoId: Long,
    val data: Instant,
    val status: StatusAvaliacao,
    @ColumnInfo(name = "protocolo_versao") val protocoloVersao: String,
    @ColumnInfo(name = "regras_versao") val regrasVersao: String?,
    @ColumnInfo(name = "consentimento_em") val consentimentoEm: Instant,
    @ColumnInfo(name = "consentimento_versao") val consentimentoVersao: String,
    @ColumnInfo(name = "profissional_nome") val profissionalNome: String?,
    @ColumnInfo(name = "profissional_registro") val profissionalRegistro: String?,
    @ColumnInfo(name = "conclusao_final") val conclusaoFinal: String?,
    @ColumnInfo(name = "aprovada_em") val aprovadaEm: Instant? = null,
    @ColumnInfo(name = "versao_app") val versaoApp: String? = null,
)

@Entity(
    tableName = "foto_avaliacao",
    foreignKeys = [
        ForeignKey(
            entity = AvaliacaoEntity::class,
            parentColumns = ["id"],
            childColumns = ["avaliacao_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["avaliacao_id", "slot"], unique = true)],
)
data class FotoAvaliacaoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "avaliacao_id") val avaliacaoId: Long,
    val slot: Int,
    @ColumnInfo(name = "caminho_arquivo") val caminhoArquivo: String,
    @ColumnInfo(name = "largura_px") val larguraPx: Int,
    @ColumnInfo(name = "altura_px") val alturaPx: Int,
    @ColumnInfo(name = "rotacao_correcao") val rotacaoCorrecao: Double,
    @ColumnInfo(name = "qualidade_ok") val qualidadeOk: Boolean?,
    @ColumnInfo(name = "motivos_reprovacao") val motivosReprovacao: List<MotivoReprovacao>,
    @ColumnInfo(name = "importada_em") val importadaEm: Instant,
    @ColumnInfo(name = "analisada_em") val analisadaEm: Instant? = null,
    @ColumnInfo(name = "modelo_pose") val modeloPose: String? = null,
    @ColumnInfo(name = "linha_prumo_x") val linhaPrumoX: Double? = null,
    @ColumnInfo(name = "topo_cabeca_y") val topoCabecaY: Double? = null,
    @ColumnInfo(name = "base_y") val baseY: Double? = null,
)

@Entity(
    tableName = "ponto_anatomico",
    foreignKeys = [
        ForeignKey(
            entity = FotoAvaliacaoEntity::class,
            parentColumns = ["id"],
            childColumns = ["foto_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("foto_id")],
)
data class PontoAnatomicoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "foto_id") val fotoId: Long,
    val tipo: TipoPonto,
    val x: Double,
    val y: Double,
    val confianca: Double?,
    val origem: OrigemPonto,
    val ordem: Int,
)

/** Resultado de consulta: avaliação + quantidade de fotos. */
data class AvaliacaoComTotalFotos(
    @Embedded val avaliacao: AvaliacaoEntity,
    @ColumnInfo(name = "total_fotos") val totalFotos: Int,
    @ColumnInfo(name = "total_achados") val totalAchados: Int,
)

/** Linha de [br.com.alinealves.avaliacaopostural.data.local.db.dao.AvaliacaoDao.observarUltimaPorAluno]. */
data class UltimaAvaliacaoAluno(
    @ColumnInfo(name = "aluno_id") val alunoId: Long,
    val ultima: Instant,
)
