package br.com.alinealves.avaliacaopostural.domain.model

/**
 * IA = estimado pelo modelo de pose ("aproximado por IA" no relatório);
 * MANUAL = marcado pelo profissional; AJUSTADO = estimado pela IA e movido pelo profissional.
 */
enum class OrigemPonto { IA, MANUAL, AJUSTADO }

/**
 * Ponto anatômico de uma foto.
 * [x] e [y] são normalizados (0–1) em relação à imagem ORIGINAL armazenada (já em pé):
 * (0,0) = canto superior esquerdo, (1,1) = canto inferior direito. A IA pode estimar pontos
 * um pouco fora da imagem (valores < 0 ou > 1); eles são mantidos como vieram.
 */
data class PontoAnatomico(
    val id: Long = 0,
    val fotoId: Long,
    val tipo: TipoPonto,
    val x: Double,
    val y: Double,
    /** Confiança 0–1 da IA (visibilidade do landmark). null para pontos marcados pelo profissional. */
    val confianca: Double?,
    val origem: OrigemPonto,
    /** Ordem para tipos com vários pontos (ex.: processos espinhosos). */
    val ordem: Int = 0,
) {
    val dentroDaImagem: Boolean get() = x in 0.0..1.0 && y in 0.0..1.0
}
