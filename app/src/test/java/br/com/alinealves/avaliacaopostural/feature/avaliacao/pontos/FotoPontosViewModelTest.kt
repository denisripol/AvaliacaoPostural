package br.com.alinealves.avaliacaopostural.feature.avaliacao.pontos

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeAlunoRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeAnalisadorImagem
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeArmazenamentoFotos
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeAvaliacaoRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.FakePoseDetector
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeProtocoloRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeRegrasRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.RelogioFixo
import br.com.alinealves.avaliacaopostural.domain.fakes.alunoExemplo
import br.com.alinealves.avaliacaopostural.domain.fakes.avaliacaoExemplo
import br.com.alinealves.avaliacaopostural.domain.fakes.protocoloExemplo
import br.com.alinealves.avaliacaopostural.domain.geometry.OrigemPrumo
import br.com.alinealves.avaliacaopostural.domain.geometry.Ponto
import br.com.alinealves.avaliacaopostural.domain.geometry.TamanhoGrade
import br.com.alinealves.avaliacaopostural.domain.model.CodigoMedida
import br.com.alinealves.avaliacaopostural.domain.model.Direcao
import br.com.alinealves.avaliacaopostural.domain.model.OrigemPonto
import br.com.alinealves.avaliacaopostural.domain.model.RegraLinhaPrumo
import br.com.alinealves.avaliacaopostural.domain.model.StatusAvaliacao
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto
import br.com.alinealves.avaliacaopostural.domain.rules.Classificacao
import br.com.alinealves.avaliacaopostural.domain.rules.RegrasInvalidasException
import br.com.alinealves.avaliacaopostural.domain.usecase.analise.AnalisarFoto
import br.com.alinealves.avaliacaopostural.domain.usecase.analise.EditarPontos
import br.com.alinealves.avaliacaopostural.domain.usecase.analise.ObservarAnaliseFoto
import br.com.alinealves.avaliacaopostural.domain.usecase.analise.ObservarFotoComPontos
import br.com.alinealves.avaliacaopostural.domain.usecase.analise.SalvarAjustesSimetrografo
import br.com.alinealves.avaliacaopostural.domain.usecase.foto.ImportarFoto
import br.com.alinealves.avaliacaopostural.domain.usecase.foto.ValidarFotoBasica
import br.com.alinealves.avaliacaopostural.testutil.MainDispatcherRule
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import kotlin.math.tan

/** Foto 1080 x 1920 (padrão do fake), pessoa de exemplo: prumo anterior em x = 540. */
class FotoPontosViewModelTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    private val alunos = FakeAlunoRepository(listOf(alunoExemplo(id = 1, alturaCm = 170.0)))
    private val avaliacoes = FakeAvaliacaoRepository(
        listOf(avaliacaoExemplo(id = 1, alunoId = 1), avaliacaoExemplo(id = 2, alunoId = 1, status = StatusAvaliacao.APROVADA))
    )
    private val protocolos = FakeProtocoloRepository(
        protocoloExemplo().let { p ->
            p.copy(slots = p.slots.map { if (it.id == 1) it.copy(regraLinhaPrumo = RegraLinhaPrumo.PONTO_MEDIO_MALEOLOS_MEDIAIS, pontosNecessarios = NECESSARIOS) else it })
        }
    )
    private val relogio = RelogioFixo()
    private val regras = FakeRegrasRepository()

    private suspend fun fotoAnalisada(avaliacaoId: Long = 1) {
        // Para a avaliação aprovada, importa como rascunho e aprova depois.
        val status = avaliacoes.buscar(avaliacaoId)!!.status
        avaliacoes.avaliacoes.value = avaliacoes.avaliacoes.value +
            (avaliacaoId to avaliacoes.buscar(avaliacaoId)!!.copy(status = StatusAvaliacao.RASCUNHO))
        ImportarFoto(avaliacoes, protocolos, FakeArmazenamentoFotos(), ValidarFotoBasica(), relogio)(avaliacaoId, 1, "content://a")
        AnalisarFoto(avaliacoes, protocolos, FakePoseDetector(), FakeAnalisadorImagem(), ValidarFotoBasica(), relogio)(avaliacaoId, 1)
        avaliacoes.avaliacoes.value = avaliacoes.avaliacoes.value +
            (avaliacaoId to avaliacoes.buscar(avaliacaoId)!!.copy(status = status))
    }

    private fun viewModel(avaliacaoId: Long = 1, slot: Int = 1) = FotoPontosViewModel(
        avaliacaoId,
        slot,
        ObservarAnaliseFoto(ObservarFotoComPontos(avaliacoes, protocolos), avaliacoes, alunos),
        SalvarAjustesSimetrografo(avaliacoes),
        EditarPontos(avaliacoes),
        regras,
    )

    private suspend fun ReceiveTurbine<FotoPontosUiState>.atual() = expectMostRecentItem()

    @Test
    fun `simetrografo calibrado pela altura do aluno`() = runTest {
        fotoAnalisada()
        viewModel().state.test {
            val s = atual()
            val sim = s.simetrografo!!
            assertThat(sim.calibrado).isTrue()
            assertThat(sim.escala!!.alturaCm).isEqualTo(170.0)
            assertThat(sim.prumoX).isWithin(1e-6).of(540.0)
            assertThat(sim.origemPrumo).isEqualTo(OrigemPrumo.REGRA_DA_VISTA)
            assertThat(s.camadas).containsExactlyElementsIn(Camada.entries)
        }
    }

    @Test
    fun `arrastar o prumo grava a nova posicao`() = runTest {
        fotoAnalisada()
        val vm = viewModel()
        vm.state.test {
            atual()
            assertThat(vm.iniciarArraste(Ponto(548.0, 900.0), toleranciaPx = 20.0)).isTrue()
            vm.arrastar(Ponto(600.0, 950.0))
            assertThat(atual().simetrografo!!.prumoX).isWithin(1e-6).of(600.0)
            vm.finalizarArraste()
            val s = atual()
            assertThat(s.arrastando).isNull()
            assertThat(s.simetrografo!!.origemPrumo).isEqualTo(OrigemPrumo.MANUAL)
        }
        assertThat(avaliacoes.buscarFoto(1, 1)!!.linhaPrumoX).isWithin(1e-9).of(600.0 / 1080)
    }

    @Test
    fun `toque longe da linha nao pega nada`() = runTest {
        fotoAnalisada()
        val vm = viewModel()
        vm.state.test {
            atual()
            assertThat(vm.iniciarArraste(Ponto(800.0, 900.0), toleranciaPx = 20.0)).isFalse()
            vm.arrastar(Ponto(900.0, 900.0))
            assertThat(vm.state.value.simetrografo!!.prumoX).isWithin(1e-6).of(540.0)
        }
    }

    @Test
    fun `prumo oculto nao pode ser arrastado`() = runTest {
        fotoAnalisada()
        val vm = viewModel()
        vm.state.test {
            atual()
            vm.alternar(Camada.PRUMO)
            assertThat(atual().visivel(Camada.PRUMO)).isFalse()
            assertThat(vm.iniciarArraste(Ponto(540.0, 900.0), 20.0)).isFalse()
        }
    }

    @Test
    fun `restaurar prumo automatico`() = runTest {
        fotoAnalisada()
        val vm = viewModel()
        vm.state.test {
            atual()
            vm.iniciarArraste(Ponto(540.0, 900.0), 20.0)
            vm.arrastar(Ponto(300.0, 900.0))
            vm.finalizarArraste()
            vm.restaurarPrumo()
            assertThat(atual().simetrografo!!.origemPrumo).isEqualTo(OrigemPrumo.REGRA_DA_VISTA)
        }
        assertThat(avaliacoes.buscarFoto(1, 1)!!.linhaPrumoX).isNull()
    }

    @Test
    fun `corrigir inclinacao alinhando a linha a uma vertical real`() = runTest {
        fotoAnalisada()
        val vm = viewModel()
        vm.state.test {
            atual()
            vm.iniciarInclinacao()
            val f = atual().ferramenta as Ferramenta.Inclinacao
            assertThat(f.angulo).isWithin(1e-9).of(0.0)

            // Move a ponta de baixo para a esquerda: batente inclinado 4° no sentido horário.
            val comprimento = f.base.y - f.topo.y
            val novaBase = Ponto(f.topo.x - comprimento * tan(Math.toRadians(4.0)), f.base.y)
            assertThat(vm.iniciarArraste(f.base, 20.0)).isTrue()
            vm.arrastar(novaBase)
            vm.finalizarArraste()
            assertThat((atual().ferramenta as Ferramenta.Inclinacao).angulo).isWithin(1e-6).of(4.0)

            vm.aplicarInclinacao()
            val s = atual()
            assertThat(s.ferramenta).isEqualTo(Ferramenta.Nenhuma)
            assertThat(s.simetrografo!!.rotacaoGraus).isWithin(1e-6).of(4.0)
        }
        assertThat(avaliacoes.buscarFoto(1, 1)!!.rotacaoCorrecao).isWithin(1e-6).of(4.0)
    }

    @Test
    fun `inclinacao acima do limite e limitada e avisa`() = runTest {
        fotoAnalisada()
        val vm = viewModel()
        vm.state.test {
            atual()
            vm.iniciarInclinacao()
            val f = atual().ferramenta as Ferramenta.Inclinacao
            vm.iniciarArraste(f.base, 20.0)
            vm.arrastar(Ponto(0.0, f.base.y)) // muito inclinado
            vm.finalizarArraste()
            vm.aplicarInclinacao()
            val s = atual()
            assertThat(s.simetrografo!!.rotacaoGraus).isEqualTo(15.0)
            assertThat(s.aviso).isEqualTo(AvisoSimetrografo.INCLINACAO_LIMITADA)
            vm.avisoExibido()
            assertThat(atual().aviso).isNull()
            vm.zerarInclinacao()
            assertThat(atual().simetrografo!!.rotacaoGraus).isEqualTo(0.0)
        }
    }

    @Test
    fun `calibrar arrastando o topo da cabeca`() = runTest {
        fotoAnalisada()
        val vm = viewModel()
        vm.state.test {
            val antes = atual().simetrografo!!
            vm.iniciarCalibracao()
            atual()
            assertThat(vm.iniciarArraste(Ponto(540.0, antes.topoCabecaY!!), 20.0)).isTrue()
            vm.arrastar(Ponto(540.0, antes.topoCabecaY!! - 50))
            vm.finalizarArraste()
            val depois = atual().simetrografo!!
            assertThat(depois.topoEstimado).isFalse()
            assertThat(depois.escala!!.pixelsPorCm).isGreaterThan(antes.escala!!.pixelsPorCm)

            vm.restaurarCalibracao()
            assertThat(atual().simetrografo!!.topoEstimado).isTrue()
            vm.fecharFerramenta()
            assertThat(atual().ferramenta).isEqualTo(Ferramenta.Nenhuma)
        }
    }

    @Test
    fun `topo nao passa da base`() = runTest {
        fotoAnalisada()
        val vm = viewModel()
        vm.state.test {
            val sim = atual().simetrografo!!
            vm.iniciarCalibracao()
            atual()
            vm.iniciarArraste(Ponto(540.0, sim.topoCabecaY!!), 20.0)
            vm.arrastar(Ponto(540.0, 5000.0))
            val depois = atual().simetrografo!!
            assertThat(depois.topoCabecaY!!).isLessThan(depois.baseY!!)
        }
    }

    @Test
    fun `tamanho da grade`() = runTest {
        fotoAnalisada()
        val vm = viewModel()
        vm.state.test {
            val cinco = atual().simetrografo!!.ladoQuadradoPx
            vm.definirTamanhoGrade(TamanhoGrade.DEZ_CM)
            assertThat(atual().simetrografo!!.ladoQuadradoPx).isWithin(1e-9).of(cinco * 2)
        }
    }

    @Test
    fun `avaliacao aprovada e somente leitura`() = runTest {
        fotoAnalisada(avaliacaoId = 2)
        val vm = viewModel(avaliacaoId = 2)
        vm.state.test {
            assertThat(atual().editavel).isFalse()
            assertThat(vm.iniciarArraste(Ponto(540.0, 900.0), 20.0)).isFalse()
            vm.iniciarInclinacao()
            assertThat(vm.state.value.ferramenta).isEqualTo(Ferramenta.Nenhuma)
        }
    }

    @Test
    fun `selecionar ponto liga a camada de pontos`() = runTest {
        fotoAnalisada()
        val vm = viewModel()
        vm.state.test {
            atual()
            vm.alternar(Camada.PONTOS)
            vm.selecionar(TipoPonto.NARIZ)
            val s = atual()
            assertThat(s.selecionado).isEqualTo(TipoPonto.NARIZ)
            assertThat(s.visivel(Camada.PONTOS)).isTrue()
            vm.selecionar(TipoPonto.NARIZ)
            assertThat(atual().selecionado).isNull()
        }
    }

    @Test
    fun `slot sem foto`() = runTest {
        viewModel(slot = 4).state.test {
            assertThat(atual().naoEncontrada).isTrue()
        }
    }

    // ---------- Etapa 5: revisão de pontos ----------

    /** Tornozelo direito da pessoa de exemplo: (0,45; 0,90) → (486; 1728) px. */
    private val tornozeloD = Ponto(486.0, 1728.0)

    private fun pontoGravado(tipo: TipoPonto) =
        avaliacoes.pontos.value.values.flatten().single { it.tipo == tipo }

    @Test
    fun `medidas da vista recalculadas e classificadas ao arrastar um ponto`() = runTest {
        fotoAnalisada()
        val vm = viewModel()
        vm.state.test {
            // Pessoa de exemplo: ombros nivelados em y = 0,25 × 1920 = 480; D em x = 0,42 × 1080.
            val inicial = atual().medidas.single()
            assertThat(inicial.medida.codigo).isEqualTo(CodigoMedida.DESNIVEL_OMBROS)
            assertThat(inicial.medida.valor).isEqualTo(0.0)
            assertThat(inicial.classificacao).isEqualTo(Classificacao.NORMAL)

            assertThat(vm.iniciarArraste(Ponto(453.6, 480.0), 20.0)).isTrue()
            // Desce o ombro D o suficiente para 5° (distância entre ombros = 172,8 px).
            vm.arrastar(Ponto(453.6, 480.0 + tan(Math.toRadians(5.0)) * 172.8))
            val arrastando = atual().medidas.single()
            assertThat(arrastando.medida.valor).isEqualTo(5.0)
            assertThat(arrastando.medida.direcao).isEqualTo(Direcao.DIREITA)
            assertThat(arrastando.classificacao).isEqualTo(Classificacao.MODERADO)
            vm.finalizarArraste()
            // Depois de gravar, o valor continua o mesmo (agora vindo do banco).
            assertThat(atual().medidas.single().medida.valor).isEqualTo(5.0)
        }
        assertThat(pontoGravado(TipoPonto.OMBRO_D_CENTRO_ARTICULAR).origem).isEqualTo(OrigemPonto.AJUSTADO)
    }

    @Test
    fun `sem arquivo de regras as medidas aparecem sem classificacao`() = runTest {
        regras.falha = RegrasInvalidasException(listOf("teste"))
        fotoAnalisada()
        viewModel().state.test {
            val m = atual().medidas.single()
            assertThat(m.medida.valor).isEqualTo(0.0)
            assertThat(m.classificacao).isNull()
        }
    }

    @Test
    fun `arrastar ponto recalcula o simetrografo ao vivo e grava como ajustado`() = runTest {
        fotoAnalisada()
        val vm = viewModel()
        vm.state.test {
            assertThat(atual().simetrografo!!.prumoX).isWithin(1e-6).of(540.0)
            assertThat(vm.iniciarArraste(Ponto(490.0, 1725.0), 20.0)).isTrue()
            assertThat(atual().selecionado).isEqualTo(TipoPonto.TORNOZELO_D)

            vm.arrastar(Ponto(386.0, 1728.0))
            // Antes de soltar: o prumo (ponto médio dos tornozelos) já se moveu 50 px.
            assertThat(atual().simetrografo!!.prumoX).isWithin(1e-6).of(490.0)
            assertThat(pontoGravado(TipoPonto.TORNOZELO_D).origem).isEqualTo(OrigemPonto.IA) // ainda não gravou

            vm.finalizarArraste()
            assertThat(atual().simetrografo!!.prumoX).isWithin(1e-6).of(490.0)
        }
        val gravado = pontoGravado(TipoPonto.TORNOZELO_D)
        assertThat(gravado.origem).isEqualTo(OrigemPonto.AJUSTADO)
        assertThat(gravado.x).isWithin(1e-9).of(386.0 / 1080)
    }

    @Test
    fun `encostar no ponto sem arrastar nao muda nada`() = runTest {
        fotoAnalisada()
        val vm = viewModel()
        vm.state.test {
            atual()
            vm.iniciarArraste(tornozeloD, 20.0)
            vm.finalizarArraste()
            vm.tocar(tornozeloD, 20.0)
            assertThat(atual().selecionado).isEqualTo(TipoPonto.TORNOZELO_D)
        }
        assertThat(pontoGravado(TipoPonto.TORNOZELO_D).origem).isEqualTo(OrigemPonto.IA)
    }

    @Test
    fun `ponto tem prioridade sobre a linha de prumo`() = runTest {
        fotoAnalisada()
        val vm = viewModel()
        vm.state.test {
            atual()
            // O tornozelo E (594, 1728) está a 54 px do prumo; com tolerância 60 os dois "pegam".
            assertThat(vm.iniciarArraste(Ponto(560.0, 1728.0), 60.0)).isTrue()
            assertThat(atual().arrastando).isInstanceOf(AlvoArraste.PontoFoto::class.java)
        }
    }

    @Test
    fun `toque no vazio limpa a selecao`() = runTest {
        fotoAnalisada()
        val vm = viewModel()
        vm.state.test {
            atual()
            vm.tocar(tornozeloD, 20.0)
            assertThat(atual().selecionado).isEqualTo(TipoPonto.TORNOZELO_D)
            vm.tocar(Ponto(10.0, 10.0), 20.0)
            assertThat(atual().selecionado).isNull()
        }
    }

    @Test
    fun `marcacao guiada mostra o guia, marca e avanca para o proximo pendente`() = runTest {
        fotoAnalisada()
        val vm = viewModel()
        vm.state.test {
            val antes = atual().analise!!.fotoComPontos
            assertThat(antes.itensRevisao.filter { !it.marcado }.map { it.tipo })
                .containsExactly(TipoPonto.C7, TipoPonto.EIAS_D, TipoPonto.PROCESSO_ESPINHOSO).inOrder()

            vm.iniciarMarcacao(TipoPonto.C7)
            val marcando = atual()
            assertThat(marcando.ferramenta).isEqualTo(Ferramenta.MarcarPonto(TipoPonto.C7))
            assertThat(marcando.guia).isNotNull()

            vm.tocar(Ponto(540.0, 400.0), 20.0)
            val depois = atual()
            val c7 = pontoGravado(TipoPonto.C7)
            assertThat(c7.origem).isEqualTo(OrigemPonto.MANUAL)
            assertThat(c7.x).isWithin(1e-9).of(0.5)
            // Avançou sozinho para o próximo ponto simples pendente.
            assertThat(depois.ferramenta).isEqualTo(Ferramenta.MarcarPonto(TipoPonto.EIAS_D))

            vm.proximoPonto() // pula a EIAS: não há outro ponto simples pendente
            assertThat(atual().ferramenta).isEqualTo(Ferramenta.Nenhuma)
        }
    }

    @Test
    fun `coluna aceita varios toques ate concluir`() = runTest {
        fotoAnalisada()
        val vm = viewModel()
        vm.state.test {
            atual()
            vm.iniciarMarcacao(TipoPonto.PROCESSO_ESPINHOSO)
            repeat(3) { vm.tocar(Ponto(540.0, 500.0 + it * 100), 20.0) }
            assertThat(atual().ferramenta).isEqualTo(Ferramenta.MarcarPonto(TipoPonto.PROCESSO_ESPINHOSO))
            vm.fecharFerramenta()
            val item = atual().analise!!.fotoComPontos.itensRevisao.single { it.tipo == TipoPonto.PROCESSO_ESPINHOSO }
            assertThat(item.pontos.map { it.ordem }).containsExactly(0, 1, 2).inOrder()
        }
    }

    @Test
    fun `confirmar ponto de baixa confianca e remover ponto manual`() = runTest {
        fotoAnalisada()
        val vm = viewModel()
        vm.state.test {
            atual()
            vm.confirmar(pontoGravado(TipoPonto.TORNOZELO_D))
            assertThat(pontoGravado(TipoPonto.TORNOZELO_D).origem).isEqualTo(OrigemPonto.AJUSTADO)

            vm.iniciarMarcacao(TipoPonto.C7)
            vm.tocar(Ponto(540.0, 400.0), 20.0)
            vm.remover(pontoGravado(TipoPonto.C7))
            val itens = atual().analise!!.fotoComPontos.itensRevisao
            assertThat(itens.single { it.tipo == TipoPonto.C7 }.marcado).isFalse()
        }
    }

    @Test
    fun `avaliacao aprovada nao marca pontos`() = runTest {
        fotoAnalisada(avaliacaoId = 2)
        val vm = viewModel(avaliacaoId = 2)
        vm.state.test {
            atual()
            vm.iniciarMarcacao(TipoPonto.C7)
            assertThat(vm.state.value.ferramenta).isEqualTo(Ferramenta.Nenhuma)
            assertThat(vm.iniciarArraste(tornozeloD, 20.0)).isFalse()
        }
    }

    private companion object {
        val NECESSARIOS = listOf(
            TipoPonto.TORNOZELO_D, TipoPonto.TORNOZELO_E, TipoPonto.C7, TipoPonto.EIAS_D, TipoPonto.PROCESSO_ESPINHOSO,
        )
    }
}
