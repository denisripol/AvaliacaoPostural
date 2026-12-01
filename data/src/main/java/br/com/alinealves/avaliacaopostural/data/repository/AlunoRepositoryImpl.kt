package br.com.alinealves.avaliacaopostural.data.repository

import br.com.alinealves.avaliacaopostural.data.local.db.dao.AlunoDao
import br.com.alinealves.avaliacaopostural.data.local.db.entity.AlunoEntity
import br.com.alinealves.avaliacaopostural.domain.model.Aluno
import br.com.alinealves.avaliacaopostural.domain.repository.AlunoRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.text.Collator
import java.util.Locale
import javax.inject.Inject

class AlunoRepositoryImpl @Inject constructor(
    private val dao: AlunoDao,
) : AlunoRepository {

    /** Ordena como em português: "Ângela" antes de "Bruno", sem diferenciar maiúsculas. */
    private val collator: Collator = Collator.getInstance(Locale.forLanguageTag("pt-BR")).apply {
        strength = Collator.PRIMARY
    }

    override fun observarTodos(): Flow<List<Aluno>> =
        dao.observarTodos().map { lista ->
            lista.map { it.paraDominio() }.sortedWith(compareBy(collator) { it.nome })
        }

    override fun observarPorId(id: Long): Flow<Aluno?> = dao.observarPorId(id).map { it?.paraDominio() }

    override suspend fun buscarPorId(id: Long): Aluno? = dao.buscarPorId(id)?.paraDominio()

    override suspend fun salvar(aluno: Aluno): Long {
        val retorno = dao.upsert(aluno.paraEntity())
        // @Upsert retorna -1 quando atualiza uma linha existente.
        return if (aluno.id != 0L) aluno.id else retorno
    }

    /** Avaliações e fotos (no banco) caem em cascata; os arquivos são apagados pelo caso de uso ExcluirAluno. */
    override suspend fun excluir(id: Long) = dao.excluir(id)
}

internal fun AlunoEntity.paraDominio() = Aluno(
    id = id,
    nome = nome,
    dataNascimento = dataNascimento,
    sexo = sexo,
    alturaCm = alturaCm,
    pesoKg = pesoKg,
    lateralidade = lateralidade,
    observacoes = observacoes,
    criadoEm = criadoEm,
)

internal fun Aluno.paraEntity() = AlunoEntity(
    id = id,
    nome = nome,
    dataNascimento = dataNascimento,
    sexo = sexo,
    alturaCm = alturaCm,
    pesoKg = pesoKg,
    lateralidade = lateralidade,
    observacoes = observacoes,
    criadoEm = criadoEm,
)
