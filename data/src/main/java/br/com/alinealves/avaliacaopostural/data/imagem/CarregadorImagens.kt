package br.com.alinealves.avaliacaopostural.data.imagem

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.core.graphics.scale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Decifra e decodifica fotos para exibição, só em memória (nunca grava a versão em claro).
 * Cache LRU por caminho + tamanho. Como cada importação gera um caminho novo, não há
 * necessidade de invalidar o cache ao trocar a foto de um slot.
 */
@Singleton
class CarregadorImagens @Inject constructor(
    private val armazenamento: ArmazenamentoFotosImpl,
) {
    private val cache = object : LruCache<String, Bitmap>(tamanhoCacheKb()) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount / 1024
    }

    /** @return null se o arquivo não existir ou não puder ser lido. */
    suspend fun carregar(caminho: String, ladoMaximo: Int): Bitmap? {
        val chave = "$caminho@$ladoMaximo"
        cache.get(chave)?.let { return it }
        return withContext(Dispatchers.IO) {
            runCatching {
                val bytes = armazenamento.lerDescriptografado(caminho)
                val limites = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, limites)
                val opcoes = BitmapFactory.Options().apply {
                    inSampleSize = GeometriaImagem.inSampleSize(Dimensoes(limites.outWidth, limites.outHeight), ladoMaximo)
                }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opcoes)
            }.getOrNull()?.also { cache.put(chave, it) }
        }
    }

    /**
     * Como [carregar], mas com o lado maior EXATAMENTE em [ladoMaximo] (ou menor, se a foto for menor).
     * Usado na análise: métricas como nitidez dependem da escala, então ela precisa ser fixa.
     */
    suspend fun carregarExato(caminho: String, ladoMaximo: Int): Bitmap? {
        val chave = "$caminho#exato@$ladoMaximo"
        cache.get(chave)?.let { return it }
        val base = carregar(caminho, ladoMaximo) ?: return null
        val alvo = GeometriaImagem.limitar(Dimensoes(base.width, base.height), ladoMaximo)
        if (alvo.largura == base.width && alvo.altura == base.height) return base
        return withContext(Dispatchers.Default) {
            base.scale(alvo.largura, alvo.altura)
        }.also { cache.put(chave, it) }
    }

    private companion object {
        fun tamanhoCacheKb(): Int = (Runtime.getRuntime().maxMemory() / 1024 / 8).toInt()
    }
}
