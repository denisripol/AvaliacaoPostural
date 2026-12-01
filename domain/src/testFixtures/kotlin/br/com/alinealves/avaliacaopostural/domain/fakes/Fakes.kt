package br.com.alinealves.avaliacaopostural.domain.fakes

import br.com.alinealves.avaliacaopostural.domain.common.Relogio
import br.com.alinealves.avaliacaopostural.domain.model.Aluno
import br.com.alinealves.avaliacaopostural.domain.model.Lateralidade
import br.com.alinealves.avaliacaopostural.domain.model.Profissional
import br.com.alinealves.avaliacaopostural.domain.model.Sexo
import br.com.alinealves.avaliacaopostural.domain.repository.AlunoRepository
import br.com.alinealves.avaliacaopostural.domain.repository.ProfissionalRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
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
