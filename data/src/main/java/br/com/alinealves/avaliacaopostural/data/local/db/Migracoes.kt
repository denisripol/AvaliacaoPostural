package br.com.alinealves.avaliacaopostural.data.local.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * 6 → 7: perfil do profissional com apelido, profissão, conselho e contato.
 * Manual (não AutoMigration) porque o apelido de quem já tem perfil recebe o primeiro nome.
 * O número de registro antigo fica como está (pode já trazer a sigla, ex.: "CREF 012345-G/SP");
 * profissão e conselho ficam vazios até o profissional editar o perfil.
 */
val MIGRACAO_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE profissional ADD COLUMN apelido TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE profissional ADD COLUMN profissao TEXT")
        db.execSQL("ALTER TABLE profissional ADD COLUMN profissao_outra TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE profissional ADD COLUMN conselho TEXT")
        db.execSQL("ALTER TABLE profissional ADD COLUMN conselho_outro TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE profissional ADD COLUMN contato TEXT NOT NULL DEFAULT ''")
        db.execSQL(
            """
            UPDATE profissional SET apelido = CASE
                WHEN instr(trim(nome), ' ') > 0 THEN substr(trim(nome), 1, instr(trim(nome), ' ') - 1)
                ELSE trim(nome)
            END
            """.trimIndent()
        )
    }
}

/** Migrações manuais, na ordem; as demais são AutoMigration em [AppDatabase]. */
val MIGRACOES_MANUAIS = arrayOf(MIGRACAO_6_7)
