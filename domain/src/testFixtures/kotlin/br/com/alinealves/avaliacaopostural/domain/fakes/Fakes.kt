package br.com.alinealves.avaliacaopostural.domain.fakes

import br.com.alinealves.avaliacaopostural.domain.common.Relogio
import br.com.alinealves.avaliacaopostural.domain.model.Aluno
import br.com.alinealves.avaliacaopostural.domain.model.Avaliacao
import br.com.alinealves.avaliacaopostural.domain.model.CodigoMedida
import br.com.alinealves.avaliacaopostural.domain.model.FotoAvaliacao
import br.com.alinealves.avaliacaopostural.domain.geometry.Mascara
import br.com.alinealves.avaliacaopostural.domain.model.CamadaRecorte
import br.com.alinealves.avaliacaopostural.domain.model.CapturaAnalise
import br.com.alinealves.avaliacaopostural.domain.model.Lateralidade
import br.com.alinealves.avaliacaopostural.domain.model.OrigemPonto
import br.com.alinealves.avaliacaopostural.domain.model.PontoAnatomico
import br.com.alinealves.avaliacaopostural.domain.pose.AnalisadorImagem
import br.com.alinealves.avaliacaopostural.domain.pose.DeteccaoPose
import br.com.alinealves.avaliacaopostural.domain.pose.FalhaDeteccao
import br.com.alinealves.avaliacaopostural.domain.pose.LandmarkDetectado
import br.com.alinealves.avaliacaopostural.domain.pose.MetricasImagem
import br.com.alinealves.avaliacaopostural.domain.pose.PessoaDetectada
import br.com.alinealves.avaliacaopostural.domain.pose.PoseDetector
import br.com.alinealves.avaliacaopostural.domain.model.Profissional
import br.com.alinealves.avaliacaopostural.domain.model.Protocolo
import br.com.alinealves.avaliacaopostural.domain.model.RegraLinhaPrumo
import br.com.alinealves.avaliacaopostural.domain.model.ResumoAvaliacao
import br.com.alinealves.avaliacaopostural.domain.model.Sexo
import br.com.alinealves.avaliacaopostural.domain.model.SlotProtocolo
import br.com.alinealves.avaliacaopostural.domain.model.StatusAvaliacao
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto
import br.com.alinealves.avaliacaopostural.domain.model.Vista
import br.com.alinealves.avaliacaopostural.domain.repository.AlunoRepository
import br.com.alinealves.avaliacaopostural.domain.repository.ArmazenamentoRecortes
import br.com.alinealves.avaliacaopostural.domain.repository.RecorteRepository
import br.com.alinealves.avaliacaopostural.domain.repository.SegmentadorPessoa
import br.com.alinealves.avaliacaopostural.domain.repository.ArmazenamentoFotos
import br.com.alinealves.avaliacaopostural.domain.repository.AvaliacaoRepository
import br.com.alinealves.avaliacaopostural.domain.repository.FalhaImportacaoFoto
import br.com.alinealves.avaliacaopostural.domain.repository.FotoImportada
import br.com.alinealves.avaliacaopostural.domain.repository.ProfissionalRepository
import br.com.alinealves.avaliacaopostural.domain.repository.ProtocoloRepository
import br.com.alinealves.avaliacaopostural.domain.repository.RegrasRepository
import br.com.alinealves.avaliacaopostural.domain.repository.ConclusaoRepository
import br.com.alinealves.avaliacaopostural.domain.common.InfoApp
import br.com.alinealves.avaliacaopostural.domain.laudo.ArquivoLaudo
import br.com.alinealves.avaliacaopostural.domain.laudo.ConteudoLaudo
import br.com.alinealves.avaliacaopostural.domain.laudo.GeradorLaudo
import br.com.alinealves.avaliacaopostural.domain.laudo.OpcoesLaudo
import br.com.alinealves.avaliacaopostural.domain.model.Aprovacao
import br.com.alinealves.avaliacaopostural.domain.model.DecisaoAchado
import br.com.alinealves.avaliacaopostural.domain.model.MedidaRegistrada
import br.com.alinealves.avaliacaopostural.domain.model.Direcao
import br.com.alinealves.avaliacaopostural.domain.rules.Classificacao
import br.com.alinealves.avaliacaopostural.domain.rules.ConjuntoRegras
import br.com.alinealves.avaliacaopostural.domain.rules.Faixa
import br.com.alinealves.avaliacaopostural.domain.rules.Regra
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.time.Instant
import java.time.LocalDate

/** Relógio fixo para testes: 2026-12-01 12:00 UTC. */
class RelogioFixo(
    var instante: Instant = Instant.parse("2026-12-01T12:00:00Z"),
    var data: LocalDate = LocalDate.of(2026, 12, 1),
) : Relogio {
    override fun agora(): Instant = instante
    override fun hoje(): LocalDate = data
}

class FakeAlunoRepository(iniciais: List<Aluno> = emptyList()) : AlunoRepository {
    private var proximoId = (iniciais.maxOfOrNull { it.id } ?: 0) + 1
    val alunos = MutableStateFlow(iniciais.associateBy { it.id })

    override fun observarTodos(): Flow<List<Aluno>> =
        alunos.map { mapa -> mapa.values.sortedBy { it.nome.lowercase() } }

    override fun observarPorId(id: Long): Flow<Aluno?> = alunos.map { it[id] }

    override suspend fun buscarPorId(id: Long): Aluno? = alunos.value[id]

    override suspend fun salvar(aluno: Aluno): Long {
        val id = if (aluno.id == 0L) proximoId++ else aluno.id
        alunos.update { it + (id to aluno.copy(id = id)) }
        return id
    }

    override suspend fun excluir(id: Long) {
        alunos.update { it - id }
    }
}

class FakeProfissionalRepository(inicial: Profissional? = null) : ProfissionalRepository {
    val atual = MutableStateFlow(inicial)
    override fun observar(): Flow<Profissional?> = atual
    override suspend fun salvar(profissional: Profissional) {
        atual.value = profissional
    }
}

class FakeAvaliacaoRepository(iniciais: List<Avaliacao> = emptyList()) : AvaliacaoRepository {
    private var proximoId = (iniciais.maxOfOrNull { it.id } ?: 0) + 1
    private var proximoFotoId = 1L
    val avaliacoes = MutableStateFlow(iniciais.associateBy { it.id })
    /** Chave: avaliacaoId to slot. */
    val fotos = MutableStateFlow<Map<Pair<Long, Int>, FotoAvaliacao>>(emptyMap())
    var falharAoSalvarFoto = false

    override fun observarPorAluno(alunoId: Long): Flow<List<ResumoAvaliacao>> =
        combine(avaliacoes, fotos) { avs, fs ->
            avs.values.filter { it.alunoId == alunoId }
                .sortedByDescending { it.data }
                .map { a -> ResumoAvaliacao(a, fs.keys.count { it.first == a.id }) }
        }

    override fun observarUltimaAvaliacaoPorAluno(): Flow<Map<Long, Instant>> =
        avaliacoes.map { avs -> avs.values.groupBy { it.alunoId }.mapValues { (_, l) -> l.maxOf { it.data } } }

    override fun observar(id: Long): Flow<Avaliacao?> = avaliacoes.map { it[id] }

    override suspend fun buscar(id: Long): Avaliacao? = avaliacoes.value[id]

    override suspend fun criar(avaliacao: Avaliacao): Long {
        val id = proximoId++
        avaliacoes.update { it + (id to avaliacao.copy(id = id)) }
        return id
    }

    override suspend fun excluir(id: Long) {
        avaliacoes.update { it - id }
        fotos.update { m -> m.filterKeys { it.first != id } }
        cascataPontos()
    }

    override suspend fun idsPorAluno(alunoId: Long): List<Long> =
        avaliacoes.value.values.filter { it.alunoId == alunoId }.map { it.id }

    override fun observarFotos(avaliacaoId: Long): Flow<List<FotoAvaliacao>> =
        fotos.map { m -> m.values.filter { it.avaliacaoId == avaliacaoId }.sortedBy { it.slot } }

    override suspend fun buscarFoto(avaliacaoId: Long, slot: Int): FotoAvaliacao? = fotos.value[avaliacaoId to slot]

    override fun observarFoto(avaliacaoId: Long, slot: Int): Flow<FotoAvaliacao?> =
        fotos.map { it[avaliacaoId to slot] }

    override suspend fun salvarFoto(foto: FotoAvaliacao): Long {
        check(!falharAoSalvarFoto) { "falha simulada" }
        val id = proximoFotoId++
        fotos.update { it + ((foto.avaliacaoId to foto.slot) to foto.copy(id = id)) }
        cascataPontos()
        return id
    }

    override suspend fun removerFoto(avaliacaoId: Long, slot: Int) {
        fotos.update { it - (avaliacaoId to slot) }
        cascataPontos()
    }

    /** fotoId -> pontos */
    val pontos = MutableStateFlow<Map<Long, List<PontoAnatomico>>>(emptyMap())

    override fun observarPontos(fotoId: Long): Flow<List<PontoAnatomico>> = pontos.map { it[fotoId].orEmpty() }

    override suspend fun salvarAnalise(foto: FotoAvaliacao, pontosIa: List<PontoAnatomico>): Boolean {
        val atual = fotos.value[foto.avaliacaoId to foto.slot]
        if (atual == null || atual.id != foto.id || atual.caminhoArquivo != foto.caminhoArquivo) return false
        fotos.update { it + ((foto.avaliacaoId to foto.slot) to foto) }
        val mantidos = pontos.value[foto.id].orEmpty().filter { it.origem != OrigemPonto.IA }
        // Como o banco: cada ponto inserido ganha um id novo.
        val inseridos = pontosIa.map { it.copy(id = proximoPontoId++, fotoId = foto.id) }
        pontos.update { it + (foto.id to (mantidos + inseridos)) }
        return true
    }

    override suspend fun salvarAjustesSimetrografo(foto: FotoAvaliacao): Boolean {
        val atual = fotos.value[foto.avaliacaoId to foto.slot]
        if (atual == null || atual.id != foto.id || atual.caminhoArquivo != foto.caminhoArquivo) return false
        fotos.update {
            it + ((foto.avaliacaoId to foto.slot) to atual.copy(
                rotacaoCorrecao = foto.rotacaoCorrecao,
                linhaPrumoX = foto.linhaPrumoX,
                topoCabecaY = foto.topoCabecaY,
                baseY = foto.baseY,
            ))
        }
        return true
    }

    private var proximoPontoId = 1_000L

    override suspend fun salvarPonto(ponto: PontoAnatomico): Long {
        val id = if (ponto.id == 0L) proximoPontoId++ else ponto.id
        val salvo = ponto.copy(id = id)
        pontos.update { m ->
            val lista = m[ponto.fotoId].orEmpty().filter { it.id != id } + salvo
            m + (ponto.fotoId to lista)
        }
        return id
    }

    override suspend fun removerPonto(pontoId: Long) {
        pontos.update { m -> m.mapValues { (_, lista) -> lista.filter { it.id != pontoId } } }
    }

    /** Simula ON DELETE CASCADE: pontos de fotos que não existem mais somem. */
    private fun cascataPontos() {
        val ids = fotos.value.values.map { it.id }.toSet()
        pontos.update { m -> m.filterKeys { it in ids } }
    }
}

class FakePoseDetector(
    var deteccao: DeteccaoPose = DeteccaoPose(listOf(pessoaExemplo())),
    var falha: String? = null,
) : PoseDetector {
    override val versaoModelo = "modelo-teste v1"
    var chamadas = 0
    override suspend fun detectar(foto: FotoAvaliacao): DeteccaoPose {
        chamadas++
        falha?.let { throw FalhaDeteccao(it) }
        return deteccao
    }
}

class FakeAnalisadorImagem(
    var metricas: MetricasImagem = MetricasImagem(brilhoMedio = 0.5, nitidez = 200.0),
) : AnalisadorImagem {
    override suspend fun metricas(foto: FotoAvaliacao): MetricasImagem = metricas
}

/**
 * Pessoa sintética em pé, vista anterior, com os 33 landmarks do MediaPipe.
 * Lado ESQUERDO do aluno aparece à DIREITA da imagem (x maior).
 */
fun pessoaExemplo(
    confianca: Double = 0.95,
    centroX: Double = 0.5,
    escala: Double = 1.0,
    deslocY: Double = 0.0,
): PessoaDetectada {
    val modelo = mapOf(
        0 to (0.50 to 0.12),
        1 to (0.51 to 0.10), 2 to (0.52 to 0.10), 3 to (0.53 to 0.10),
        4 to (0.49 to 0.10), 5 to (0.48 to 0.10), 6 to (0.47 to 0.10),
        7 to (0.54 to 0.11), 8 to (0.46 to 0.11),
        9 to (0.51 to 0.14), 10 to (0.49 to 0.14),
        11 to (0.58 to 0.25), 12 to (0.42 to 0.25),
        13 to (0.60 to 0.40), 14 to (0.40 to 0.40),
        15 to (0.61 to 0.52), 16 to (0.39 to 0.52),
        17 to (0.61 to 0.55), 18 to (0.39 to 0.55),
        19 to (0.61 to 0.56), 20 to (0.39 to 0.56),
        21 to (0.60 to 0.55), 22 to (0.40 to 0.55),
        23 to (0.55 to 0.52), 24 to (0.45 to 0.52),
        25 to (0.55 to 0.72), 26 to (0.45 to 0.72),
        27 to (0.55 to 0.90), 28 to (0.45 to 0.90),
        29 to (0.55 to 0.93), 30 to (0.45 to 0.93),
        31 to (0.56 to 0.95), 32 to (0.44 to 0.95),
    )
    return PessoaDetectada(
        modelo.map { (i, xy) ->
            LandmarkDetectado(
                indice = i,
                x = centroX + (xy.first - 0.5) * escala,
                y = xy.second * escala + deslocY,
                visibilidade = confianca,
                presenca = confianca,
            )
        }.sortedBy { it.indice }
    )
}

class FakeArmazenamentoFotos(
    var largura: Int = 1080,
    var altura: Int = 1920,
) : ArmazenamentoFotos {
    val arquivos = mutableSetOf<String>()
    val avaliacoesExcluidas = mutableListOf<Long>()
    var falha: FalhaImportacaoFoto.Motivo? = null
    private var contador = 0

    override suspend fun importar(origem: String, avaliacaoId: Long, slot: Int): FotoImportada {
        falha?.let { throw FalhaImportacaoFoto(it) }
        val caminho = "fotos/$avaliacaoId/slot${slot}_${++contador}.enc"
        arquivos += caminho
        return FotoImportada(caminho, largura, altura)
    }

    override suspend fun excluir(caminho: String) {
        arquivos -= caminho
    }

    override suspend fun excluirDaAvaliacao(avaliacaoId: Long) {
        avaliacoesExcluidas += avaliacaoId
        arquivos.removeAll { it.startsWith("fotos/$avaliacaoId/") }
    }
}

class FakeProtocoloRepository(var protocolo: Protocolo = protocoloExemplo()) : ProtocoloRepository {
    override suspend fun carregarPadrao(): Protocolo = protocolo
}

fun protocoloExemplo(): Protocolo {
    val vistas = listOf(
        Vista.ANTERIOR, Vista.POSTERIOR, Vista.LATERAL_D, Vista.LATERAL_E,
        Vista.ADAMS, Vista.OUTRA, Vista.OUTRA, Vista.OUTRA,
    )
    return Protocolo(
        versao = "1.0.0-teste",
        slots = vistas.mapIndexed { i, vista ->
            SlotProtocolo(
                id = i + 1,
                nome = "Slot ${i + 1}",
                vista = vista,
                instrucoesDeFoto = "Instruções ${i + 1}",
                pontosNecessarios = if (i == 0) listOf(TipoPonto.OMBRO_D_CENTRO_ARTICULAR) else emptyList(),
                medidas = if (i == 0) listOf(CodigoMedida.DESNIVEL_OMBROS) else emptyList(),
                regraLinhaPrumo = RegraLinhaPrumo.NENHUMA,
            )
        },
    )
}

/** Usa o [FakeAvaliacaoRepository] para status/texto, como o banco faz com a tabela avaliacao. */
class FakeConclusaoRepository(private val avaliacoes: FakeAvaliacaoRepository) : ConclusaoRepository {
    val decisoes = MutableStateFlow<List<DecisaoAchado>>(emptyList())
    val medidas = MutableStateFlow<List<MedidaRegistrada>>(emptyList())
    private var proximoId = 1L

    override fun observarDecisoes(avaliacaoId: Long): Flow<List<DecisaoAchado>> =
        decisoes.map { l -> l.filter { it.avaliacaoId == avaliacaoId } }

    override suspend fun salvarDecisao(decisao: DecisaoAchado) {
        decisoes.update { l ->
            val existente = l.firstOrNull { it.avaliacaoId == decisao.avaliacaoId && it.chave == decisao.chave }
            l.filterNot { it === existente } + decisao.copy(id = existente?.id ?: proximoId++)
        }
    }

    override suspend fun removerDecisao(avaliacaoId: Long, chave: String) {
        decisoes.update { l -> l.filterNot { it.avaliacaoId == avaliacaoId && it.chave == chave } }
    }

    override suspend fun salvarTextoConclusao(avaliacaoId: Long, texto: String): Boolean {
        val a = avaliacoes.avaliacoes.value[avaliacaoId] ?: return false
        if (!a.editavel) return false
        avaliacoes.avaliacoes.update { it + (avaliacaoId to a.copy(conclusaoFinal = texto)) }
        return true
    }

    override suspend fun marcarEmRevisao(avaliacaoId: Long) {
        val a = avaliacoes.avaliacoes.value[avaliacaoId] ?: return
        if (a.status == StatusAvaliacao.RASCUNHO) {
            avaliacoes.avaliacoes.update { it + (avaliacaoId to a.copy(status = StatusAvaliacao.EM_REVISAO)) }
        }
    }

    override suspend fun aprovar(aprovacao: Aprovacao): Boolean {
        val id = aprovacao.avaliacao.id
        val atual = avaliacoes.avaliacoes.value[id] ?: return false
        if (!atual.editavel) return false
        avaliacoes.avaliacoes.update { it + (id to aprovacao.avaliacao) }
        decisoes.update { l -> l.filterNot { it.avaliacaoId == id } + aprovacao.decisoes }
        medidas.update { l -> l.filterNot { it.avaliacaoId == id } + aprovacao.medidas }
        return true
    }

    override fun observarMedidasRegistradas(avaliacaoId: Long): Flow<List<MedidaRegistrada>> =
        medidas.map { l -> l.filter { it.avaliacaoId == avaliacaoId } }
}

class FakeGeradorLaudo : GeradorLaudo {
    var ultimo: ConteudoLaudo? = null
    var ultimasOpcoes: OpcoesLaudo? = null
    var falha: Exception? = null

    override suspend fun gerar(conteudo: ConteudoLaudo, opcoes: OpcoesLaudo): ArquivoLaudo {
        falha?.let { throw it }
        ultimo = conteudo
        ultimasOpcoes = opcoes
        return ArquivoLaudo("/tmp/laudo_${conteudo.avaliacao.id}.pdf", "avaliacao_postural.pdf", 3 + conteudo.fotos.size)
    }
}

class FakeInfoApp(override val versaoApp: String = "1.0-teste") : InfoApp

class FakeRegrasRepository(var regras: ConjuntoRegras = regrasExemplo()) : RegrasRepository {
    var falha: Exception? = null
    override suspend fun carregar(): ConjuntoRegras {
        falha?.let { throw it }
        return regras
    }
}

/** Regras de teste: desnível de ombros normal < 2°, leve < 4°, moderado < 6°, acentuado ≥ 6°. */
fun regrasExemplo(): ConjuntoRegras = ConjuntoRegras(
    versao = "teste-1",
    revisar = true,
    regras = listOf(
        Regra(
            id = "R_OMBROS",
            medida = CodigoMedida.DESNIVEL_OMBROS,
            faixas = listOf(
                Faixa(Classificacao.NORMAL, null, 2.0),
                Faixa(Classificacao.LEVE, 2.0, 4.0),
                Faixa(Classificacao.MODERADO, 4.0, 6.0),
                Faixa(Classificacao.ACENTUADO, 6.0, null),
            ),
            texto = "Observa-se desnível de ombros ({valor}, {classificacao}).",
            textosPorDirecao = mapOf(Direcao.DIREITA to "Observa-se ombro direito mais baixo ({valor}, {classificacao})."),
            fonte = "teste",
            revisar = true,
        ),
    ),
    padroes = emptyList(),
)

fun alunoExemplo(
    id: Long = 0,
    nome: String = "Maria Silva",
    dataNascimento: LocalDate = LocalDate.of(1990, 5, 20),
    sexo: Sexo = Sexo.FEMININO,
    alturaCm: Double = 165.0,
    pesoKg: Double = 60.5,
    lateralidade: Lateralidade = Lateralidade.DESTRO,
    observacoes: String = "",
    criadoEm: Instant = Instant.parse("2026-01-10T10:00:00Z"),
) = Aluno(id, nome, dataNascimento, sexo, alturaCm, pesoKg, lateralidade, observacoes, criadoEm)

fun avaliacaoExemplo(
    id: Long = 0,
    alunoId: Long = 1,
    data: Instant = Instant.parse("2026-11-20T14:00:00Z"),
    status: StatusAvaliacao = StatusAvaliacao.RASCUNHO,
) = Avaliacao(
    id = id,
    alunoId = alunoId,
    data = data,
    status = status,
    protocoloVersao = "1.0.0-teste",
    consentimentoEm = data,
    consentimentoVersao = "1",
)

class FakeRecorteRepository : RecorteRepository {
    private var proximoId = 1L
    val camadas = MutableStateFlow<Map<Long, CamadaRecorte>>(emptyMap())
    val capturas = MutableStateFlow<List<CapturaAnalise>>(emptyList())

    override fun observarCamadas(fotoId: Long): Flow<List<CamadaRecorte>> =
        camadas.map { m -> m.values.filter { it.fotoId == fotoId }.sortedBy { it.ordem } }

    override suspend fun salvarCamada(camada: CamadaRecorte): Long {
        val id = if (camada.id == 0L) proximoId++ else camada.id
        camadas.update { it + (id to camada.copy(id = id)) }
        return id
    }

    override suspend fun removerCamada(id: Long) = camadas.update { it - id }

    override fun observarCapturas(avaliacaoId: Long): Flow<List<CapturaAnalise>> =
        capturas.map { l -> l.filter { it.avaliacaoId == avaliacaoId } }

    override suspend fun salvarCaptura(captura: CapturaAnalise): Long {
        val id = proximoId++
        capturas.update { it + captura.copy(id = id) }
        return id
    }
}

class FakeArmazenamentoRecortes : ArmazenamentoRecortes {
    val arquivos = mutableMapOf<String, Mascara>()
    val capturas = mutableMapOf<String, ByteArray>()

    override suspend fun salvarMascara(foto: FotoAvaliacao, nome: String, mascara: Mascara): String {
        val caminho = "${foto.caminhoArquivo}.mascaras/$nome.msk.enc"
        arquivos[caminho] = mascara.copia()
        return caminho
    }

    override suspend fun lerMascara(caminho: String): Mascara? = arquivos[caminho]?.copia()

    override fun caminhoPessoa(foto: FotoAvaliacao) = "${foto.caminhoArquivo}.mascaras/pessoa.msk.enc"

    override suspend fun excluir(caminho: String) {
        arquivos.remove(caminho)
    }

    override suspend fun salvarCaptura(avaliacaoId: Long, jpeg: ByteArray): String {
        val caminho = "fotos/$avaliacaoId/capturas/${capturas.size + 1}.jpg.enc"
        capturas[caminho] = jpeg
        return caminho
    }
}

/** Devolve um retângulo cobrindo a área entre os pontos (pessoa "chapada"), ou [mascara] se definida. */
class FakeSegmentador(var mascara: Mascara? = null, var falha: String? = null) : SegmentadorPessoa {
    override val versaoModelo = "segmentador-teste"
    var chamadas = 0
    override suspend fun segmentar(foto: FotoAvaliacao, pontos: List<PontoAnatomico>): Mascara {
        chamadas++
        falha?.let { throw FalhaDeteccao(it) }
        mascara?.let { return it }
        val xs = pontos.map { (it.x * foto.larguraPx).toInt() }
        val ys = pontos.map { (it.y * foto.alturaPx).toInt() }
        val x0 = xs.min() - 20
        val y0 = ys.min() - 60
        val w = xs.max() + 20 - x0
        val h = ys.max() + 10 - y0
        return Mascara(w, h, x0, y0, ByteArray(w * h) { 255.toByte() })
    }
}
