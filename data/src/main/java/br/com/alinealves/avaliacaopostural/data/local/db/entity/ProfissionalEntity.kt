package br.com.alinealves.avaliacaopostural.data.local.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import br.com.alinealves.avaliacaopostural.domain.model.Conselho
import br.com.alinealves.avaliacaopostural.domain.model.Profissao

/** Tabela de linha única: há apenas um profissional por aparelho. Colunas a partir de apelido: Room v7. */
@Entity(tableName = "profissional")
data class ProfissionalEntity(
    @PrimaryKey val id: Int = ID_UNICO,
    val nome: String,
    @ColumnInfo(name = "numero_registro") val numeroRegistro: String,
    @ColumnInfo(defaultValue = "") val apelido: String = "",
    val profissao: Profissao? = null,
    @ColumnInfo(name = "profissao_outra", defaultValue = "") val profissaoOutra: String = "",
    val conselho: Conselho? = null,
    @ColumnInfo(name = "conselho_outro", defaultValue = "") val conselhoOutro: String = "",
    @ColumnInfo(defaultValue = "") val contato: String = "",
) {
    companion object {
        const val ID_UNICO = 1
    }
}
