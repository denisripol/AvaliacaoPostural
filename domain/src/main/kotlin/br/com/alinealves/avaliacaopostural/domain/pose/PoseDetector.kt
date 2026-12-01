package br.com.alinealves.avaliacaopostural.domain.pose

import br.com.alinealves.avaliacaopostural.domain.model.FotoAvaliacao

/**
 * Landmark devolvido pelo detector, no padrão de 33 pontos do MediaPipe Pose.
 * Coordenadas normalizadas (0–1) em relação à imagem armazenada; podem sair um pouco da faixa.
 */
data class LandmarkDetectado(
    val indice: Int,
    val x: Double,
    val y: Double,
    /** Probabilidade de o ponto estar visível (não oculto). */
    val visibilidade: Double?,
    /** Probabilidade de o ponto estar dentro da imagem. */
    val presenca: Double?,
) {
    /** Confiança usada pelo app: visibilidade; se ausente, presença; se ambas ausentes, 0. */
    val confianca: Double get() = visibilidade ?: presenca ?: 0.0
}

/** Uma pessoa detectada = lista de landmarks (normalmente 33). */
data class PessoaDetectada(val landmarks: List<LandmarkDetectado>) {
    fun landmark(indice: Int): LandmarkDetectado? = landmarks.firstOrNull { it.indice == indice }
}

data class DeteccaoPose(val pessoas: List<PessoaDetectada>)

class FalhaDeteccao(mensagem: String, causa: Throwable? = null) : Exception(mensagem, causa)

/**
 * Ponto de troca do modelo de pose. MVP: MediaPipe PoseLandmarker no aparelho.
 * Fase 2: modelo próprio treinado com as fotos já avaliadas pelo cliente — basta outra implementação.
 */
interface PoseDetector {
    /** Identifica modelo e versão; registrado em cada foto e no laudo. */
    val versaoModelo: String

    /** @throws FalhaDeteccao */
    suspend fun detectar(foto: FotoAvaliacao): DeteccaoPose
}

/**
 * Métricas simples de qualidade da imagem, calculadas numa cópia reduzida
 * (lado maior = [AnalisadorImagem.LADO_ANALISE] px) para que os limiares não dependam da resolução.
 */
data class MetricasImagem(
    /** Luminância média, 0 (preto) a 1 (branco). */
    val brilhoMedio: Double,
    /** Variância do Laplaciano: quanto menor, mais borrada. */
    val nitidez: Double,
)

interface AnalisadorImagem {
    /** @throws FalhaDeteccao */
    suspend fun metricas(foto: FotoAvaliacao): MetricasImagem

    companion object {
        const val LADO_ANALISE = 512
    }
}
