package br.com.alinealves.avaliacaopostural.domain.usecase.laudo

import br.com.alinealves.avaliacaopostural.domain.conclusion.TemplateConclusionWriter
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeAlunoRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeAvaliacaoRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeConclusaoRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeGeradorLaudo
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeInfoApp
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeProfissionalRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeProtocoloRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeRecorteRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeRegrasRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.RelogioFixo
import br.com.alinealves.avaliacaopostural.domain.fakes.alunoExemplo
import br.com.alinealves.avaliacaopostural.domain.fakes.avaliacaoExemplo
import br.com.alinealves.avaliacaopostural.domain.laudo.OpcoesLaudo
import br.com.alinealves.avaliacaopostural.domain.laudo.RegiaoRosto
import br.com.alinealves.avaliacaopostural.domain.model.CapturaAnalise
import br.com.alinealves.avaliacaopostural.domain.model.CodigoMedida
import br.com.alinealves.avaliacaopostural.domain.model.ComponenteMedida
import br.com.alinealves.avaliacaopostural.domain.model.Direcao
import br.com.alinealves.avaliacaopostural.domain.model.FotoAvaliacao
import br.com.alinealves.avaliacaopostural.domain.model.MedidaRegistrada
import br.com.alinealves.avaliacaopostural.domain.model.OrigemPonto
import br.com.alinealves.avaliacaopostural.domain.model.PontoAnatomico
import br.com.alinealves.avaliacaopostural.domain.model.Profissional
import br.com.alinealves.avaliacaopostural.domain.model.StatusAvaliacao
import br.com.alinealves.avaliacaopostural.domain.model.TipoAchado
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto
import br.com.alinealves.avaliacaopostural.domain.model.UnidadeMedida
import br.com.alinealves.avaliacaopostural.domain.model.Vista
import br.com.alinealves.avaliacaopostural.domain.rules.Classificacao
import br.com.alinealves.avaliacaopostural.domain.usecase.conclusao.AprovarAvaliacao
import br.com.alinealves.avaliacaopostural.domain.usecase.conclusao.DecidirAchado
import br.com.alinealves.avaliacaopostural.domain.usecase.conclusao.GerarTextoConclusao
import br.com.alinealves.avaliacaopostural.domain.usecase.conclusao.ObservarRevisao
import br.com.alinealves.avaliacaopostural.domain.usecase.conclusao.SalvarTextoConclusao
import br.com.alinealves.avaliacaopostural.domain.usecase.medidas.ObservarResultadoAvaliacao
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

class LaudoUseCasesTest {

    private val avaliacoes = FakeAvaliacaoRepository(
        listOf(
            avaliacaoExemplo(id = 1, alunoId = 1, data = Instant.parse("2026-01-10T12:00:00Z")),
            avaliacaoExemplo(id = 2, alunoId = 1, data = Instant.parse("2026-06-10T12:00:00Z")),
        )
    )
    private val alunos = FakeAlunoRepository(listOf(alunoExemplo(id = 1, dataNascimento = LocalDate.of(1990, 6, 15))))
    private val protocolos = FakeProtocoloRepository()
    private val conclusoes = FakeConclusaoRepository(avaliacoes)
    private val recortes = FakeRecorteRepository()
    private val gerador = FakeGeradorLaudo()
    private val gerarLaudo = GerarLaudo(avaliacoes, alunos, protocolos, conclusoes, recortes, gerador)
    private val observar = ObservarRevisao(
        ObservarResultadoAvaliacao(avaliacoes, protocolos, alunos, FakeRegrasRepository()),
        conclusoes,
        FakeProfissionalRepository(Profissional("Ana Souza", "CREF 1234-G/SP")),
    )

    /** Ombros com desnível (dy px em 100 px), decide tudo, gera texto e aprova. */
    private suspend fun avaliacaoAprovada(id: Long, dy: Double) {
        val fotoId = avaliacoes.salvarFoto(
            FotoAvaliacao(
                avaliacaoId = id, slot = 1, caminhoArquivo = "f$id", larguraPx = 1000, alturaPx = 1000,
                importadaEm = Instant.EPOCH, modeloPose = "pose v1",
            )
        )
        avaliacoes.salvarPonto(PontoAnatomico(fotoId = fotoId, tipo = TipoPonto.OMBRO_D_CENTRO_ARTICULAR, x = 0.45, y = 0.30 + dy / 1000, confianca = 0.9, origem = OrigemPonto.IA))
        avaliacoes.salvarPonto(PontoAnatomico(fotoId = fotoId, tipo = TipoPonto.OMBRO_E_CENTRO_ARTICULAR, x = 0.55, y = 0.30, confianca = 0.9, origem = OrigemPonto.IA))
        val decidir = DecidirAchado(avaliacoes, conclusoes)
        observar(id).first()!!.itens.filter { it.tipo != TipoAchado.OBSERVACAO }.forEach { decidir.aceitar(id, it) }
        GerarTextoConclusao(TemplateConclusionWriter(), SalvarTextoConclusao(conclusoes))(id, observar(id).first()!!.itens)
        val r = AprovarAvaliacao(observar, conclusoes, RelogioFixo(), FakeInfoApp())(id)
        assertThat(r).isEqualTo(AprovarAvaliacao.Resultado.Aprovada)
    }

    // ---------- laudo ----------

    @Test
    fun `laudo so para avaliacao aprovada`() = runTest {
        assertThat(gerarLaudo(1, OpcoesLaudo())).isEqualTo(GerarLaudo.Resultado.NaoAprovada)
        assertThat(gerador.ultimo).isNull()
        assertThat(gerarLaudo(99, OpcoesLaudo())).isEqualTo(GerarLaudo.Resultado.NaoEncontrada)
    }

    @Test
    fun `conteudo do laudo usa as medidas registradas na aprovacao`() = runTest {
        avaliacaoAprovada(1, dy = 10.0)
        recortes.salvarCaptura(CapturaAnalise(avaliacaoId = 1, fotoId = null, caminho = "c", legenda = "Ombros", criadaEm = Instant.EPOCH))

        val r = gerarLaudo(1, OpcoesLaudo(borrarRosto = true), ZoneOffset.UTC)
        assertThat(r).isInstanceOf(GerarLaudo.Resultado.Gerado::class.java)
        val c = gerador.ultimo!!
        assertThat(c.avaliacao.status).isEqualTo(StatusAvaliacao.APROVADA)
        assertThat(c.idadeNaAvaliacao).isEqualTo(35) // 15/06/1990 → 10/01/2026
        assertThat(c.fotos.single().medidas.single().valor).isEqualTo(5.7)
        assertThat(c.fotos.single().simetrografo.larguraPx).isEqualTo(1000)
        assertThat(c.capturas.single().legenda).isEqualTo("Ombros")
        assertThat(c.modelosPose).containsExactly("pose v1")
        assertThat(gerador.ultimasOpcoes!!.borrarRosto).isTrue()
    }

    @Test
    fun `sem capturas quando o profissional nao quer`() = runTest {
        avaliacaoAprovada(1, dy = 10.0)
        recortes.salvarCaptura(CapturaAnalise(avaliacaoId = 1, fotoId = null, caminho = "c", legenda = "x", criadaEm = Instant.EPOCH))
        gerarLaudo(1, OpcoesLaudo(incluirCapturas = false))
        assertThat(gerador.ultimo!!.capturas).isEmpty()
    }

    @Test
    fun `falha do gerador vira resultado`() = runTest {
        avaliacaoAprovada(1, dy = 10.0)
        gerador.falha = IllegalStateException("sem espaço")
        assertThat(gerarLaudo(1, OpcoesLaudo())).isEqualTo(GerarLaudo.Resultado.Falha("sem espaço"))
    }

    // ---------- rosto ----------

    private fun ponto(tipo: TipoPonto, x: Double, y: Double) =
        PontoAnatomico(fotoId = 1, tipo = tipo, x = x, y = y, confianca = 0.9, origem = OrigemPonto.IA)

    @Test
    fun `regiao do rosto cobre os pontos da face com folga`() {
        val pontos = listOf(
            ponto(TipoPonto.NARIZ, 0.50, 0.12), ponto(TipoPonto.OLHO_D, 0.48, 0.10), ponto(TipoPonto.OLHO_E, 0.52, 0.10),
            ponto(TipoPonto.ORELHA_D, 0.46, 0.11), ponto(TipoPonto.ORELHA_E, 0.54, 0.11),
            ponto(TipoPonto.TORNOZELO_D, 0.45, 0.90),
        )
        val r = RegiaoRosto.estimar(pontos, 1000, 2000)!!
        // Pontos da face em x 460..540 e y 200..240.
        assertThat(r.x0).isLessThan(460.0)
        assertThat(r.x1).isGreaterThan(540.0)
        assertThat(r.y0).isLessThan(200.0 - 50) // testa
        assertThat(r.y1).isGreaterThan(240.0 + 30) // queixo
        assertThat(r.y1).isLessThan(500.0) // não desce até o tronco
    }

    @Test
    fun `regiao do rosto limitada a imagem e exige dois pontos`() {
        val r = RegiaoRosto.estimar(listOf(ponto(TipoPonto.NARIZ, 0.5, 0.01), ponto(TipoPonto.OLHO_D, 0.49, 0.0)), 1000, 2000)!!
        assertThat(r.y0).isEqualTo(0.0)
        assertThat(RegiaoRosto.estimar(listOf(ponto(TipoPonto.NARIZ, 0.5, 0.1)), 1000, 2000)).isNull()
    }

    // ---------- comparação ----------

    private fun medida(vista: Vista, codigo: CodigoMedida, valor: Double?, direcao: Direcao?, classe: Classificacao?, comp: ComponenteMedida = ComponenteMedida.UNICO) =
        MedidaRegistrada(
            avaliacaoId = 0, slot = 1, vista = vista, codigo = codigo, componente = comp, unidade = UnidadeMedida.GRAUS,
            valor = valor, direcao = direcao, valorCm = null, classificacao = classe, regraId = null, origem = null,
            aproximada = false, motivo = null,
        )

    @Test
    fun `comparacao junta pela vista, medida e componente`() {
        val a = listOf(
            medida(Vista.ANTERIOR, CodigoMedida.DESNIVEL_OMBROS, 4.5, Direcao.DIREITA, Classificacao.MODERADO),
            medida(Vista.ANTERIOR, CodigoMedida.ALINHAMENTO_JOELHOS, 6.0, Direcao.VALGO, Classificacao.LEVE, ComponenteMedida.DIREITO),
        )
        val b = listOf(
            medida(Vista.ANTERIOR, CodigoMedida.DESNIVEL_OMBROS, 1.2, Direcao.ESQUERDA, Classificacao.NORMAL),
            medida(Vista.LATERAL_D, CodigoMedida.ANTERIORIZACAO_CABECA, 48.0, null, Classificacao.LEVE),
        )
        val linhas = ComparacaoAvaliacoes.comparar(a, b)
        assertThat(linhas.map { it.vista to it.codigo }).containsExactly(
            Vista.ANTERIOR to CodigoMedida.DESNIVEL_OMBROS,
            Vista.ANTERIOR to CodigoMedida.ALINHAMENTO_JOELHOS,
            Vista.LATERAL_D to CodigoMedida.ANTERIORIZACAO_CABECA,
        ).inOrder()
        val ombros = linhas.first()
        assertThat(ombros.diferenca).isEqualTo(-3.3)
        assertThat(ombros.sentidoMudou).isTrue()
        assertThat(ombros.variacaoClassificacao).isEqualTo(-2)
        assertThat(linhas[1].b).isNull()
        assertThat(linhas[1].diferenca).isNull()
        assertThat(linhas[2].a).isNull()
    }

    @Test
    fun `comparar duas avaliacoes aprovadas do aluno`() = runTest {
        avaliacaoAprovada(1, dy = 10.0)
        avaliacaoAprovada(2, dy = 3.0)
        // Ordem dos argumentos não importa: A é sempre a mais antiga.
        val c = CompararAvaliacoes(avaliacoes, conclusoes)(2, 1)!!
        assertThat(c.a.id).isEqualTo(1)
        assertThat(c.b.id).isEqualTo(2)
        val linha = c.linhas.single()
        assertThat(linha.a!!.valor).isEqualTo(5.7)
        assertThat(linha.b!!.valor).isEqualTo(1.7)
        assertThat(linha.diferenca).isEqualTo(-4.0)
        assertThat(c.fotosA.getValue(Vista.ANTERIOR).caminhoArquivo).isEqualTo("f1")
        assertThat(c.fotosB.getValue(Vista.ANTERIOR).caminhoArquivo).isEqualTo("f2")
        assertThat(ObservarAvaliacoesAprovadas(avaliacoes)(1).first().map { it.id }).containsExactly(2L, 1L).inOrder()
    }

    @Test
    fun `nao compara avaliacao nao aprovada`() = runTest {
        avaliacaoAprovada(1, dy = 10.0)
        assertThat(CompararAvaliacoes(avaliacoes, conclusoes)(1, 2)).isNull()
    }
}
