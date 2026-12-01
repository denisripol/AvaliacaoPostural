package br.com.alinealves.avaliacaopostural.data.imagem

/**
 * Transformação necessária para deixar a imagem "em pé", conforme a tag EXIF Orientation.
 * Ordem: primeiro gira [rotacaoGraus] no sentido horário, depois espelha na horizontal se [espelhar].
 * (Mesma convenção usada por Glide/Coil com `Matrix.setRotate` + `postScale(-1, 1)`.)
 */
data class TransformacaoExif(val rotacaoGraus: Int, val espelhar: Boolean) {
    val trocaDimensoes: Boolean get() = rotacaoGraus == 90 || rotacaoGraus == 270
    val identidade: Boolean get() = rotacaoGraus == 0 && !espelhar
}

data class Dimensoes(val largura: Int, val altura: Int) {
    val ladoMaior: Int get() = maxOf(largura, altura)
}

/** Funções puras (sem Android) para normalizar imagens. Testadas em JVM. */
object GeometriaImagem {

    // Valores da tag EXIF Orientation (iguais às constantes de ExifInterface).
    const val EXIF_NORMAL = 1
    const val EXIF_FLIP_HORIZONTAL = 2
    const val EXIF_ROTATE_180 = 3
    const val EXIF_FLIP_VERTICAL = 4
    const val EXIF_TRANSPOSE = 5
    const val EXIF_ROTATE_90 = 6
    const val EXIF_TRANSVERSE = 7
    const val EXIF_ROTATE_270 = 8

    fun transformacao(orientacaoExif: Int): TransformacaoExif = when (orientacaoExif) {
        EXIF_FLIP_HORIZONTAL -> TransformacaoExif(0, true)
        EXIF_ROTATE_180 -> TransformacaoExif(180, false)
        EXIF_FLIP_VERTICAL -> TransformacaoExif(180, true)
        EXIF_TRANSPOSE -> TransformacaoExif(90, true)
        EXIF_ROTATE_90 -> TransformacaoExif(90, false)
        EXIF_TRANSVERSE -> TransformacaoExif(270, true)
        EXIF_ROTATE_270 -> TransformacaoExif(270, false)
        else -> TransformacaoExif(0, false) // NORMAL, UNDEFINED ou valor inválido
    }

    fun dimensoesFinais(original: Dimensoes, t: TransformacaoExif): Dimensoes =
        if (t.trocaDimensoes) Dimensoes(original.altura, original.largura) else original

    /**
     * Onde o pixel (x, y) da imagem original vai parar na imagem transformada.
     * Usado nos testes para documentar a semântica de cada orientação.
     */
    fun mapearPixel(x: Int, y: Int, original: Dimensoes, t: TransformacaoExif): Pair<Int, Int> {
        val w = original.largura
        val h = original.altura
        // Rotação horária
        var (rx, ry) = when (t.rotacaoGraus) {
            90 -> (h - 1 - y) to x
            180 -> (w - 1 - x) to (h - 1 - y)
            270 -> y to (w - 1 - x)
            else -> x to y
        }
        if (t.espelhar) {
            val larguraRotacionada = if (t.trocaDimensoes) h else w
            rx = larguraRotacionada - 1 - rx
        }
        return rx to ry
    }

    /** Maior potência de 2 que mantém o lado maior >= [ladoMaximo] (decodificação econômica). */
    fun inSampleSize(original: Dimensoes, ladoMaximo: Int): Int {
        require(ladoMaximo > 0)
        var amostra = 1
        while (original.ladoMaior / (amostra * 2) >= ladoMaximo) amostra *= 2
        return amostra
    }

    /** Dimensões finais com o lado maior limitado a [ladoMaximo], preservando a proporção. */
    fun limitar(d: Dimensoes, ladoMaximo: Int): Dimensoes {
        if (d.ladoMaior <= ladoMaximo) return d
        val escala = ladoMaximo.toDouble() / d.ladoMaior
        return Dimensoes(
            largura = maxOf(1, Math.round(d.largura * escala).toInt()),
            altura = maxOf(1, Math.round(d.altura * escala).toInt()),
        )
    }
}
