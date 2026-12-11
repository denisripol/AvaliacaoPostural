package br.com.alinealves.avaliacaopostural.data.local.db

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Teste instrumentado (precisa de aparelho/emulador): `./gradlew :data:connectedAndroidTest`. */
@RunWith(AndroidJUnit4::class)
class MigracaoProfissionalTest {

    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AppDatabase::class.java)

    @Test
    fun migracao6para7PreservaPerfilEPreencheApelido() {
        helper.createDatabase(BANCO, 6).use { db ->
            db.execSQL("INSERT INTO profissional (id, nome, numero_registro) VALUES (1, '  Paula Reis Costa', 'CREF 012345-G/SP')")
        }
        val db = helper.runMigrationsAndValidate(BANCO, 7, true, MIGRACAO_6_7)
        db.query("SELECT nome, numero_registro, apelido, profissao, conselho, contato FROM profissional").use { c ->
            assertThat(c.moveToFirst()).isTrue()
            assertThat(c.getString(0)).isEqualTo("  Paula Reis Costa")
            assertThat(c.getString(1)).isEqualTo("CREF 012345-G/SP")
            assertThat(c.getString(2)).isEqualTo("Paula")
            assertThat(c.isNull(3)).isTrue()
            assertThat(c.isNull(4)).isTrue()
            assertThat(c.getString(5)).isEmpty()
        }
        db.close()
    }

    private companion object {
        const val BANCO = "migracao-teste"
    }
}
