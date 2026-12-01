package br.com.alinealves.avaliacaopostural.domain.repository

import br.com.alinealves.avaliacaopostural.domain.model.Aluno
import kotlinx.coroutines.flow.Flow

interface AlunoRepository {
    /** Alunos ordenados por nome. */
    fun observarTodos(): Flow<List<Aluno>>

    suspend fun buscarPorId(id: Long): Aluno?

    /** Insere (id == 0) ou atualiza. Retorna o id. */
    suspend fun salvar(aluno: Aluno): Long

    /**
     * Exclui o aluno e TUDO o que depende dele (avaliações, fotos, pontos, medidas, achados
     * e os arquivos de imagem no armazenamento interno). Exigência da LGPD.
     */
    suspend fun excluir(id: Long)
}
