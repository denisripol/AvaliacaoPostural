package br.com.alinealves.avaliacaopostural.data.local.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import br.com.alinealves.avaliacaopostural.data.local.db.dao.AlunoDao
import br.com.alinealves.avaliacaopostural.data.local.db.dao.ProfissionalDao
import br.com.alinealves.avaliacaopostural.data.local.db.entity.AlunoEntity
import br.com.alinealves.avaliacaopostural.data.local.db.entity.ProfissionalEntity

/**
 * Banco local criptografado (SQLCipher). O schema de cada versão é exportado em `data/schemas/`.
 * Toda mudança de schema exige incrementar `version` e escrever a migração (sem destrutivas).
 */
@Database(
    entities = [AlunoEntity::class, ProfissionalEntity::class],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun alunoDao(): AlunoDao
    abstract fun profissionalDao(): ProfissionalDao

    companion object {
        const val NOME_ARQUIVO = "avaliacao_postural.db"
    }
}
