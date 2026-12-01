package br.com.alinealves.avaliacaopostural.domain.fakes

import br.com.alinealves.avaliacaopostural.domain.common.Relogio
import br.com.alinealves.avaliacaopostural.domain.model.Aluno
import br.com.alinealves.avaliacaopostural.domain.model.Avaliacao
import br.com.alinealves.avaliacaopostural.domain.model.CodigoMedida
import br.com.alinealves.avaliacaopostural.domain.model.FotoAvaliacao
import br.com.alinealves.avaliacaopostural.domain.model.Lateralidade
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
import br.com.alinealves.avaliacaopostural.domain.repository.ArmazenamentoFotos
import br.com.alinealves.avaliacaopostural.domain.repository.AvaliacaoRepository
import br.com.alinealves.avaliacaopostural.domain.repository.FalhaImportacaoFoto
import br.com.alinealves.avaliacaopostural.domain.repository.FotoImportada
import br.com.alinealves.avaliacaopostural.domain.repository.ProfissionalRepository
import br.com.alinealves.avaliacaopostural.domain.repository.ProtocoloRepository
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
    }

    override suspend fun idsPorAluno(alunoId: Long): List<Long> =
        avaliacoes.value.values.filter { it.alunoId == alunoId }.map { it.id }

    override fun observarFotos(avaliacaoId: Long): Flow<List<FotoAvaliacao>> =
        fotos.map { m -> m.values.filter { it.avaliacaoId == avaliacaoId }.sortedBy { it.slot } }

    override suspend fun buscarFoto(avaliacaoId: Long, slot: Int): FotoAvaliacao? = fotos.value[avaliacaoId to slot]

    override suspend fun salvarFoto(foto: FotoAvaliacao): Long {
        check(!falharAoSalvarFoto) { "falha simulada" }
        val id = proximoFotoId++
        fotos.update { it + ((foto.avaliacaoId to foto.slot) to foto.copy(id = id)) }
        return id
    }

    override suspend fun removerFoto(avaliacaoId: Long, slot: Int) {
        fotos.update { it - (avaliacaoId to slot) }
    }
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
