package br.com.alinealves.avaliacaopostural.data.protocolo

import br.com.alinealves.avaliacaopostural.domain.model.CodigoMedida
import br.com.alinealves.avaliacaopostural.domain.model.Protocolo
import br.com.alinealves.avaliacaopostural.domain.model.ProtocoloInvalidoException
import br.com.alinealves.avaliacaopostural.domain.model.RegraLinhaPrumo
import br.com.alinealves.avaliacaopostural.domain.model.SlotProtocolo
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto
import br.com.alinealves.avaliacaopostural.domain.model.Vista
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

@Serializable
internal data class ProtocoloJson(
    val versao: String,
    val revisar: Boolean = false,
    val observacao: String = "",
    val slots: List<SlotJson>,
)

@Serializable
internal data class SlotJson(
    val id: Int,
    val nome: String,
    val vista: String,
    @SerialName("instrucoes_de_foto") val instrucoesDeFoto: String = "",
    @SerialName("pontos_necessarios") val pontosNecessarios: List<String> = emptyList(),
    val medidas: List<String> = emptyList(),
    @SerialName("regra_linha_prumo") val regraLinhaPrumo: String = RegraLinhaPrumo.NENHUMA.name,
)

/**
 * Converte o JSON do protocolo para o modelo de domínio.
 * Códigos desconhecidos (vista, ponto, medida, regra) são erro: o arquivo é editado à mão e
 * um erro de digitação não pode passar despercebido.
 */
object ProtocoloParser {

    private val json = Json { ignoreUnknownKeys = true }

    /** @throws ProtocoloInvalidoException */
    fun parse(conteudo: String): Protocolo {
        val dto = try {
            json.decodeFromString<ProtocoloJson>(conteudo)
        } catch (e: SerializationException) {
            throw ProtocoloInvalidoException(listOf("JSON malformado: ${e.message}"))
        } catch (e: IllegalArgumentException) {
            throw ProtocoloInvalidoException(listOf("JSON malformado: ${e.message}"))
        }

        val problemas = mutableListOf<String>()
        val slots = dto.slots.map { s ->
            SlotProtocolo(
                id = s.id,
                nome = s.nome.trim(),
                vista = enumOu<Vista>(s.vista, "slot ${s.id}: vista", problemas) ?: Vista.OUTRA,
                instrucoesDeFoto = s.instrucoesDeFoto.trim(),
                pontosNecessarios = s.pontosNecessarios.mapNotNull {
                    enumOu<TipoPonto>(it, "slot ${s.id}: ponto", problemas)
                },
                medidas = s.medidas.mapNotNull { enumOu<CodigoMedida>(it, "slot ${s.id}: medida", problemas) },
                regraLinhaPrumo = enumOu<RegraLinhaPrumo>(s.regraLinhaPrumo, "slot ${s.id}: regra_linha_prumo", problemas)
                    ?: RegraLinhaPrumo.NENHUMA,
            )
        }
        val protocolo = Protocolo(versao = dto.versao.trim(), slots = slots.sortedBy { it.id })
        problemas += protocolo.validar()
        if (problemas.isNotEmpty()) throw ProtocoloInvalidoException(problemas)
        return protocolo
    }

    private inline fun <reified E : Enum<E>> enumOu(valor: String, onde: String, problemas: MutableList<String>): E? =
        enumValues<E>().firstOrNull { it.name == valor.trim() }
            ?: null.also { problemas += "$onde desconhecido(a): \"$valor\"" }
}
