package br.com.alinealves.avaliacaopostural.data.recorte

import br.com.alinealves.avaliacaopostural.data.imagem.ArmazenamentoFotosImpl
import br.com.alinealves.avaliacaopostural.domain.geometry.Mascara
import br.com.alinealves.avaliacaopostural.domain.model.FotoAvaliacao
import br.com.alinealves.avaliacaopostural.domain.repository.ArmazenamentoRecortes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Máscaras em `<arquivo da foto>.mascaras/<nome>.msk.enc` e capturas em `fotos/<avaliação>/capturas/`,
 * tudo cifrado como as fotos. Apagar a foto apaga a pasta de máscaras junto.
 */
@Singleton
class ArmazenamentoRecortesImpl @Inject constructor(
    private val fotos: ArmazenamentoFotosImpl,
) : ArmazenamentoRecortes {

    override suspend fun salvarMascara(foto: FotoAvaliacao, nome: String, mascara: Mascara): String =
        withContext(Dispatchers.IO) {
            val caminho = caminhoMascara(foto, nome)
            fotos.gravarCifrado(caminho, MascaraCodec.codificar(mascara))
            caminho
        }

    override suspend fun lerMascara(caminho: String): Mascara? = withContext(Dispatchers.IO) {
        runCatching { fotos.lerCifrado(caminho)?.let(MascaraCodec::decodificar) }.getOrNull()
    }

    override fun caminhoPessoa(foto: FotoAvaliacao): String = caminhoMascara(foto, "pessoa")

    override suspend fun excluir(caminho: String) {
        withContext(Dispatchers.IO) { fotos.excluirArquivo(caminho) }
    }

    override suspend fun salvarCaptura(avaliacaoId: Long, jpeg: ByteArray): String = withContext(Dispatchers.IO) {
        val caminho = "${ArmazenamentoFotosImpl.PASTA}/$avaliacaoId/capturas/${UUID.randomUUID()}.jpg.enc"
        fotos.gravarCifrado(caminho, jpeg)
        caminho
    }

    private fun caminhoMascara(foto: FotoAvaliacao, nome: String): String {
        val seguro = nome.replace(Regex("[^A-Za-z0-9_-]"), "_")
        return "${foto.caminhoArquivo}${ArmazenamentoFotosImpl.SUFIXO_MASCARAS}/$seguro.msk.enc"
    }
}
