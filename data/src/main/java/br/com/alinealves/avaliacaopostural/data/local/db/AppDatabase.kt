package br.com.alinealves.avaliacaopostural.data.local.db

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import br.com.alinealves.avaliacaopostural.data.local.db.dao.AlunoDao
import br.com.alinealves.avaliacaopostural.data.local.db.dao.AvaliacaoDao
import br.com.alinealves.avaliacaopostural.data.local.db.dao.ProfissionalDao
import br.com.alinealves.avaliacaopostural.data.local.db.entity.AlunoEntity
import br.com.alinealves.avaliacaopostural.data.local.db.entity.AvaliacaoEntity
import br.com.alinealves.avaliacaopostural.data.local.db.entity.FotoAvaliacaoEntity
import br.com.alinealves.avaliacaopostural.data.local.db.entity.ProfissionalEntity

/**
 * Banco local criptografado (SQLCipher). O schema de cada versão é exportado em `data/schemas/`.
 * Toda mudança de schema exige incrementar `version` e escrever a migração (sem destrutivas).
 *
 * v1: aluno, profissional
 * v2: avaliacao, foto_avaliacao (Etapa 2)
 */
@Database(
    entities = [
        AlunoEntity::class,
        ProfissionalEntity::class,
        AvaliacaoEntity::class,
        FotoAvaliacaoEntity::class,
    ],
    version = 2,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun alunoDao(): AlunoDao
    abstract fun profissionalDao(): ProfissionalDao
    abstract fun avaliacaoDao(): AvaliacaoDao

    companion object {
        const val NOME_ARQUIVO = "avaliacao_postural.db"
    }
}
