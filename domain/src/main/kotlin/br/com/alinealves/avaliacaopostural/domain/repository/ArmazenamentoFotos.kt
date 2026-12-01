package br.com.alinealves.avaliacaopostural.domain.repository

/** Resultado da importação: arquivo já normalizado (em pé, sem EXIF) e cifrado. */
data class FotoImportada(
    val caminho: String,
    val larguraPx: Int,
    val alturaPx: Int,
)

class FalhaImportacaoFoto(val motivo: Motivo, causa: Throwable? = null) :
    Exception("Falha ao importar foto: $motivo", causa) {
    enum class Motivo { ARQUIVO_ILEGIVEL, FORMATO_NAO_SUPORTADO, ARQUIVO_GRANDE_DEMAIS }
}

/**
 * Armazenamento das imagens no diretório interno do app, sempre cifradas.
 * Nunca usa pastas públicas.
 */
interface ArmazenamentoFotos {
    /**
     * Copia a imagem de [origem] (URI do Photo Picker), aplica a rotação EXIF aos pixels,
     * reduz para o tamanho de trabalho, remove metadados (inclusive GPS) e grava cifrada.
     * @throws FalhaImportacaoFoto
     */
    suspend fun importar(origem: String, avaliacaoId: Long, slot: Int): FotoImportada

    suspend fun excluir(caminho: String)

    /** Apaga todos os arquivos de uma avaliação. */
    suspend fun excluirDaAvaliacao(avaliacaoId: Long)
}
