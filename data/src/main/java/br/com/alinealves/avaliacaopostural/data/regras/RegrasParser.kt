package br.com.alinealves.avaliacaopostural.data.regras

import br.com.alinealves.avaliacaopostural.domain.model.CodigoMedida
import br.com.alinealves.avaliacaopostural.domain.model.ComponenteMedida
import br.com.alinealves.avaliacaopostural.domain.model.Direcao
import br.com.alinealves.avaliacaopostural.domain.rules.Classificacao
import br.com.alinealves.avaliacaopostural.domain.rules.CondicaoPadrao
import br.com.alinealves.avaliacaopostural.domain.rules.ConjuntoRegras
import br.com.alinealves.avaliacaopostural.domain.rules.Faixa
import br.com.alinealves.avaliacaopostural.domain.rules.Padrao
import br.com.alinealves.avaliacaopostural.domain.rules.Regra
import br.com.alinealves.avaliacaopostural.domain.rules.RegrasInvalidasException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

@Serializable
internal data class RegrasJson(
    val versao: String,
    val revisar: Boolean = false,
    val observacao: String = "",
    @SerialName("nomes_componentes") val nomesComponentes: Map<String, String> = emptyMap(),
    val regras: List<RegraJson>,
    val padroes: List<PadraoJson> = emptyList(),
)

@Serializable
internal data class RegraJson(
    val id: String,
    val medida: String,
    val componentes: List<String> = emptyList(),
    val direcoes: List<String> = emptyList(),
    val faixas: List<FaixaJson>,
    val texto: String = "",
    @SerialName("textos_por_direcao") val textosPorDirecao: Map<String, String> = emptyMap(),
    val fonte: String = "",
    // Sem o campo, a regra é tratada como provisória: só deixa de ser quando o profissional diz.
    val revisar: Boolean = true,
)

@Serializable
internal data class FaixaJson(val classificacao: String, val min: Double? = null, val max: Double? = null)

@Serializable
internal data class PadraoJson(
    val id: String,
    val condicoes: List<CondicaoJson>,
    val texto: String,
    val fonte: String = "",
    val revisar: Boolean = true,
)

@Serializable
internal data class CondicaoJson(
    val regra: String,
    val minima: String = "LEVE",
    val direcoes: List<String> = emptyList(),
)

/**
 * Converte `regras_v1.json` para o domínio. Como o protocolo, o arquivo é editado à mão:
 * código desconhecido, faixa sobreposta ou texto com "diagnóstico" são erro.
 */
object RegrasParser {

    private val json = Json { ignoreUnknownKeys = true }

    /** @throws RegrasInvalidasException */
    fun parse(conteudo: String): ConjuntoRegras {
        val dto = try {
            json.decodeFromString<RegrasJson>(conteudo)
        } catch (e: SerializationException) {
            throw RegrasInvalidasException(listOf("JSON malformado: ${e.message}"))
        } catch (e: IllegalArgumentException) {
            throw RegrasInvalidasException(listOf("JSON malformado: ${e.message}"))
        }

        val problemas = mutableListOf<String>()
        val regras = dto.regras.map { r ->
            Regra(
                id = r.id.trim(),
                medida = enumOu<CodigoMedida>(r.medida, "${r.id}: medida", problemas) ?: CodigoMedida.INCLINACAO_CABECA,
                componentes = r.componentes.mapNotNull { enumOu<ComponenteMedida>(it, "${r.id}: componente", problemas) }.toSet(),
                direcoes = r.direcoes.mapNotNull { enumOu<Direcao>(it, "${r.id}: direção", problemas) }.toSet(),
                faixas = r.faixas.mapNotNull { f ->
                    enumOu<Classificacao>(f.classificacao, "${r.id}: classificação", problemas)?.let { Faixa(it, f.min, f.max) }
                },
                texto = r.texto.trim(),
                textosPorDirecao = r.textosPorDirecao.mapNotNull { (k, v) ->
                    enumOu<Direcao>(k, "${r.id}: textos_por_direcao", problemas)?.let { it to v.trim() }
                }.toMap(),
                fonte = r.fonte.trim(),
                revisar = r.revisar,
            )
        }
        val padroes = dto.padroes.map { p ->
            Padrao(
                id = p.id.trim(),
                condicoes = p.condicoes.map { c ->
                    CondicaoPadrao(
                        regraId = c.regra.trim(),
                        minima = enumOu<Classificacao>(c.minima, "${p.id}: mínima", problemas) ?: Classificacao.LEVE,
                        direcoes = c.direcoes.mapNotNull { enumOu<Direcao>(it, "${p.id}: direção", problemas) }.toSet(),
                    )
                },
                texto = p.texto.trim(),
                fonte = p.fonte.trim(),
                revisar = p.revisar,
            )
        }
        val nomes = dto.nomesComponentes.mapNotNull { (k, v) ->
            enumOu<ComponenteMedida>(k, "nomes_componentes", problemas)?.let { it to v.trim() }
        }.toMap()

        val conjunto = ConjuntoRegras(dto.versao.trim(), dto.revisar, regras, padroes, nomes)
        problemas += conjunto.validar()
        if (problemas.isNotEmpty()) throw RegrasInvalidasException(problemas)
        return conjunto
    }

    private inline fun <reified E : Enum<E>> enumOu(valor: String, onde: String, problemas: MutableList<String>): E? =
        enumValues<E>().firstOrNull { it.name == valor.trim() }
            ?: null.also { problemas += "$onde desconhecido(a): \"$valor\"" }
}
