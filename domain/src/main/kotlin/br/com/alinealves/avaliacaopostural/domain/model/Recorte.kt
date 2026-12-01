package br.com.alinealves.avaliacaopostural.domain.model

import java.time.Instant

/** Segmentos corporais do recorte automático (seção 5A). LIVRE = recorte manual com o laço. */
enum class Segmento {
    CABECA_PESCOCO, TRONCO, BRACO_D, BRACO_E, PELVE, PERNA_D, PERNA_E, PE_D, PE_E, LIVRE;

    companion object {
        val AUTOMATICOS = entries - LIVRE
    }
}

/**
 * Posição da peça recortada, em PIXELS da imagem original. Aplicada em torno do centro da
 * caixa da máscara: escala (e espelho), depois rotação, depois translação.
 */
data class TransformacaoCamada(
    val dx: Double = 0.0,
    val dy: Double = 0.0,
    /** Graus, horário positivo (convenção da tela). */
    val rotacaoGraus: Double = 0.0,
    val escala: Double = 1.0,
    val espelhado: Boolean = false,
) {
    val original: Boolean get() = this == TransformacaoCamada()
}

/**
 * Peça recortada da foto, exibida como camada por cima dela. É só para análise visual:
 * as medidas automáticas continuam sendo feitas sobre a foto original.
 */
data class CamadaRecorte(
    val id: Long = 0,
    val fotoId: Long,
    val segmento: Segmento,
    /** Número do recorte livre (1, 2, ...) para o nome exibido; 0 nos automáticos. */
    val numero: Int = 0,
    /** Arquivo cifrado da máscara (ALPHA_8, resolução da imagem, recortada à caixa envolvente). */
    val caminhoMascara: String,
    val mascaraX0: Int,
    val mascaraY0: Int,
    val mascaraLargura: Int,
    val mascaraAltura: Int,
    val transformacao: TransformacaoCamada = TransformacaoCamada(),
    /** 0 = invisível, 1 = opaca. */
    val opacidade: Double = 1.0,
    val visivel: Boolean = true,
    val ordem: Int = 0,
    val criadaEm: Instant,
) {
    /** Centro da caixa da máscara: pivô de rotação, escala e espelho. */
    val pivoX: Double get() = mascaraX0 + mascaraLargura / 2.0
    val pivoY: Double get() = mascaraY0 + mascaraAltura / 2.0
}

/** Captura da tela de análise (com recortes) para incluir no PDF com legenda (Etapa 8). */
data class CapturaAnalise(
    val id: Long = 0,
    val avaliacaoId: Long,
    val fotoId: Long?,
    val caminho: String,
    val legenda: String,
    val criadaEm: Instant,
)
