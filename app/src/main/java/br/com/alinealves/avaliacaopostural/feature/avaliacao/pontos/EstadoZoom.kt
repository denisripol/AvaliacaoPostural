package br.com.alinealves.avaliacaopostural.feature.avaliacao.pontos

import br.com.alinealves.avaliacaopostural.domain.geometry.Ponto

/**
 * Zoom e deslocamento da área da foto. Puro (testado na JVM).
 *
 * O conteúdo (foto + desenhos) é transformado com `graphicsLayer(transformOrigin = 0,0)`:
 * ponto do conteúdo q aparece na tela em `d + q × zoom` (relativo ao canto da área da foto).
 * [larguraConteudo]/[alturaConteudo] = tamanho da área da foto sem zoom.
 */
data class EstadoZoom(
    val zoom: Float = 1f,
    val dx: Float = 0f,
    val dy: Float = 0f,
) {
    /** Tela (relativa ao canto da área da foto) → conteúdo sem zoom. */
    fun paraConteudo(x: Float, y: Float): Pair<Float, Float> = (x - dx) / zoom to (y - dy) / zoom

    /**
     * Aplica um gesto de pinça/arraste: [fator] de zoom em torno de ([cx], [cy]) + deslocamento ([px], [py]).
     * O ponto sob os dedos continua sob os dedos.
     */
    fun aplicar(cx: Float, cy: Float, px: Float, py: Float, fator: Float, larguraConteudo: Float, alturaConteudo: Float): EstadoZoom {
        val novoZoom = (zoom * fator).coerceIn(ZOOM_MINIMO, ZOOM_MAXIMO)
        val razao = novoZoom / zoom
        val ndx = cx - (cx - dx) * razao + px
        val ndy = cy - (cy - dy) * razao + py
        return EstadoZoom(novoZoom, ndx, ndy).limitado(larguraConteudo, alturaConteudo)
    }

    /** Zoom por botão, centrado no meio da área. */
    fun comZoom(novoZoom: Float, larguraConteudo: Float, alturaConteudo: Float): EstadoZoom =
        aplicar(larguraConteudo / 2, alturaConteudo / 2, 0f, 0f, novoZoom / zoom, larguraConteudo, alturaConteudo)

    /** Impede "sobrar" fundo: o conteúdo ampliado sempre cobre a área inteira. */
    fun limitado(largura: Float, altura: Float): EstadoZoom = copy(
        dx = dx.coerceIn(largura * (1 - zoom), 0f),
        dy = dy.coerceIn(altura * (1 - zoom), 0f),
    )

    companion object {
        const val ZOOM_MINIMO = 1f
        const val ZOOM_MAXIMO = 6f
    }
}

/**
 * Converte toque em pixels da imagem.
 * @param toqueX/toqueY posição relativa ao canto da área da foto (sem zoom aplicado ainda)
 * @param larguraConteudo largura da área da foto sem zoom, em px de tela
 */
fun toqueParaImagem(toqueX: Float, toqueY: Float, zoom: EstadoZoom, larguraConteudo: Float, larguraImagemPx: Int): Ponto {
    val (qx, qy) = zoom.paraConteudo(toqueX, toqueY)
    val k = larguraConteudo / larguraImagemPx
    return Ponto((qx / k).toDouble(), (qy / k).toDouble())
}
