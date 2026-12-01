package br.com.alinealves.avaliacaopostural.data.local.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import br.com.alinealves.avaliacaopostural.domain.model.Segmento
import java.time.Instant

@Entity(
    tableName = "camada_recorte",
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
data class CamadaRecorteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "foto_id") val fotoId: Long,
    val segmento: Segmento,
    val numero: Int,
    @ColumnInfo(name = "caminho_mascara") val caminhoMascara: String,
    @ColumnInfo(name = "mascara_x0") val mascaraX0: Int,
    @ColumnInfo(name = "mascara_y0") val mascaraY0: Int,
    @ColumnInfo(name = "mascara_largura") val mascaraLargura: Int,
    @ColumnInfo(name = "mascara_altura") val mascaraAltura: Int,
    val dx: Double,
    val dy: Double,
    @ColumnInfo(name = "rotacao_graus") val rotacaoGraus: Double,
    val escala: Double,
    val espelhado: Boolean,
    val opacidade: Double,
    val visivel: Boolean,
    val ordem: Int,
    @ColumnInfo(name = "criada_em") val criadaEm: Instant,
)

@Entity(
    tableName = "captura_analise",
    foreignKeys = [
        ForeignKey(
            entity = AvaliacaoEntity::class,
            parentColumns = ["id"],
            childColumns = ["avaliacao_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("avaliacao_id")],
)
data class CapturaAnaliseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "avaliacao_id") val avaliacaoId: Long,
    /** Sem FK: a captura continua valendo mesmo se a foto for trocada depois. */
    @ColumnInfo(name = "foto_id") val fotoId: Long?,
    val caminho: String,
    val legenda: String,
    @ColumnInfo(name = "criada_em") val criadaEm: Instant,
)
