package br.com.alinealves.avaliacaopostural.data.local.security

import com.google.crypto.tink.StreamingAead
import java.io.File
import java.io.IOException

/**
 * Grava e lê arquivos cifrados (AES-256-GCM em blocos, via Tink StreamingAead).
 *
 * [contexto] é o "associated data": normalmente o caminho relativo do arquivo. Ele precisa ser o
 * mesmo na leitura, o que impede trocar um arquivo cifrado por outro sem ser detectado.
 *
 * Classe sem dependência do Android para ser testada na JVM; o [StreamingAead] real vem do
 * keyset protegido pelo Android Keystore (ver [TinkProvider]).
 */
class CriptografiaArquivos(private val aead: StreamingAead) {

    fun gravar(destino: File, dados: ByteArray, contexto: String) {
        destino.parentFile?.mkdirs()
        val tmp = File(destino.parentFile, destino.name + ".tmp")
        try {
            aead.newEncryptingStream(tmp.outputStream(), contexto.toByteArray(Charsets.UTF_8)).use { it.write(dados) }
            if (destino.exists() && !destino.delete()) throw IOException("Não foi possível substituir $destino")
            if (!tmp.renameTo(destino)) throw IOException("Não foi possível gravar $destino")
        } finally {
            tmp.delete()
        }
    }

    /** @throws java.io.IOException se o arquivo foi alterado ou o contexto não confere. */
    fun ler(origem: File, contexto: String): ByteArray =
        aead.newDecryptingStream(origem.inputStream(), contexto.toByteArray(Charsets.UTF_8)).use { it.readBytes() }
}
