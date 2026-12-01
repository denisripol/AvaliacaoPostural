package br.com.alinealves.avaliacaopostural.feature.avaliacao.fotos

import app.cash.turbine.test
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeAnalisadorImagem
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeArmazenamentoFotos
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeAvaliacaoRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.FakePoseDetector
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeProtocoloRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.RelogioFixo
import br.com.alinealves.avaliacaopostural.domain.fakes.avaliacaoExemplo
import br.com.alinealves.avaliacaopostural.domain.fakes.pessoaExemplo
import br.com.alinealves.avaliacaopostural.domain.model.MotivoReprovacao
import br.com.alinealves.avaliacaopostural.domain.model.StatusAvaliacao
import br.com.alinealves.avaliacaopostural.domain.pose.DeteccaoPose
import br.com.alinealves.avaliacaopostural.domain.repository.FalhaImportacaoFoto
import br.com.alinealves.avaliacaopostural.domain.usecase.analise.AnalisarFoto
import br.com.alinealves.avaliacaopostural.domain.usecase.analise.SlotsPendentesDeAnalise
import br.com.alinealves.avaliacaopostural.domain.usecase.avaliacao.ExcluirAvaliacao
import br.com.alinealves.avaliacaopostural.domain.usecase.avaliacao.ObservarAvaliacaoComFotos
import br.com.alinealves.avaliacaopostural.domain.usecase.foto.ImportarFoto
import br.com.alinealves.avaliacaopostural.domain.usecase.foto.RemoverFoto
import br.com.alinealves.avaliacaopostural.domain.usecase.foto.ValidarFotoBasica
import br.com.alinealves.avaliacaopostural.testutil.MainDispatcherRule
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test

class FotosAvaliacaoViewModelTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    private val avaliacoes = FakeAvaliacaoRepository(
        listOf(avaliacaoExemplo(id = 1), avaliacaoExemplo(id = 2, status = StatusAvaliacao.APROVADA))
    )
    private val protocolos = FakeProtocoloRepository()
    private val armazenamento = FakeArmazenamentoFotos()
    private val detector = FakePoseDetector()
    private val relogio = RelogioFixo()
    private val importar = ImportarFoto(avaliacoes, protocolos, armazenamento, ValidarFotoBasica(), relogio)

    private fun viewModel(id: Long = 1) = FotosAvaliacaoViewModel(
        avaliacaoId = id,
        observarAvaliacao = ObservarAvaliacaoComFotos(avaliacoes, protocolos),
        importarFoto = importar,
        removerFoto = RemoverFoto(avaliacoes, armazenamento),
        excluirAvaliacao = ExcluirAvaliacao(avaliacoes, armazenamento),
        analisarFoto = AnalisarFoto(avaliacoes, protocolos, detector, FakeAnalisadorImagem(), ValidarFotoBasica(), relogio),
        slotsPendentes = SlotsPendentesDeAnalise(avaliacoes),
    )

    @Test
    fun `foto importada e analisada automaticamente`() = runTest {
        val vm = viewModel()
        vm.state.test {
            expectMostRecentItem()
            vm.onFotoEscolhida(1, "content://a")
            val s = expectMostRecentItem()
            val foto = s.dados!!.slots.first().foto!!
            assertThat(foto.analisada).isTrue()
            assertThat(foto.qualidadeOk).isTrue()
            assertThat(s.analisando).isEmpty()
            assertThat(avaliacoes.pontos.value[foto.id]).isNotEmpty()
        }
    }

    @Test
    fun `ao abrir analisa fotos pendentes`() = runTest {
        importar(1, 2, "content://antiga") // importada sem análise
        importar(1, 6, "content://antiga2")
        val vm = viewModel()
        vm.state.test {
            val s = expectMostRecentItem()
            assertThat(s.dados!!.slots.mapNotNull { it.foto }.all { it.analisada }).isTrue()
            assertThat(detector.chamadas).isEqualTo(2)
        }
    }

    @Test
    fun `falha na analise avisa e permite reanalisar`() = runTest {
        detector.falha = "erro"
        val vm = viewModel()
        vm.state.test {
            expectMostRecentItem()
            vm.onFotoEscolhida(3, "content://a")
            val s = expectMostRecentItem()
            assertThat(s.mensagem).isEqualTo(MensagemFotos.FalhaAnalise(3))
            assertThat(s.dados!!.slots[2].foto!!.analisada).isFalse()

            detector.falha = null
            vm.reanalisar(3)
            assertThat(expectMostRecentItem().dados!!.slots[2].foto!!.analisada).isTrue()
        }
    }

    @Test
    fun `pessoa cortada vira aviso de qualidade`() = runTest {
        detector.deteccao = DeteccaoPose(listOf(pessoaExemplo(deslocY = 0.1)))
        val vm = viewModel()
        vm.state.test {
            expectMostRecentItem()
            vm.onFotoEscolhida(1, "content://a")
            val foto = expectMostRecentItem().dados!!.slots.first().foto!!
            assertThat(foto.qualidadeOk).isFalse()
            assertThat(foto.motivosReprovacao).contains(MotivoReprovacao.PESSOA_INCOMPLETA)
        }
    }

    @Test
    fun `estado inicial com 8 slots vazios`() = runTest {
        viewModel().state.test {
            val s = expectMostRecentItem()
            assertThat(s.carregando).isFalse()
            assertThat(s.dados!!.slots).hasSize(8)
            assertThat(s.dados.totalFotos).isEqualTo(0)
            assertThat(s.editavel).isTrue()
        }
    }

    @Test
    fun `escolher foto para um slot`() = runTest {
        val vm = viewModel()
        vm.state.test {
            expectMostRecentItem()
            vm.onFotoEscolhida(4, "content://foto")
            val s = expectMostRecentItem()
            assertThat(s.importando).isEmpty()
            assertThat(s.dados!!.slots.single { it.slot.id == 4 }.foto).isNotNull()
            assertThat(s.dados.totalFotos).isEqualTo(1)
        }
    }

    @Test
    fun `varias fotos preenchem os vazios e avisam excedentes`() = runTest {
        val vm = viewModel()
        vm.state.test {
            expectMostRecentItem()
            vm.onFotoEscolhida(2, "content://ja")
            expectMostRecentItem()

            vm.onVariasFotosEscolhidas((1..8).map { "content://$it" })

            val s = expectMostRecentItem()
            assertThat(s.dados!!.completa).isTrue()
            assertThat(s.mensagem).isEqualTo(MensagemFotos.FotosExcedentes(1))
            vm.mensagemExibida()
            assertThat(expectMostRecentItem().mensagem).isNull()
        }
    }

    @Test
    fun `varias fotos funcionam mesmo sem estado em memoria (processo recriado)`() = runTest {
        // Ninguém observa o estado: simula o ViewModel recém-recriado ao voltar da galeria.
        val vm = viewModel()
        vm.onVariasFotosEscolhidas(listOf("content://a", "content://b"))
        assertThat(avaliacoes.fotos.value.keys.map { it.second }).containsExactly(1, 2)
    }

    @Test
    fun `falha de importacao vira mensagem`() = runTest {
        armazenamento.falha = FalhaImportacaoFoto.Motivo.FORMATO_NAO_SUPORTADO
        val vm = viewModel()
        vm.state.test {
            expectMostRecentItem()
            vm.onFotoEscolhida(1, "content://x")
            val s = expectMostRecentItem()
            assertThat(s.mensagem)
                .isEqualTo(MensagemFotos.FalhaImportacao(1, FalhaImportacaoFoto.Motivo.FORMATO_NAO_SUPORTADO))
            assertThat(s.importando).isEmpty()
        }
    }

    @Test
    fun `foto em paisagem fica marcada para verificar`() = runTest {
        armazenamento.largura = 1920
        armazenamento.altura = 1080
        val vm = viewModel()
        vm.state.test {
            expectMostRecentItem()
            vm.onFotoEscolhida(1, "content://x")
            val foto = expectMostRecentItem().dados!!.slots.first().foto!!
            assertThat(foto.qualidadeOk).isFalse()
            assertThat(foto.motivosReprovacao).containsExactly(MotivoReprovacao.ORIENTACAO_PAISAGEM)
        }
    }

    @Test
    fun `remover foto`() = runTest {
        val vm = viewModel()
        vm.state.test {
            vm.onFotoEscolhida(3, "content://x")
            vm.remover(3)
            assertThat(expectMostRecentItem().dados!!.totalFotos).isEqualTo(0)
        }
        assertThat(armazenamento.arquivos).isEmpty()
    }

    @Test
    fun `avaliacao aprovada nao e editavel`() = runTest {
        val vm = viewModel(2)
        vm.state.test {
            assertThat(expectMostRecentItem().editavel).isFalse()
            vm.onFotoEscolhida(1, "content://x")
            assertThat(expectMostRecentItem().mensagem).isEqualTo(MensagemFotos.AvaliacaoBloqueada)
        }
    }

    @Test
    fun `excluir avaliacao`() = runTest {
        val vm = viewModel()
        vm.state.test {
            expectMostRecentItem()
            vm.pedirExclusao()
            assertThat(expectMostRecentItem().confirmandoExclusao).isTrue()
            vm.confirmarExclusao()
            val s = expectMostRecentItem()
            assertThat(s.excluida).isTrue()
            assertThat(s.naoEncontrada).isFalse()
        }
        assertThat(avaliacoes.avaliacoes.value.keys).containsExactly(2L)
    }
}
