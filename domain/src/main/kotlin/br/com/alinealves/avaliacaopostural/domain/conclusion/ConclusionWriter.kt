package br.com.alinealves.avaliacaopostural.domain.conclusion

import br.com.alinealves.avaliacaopostural.domain.model.CodigoMedida
import br.com.alinealves.avaliacaopostural.domain.model.ComponenteMedida
import br.com.alinealves.avaliacaopostural.domain.model.Direcao
import br.com.alinealves.avaliacaopostural.domain.model.OrigemMedida
import br.com.alinealves.avaliacaopostural.domain.model.TipoAchado
import br.com.alinealves.avaliacaopostural.domain.model.UnidadeMedida
import br.com.alinealves.avaliacaopostural.domain.model.Vista
import br.com.alinealves.avaliacaopostural.domain.rules.Classificacao
import br.com.alinealves.avaliacaopostural.domain.rules.MotorRegras
import javax.inject.Inject

/**
 * Achado aprovado pelo profissional, em forma estruturada. É TUDO o que um redator recebe:
 * sem nome do aluno, sem fotos, sem dados pessoais (requisito da fase 2 com LLM).
 */
data class AchadoEstruturado(
    val slot: Int,
    val vista: Vista,
    val regraId: String,
    val medida: CodigoMedida,
    val componente: ComponenteMedida,
    val valor: Double?,
    val unidade: UnidadeMedida,
    val valorCm: Double?,
    val direcao: Direcao?,
    val classificacao: Classificacao,
    val origem: OrigemMedida,
    val aproximada: Boolean,
    /** Frase aceita (ou editada) pelo profissional. */
    val texto: String,
)

data class PadraoEstruturado(val padraoId: String, val texto: String, val regrasBase: List<String>)

data class EntradaConclusao(
    val achados: List<AchadoEstruturado>,
    val padroes: List<PadraoEstruturado>,
    /** Observações livres do profissional. */
    val observacoes: List<String>,
) {
    companion object {
        /** Só os itens que entram na conclusão (aceitos/editados e não bloqueados). */
        fun de(itens: List<ItemConclusao>): EntradaConclusao {
            val validos = itens.filter { it.entraNaConclusao }
            return EntradaConclusao(
                achados = validos.mapNotNull { item ->
                    val a = item.achado ?: return@mapNotNull null
                    AchadoEstruturado(
                        slot = a.slot,
                        vista = a.vista,
                        regraId = a.regra.id,
                        medida = a.medida.codigo,
                        componente = a.medida.componente,
                        valor = a.medida.valor,
                        unidade = a.medida.unidade,
                        valorCm = a.medida.valorCm,
                        direcao = a.medida.direcao,
                        classificacao = a.classificacao,
                        origem = a.medida.origem,
                        aproximada = a.medida.aproximada,
                        texto = item.textoFinal,
                    )
                },
                padroes = validos.mapNotNull { item ->
                    val p = item.padrao ?: return@mapNotNull null
                    PadraoEstruturado(p.padrao.id, item.textoFinal, p.base.map { it.regra.id }.distinct())
                },
                observacoes = validos.filter { it.tipo == TipoAchado.OBSERVACAO }.map { it.textoFinal }.filter { it.isNotBlank() },
            )
        }
    }
}

/**
 * Camada 3 do motor de conclusão (seção 8): redige o texto a partir dos achados aprovados.
 * MVP: [TemplateConclusionWriter] (offline). Fase 2: `LlmConclusionWriter`, que chama o NOSSO
 * backend (nunca o provedor de LLM direto do app) enviando só [EntradaConclusao].
 */
interface ConclusionWriter {
    suspend fun redigir(entrada: EntradaConclusao): String
}

/**
 * Redação por template. Cada frase cita a medida que a sustenta, o valor e a origem dos pontos.
 * Linguagem: "observa-se", "sugere", "compatível com"; nunca "diagnóstico".
 */
class TemplateConclusionWriter @Inject constructor() : ConclusionWriter {

    override suspend fun redigir(entrada: EntradaConclusao): String = buildString {
        appendLine(ABERTURA)

        entrada.achados.groupBy { it.slot }.toSortedMap().forEach { (slot, achados) ->
            appendLine()
            appendLine("${NomesRelatorio.vista(achados.first().vista)} (foto $slot)")
            achados.forEach { appendLine("- ${frase(it.texto)} ${referencia(it)}") }
        }

        if (entrada.padroes.isNotEmpty()) {
            appendLine()
            appendLine("Padrões observados")
            entrada.padroes.forEach { appendLine("- ${frase(it.texto)}") }
        }

        if (entrada.achados.isEmpty() && entrada.padroes.isEmpty()) {
            appendLine()
            appendLine(SEM_ACHADOS)
        }

        if (entrada.observacoes.isNotEmpty()) {
            appendLine()
            appendLine("Observações do profissional")
            entrada.observacoes.forEach { appendLine("- ${frase(it)}") }
        }

        appendLine()
        append(FECHAMENTO)
    }

    /** "[Desnível de ombros: 4,5° (1,2 cm); pontos aproximados por IA]". */
    fun referencia(a: AchadoEstruturado): String {
        val nome = listOfNotNull(NomesRelatorio.medida(a.medida), NomesRelatorio.componente(a.componente)).joinToString(", ")
        val valor = a.valor?.let { v ->
            val principal = MotorRegras.formatar(v, a.unidade)
            val cm = a.valorCm?.takeIf { a.unidade == UnidadeMedida.GRAUS }?.let { " (${MotorRegras.formatar(it, UnidadeMedida.CM)})" }.orEmpty()
            principal + cm
        }
        val detalhes = listOfNotNull(
            NomesRelatorio.origem(a.origem),
            "referência aproximada pelo centro articular".takeIf { a.aproximada },
        ).joinToString("; ")
        return "[" + listOfNotNull(valor?.let { "$nome: $it" } ?: nome, detalhes).joinToString("; ") + "]"
    }

    private fun frase(texto: String): String {
        val t = texto.trim()
        return if (t.isEmpty() || t.last() in ".!?") t else "$t."
    }

    companion object {
        const val ABERTURA =
            "Avaliação postural por imagem, com pontos anatômicos e medidas revisados pelo profissional responsável."
        const val SEM_ACHADOS =
            "Nas medidas realizadas, não se observam desvios fora das faixas de referência adotadas."
        const val FECHAMENTO =
            "Os achados acima são observações posturais baseadas em imagem e devem ser interpretados pelo " +
                "profissional responsável em conjunto com a avaliação presencial."
    }
}
