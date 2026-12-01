package br.com.alinealves.avaliacaopostural.data.local.db

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import br.com.alinealves.avaliacaopostural.data.local.db.entity.AlunoEntity
import br.com.alinealves.avaliacaopostural.data.repository.AlunoRepositoryImpl
import br.com.alinealves.avaliacaopostural.domain.model.Lateralidade
import br.com.alinealves.avaliacaopostural.domain.model.Sexo
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.LocalDate

/** Teste instrumentado (precisa de aparelho/emulador): `./gradlew :data:connectedAndroidTest`. */
@RunWith(AndroidJUnit4::class)
class AlunoDaoTest {

    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java,
        ).build()
    }

    @After
    fun tearDown() = db.close()

    private fun entity(nome: String) = AlunoEntity(
        nome = nome,
        dataNascimento = LocalDate.of(1995, 3, 15),
        sexo = Sexo.FEMININO,
        alturaCm = 168.5,
        pesoKg = 62.0,
        lateralidade = Lateralidade.DESTRO,
        observacoes = "",
        criadoEm = Instant.parse("2026-12-01T12:00:00Z"),
    )

    @Test
    fun inserirLerAtualizarExcluir() = runTest {
        val repo = AlunoRepositoryImpl(db.alunoDao())
        val idBruno = db.alunoDao().upsert(entity("Bruno"))
        db.alunoDao().upsert(entity("Ângela"))

        assertThat(repo.observarTodos().first().map { it.nome }).containsExactly("Ângela", "Bruno").inOrder()

        val bruno = repo.buscarPorId(idBruno)!!
        assertThat(bruno.dataNascimento).isEqualTo(LocalDate.of(1995, 3, 15))
        assertThat(repo.salvar(bruno.copy(pesoKg = 70.0))).isEqualTo(idBruno)
        assertThat(repo.buscarPorId(idBruno)!!.pesoKg).isEqualTo(70.0)

        repo.excluir(idBruno)
        assertThat(repo.buscarPorId(idBruno)).isNull()
    }
}
