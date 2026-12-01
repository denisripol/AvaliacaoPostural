package br.com.alinealves.avaliacaopostural.data.local.db

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import br.com.alinealves.avaliacaopostural.data.local.db.entity.AlunoEntity
import br.com.alinealves.avaliacaopostural.data.repository.AvaliacaoRepositoryImpl
import br.com.alinealves.avaliacaopostural.data.repository.ConclusaoRepositoryImpl
import br.com.alinealves.avaliacaopostural.domain.model.Aprovacao
import br.com.alinealves.avaliacaopostural.domain.model.Avaliacao
import br.com.alinealves.avaliacaopostural.domain.model.CodigoMedida
import br.com.alinealves.avaliacaopostural.domain.model.ComponenteMedida
import br.com.alinealves.avaliacaopostural.domain.model.DecisaoAchado
import br.com.alinealves.avaliacaopostural.domain.model.Lateralidade
import br.com.alinealves.avaliacaopostural.domain.model.MedidaRegistrada
import br.com.alinealves.avaliacaopostural.domain.model.Sexo
import br.com.alinealves.avaliacaopostural.domain.model.StatusAchado
import br.com.alinealves.avaliacaopostural.domain.model.StatusAvaliacao
import br.com.alinealves.avaliacaopostural.domain.model.TipoAchado
import br.com.alinealves.avaliacaopostural.domain.model.UnidadeMedida
import br.com.alinealves.avaliacaopostural.domain.model.Vista
import br.com.alinealves.avaliacaopostural.domain.rules.Classificacao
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
class ConclusaoDaoTest {

    private lateinit var db: AppDatabase
    private lateinit var conclusoes: ConclusaoRepositoryImpl
    private lateinit var avaliacoes: AvaliacaoRepositoryImpl
    private var avaliacaoId = 0L

    @Before
    fun setUp() = runTest {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java).build()
        conclusoes = ConclusaoRepositoryImpl(db.conclusaoDao())
        avaliacoes = AvaliacaoRepositoryImpl(db.avaliacaoDao())
        val alunoId = db.alunoDao().upsert(
            AlunoEntity(
                nome = "Teste", dataNascimento = LocalDate.of(1990, 1, 1), sexo = Sexo.FEMININO, alturaCm = 160.0,
                pesoKg = 60.0, lateralidade = Lateralidade.DESTRO, observacoes = "", criadoEm = Instant.EPOCH,
            )
        )
        avaliacaoId = avaliacoes.criar(
            Avaliacao(alunoId = alunoId, data = Instant.EPOCH, protocoloVersao = "1", consentimentoEm = Instant.EPOCH, consentimentoVersao = "1")
        )
    }

    @After
    fun tearDown() = db.close()

    private fun decisao(chave: String, status: StatusAchado) =
        DecisaoAchado(avaliacaoId = avaliacaoId, chave = chave, tipo = TipoAchado.REGRA, status = status, textoSugerido = "s")

    @Test
    fun decisaoDaMesmaChaveESubstituida() = runTest {
        conclusoes.salvarDecisao(decisao("R|1|UNICO", StatusAchado.ACEITO))
        conclusoes.salvarDecisao(decisao("R|1|UNICO", StatusAchado.REMOVIDO))
        val lista = conclusoes.observarDecisoes(avaliacaoId).first()
        assertThat(lista.single().status).isEqualTo(StatusAchado.REMOVIDO)
        conclusoes.removerDecisao(avaliacaoId, "R|1|UNICO")
        assertThat(conclusoes.observarDecisoes(avaliacaoId).first()).isEmpty()
    }

    @Test
    fun textoEStatusEAprovacaoUnica() = runTest {
        assertThat(conclusoes.salvarTextoConclusao(avaliacaoId, "rascunho")).isTrue()
        conclusoes.marcarEmRevisao(avaliacaoId)
        val emRevisao = avaliacoes.buscar(avaliacaoId)!!
        assertThat(emRevisao.status).isEqualTo(StatusAvaliacao.EM_REVISAO)
        assertThat(emRevisao.conclusaoFinal).isEqualTo("rascunho")

        val aprovada = emRevisao.copy(status = StatusAvaliacao.APROVADA, aprovadaEm = Instant.ofEpochSecond(10), versaoApp = "1.0")
        val medida = MedidaRegistrada(
            avaliacaoId = avaliacaoId, slot = 1, vista = Vista.ANTERIOR, codigo = CodigoMedida.DESNIVEL_OMBROS,
            componente = ComponenteMedida.UNICO, unidade = UnidadeMedida.GRAUS, valor = 4.5, direcao = null, valorCm = null,
            classificacao = Classificacao.MODERADO, regraId = "R", origem = null, aproximada = false, motivo = null,
        )
        assertThat(conclusoes.aprovar(Aprovacao(aprovada, listOf(decisao("R|1|UNICO", StatusAchado.ACEITO)), listOf(medida)))).isTrue()
        assertThat(avaliacoes.buscar(avaliacaoId)!!.versaoApp).isEqualTo("1.0")
        assertThat(conclusoes.observarMedidasRegistradas(avaliacaoId).first().single().valor).isEqualTo(4.5)

        // Aprovada: texto e nova aprovação são recusados.
        assertThat(conclusoes.salvarTextoConclusao(avaliacaoId, "outro")).isFalse()
        assertThat(conclusoes.aprovar(Aprovacao(aprovada, emptyList(), emptyList()))).isFalse()
        assertThat(conclusoes.observarDecisoes(avaliacaoId).first()).hasSize(1)
    }
}
