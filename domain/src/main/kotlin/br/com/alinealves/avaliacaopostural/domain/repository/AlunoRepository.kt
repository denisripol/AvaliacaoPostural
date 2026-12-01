package br.com.alinealves.avaliacaopostural.domain.repository

import br.com.alinealves.avaliacaopostural.domain.model.Aluno
import kotlinx.coroutines.flow.Flow

interface AlunoRepository {
    /** Alunos ordenados por nome. */
    fun observarTodos(): Flow<List<Aluno>>

    fun observarPorId(id: Long): Flow<Aluno?>

    suspend fun buscarPorId(id: Long): Aluno?

    /** Insere (id == 0) ou atualiza. Retorna o id. */
    suspend fun salvar(aluno: Aluno): Long

    /**
     * Exclui o aluno e, em cascata no banco, avaliações, fotos, pontos, medidas e achados.
     * Os arquivos de imagem são apagados pelo caso de uso ExcluirAluno.
     */
    suspend fun excluir(id: Long)
}
