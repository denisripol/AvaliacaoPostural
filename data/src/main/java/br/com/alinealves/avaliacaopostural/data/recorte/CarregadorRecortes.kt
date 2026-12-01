package br.com.alinealves.avaliacaopostural.data.recorte

import android.graphics.Bitmap
import android.util.LruCache
import androidx.core.graphics.get
import br.com.alinealves.avaliacaopostural.data.imagem.CarregadorImagens
import br.com.alinealves.avaliacaopostural.domain.geometry.Mascara
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max

/**
 * Monta a imagem da peça recortada: pixels da foto dentro da caixa da máscara, com a
 * transparência da máscara. Só em memória; tamanho = caixa do segmento (não a foto inteira).
 */
@Singleton
class CarregadorRecortes @Inject constructor(
    private val imagens: CarregadorImagens,
) {
    private val cache = object : LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / 1024 / 16).toInt()) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount / 1024
    }

    /**
     * @param larguraFoto/alturaFoto dimensões da imagem armazenada (sistema de coordenadas da máscara)
     * @param chave identifica a máscara (ex.: caminho do arquivo) para o cache
     */
    suspend fun peca(caminhoFoto: String, larguraFoto: Int, alturaFoto: Int, mascara: Mascara, chave: String): Bitmap? {
        if (mascara.vazia) return null
        cache.get(chave)?.let { return it }
        val foto = imagens.carregarExato(caminhoFoto, max(larguraFoto, alturaFoto)) ?: return null
        return withContext(Dispatchers.Default) {
            val k = foto.width.toDouble() / larguraFoto
            val pixels = IntArray(mascara.largura * mascara.altura)
            val dentroDaFoto = mascara.x0 >= 0 && mascara.y0 >= 0 &&
                mascara.x0 + mascara.largura <= foto.width && mascara.y0 + mascara.altura <= foto.height
            if (k == 1.0 && dentroDaFoto) {
                // Caminho normal: a foto carregada tem a resolução da máscara; lê o bloco de uma vez.
                foto.getPixels(pixels, 0, mascara.largura, mascara.x0, mascara.y0, mascara.largura, mascara.altura)
                for (i in pixels.indices) {
                    val a = mascara.alfa[i].toInt() and 0xFF
                    pixels[i] = (a shl 24) or (pixels[i] and 0x00FFFFFF)
                }
                return@withContext Bitmap.createBitmap(pixels, mascara.largura, mascara.altura, Bitmap.Config.ARGB_8888)
            }
            for (y in 0 until mascara.altura) {
                val fy = ((mascara.y0 + y) * k).toInt().coerceIn(0, foto.height - 1)
                for (x in 0 until mascara.largura) {
                    val a = mascara.alfa[y * mascara.largura + x].toInt() and 0xFF
                    if (a == 0) continue
                    val fx = ((mascara.x0 + x) * k).toInt().coerceIn(0, foto.width - 1)
                    pixels[y * mascara.largura + x] = (a shl 24) or (foto[fx, fy] and 0x00FFFFFF)
                }
            }
            Bitmap.createBitmap(pixels, mascara.largura, mascara.altura, Bitmap.Config.ARGB_8888)
        }.also { cache.put(chave, it) }
    }

    /** Bitmap ALPHA_8 da máscara (pré-visualização do recorte em ajuste). */
    suspend fun bitmapMascara(mascara: Mascara): Bitmap? {
        if (mascara.largura == 0 || mascara.altura == 0) return null
        return withContext(Dispatchers.Default) {
            val pixels = IntArray(mascara.alfa.size) { (mascara.alfa[it].toInt() and 0xFF) shl 24 }
            Bitmap.createBitmap(pixels, mascara.largura, mascara.altura, Bitmap.Config.ARGB_8888)
                .extractAlpha()
        }
    }
}
