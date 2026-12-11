package br.com.alinealves.avaliacaopostural.domain.repository

import br.com.alinealves.avaliacaopostural.domain.model.Avaliacao
import br.com.alinealves.avaliacaopostural.domain.model.FotoAvaliacao
import br.com.alinealves.avaliacaopostural.domain.model.PontoAnatomico
import br.com.alinealves.avaliacaopostural.domain.model.ResumoAvaliacao
import kotlinx.coroutines.flow.Flow
import java.time.Instant

interface AvaliacaoRepository {
    /** Mais recentes primeiro. */
    fun observarPorAluno(alunoId: Long): Flow<List<ResumoAvaliacao>>

    /** Data da avaliação mais recente de cada aluno (chave = alunoId); alunos sem avaliação ficam de fora. */
    fun observarUltimaAvaliacaoPorAluno(): Flow<Map<Long, Instant>>

    fun observar(id: Long): Flow<Avaliacao?>

    suspend fun buscar(id: Long): Avaliacao?

    suspend fun criar(avaliacao: Avaliacao): Long

    /** Remove a avaliação e, em cascata, suas fotos no banco. Arquivos: ver [ArmazenamentoFotos]. */
    suspend fun excluir(id: Long)

    suspend fun idsPorAluno(alunoId: Long): List<Long>

    /** Ordenadas por slot. */
    fun observarFotos(avaliacaoId: Long): Flow<List<FotoAvaliacao>>

    suspend fun buscarFoto(avaliacaoId: Long, slot: Int): FotoAvaliacao?

    fun observarFoto(avaliacaoId: Long, slot: Int): Flow<FotoAvaliacao?>

    /** Insere ou substitui a foto do slot (os pontos da foto anterior são apagados em cascata). */
    suspend fun salvarFoto(foto: FotoAvaliacao): Long

    suspend fun removerFoto(avaliacaoId: Long, slot: Int)

    fun observarPontos(fotoId: Long): Flow<List<PontoAnatomico>>

    /**
     * Grava o resultado da análise de uma foto numa única transação: atualiza qualidade, data e modelo
     * da foto e substitui os pontos de origem IA (pontos MANUAL/AJUSTADO são preservados).
     *
     * @return false se a foto não existe mais ou foi trocada durante a análise
     *   (o arquivo não é mais [FotoAvaliacao.caminhoArquivo]); nada é gravado nesse caso.
     */
    suspend fun salvarAnalise(foto: FotoAvaliacao, pontosIa: List<PontoAnatomico>): Boolean

    /**
     * Grava inclinação, prumo, topo e base do simetrógrafo da foto.
     * @return false se a foto não existe mais ou foi trocada (arquivo diferente).
     */
    suspend fun salvarAjustesSimetrografo(foto: FotoAvaliacao): Boolean

    /** Insere (id == 0) ou atualiza um ponto. Retorna o id. */
    suspend fun salvarPonto(ponto: PontoAnatomico): Long

    suspend fun removerPonto(pontoId: Long)
}
