package br.com.alinealves.avaliacaopostural.data.imagem

import android.content.Context
import androidx.core.net.toUri
import br.com.alinealves.avaliacaopostural.data.local.security.CriptografiaArquivos
import br.com.alinealves.avaliacaopostural.domain.repository.ArmazenamentoFotos
import br.com.alinealves.avaliacaopostural.domain.repository.FalhaImportacaoFoto
import br.com.alinealves.avaliacaopostural.domain.repository.FotoImportada
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Fotos em `filesDir/fotos/<avaliacaoId>/` (armazenamento interno, inacessível a outros apps),
 * sempre cifradas. O caminho gravado no banco é relativo a `filesDir`.
 */
@Singleton
class ArmazenamentoFotosImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val cripto: CriptografiaArquivos,
    private val processador: ProcessadorImagem,
) : ArmazenamentoFotos {

    private val raiz: File get() = context.filesDir

    override suspend fun importar(origem: String, avaliacaoId: Long, slot: Int): FotoImportada =
        withContext(Dispatchers.IO) {
            val bytes = try {
                context.contentResolver.openInputStream(origem.toUri())?.use { lerComLimite(it) }
            } catch (e: FalhaImportacaoFoto) {
                throw e
            } catch (e: Exception) {
                throw FalhaImportacaoFoto(FalhaImportacaoFoto.Motivo.ARQUIVO_ILEGIVEL, e)
            } ?: throw FalhaImportacaoFoto(FalhaImportacaoFoto.Motivo.ARQUIVO_ILEGIVEL)

            val imagem = try {
                processador.normalizar(bytes)
            } catch (e: FalhaImportacaoFoto) {
                throw e
            } catch (e: OutOfMemoryError) {
                throw FalhaImportacaoFoto(FalhaImportacaoFoto.Motivo.ARQUIVO_GRANDE_DEMAIS, e)
            }

            val caminho = "$PASTA/$avaliacaoId/slot${slot}_${UUID.randomUUID()}.jpg.enc"
            try {
                cripto.gravar(arquivo(caminho), imagem.jpeg, caminho)
            } catch (e: IOException) {
                throw FalhaImportacaoFoto(FalhaImportacaoFoto.Motivo.ARQUIVO_ILEGIVEL, e)
            }
            FotoImportada(caminho, imagem.largura, imagem.altura)
        }

    override suspend fun excluir(caminho: String) {
        withContext(Dispatchers.IO) {
            arquivo(caminho).delete()
            // Máscaras de recorte da foto ficam ao lado dela (ver ArmazenamentoRecortesImpl).
            arquivo(caminho + SUFIXO_MASCARAS).deleteRecursively()
        }
    }

    override suspend fun excluirDaAvaliacao(avaliacaoId: Long) {
        withContext(Dispatchers.IO) { File(File(raiz, PASTA), avaliacaoId.toString()).deleteRecursively() }
    }

    /** Lê o JPEG em claro, só em memória. */
    fun lerDescriptografado(caminho: String): ByteArray = cripto.ler(arquivo(caminho), caminho)

    /** Grava bytes cifrados num caminho relativo dentro da pasta de fotos (máscaras, capturas). */
    fun gravarCifrado(caminho: String, dados: ByteArray) = cripto.gravar(arquivo(caminho), dados, caminho)

    /** @return null se o arquivo não existir. */
    fun lerCifrado(caminho: String): ByteArray? = arquivo(caminho).takeIf { it.exists() }?.let { cripto.ler(it, caminho) }

    fun excluirArquivo(caminho: String) {
        arquivo(caminho).delete()
    }

    /** Resolve o caminho relativo garantindo que ele não escape da pasta de fotos. */
    private fun arquivo(caminho: String): File {
        val base = File(raiz, PASTA).canonicalFile
        val alvo = File(raiz, caminho).canonicalFile
        require(alvo.path.startsWith(base.path + File.separator)) { "Caminho fora da pasta de fotos" }
        return alvo
    }

    private fun lerComLimite(entrada: InputStream): ByteArray {
        val bytes = entrada.readNBytesCompat(TAMANHO_MAXIMO + 1)
        if (bytes.size > TAMANHO_MAXIMO) throw FalhaImportacaoFoto(FalhaImportacaoFoto.Motivo.ARQUIVO_GRANDE_DEMAIS)
        return bytes
    }

    private fun InputStream.readNBytesCompat(limite: Int): ByteArray {
        val saida = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(64 * 1024)
        var total = 0
        while (total < limite) {
            val lidos = read(buffer, 0, minOf(buffer.size, limite - total))
            if (lidos < 0) break
            saida.write(buffer, 0, lidos)
            total += lidos
        }
        return saida.toByteArray()
    }

    companion object {
        const val PASTA = "fotos"
        const val SUFIXO_MASCARAS = ".mascaras"
        /** Fotos de celular raramente passam de 15 MB; acima de 40 MB recusamos. */
        const val TAMANHO_MAXIMO = 40 * 1024 * 1024
    }
}
