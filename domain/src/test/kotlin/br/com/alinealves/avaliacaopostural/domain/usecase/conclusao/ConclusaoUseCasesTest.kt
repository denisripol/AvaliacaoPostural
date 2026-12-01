package br.com.alinealves.avaliacaopostural.domain.usecase.conclusao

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
import br.com.alinealves.avaliacaopostural.domain.rules.Classificacao
import br.com.alinealves.avaliacaopostural.domain.usecase.medidas.ObservarResultadoAvaliacao
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.time.Instant

class ConclusaoUseCasesTest {

    private val relogio = RelogioFixo()
    private val avaliacoes = FakeAvaliacaoRepository(listOf(avaliacaoExemplo(id = 1, alunoId = 1)))
    private val conclusoes = FakeConclusaoRepository(avaliacoes)
    private val profissionais = FakeProfissionalRepository(Profissional("Ana Souza", "CREF 1234-G/SP"))
    private val observar = ObservarRevisao(
        ObservarResultadoAvaliacao(avaliacoes, FakeProtocoloRepository(), FakeAlunoRepository(listOf(alunoExemplo(id = 1))), FakeRegrasRepository()),
        conclusoes,
        profissionais,
    )
    private val decidir = DecidirAchado(avaliacoes, conclusoes)
    private val gerar = GerarTextoConclusao(TemplateConclusionWriter(), SalvarTextoConclusao(conclusoes))
    private val aprovar = AprovarAvaliacao(observar, conclusoes, relogio, FakeInfoApp("2.3.4"))

    private var fotoId = 0L

    /** Ombro D 10 px abaixo do E a 100 px: ~5,7° → moderado nas regras de exemplo. */
    private suspend fun fotoComDesnivel(confianca: Double = 0.9) {
        fotoId = avaliacoes.salvarFoto(
            FotoAvaliacao(avaliacaoId = 1, slot = 1, caminhoArquivo = "f", larguraPx = 1000, alturaPx = 1000, importadaEm = Instant.EPOCH)
        )
        avaliacoes.salvarPonto(PontoAnatomico(fotoId = fotoId, tipo = TipoPonto.OMBRO_D_CENTRO_ARTICULAR, x = 0.45, y = 0.31, confianca = confianca, origem = OrigemPonto.IA))
        avaliacoes.salvarPonto(PontoAnatomico(fotoId = fotoId, tipo = TipoPonto.OMBRO_E_CENTRO_ARTICULAR, x = 0.55, y = 0.30, confianca = 0.9, origem = OrigemPonto.IA))
    }

    private suspend fun revisao() = observar(1).first()!!
    private suspend fun item() = revisao().itens.first { it.tipo == TipoAchado.REGRA }

    @Test
    fun `aceitar marca a avaliacao em revisao`() = runTest {
        fotoComDesnivel()
        assertThat(item().pendente).isTrue()
        assertThat(decidir.aceitar(1, item())).isTrue()
        assertThat(item().status).isEqualTo(StatusAchado.ACEITO)
        assertThat(avaliacoes.buscar(1)!!.status).isEqualTo(StatusAvaliacao.EM_REVISAO)
    }

    @Test
    fun `editar, remover e desfazer`() = runTest {
        fotoComDesnivel()
        assertThat(decidir.editar(1, item(), "  Ombro direito mais baixo.  ")).isTrue()
        assertThat(item().status).isEqualTo(StatusAchado.EDITADO)
        assertThat(item().textoFinal).isEqualTo("Ombro direito mais baixo.")

        assertThat(decidir.editar(1, item(), "   ")).isFalse()
        // Editar de volta para a sugestão = aceitar.
        assertThat(decidir.editar(1, item(), item().textoSugerido)).isTrue()
        assertThat(item().status).isEqualTo(StatusAchado.ACEITO)

        decidir.remover(1, item())
        assertThat(item().status).isEqualTo(StatusAchado.REMOVIDO)
        decidir.desfazer(1, item())
        assertThat(item().status).isEqualTo(StatusAchado.SUGERIDO)
    }

    @Test
    fun `achado bloqueado nao pode ser aceito nem editado, so removido`() = runTest {
        fotoComDesnivel(confianca = 0.3)
        assertThat(item().bloqueado).isTrue()
        assertThat(decidir.aceitar(1, item())).isFalse()
        assertThat(decidir.editar(1, item(), "outro")).isFalse()
        assertThat(decidir.remover(1, item())).isTrue()
        assertThat(item().pendente).isFalse()
    }

    @Test
    fun `mover o ponto depois de aceitar exige decidir de novo`() = runTest {
        fotoComDesnivel()
        decidir.aceitar(1, item())
        val ombro = avaliacoes.pontos.value.getValue(fotoId).first { it.tipo == TipoPonto.OMBRO_D_CENTRO_ARTICULAR }
        // Leva para ~3° (leve): a frase sugerida muda.
        avaliacoes.salvarPonto(ombro.copy(y = 0.3053, origem = OrigemPonto.AJUSTADO))
        val i = item()
        assertThat(i.achado!!.classificacao).isEqualTo(Classificacao.LEVE)
        assertThat(i.desatualizado).isTrue()
        assertThat(i.pendente).isTrue()
    }

    @Test
    fun `observacoes do profissional`() = runTest {
        assertThat(decidir.adicionarObservacao(1, "  Relata dor lombar.  ")).isTrue()
        assertThat(decidir.adicionarObservacao(1, "Segunda")).isTrue()
        assertThat(decidir.adicionarObservacao(1, "")).isFalse()
        val obs = revisao().itens.filter { it.tipo == TipoAchado.OBSERVACAO }
        assertThat(obs.map { it.textoFinal }).containsExactly("Relata dor lombar.", "Segunda").inOrder()
        assertThat(obs.all { it.entraNaConclusao }).isTrue()

        decidir.editar(1, obs.first(), "Relata dor lombar ao fim do dia.")
        decidir.remover(1, obs.last())
        assertThat(revisao().itens.filter { it.tipo == TipoAchado.OBSERVACAO }.map { it.textoFinal })
            .containsExactly("Relata dor lombar ao fim do dia.")
    }

    @Test
    fun `gerar texto grava o rascunho`() = runTest {
        fotoComDesnivel()
        decidir.aceitar(1, item())
        val texto = gerar(1, revisao().itens)!!
        assertThat(texto).contains("ombro direito mais baixo")
        assertThat(avaliacoes.buscar(1)!!.conclusaoFinal).isEqualTo(texto)
    }

    @Test
    fun `aprovar com pendencias e recusado`() = runTest {
        fotoComDesnivel()
        profissionais.atual.value = null
        val r = aprovar(1) as AprovarAvaliacao.Resultado.ComPendencias
        assertThat(r.pendencias.map { it.tipo }).containsAtLeast(
            TipoPendencia.SEM_PROFISSIONAL, TipoPendencia.ITENS_PENDENTES, TipoPendencia.CONCLUSAO_VAZIA,
        )
        assertThat(avaliacoes.buscar(1)!!.status).isNotEqualTo(StatusAvaliacao.APROVADA)
    }

    @Test
    fun `aprovar grava profissional, versoes, decisoes e medidas e trava a avaliacao`() = runTest {
        fotoComDesnivel()
        decidir.aceitar(1, item())
        revisao().itens.filter { it.tipo == TipoAchado.PADRAO }.forEach { decidir.remover(1, it) }
        gerar(1, revisao().itens)

        assertThat(aprovar(1)).isEqualTo(AprovarAvaliacao.Resultado.Aprovada)

        val a = avaliacoes.buscar(1)!!
        assertThat(a.status).isEqualTo(StatusAvaliacao.APROVADA)
        assertThat(a.profissionalNome).isEqualTo("Ana Souza")
        assertThat(a.profissionalRegistro).isEqualTo("CREF 1234-G/SP")
        assertThat(a.aprovadaEm).isEqualTo(relogio.agora())
        assertThat(a.regrasVersao).isEqualTo("teste-1")
        assertThat(a.versaoApp).isEqualTo("2.3.4")

        val decisao = conclusoes.decisoes.value.single { it.tipo == TipoAchado.REGRA }
        assertThat(decisao.status).isEqualTo(StatusAchado.ACEITO)
        assertThat(decisao.regraId).isEqualTo("R_OMBROS")
        assertThat(decisao.classificacao).isEqualTo(Classificacao.MODERADO)
        assertThat(decisao.texto).contains("ombro direito mais baixo")
        assertThat(conclusoes.medidas.value.single().valor).isEqualTo(5.7)

        // Depois de aprovada, nada muda.
        assertThat(decidir.remover(1, item())).isFalse()
        assertThat(SalvarTextoConclusao(conclusoes)(1, "outro")).isFalse()
        assertThat(aprovar(1)).isInstanceOf(AprovarAvaliacao.Resultado.ComPendencias::class.java)
    }

    @Test
    fun `avaliacao inexistente`() = runTest {
        assertThat(aprovar(99)).isEqualTo(AprovarAvaliacao.Resultado.NaoEncontrada)
    }
}
