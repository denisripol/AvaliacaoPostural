package br.com.alinealves.avaliacaopostural.data.local.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/** Tabela de linha única: há apenas um profissional por aparelho. */
@Entity(tableName = "profissional")
data class ProfissionalEntity(
    @PrimaryKey val id: Int = ID_UNICO,
    val nome: String,
    @ColumnInfo(name = "numero_registro") val numeroRegistro: String,
) {
    companion object {
        const val ID_UNICO = 1
    }
}
