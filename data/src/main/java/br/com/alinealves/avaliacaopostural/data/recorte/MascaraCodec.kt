package br.com.alinealves.avaliacaopostural.data.recorte

import br.com.alinealves.avaliacaopostural.domain.geometry.Mascara
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.util.zip.DeflaterOutputStream
import java.util.zip.InflaterInputStream

/**
 * Formato do arquivo de máscara (antes de cifrar):
 * "MSK1" | largura | altura | x0 | y0 (int32) | bytes de alfa comprimidos (deflate).
 * Máscaras são quase só 0 e 255: comprimem para uma fração mínima do tamanho original.
 */
object MascaraCodec {
    private val ASSINATURA = byteArrayOf('M'.code.toByte(), 'S'.code.toByte(), 'K'.code.toByte(), '1'.code.toByte())

    fun codificar(m: Mascara): ByteArray {
        val saida = ByteArrayOutputStream()
        DataOutputStream(saida).use { d ->
            d.write(ASSINATURA)
            d.writeInt(m.largura)
            d.writeInt(m.altura)
            d.writeInt(m.x0)
            d.writeInt(m.y0)
            DeflaterOutputStream(d).use { it.write(m.alfa) }
        }
        return saida.toByteArray()
    }

    /** @throws IOException se o conteúdo não for uma máscara válida. */
    fun decodificar(bytes: ByteArray): Mascara {
        DataInputStream(ByteArrayInputStream(bytes)).use { d ->
            val assinatura = ByteArray(4).also { d.readFully(it) }
            if (!assinatura.contentEquals(ASSINATURA)) throw IOException("Arquivo de máscara inválido")
            val largura = d.readInt()
            val altura = d.readInt()
            val x0 = d.readInt()
            val y0 = d.readInt()
            if (largura < 0 || altura < 0 || largura.toLong() * altura > MAX_PIXELS) throw IOException("Máscara com tamanho inválido")
            val alfa = ByteArray(largura * altura)
            InflaterInputStream(d).use { entrada ->
                var lidos = 0
                while (lidos < alfa.size) {
                    val n = entrada.read(alfa, lidos, alfa.size - lidos)
                    if (n < 0) throw IOException("Máscara truncada")
                    lidos += n
                }
            }
            return Mascara(largura, altura, x0, y0, alfa)
        }
    }

    /** Limite de segurança (imagens de trabalho têm no máximo 2560 px no lado maior). */
    private const val MAX_PIXELS = 4096L * 4096L
}
