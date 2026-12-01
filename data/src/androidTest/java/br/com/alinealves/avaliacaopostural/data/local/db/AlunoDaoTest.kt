package br.com.alinealves.avaliacaopostural.data.local.db

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import br.com.alinealves.avaliacaopostural.data.local.db.entity.AlunoEntity
import br.com.alinealves.avaliacaopostural.data.repository.AlunoRepositoryImpl
import br.com.alinealves.avaliacaopostural.data.repository.AvaliacaoRepositoryImpl
import br.com.alinealves.avaliacaopostural.data.repository.paraEntity
import br.com.alinealves.avaliacaopostural.domain.model.Avaliacao
import br.com.alinealves.avaliacaopostural.domain.model.FotoAvaliacao
import br.com.alinealves.avaliacaopostural.domain.model.Lateralidade
import br.com.alinealves.avaliacaopostural.domain.model.MotivoReprovacao
import br.com.alinealves.avaliacaopostural.domain.model.OrigemPonto
import br.com.alinealves.avaliacaopostural.domain.model.PontoAnatomico
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto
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

    @Test
    fun excluirAlunoApagaAvaliacoesEFotosEmCascata() = runTest {
        val alunoId = db.alunoDao().upsert(entity("Carla"))
        val avaliacoes = AvaliacaoRepositoryImpl(db.avaliacaoDao())
        val instante = Instant.parse("2026-12-01T12:00:00Z")
        val avaliacaoId = avaliacoes.criar(
            Avaliacao(
                alunoId = alunoId,
                data = instante,
                protocoloVersao = "1.0.0",
                consentimentoEm = instante,
                consentimentoVersao = "1",
            )
        )
        val foto = FotoAvaliacao(
            avaliacaoId = avaliacaoId,
            slot = 1,
            caminhoArquivo = "fotos/$avaliacaoId/a.enc",
            larguraPx = 1080,
            alturaPx = 1920,
            motivosReprovacao = listOf(MotivoReprovacao.RESOLUCAO_BAIXA),
            importadaEm = instante,
        )
        avaliacoes.salvarFoto(foto)
        // Substituir a foto do mesmo slot não pode violar o índice único.
        avaliacoes.salvarFoto(foto.copy(caminhoArquivo = "fotos/$avaliacaoId/b.enc"))
        assertThat(avaliacoes.observarFotos(avaliacaoId).first().single().caminhoArquivo).endsWith("b.enc")
        assertThat(avaliacoes.observarPorAluno(alunoId).first().single().totalFotos).isEqualTo(1)

        db.alunoDao().excluir(alunoId)

        assertThat(avaliacoes.buscar(avaliacaoId)).isNull()
        assertThat(avaliacoes.buscarFoto(avaliacaoId, 1)).isNull()
    }

    @Test
    fun salvarAnaliseSubstituiPontosDaIaEPreservaManuais() = runTest {
        val alunoId = db.alunoDao().upsert(entity("Diego"))
        val avaliacoes = AvaliacaoRepositoryImpl(db.avaliacaoDao())
        val instante = Instant.parse("2026-12-01T12:00:00Z")
        val avaliacaoId = avaliacoes.criar(
            Avaliacao(alunoId = alunoId, data = instante, protocoloVersao = "1", consentimentoEm = instante, consentimentoVersao = "1")
        )
        val fotoId = avaliacoes.salvarFoto(
            FotoAvaliacao(
                avaliacaoId = avaliacaoId, slot = 1, caminhoArquivo = "fotos/x.enc",
                larguraPx = 1080, alturaPx = 1920, importadaEm = instante,
            )
        )
        val foto = avaliacoes.buscarFoto(avaliacaoId, 1)!!
        fun ia(tipo: TipoPonto, x: Double) =
            PontoAnatomico(fotoId = fotoId, tipo = tipo, x = x, y = 0.5, confianca = 0.9, origem = OrigemPonto.IA)

        val analisada = foto.copy(qualidadeOk = true, analisadaEm = instante, modeloPose = "teste")
        assertThat(avaliacoes.salvarAnalise(analisada, listOf(ia(TipoPonto.NARIZ, 0.5)))).isTrue()
        db.avaliacaoDao().inserirPontos(
            listOf(PontoAnatomico(fotoId = fotoId, tipo = TipoPonto.C7, x = 0.5, y = 0.2, confianca = null, origem = OrigemPonto.MANUAL).paraEntity())
        )
        assertThat(avaliacoes.salvarAnalise(analisada, listOf(ia(TipoPonto.NARIZ, 0.6)))).isTrue()

        val pontos = avaliacoes.observarPontos(fotoId).first()
        assertThat(pontos.map { it.tipo }).containsExactly(TipoPonto.C7, TipoPonto.NARIZ)
        assertThat(pontos.single { it.tipo == TipoPonto.NARIZ }.x).isEqualTo(0.6)
        assertThat(avaliacoes.buscarFoto(avaliacaoId, 1)!!.modeloPose).isEqualTo("teste")

        // Arquivo diferente (foto trocada): nada é gravado.
        assertThat(avaliacoes.salvarAnalise(analisada.copy(caminhoArquivo = "outro"), emptyList())).isFalse()

        // Trocar a foto apaga os pontos da anterior (cascata).
        avaliacoes.salvarFoto(foto.copy(caminhoArquivo = "fotos/y.enc"))
        assertThat(avaliacoes.observarPontos(fotoId).first()).isEmpty()
    }
}
