package br.com.alinealves.avaliacaopostural.domain.model

import br.com.alinealves.avaliacaopostural.domain.geometry.AjustesSimetrografo
import java.time.Instant

enum class StatusAvaliacao { RASCUNHO, EM_REVISAO, APROVADA }

/**
 * Avaliação postural de um aluno.
 *
 * Só pode existir com consentimento de uso de imagem registrado ([consentimentoEm]).
 * Os dados do profissional e a conclusão final são preenchidos na aprovação (Etapa 7).
 */
data class Avaliacao(
    val id: Long = 0,
    val alunoId: Long,
    val data: Instant,
    val status: StatusAvaliacao = StatusAvaliacao.RASCUNHO,
    val protocoloVersao: String,
    /** Versão do arquivo de regras usado na classificação (Etapa 6). */
    val regrasVersao: String? = null,
    val consentimentoEm: Instant,
    /** Versão do texto do termo apresentado ao aluno. */
    val consentimentoVersao: String,
    val profissionalNome: String? = null,
    val profissionalRegistro: String? = null,
    /** Texto da conclusão: rascunho enquanto não aprovada; definitivo depois. */
    val conclusaoFinal: String? = null,
    val aprovadaEm: Instant? = null,
    /** Versão do app que gerou a aprovação (vai para o laudo, com a do modelo de pose e a das regras). */
    val versaoApp: String? = null,
) {
    /** Fotos e pontos só podem ser alterados antes da aprovação. */
    val editavel: Boolean get() = status != StatusAvaliacao.APROVADA
}

/**
 * Avaliação com a contagem de fotos, para listas.
 *
 * [totalAchados] = itens da conclusão aceitos ou editados (achados de regra e padrões; observações
 * livres não contam). Só é definitivo depois da aprovação.
 */
data class ResumoAvaliacao(
    val avaliacao: Avaliacao,
    val totalFotos: Int,
    val totalAchados: Int = 0,
)

/**
 * Foto de um slot do protocolo.
 *
 * O arquivo é gravado já "em pé" (rotação EXIF aplicada aos pixels) e sem metadados,
 * então todas as coordenadas normalizadas (0–1) são relativas a [larguraPx] x [alturaPx].
 */
data class FotoAvaliacao(
    val id: Long = 0,
    val avaliacaoId: Long,
    val slot: Int,
    /** Caminho relativo dentro do armazenamento interno do app (arquivo cifrado). */
    val caminhoArquivo: String,
    val larguraPx: Int,
    val alturaPx: Int,
    /** Correção de inclinação em graus definida pelo profissional (Etapa 4). */
    val rotacaoCorrecao: Double = 0.0,
    /** null = ainda não verificada. */
    val qualidadeOk: Boolean? = null,
    val motivosReprovacao: List<MotivoReprovacao> = emptyList(),
    val importadaEm: Instant,
    /** Quando a detecção de pose rodou (null = ainda não analisada). */
    val analisadaEm: Instant? = null,
    /** Versão do modelo de pose usado; vai para o laudo. */
    val modeloPose: String? = null,
    /** Simetrógrafo: posições ajustadas pelo profissional (normalizadas, sistema corrigido). null = automático. */
    val linhaPrumoX: Double? = null,
    val topoCabecaY: Double? = null,
    val baseY: Double? = null,
) {
    val analisada: Boolean get() = analisadaEm != null

    val ajustes: AjustesSimetrografo
        get() = AjustesSimetrografo(rotacaoCorrecao, linhaPrumoX, topoCabecaY, baseY)

    fun comAjustes(a: AjustesSimetrografo) =
        copy(rotacaoCorrecao = a.rotacaoGraus, linhaPrumoX = a.prumoX, topoCabecaY = a.topoCabecaY, baseY = a.baseY)
}

/**
 * Motivos de reprovação no controle de qualidade.
 * Etapa 2 verifica só os básicos (resolução/orientação); a Etapa 3 adiciona os da detecção de pose.
 */
enum class MotivoReprovacao {
    RESOLUCAO_BAIXA,
    ORIENTACAO_PAISAGEM,
    PESSOA_INCOMPLETA,
    MULTIPLAS_PESSOAS,
    NENHUMA_PESSOA,
    CONFIANCA_BAIXA,
    IMAGEM_ESCURA,
    IMAGEM_BORRADA,
}
