package br.com.alinealves.avaliacaopostural.domain.pose

import br.com.alinealves.avaliacaopostural.domain.model.MotivoReprovacao
import br.com.alinealves.avaliacaopostural.domain.model.OrigemPonto
import br.com.alinealves.avaliacaopostural.domain.model.PontoAnatomico
import br.com.alinealves.avaliacaopostural.domain.model.SlotProtocolo
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto
import br.com.alinealves.avaliacaopostural.domain.model.Vista
import kotlin.math.max
import kotlin.math.min

/**
 * Controle de qualidade automático (seção 4 do PROMPT). Funções puras.
 *
 * Limiares são TÉCNICOS (qualidade de imagem/detecção), não clínicos. A confiança mínima 0,6
 * vem do requisito; brilho e nitidez precisam ser calibrados com fotos reais do cliente.
 */
object ControleQualidade {

    /** Requisito: confiança média dos landmarks >= 0,6. */
    const val CONFIANCA_MINIMA = 0.6

    /** Luminância média abaixo disso = foto escura. */
    const val BRILHO_MINIMO = 0.20

    /** Variância do Laplaciano (imagem de 512 px) abaixo disso = borrada. CALIBRAR com fotos reais. */
    const val NITIDEZ_MINIMA = 30.0

    /** Duas detecções que se sobrepõem mais que isso são a mesma pessoa. */
    const val SOBREPOSICAO_DUPLICATA = 0.5

    /** Extremos do corpo que precisam estar dentro da foto: nariz, calcanhares e pontas dos pés. */
    private val EXTREMOS = listOf(0, 29, 30, 31, 32)

    /** Landmarks do corpo (ombros aos pés), usados quando o slot não define pontos. */
    private val CORPO = 11..32

    private val VISTAS_CORPO_INTEIRO = setOf(Vista.ANTERIOR, Vista.POSTERIOR, Vista.LATERAL_D, Vista.LATERAL_E)

    fun avaliar(deteccao: DeteccaoPose, metricas: MetricasImagem, slot: SlotProtocolo): List<MotivoReprovacao> =
        buildList {
            val pessoas = pessoasDistintas(deteccao.pessoas)
            val principal = principal(pessoas)
            when {
                principal == null -> add(MotivoReprovacao.NENHUMA_PESSOA)
                else -> {
                    if (pessoas.size > 1) add(MotivoReprovacao.MULTIPLAS_PESSOAS)
                    if (slot.vista in VISTAS_CORPO_INTEIRO && !corpoInteiro(principal)) {
                        add(MotivoReprovacao.PESSOA_INCOMPLETA)
                    }
                    if (confiancaMedia(principal, slot) < CONFIANCA_MINIMA) add(MotivoReprovacao.CONFIANCA_BAIXA)
                }
            }
            if (metricas.brilhoMedio < BRILHO_MINIMO) add(MotivoReprovacao.IMAGEM_ESCURA)
            if (metricas.nitidez < NITIDEZ_MINIMA) add(MotivoReprovacao.IMAGEM_BORRADA)
        }

    /** Pessoa principal = a de maior área (a mais próxima/central em fotos de avaliação). */
    fun principal(pessoas: List<PessoaDetectada>): PessoaDetectada? =
        pessoas.filter { it.landmarks.isNotEmpty() }.maxByOrNull { caixa(it).area }

    /** Remove detecções duplicadas da mesma pessoa (caixas muito sobrepostas). */
    fun pessoasDistintas(pessoas: List<PessoaDetectada>): List<PessoaDetectada> {
        val ordenadas = pessoas.filter { it.landmarks.isNotEmpty() }.sortedByDescending { caixa(it).area }
        val resultado = mutableListOf<PessoaDetectada>()
        for (p in ordenadas) {
            if (resultado.none { sobreposicao(caixa(it), caixa(p)) > SOBREPOSICAO_DUPLICATA }) resultado += p
        }
        return resultado
    }

    fun corpoInteiro(pessoa: PessoaDetectada): Boolean = EXTREMOS.all { i ->
        val l = pessoa.landmark(i) ?: return@all false
        l.x in 0.0..1.0 && l.y in 0.0..1.0
    }

    /**
     * Média da confiança dos pontos que ESTA vista usa (definidos no protocolo).
     * Nas laterais, o lado oposto fica oculto e teria confiança baixa naturalmente;
     * por isso não se usa a média dos 33 pontos.
     */
    fun confiancaMedia(pessoa: PessoaDetectada, slot: SlotProtocolo): Double {
        val indices = slot.pontosNecessarios.mapNotNull { it.indiceMediaPipe }.ifEmpty { CORPO.toList() }
        return indices.map { pessoa.landmark(it)?.confianca ?: 0.0 }.average()
    }

    fun pontoBaixaConfianca(ponto: PontoAnatomico): Boolean =
        ponto.origem == OrigemPonto.IA && (ponto.confianca ?: 0.0) < CONFIANCA_MINIMA

    /** Converte a pessoa detectada em pontos do app (só os tipos que o app usa). */
    fun paraPontos(pessoa: PessoaDetectada, fotoId: Long): List<PontoAnatomico> =
        TipoPonto.entries.mapNotNull { tipo ->
            val indice = tipo.indiceMediaPipe ?: return@mapNotNull null
            val l = pessoa.landmark(indice) ?: return@mapNotNull null
            PontoAnatomico(
                fotoId = fotoId,
                tipo = tipo,
                x = l.x,
                y = l.y,
                confianca = l.confianca,
                origem = OrigemPonto.IA,
            )
        }

    // ---------- caixas ----------

    data class Caixa(val x0: Double, val y0: Double, val x1: Double, val y1: Double) {
        val area: Double get() = max(0.0, x1 - x0) * max(0.0, y1 - y0)
    }

    /** Caixa envolvente dos landmarks, limitada à imagem. */
    fun caixa(p: PessoaDetectada): Caixa {
        val xs = p.landmarks.map { it.x.coerceIn(0.0, 1.0) }
        val ys = p.landmarks.map { it.y.coerceIn(0.0, 1.0) }
        return Caixa(xs.min(), ys.min(), xs.max(), ys.max())
    }

    /** Interseção sobre união (0 = separadas, 1 = idênticas). */
    fun sobreposicao(a: Caixa, b: Caixa): Double {
        val inter = Caixa(max(a.x0, b.x0), max(a.y0, b.y0), min(a.x1, b.x1), min(a.y1, b.y1)).area
        val uniao = a.area + b.area - inter
        return if (uniao <= 0.0) 0.0 else inter / uniao
    }
}
