package br.com.alinealves.avaliacaopostural.domain.laudo

import br.com.alinealves.avaliacaopostural.domain.geometry.Simetrografo
import br.com.alinealves.avaliacaopostural.domain.model.Aluno
import br.com.alinealves.avaliacaopostural.domain.model.Avaliacao
import br.com.alinealves.avaliacaopostural.domain.model.CapturaAnalise
import br.com.alinealves.avaliacaopostural.domain.model.FotoAvaliacao
import br.com.alinealves.avaliacaopostural.domain.model.MedidaRegistrada
import br.com.alinealves.avaliacaopostural.domain.model.PontoAnatomico
import br.com.alinealves.avaliacaopostural.domain.model.SlotProtocolo
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto
import kotlin.math.max
import kotlin.math.min

/** Uma foto do laudo: imagem original + simetrógrafo + pontos efetivos + medidas registradas na aprovação. */
data class FotoLaudo(
    val slot: SlotProtocolo,
    val foto: FotoAvaliacao,
    val pontos: List<PontoAnatomico>,
    val simetrografo: Simetrografo,
    val medidas: List<MedidaRegistrada>,
)

/** Tudo o que vai no PDF (seção 4, item 9). Só existe para avaliação APROVADA. */
data class ConteudoLaudo(
    val aluno: Aluno,
    val idadeNaAvaliacao: Int,
    val avaliacao: Avaliacao,
    val fotos: List<FotoLaudo>,
    val capturas: List<CapturaAnalise>,
    /** Versões dos modelos de pose usados nas fotos (normalmente uma só). */
    val modelosPose: List<String>,
)

data class OpcoesLaudo(
    /** LGPD (seção 10): borrar o rosto nas fotos do PDF. Ligado por padrão. */
    val borrarRosto: Boolean = true,
    val incluirCapturas: Boolean = true,
)

/** PDF gerado num arquivo temporário do app, até ser compartilhado/salvo pelo profissional. */
data class ArquivoLaudo(val caminhoAbsoluto: String, val nomeSugerido: String, val paginas: Int)

/** Implementação Android em `data` (PdfDocument). */
interface GeradorLaudo {
    suspend fun gerar(conteudo: ConteudoLaudo, opcoes: OpcoesLaudo): ArquivoLaudo
}

/** Retângulo em PIXELS da imagem original. */
data class Retangulo(val x0: Double, val y0: Double, val x1: Double, val y1: Double) {
    val largura: Double get() = x1 - x0
    val altura: Double get() = y1 - y0
}

/** Região do rosto a borrar, estimada pelos pontos da face (nariz, olhos, orelhas). */
object RegiaoRosto {

    private val FACE = listOf(TipoPonto.NARIZ, TipoPonto.OLHO_D, TipoPonto.OLHO_E, TipoPonto.ORELHA_D, TipoPonto.ORELHA_E)

    /** Meia largura mínima do rosto como fração da altura da imagem (pessoa de corpo inteiro). */
    const val MEIA_LARGURA_MINIMA = 0.035

    /**
     * Caixa generosa em torno dos pontos da face: cobre testa e queixo. Em caso de dúvida, borra a mais.
     * @return null se houver menos de 2 pontos da face.
     */
    fun estimar(pontos: List<PontoAnatomico>, larguraPx: Int, alturaPx: Int): Retangulo? {
        val face = pontos.filter { it.tipo in FACE }.map { it.x * larguraPx to it.y * alturaPx }
        if (face.size < 2) return null
        val xs = face.map { it.first }
        val ys = face.map { it.second }
        val cx = xs.average()
        val cy = ys.average()
        val espalhamento = max(xs.max() - xs.min(), ys.max() - ys.min())
        val meia = max(espalhamento * 0.9, alturaPx * MEIA_LARGURA_MINIMA)
        return Retangulo(
            x0 = max(0.0, cx - meia * 1.2),
            y0 = max(0.0, cy - meia * 1.7),
            x1 = min(larguraPx.toDouble(), cx + meia * 1.2),
            y1 = min(alturaPx.toDouble(), cy + meia * 1.5),
        ).takeIf { it.largura > 0 && it.altura > 0 }
    }
}
