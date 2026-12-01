package br.com.alinealves.avaliacaopostural.feature.avaliacao.conclusao

import app.cash.turbine.test
import br.com.alinealves.avaliacaopostural.domain.conclusion.TemplateConclusionWriter
import br.com.alinealves.avaliacaopostural.domain.conclusion.TipoPendencia
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeAlunoRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeAvaliacaoRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeConclusaoRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeInfoApp
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeProfissionalRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeProtocoloRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeRegrasRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.RelogioFixo
import br.com.alinealves.avaliacaopostural.domain.fakes.alunoExemplo
import br.com.alinealves.avaliacaopostural.domain.fakes.avaliacaoExemplo
import br.com.alinealves.avaliacaopostural.domain.model.FotoAvaliacao
import br.com.alinealves.avaliacaopostural.domain.model.OrigemPonto
import br.com.alinealves.avaliacaopostural.domain.model.PontoAnatomico
import br.com.alinealves.avaliacaopostural.domain.model.Profissional
import br.com.alinealves.avaliacaopostural.domain.model.StatusAchado
import br.com.alinealves.avaliacaopostural.domain.model.StatusAvaliacao
import br.com.alinealves.avaliacaopostural.domain.model.TipoAchado
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto
import br.com.alinealves.avaliacaopostural.domain.usecase.conclusao.AprovarAvaliacao
import br.com.alinealves.avaliacaopostural.domain.usecase.conclusao.DecidirAchado
import br.com.alinealves.avaliacaopostural.domain.usecase.conclusao.GerarTextoConclusao
import br.com.alinealves.avaliacaopostural.domain.usecase.conclusao.ObservarRevisao
import br.com.alinealves.avaliacaopostural.domain.usecase.conclusao.SalvarTextoConclusao
import br.com.alinealves.avaliacaopostural.domain.usecase.medidas.ObservarResultadoAvaliacao
import br.com.alinealves.avaliacaopostural.testutil.MainDispatcherRule
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import java.time.Instant

class ConclusaoViewModelTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    private val avaliacoes = FakeAvaliacaoRepository(listOf(avaliacaoExemplo(id = 1, alunoId = 1)))
    private val conclusoes = FakeConclusaoRepository(avaliacoes)
    private val profissionais = FakeProfissionalRepository(Profissional("Ana Souza", "CREF 1234-G/SP"))

    private fun viewModel(): ConclusaoViewModel {
        val observar = ObservarRevisao(
            ObservarResultadoAvaliacao(avaliacoes, FakeProtocoloRepository(), FakeAlunoRepository(listOf(alunoExemplo(id = 1))), FakeRegrasRepository()),
            conclusoes,
            profissionais,
        )
        val salvar = SalvarTextoConclusao(conclusoes)
        return ConclusaoViewModel(
            avaliacaoId = 1,
            observarRevisao = observar,
            decidir = DecidirAchado(avaliacoes, conclusoes),
            salvarTexto = salvar,
            gerarTexto = GerarTextoConclusao(TemplateConclusionWriter(), salvar),
            aprovar = AprovarAvaliacao(observar, conclusoes, RelogioFixo(), FakeInfoApp()),
        )
    }

    private suspend fun fotoComDesnivel() {
        val fotoId = avaliacoes.salvarFoto(
            FotoAvaliacao(avaliacaoId = 1, slot = 1, caminhoArquivo = "f", larguraPx = 1000, alturaPx = 1000, importadaEm = Instant.EPOCH)
        )
        avaliacoes.salvarPonto(PontoAnatomico(fotoId = fotoId, tipo = TipoPonto.OMBRO_D_CENTRO_ARTICULAR, x = 0.45, y = 0.31, confianca = 0.9, origem = OrigemPonto.IA))
        avaliacoes.salvarPonto(PontoAnatomico(fotoId = fotoId, tipo = TipoPonto.OMBRO_E_CENTRO_ARTICULAR, x = 0.55, y = 0.30, confianca = 0.9, origem = OrigemPonto.IA))
    }

    @Test
    fun `fluxo completo - aceitar, gerar texto e aprovar`() = runTest {
        fotoComDesnivel()
        val vm = viewModel()
        vm.state.test {
            val inicial = expectMostRecentItem()
            assertThat(inicial.pendencias.map { it.tipo }).containsExactly(TipoPendencia.ITENS_PENDENTES, TipoPendencia.CONCLUSAO_VAZIA)
            val item = inicial.revisao!!.itens.single()

            vm.aceitar(item)
            runCurrent()
            assertThat(expectMostRecentItem().revisao!!.itens.single().status).isEqualTo(StatusAchado.ACEITO)

            vm.pedirGeracao() // campo vazio: gera direto, sem perguntar
            runCurrent()
            val comTexto = expectMostRecentItem()
            assertThat(comTexto.texto).contains("ombro direito mais baixo")
            assertThat(comTexto.pendencias).isEmpty()

            vm.pedirAprovacao()
            assertThat(expectMostRecentItem().dialogo).isEqualTo(DialogoConclusao.ConfirmarAprovacao)
            vm.aprovar()
            runCurrent()
            val aprovado = expectMostRecentItem()
            assertThat(aprovado.editavel).isFalse()
            assertThat(aprovado.mensagem).isEqualTo(MensagemConclusao.APROVADA)
            cancelAndIgnoreRemainingEvents()
        }
        val a = avaliacoes.buscar(1)!!
        assertThat(a.status).isEqualTo(StatusAvaliacao.APROVADA)
        assertThat(a.profissionalNome).isEqualTo("Ana Souza")
    }

    @Test
    fun `digitar grava o texto depois de uma pausa`() = runTest {
        val vm = viewModel()
        vm.state.test {
            expectMostRecentItem()
            vm.editarTexto("Observa-se")
            vm.editarTexto("Observa-se postura adequada.")
            assertThat(expectMostRecentItem().texto).isEqualTo("Observa-se postura adequada.")
            assertThat(avaliacoes.buscar(1)!!.conclusaoFinal).isNull()
            advanceTimeBy(ConclusaoViewModel.ESPERA_SALVAR_MS + 1)
            runCurrent()
            assertThat(avaliacoes.buscar(1)!!.conclusaoFinal).isEqualTo("Observa-se postura adequada.")
            assertThat(avaliacoes.buscar(1)!!.status).isEqualTo(StatusAvaliacao.EM_REVISAO)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `gerar com texto existente pede confirmacao`() = runTest {
        avaliacoes.avaliacoes.value = mapOf(1L to avaliacaoExemplo(id = 1, alunoId = 1).copy(conclusaoFinal = "Meu texto"))
        val vm = viewModel()
        vm.state.test {
            expectMostRecentItem()
            vm.pedirGeracao()
            assertThat(expectMostRecentItem().dialogo).isEqualTo(DialogoConclusao.SubstituirTexto)
            vm.fecharDialogo()
            assertThat(expectMostRecentItem().texto).isEqualTo("Meu texto")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `nao abre a confirmacao com pendencias`() = runTest {
        profissionais.atual.value = null
        val vm = viewModel()
        vm.state.test {
            val s = expectMostRecentItem()
            assertThat(s.pendencias.map { it.tipo }).contains(TipoPendencia.SEM_PROFISSIONAL)
            vm.pedirAprovacao()
            assertThat(vm.state.value.dialogo).isNull()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `editar item e adicionar observacao pelos dialogos`() = runTest {
        fotoComDesnivel()
        val vm = viewModel()
        vm.state.test {
            val item = expectMostRecentItem().revisao!!.itens.single()
            vm.abrirEdicao(item)
            assertThat(expectMostRecentItem().dialogo).isEqualTo(DialogoConclusao.EditarItem(item))
            vm.salvarEdicao("Ombro direito mais baixo.")
            runCurrent()
            vm.abrirNovaObservacao()
            vm.adicionarObservacao("Relata dor lombar.")
            runCurrent()
            val s = expectMostRecentItem()
            assertThat(s.dialogo).isNull()
            assertThat(s.revisao!!.itens.map { it.status }).containsExactly(StatusAchado.EDITADO, StatusAchado.ACEITO).inOrder()
            assertThat(s.revisao!!.itens.last().tipo).isEqualTo(TipoAchado.OBSERVACAO)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
