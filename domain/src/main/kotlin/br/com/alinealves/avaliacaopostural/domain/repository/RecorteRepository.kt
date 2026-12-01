package br.com.alinealves.avaliacaopostural.domain.repository

import br.com.alinealves.avaliacaopostural.domain.geometry.Mascara
import br.com.alinealves.avaliacaopostural.domain.model.CamadaRecorte
import br.com.alinealves.avaliacaopostural.domain.model.CapturaAnalise
import br.com.alinealves.avaliacaopostural.domain.model.FotoAvaliacao
import br.com.alinealves.avaliacaopostural.domain.model.PontoAnatomico
import kotlinx.coroutines.flow.Flow

interface RecorteRepository {
    /** Ordenadas por [CamadaRecorte.ordem] (de baixo para cima). */
    fun observarCamadas(fotoId: Long): Flow<List<CamadaRecorte>>

    /** Insere (id == 0) ou atualiza. Retorna o id. */
    suspend fun salvarCamada(camada: CamadaRecorte): Long

    suspend fun removerCamada(id: Long)

    fun observarCapturas(avaliacaoId: Long): Flow<List<CapturaAnalise>>

    suspend fun salvarCaptura(captura: CapturaAnalise): Long
}

/**
 * Arquivos de máscaras e capturas, cifrados, dentro da pasta da avaliação.
 * As máscaras ficam numa pasta ao lado do arquivo da foto: apagar/trocar a foto
 * ([ArmazenamentoFotos.excluir]) apaga as máscaras dela junto.
 */
interface ArmazenamentoRecortes {
    suspend fun salvarMascara(foto: FotoAvaliacao, nome: String, mascara: Mascara): String

    suspend fun lerMascara(caminho: String): Mascara?

    /** Caminho fixo da máscara da pessoa inteira (cache da segmentação da foto). */
    fun caminhoPessoa(foto: FotoAvaliacao): String

    suspend fun excluir(caminho: String)

    suspend fun salvarCaptura(avaliacaoId: Long, jpeg: ByteArray): String
}

/** Separa a pessoa do fundo (no aparelho). Atrás de interface, como o [br.com.alinealves.avaliacaopostural.domain.pose.PoseDetector]. */
interface SegmentadorPessoa {
    val versaoModelo: String

    /**
     * @param pontos pontos da pose, usados para enquadrar a pessoa (melhora muito a segmentação)
     * @return máscara da pessoa em coordenadas da imagem
     * @throws br.com.alinealves.avaliacaopostural.domain.pose.FalhaDeteccao
     */
    suspend fun segmentar(foto: FotoAvaliacao, pontos: List<PontoAnatomico>): Mascara
}
