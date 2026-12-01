package br.com.alinealves.avaliacaopostural.data.imagem

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface
import br.com.alinealves.avaliacaopostural.domain.repository.FalhaImportacaoFoto
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import javax.inject.Inject

class ImagemNormalizada(val jpeg: ByteArray, val largura: Int, val altura: Int)

/**
 * Normaliza a foto importada:
 * 1. lê a orientação EXIF;
 * 2. decodifica já reduzida (inSampleSize) e limita o lado maior a [LADO_MAXIMO];
 * 3. aplica rotação/espelhamento aos PIXELS — depois disso a imagem está em pé e
 *    todas as coordenadas do app se referem a ela;
 * 4. recomprime em JPEG. O JPEG novo não carrega nenhum metadado (GPS, aparelho, data).
 */
class ProcessadorImagem @Inject constructor() {

    fun normalizar(original: ByteArray): ImagemNormalizada {
        val orientacao = try {
            ExifInterface(ByteArrayInputStream(original))
                .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        } catch (_: Exception) {
            ExifInterface.ORIENTATION_NORMAL // formatos sem EXIF (PNG, WebP...)
        }

        val limites = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(original, 0, original.size, limites)
        if (limites.outWidth <= 0 || limites.outHeight <= 0) {
            throw FalhaImportacaoFoto(FalhaImportacaoFoto.Motivo.FORMATO_NAO_SUPORTADO)
        }

        val opcoes = BitmapFactory.Options().apply {
            inSampleSize = GeometriaImagem.inSampleSize(Dimensoes(limites.outWidth, limites.outHeight), LADO_MAXIMO)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decodificada = BitmapFactory.decodeByteArray(original, 0, original.size, opcoes)
            ?: throw FalhaImportacaoFoto(FalhaImportacaoFoto.Motivo.FORMATO_NAO_SUPORTADO)

        val transformacao = GeometriaImagem.transformacao(orientacao)
        val alvo = GeometriaImagem.limitar(Dimensoes(decodificada.width, decodificada.height), LADO_MAXIMO)
        val matriz = Matrix().apply {
            setScale(alvo.largura.toFloat() / decodificada.width, alvo.altura.toFloat() / decodificada.height)
            postRotate(transformacao.rotacaoGraus.toFloat())
            if (transformacao.espelhar) postScale(-1f, 1f)
        }
        val final = if (transformacao.identidade && alvo.largura == decodificada.width) {
            decodificada
        } else {
            Bitmap.createBitmap(decodificada, 0, 0, decodificada.width, decodificada.height, matriz, true)
        }
        if (final !== decodificada) decodificada.recycle()

        val saida = ByteArrayOutputStream()
        final.compress(Bitmap.CompressFormat.JPEG, QUALIDADE_JPEG, saida)
        val resultado = ImagemNormalizada(saida.toByteArray(), final.width, final.height)
        final.recycle()
        return resultado
    }

    companion object {
        /** Lado maior da imagem de trabalho: detalhe suficiente para zoom e PDF, memória controlada. */
        const val LADO_MAXIMO = 2560
        const val QUALIDADE_JPEG = 92
    }
}
