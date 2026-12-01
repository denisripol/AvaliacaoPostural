package br.com.alinealves.avaliacaopostural.data.local.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import br.com.alinealves.avaliacaopostural.domain.model.CodigoMedida
import br.com.alinealves.avaliacaopostural.domain.model.ComponenteMedida
import br.com.alinealves.avaliacaopostural.domain.model.Direcao
import br.com.alinealves.avaliacaopostural.domain.model.MotivoIndisponivel
import br.com.alinealves.avaliacaopostural.domain.model.OrigemMedida
import br.com.alinealves.avaliacaopostural.domain.model.StatusAchado
import br.com.alinealves.avaliacaopostural.domain.model.TipoAchado
import br.com.alinealves.avaliacaopostural.domain.model.UnidadeMedida
import br.com.alinealves.avaliacaopostural.domain.model.Vista
import br.com.alinealves.avaliacaopostural.domain.rules.Classificacao

/** Decisão do profissional sobre um item da conclusão (seção 9: Achado). */
@Entity(
    tableName = "achado",
    foreignKeys = [
        ForeignKey(
            entity = AvaliacaoEntity::class,
            parentColumns = ["id"],
            childColumns = ["avaliacao_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["avaliacao_id", "chave"], unique = true)],
)
data class AchadoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "avaliacao_id") val avaliacaoId: Long,
    val chave: String,
    val tipo: TipoAchado,
    val status: StatusAchado,
    val texto: String?,
    @ColumnInfo(name = "texto_sugerido") val textoSugerido: String?,
    val ordem: Int,
    @ColumnInfo(name = "regra_id") val regraId: String?,
    val slot: Int?,
    val classificacao: Classificacao?,
)

/** Medida registrada na aprovação (seção 9: Medida). */
@Entity(
    tableName = "medida",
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
data class MedidaEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "avaliacao_id") val avaliacaoId: Long,
    val slot: Int,
    val vista: Vista,
    val codigo: CodigoMedida,
    val componente: ComponenteMedida,
    val unidade: UnidadeMedida,
    val valor: Double?,
    val direcao: Direcao?,
    @ColumnInfo(name = "valor_cm") val valorCm: Double?,
    val classificacao: Classificacao?,
    @ColumnInfo(name = "regra_id") val regraId: String?,
    @ColumnInfo(name = "origem_pontos") val origemPontos: OrigemMedida?,
    val aproximada: Boolean,
    val motivo: MotivoIndisponivel?,
)
