package br.com.alinealves.avaliacaopostural.domain.rules

import br.com.alinealves.avaliacaopostural.domain.model.CodigoMedida
import br.com.alinealves.avaliacaopostural.domain.model.ComponenteMedida
import br.com.alinealves.avaliacaopostural.domain.model.Direcao

/** Ordem importa: comparações "pelo menos leve" usam a ordem da enum. */
enum class Classificacao { NORMAL, LEVE, MODERADO, ACENTUADO }

/** Intervalo [min, max) do valor da medida. null = sem limite daquele lado. */
data class Faixa(val classificacao: Classificacao, val min: Double?, val max: Double?) {
    fun contem(v: Double): Boolean = (min == null || v >= min) && (max == null || v < max)
}

/**
 * Regra de classificação de uma medida (seção 8, camada 2). Vem de `assets/rules/regras_v1.json`.
 *
 * Aplica-se à medida [medida] nos [componentes] listados (vazio = todos) e nas [direcoes] listadas
 * (vazio = todas). Permite faixas diferentes por sentido (ex.: anteversão × retroversão).
 */
data class Regra(
    val id: String,
    val medida: CodigoMedida,
    val componentes: Set<ComponenteMedida> = emptySet(),
    val direcoes: Set<Direcao> = emptySet(),
    val faixas: List<Faixa>,
    /** Texto do achado; placeholders em [MotorRegras.PLACEHOLDERS]. */
    val texto: String,
    /** Texto por sentido do desvio; tem prioridade sobre [texto]. */
    val textosPorDirecao: Map<Direcao, String> = emptyMap(),
    val fonte: String,
    /** true = valores provisórios, a revisar pelo profissional responsável. */
    val revisar: Boolean,
)

/** Exige um achado da regra [regraId] com pelo menos a classificação [minima] (e um dos sentidos, se listados). */
data class CondicaoPadrao(
    val regraId: String,
    val minima: Classificacao = Classificacao.LEVE,
    val direcoes: Set<Direcao> = emptySet(),
)

/** Combinação de achados que sugere um padrão (ex.: síndrome cruzada superior). Todas as condições precisam valer. */
data class Padrao(
    val id: String,
    val condicoes: List<CondicaoPadrao>,
    val texto: String,
    val fonte: String,
    val revisar: Boolean,
)

/** Conteúdo do arquivo de regras. [versao] vai para a avaliação e para o laudo. */
data class ConjuntoRegras(
    val versao: String,
    val revisar: Boolean,
    val regras: List<Regra>,
    val padroes: List<Padrao>,
    /** Como cada componente aparece no texto (placeholder `{componente}`). */
    val nomesComponentes: Map<ComponenteMedida, String> = emptyMap(),
) {
    /** Problemas encontrados; vazia = arquivo válido. */
    fun validar(): List<String> = buildList {
        if (versao.isBlank()) add("versão vazia")
        regras.groupBy { it.id }.filter { it.value.size > 1 }.keys.forEach { add("regra repetida: $it") }
        padroes.groupBy { it.id }.filter { it.value.size > 1 }.keys.forEach { add("padrão repetido: $it") }
        regras.forEach { r ->
            if (r.id.isBlank()) add("regra sem id")
            if (r.faixas.isEmpty()) add("${r.id}: sem faixas")
            r.faixas.filter { it.min != null && it.max != null && it.min >= it.max }
                .forEach { add("${r.id}: faixa ${it.classificacao} com min >= max") }
            val ordenadas = r.faixas.sortedBy { it.min ?: Double.NEGATIVE_INFINITY }
            ordenadas.zipWithNext().forEach { (a, b) ->
                val fimA = a.max ?: Double.POSITIVE_INFINITY
                val inicioB = b.min ?: Double.NEGATIVE_INFINITY
                if (inicioB < fimA) add("${r.id}: faixas ${a.classificacao} e ${b.classificacao} se sobrepõem")
            }
            if (r.texto.isBlank() && r.textosPorDirecao.isEmpty()) add("${r.id}: sem texto")
            (listOf(r.texto) + r.textosPorDirecao.values).forEach { addAll(problemasTexto(r.id, it)) }
            if (r.fonte.isBlank()) add("${r.id}: sem fonte")
        }
        val ids = regras.map { it.id }.toSet()
        padroes.forEach { p ->
            if (p.condicoes.isEmpty()) add("${p.id}: padrão sem condições")
            p.condicoes.filter { it.regraId !in ids }.forEach { add("${p.id}: regra inexistente ${it.regraId}") }
            addAll(problemasTexto(p.id, p.texto))
            if (p.texto.isBlank()) add("${p.id}: sem texto")
            if (p.fonte.isBlank()) add("${p.id}: sem fonte")
        }
    }

    companion object {
        /** Termos proibidos no texto (seção 8): a IA sugere, quem conclui é o profissional. */
        private val PROIBIDOS = listOf("diagnóstic", "diagnostic")
        private val PLACEHOLDER = Regex("\\{([a-z_]+)}")

        fun problemasTexto(id: String, texto: String): List<String> = buildList {
            val minusculo = texto.lowercase()
            PROIBIDOS.filter { it in minusculo }.forEach { _ -> add("$id: texto não pode usar \"diagnóstico\"") }
            PLACEHOLDER.findAll(texto).map { it.groupValues[1] }
                .filter { it !in MotorRegras.PLACEHOLDERS }
                .forEach { add("$id: placeholder desconhecido {$it}") }
        }.distinct()
    }
}

class RegrasInvalidasException(val problemas: List<String>) :
    IllegalStateException("Arquivo de regras inválido: ${problemas.joinToString("; ")}")
