package br.com.alinealves.avaliacaopostural.domain.usecase.aluno

import br.com.alinealves.avaliacaopostural.domain.common.Relogio
import br.com.alinealves.avaliacaopostural.domain.model.Aluno
import br.com.alinealves.avaliacaopostural.domain.repository.AlunoRepository
import br.com.alinealves.avaliacaopostural.domain.repository.ArmazenamentoFotos
import br.com.alinealves.avaliacaopostural.domain.repository.AvaliacaoRepository
import kotlinx.coroutines.flow.Flow
import java.text.Normalizer
import javax.inject.Inject

class ObservarAlunos @Inject constructor(private val repository: AlunoRepository) {

    /** Todos os alunos, ordenados por nome. */
    operator fun invoke(): Flow<List<Aluno>> = repository.observarTodos()

    companion object {
        private val DIACRITICOS = Regex("""\p{Mn}+""")

        /** Filtra por nome ignorando maiúsculas e acentos ("joao" encontra "João"). */
        fun filtrar(alunos: List<Aluno>, termo: String): List<Aluno> {
            val chave = normalizar(termo)
            if (chave.isEmpty()) return alunos
            return alunos.filter { normalizar(it.nome).contains(chave) }
        }

        fun normalizar(texto: String): String =
            Normalizer.normalize(texto.trim().lowercase(), Normalizer.Form.NFD).replace(DIACRITICOS, "")
    }
}

class ObterAluno @Inject constructor(private val repository: AlunoRepository) {
    suspend operator fun invoke(id: Long): Aluno? = repository.buscarPorId(id)
    fun observar(id: Long): Flow<Aluno?> = repository.observarPorId(id)
}

/** Valida e salva. Na edição preserva `criadoEm`; na inclusão usa o relógio. */
class SalvarAluno @Inject constructor(
    private val repository: AlunoRepository,
    private val validar: ValidarAluno,
    private val relogio: Relogio,
) {
    sealed interface Resultado {
        data class Sucesso(val id: Long) : Resultado
        data class Invalido(val erros: Map<CampoAluno, ErroAluno>) : Resultado
        data object NaoEncontrado : Resultado
    }

    /** @param id null para novo aluno. */
    suspend operator fun invoke(id: Long?, input: AlunoInput): Resultado {
        val dados = when (val r = validar(input, relogio.hoje())) {
            is ResultadoValidacaoAluno.Invalido -> return Resultado.Invalido(r.erros)
            is ResultadoValidacaoAluno.Valido -> r.dados
        }
        val criadoEm = if (id == null) {
            relogio.agora()
        } else {
            repository.buscarPorId(id)?.criadoEm ?: return Resultado.NaoEncontrado
        }
        val aluno = Aluno(
            id = id ?: 0,
            nome = dados.nome,
            dataNascimento = dados.dataNascimento,
            sexo = dados.sexo,
            alturaCm = dados.alturaCm,
            pesoKg = dados.pesoKg,
            lateralidade = dados.lateralidade,
            observacoes = dados.observacoes,
            criadoEm = criadoEm,
        )
        return Resultado.Sucesso(repository.salvar(aluno))
    }
}

/**
 * LGPD: excluir o aluno apaga tudo. O banco remove avaliações/fotos em cascata;
 * aqui também apagamos os arquivos de imagem de cada avaliação.
 */
class ExcluirAluno @Inject constructor(
    private val repository: AlunoRepository,
    private val avaliacoes: AvaliacaoRepository,
    private val armazenamento: ArmazenamentoFotos,
) {
    suspend operator fun invoke(id: Long) {
        val idsAvaliacoes = avaliacoes.idsPorAluno(id)
        repository.excluir(id)
        idsAvaliacoes.forEach { armazenamento.excluirDaAvaliacao(it) }
    }
}
