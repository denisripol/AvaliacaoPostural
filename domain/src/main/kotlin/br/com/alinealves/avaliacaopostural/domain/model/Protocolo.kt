package br.com.alinealves.avaliacaopostural.domain.model

enum class Vista { ANTERIOR, POSTERIOR, LATERAL_D, LATERAL_E, ADAMS, OUTRA }

/** Onde posicionar automaticamente a linha de prumo (Etapa 4). O profissional pode arrastá-la. */
enum class RegraLinhaPrumo {
    /** Vista anterior. Aproximado pelo ponto médio entre os tornozelos detectados. */
    PONTO_MEDIO_MALEOLOS_MEDIAIS,
    /** Vista posterior. */
    PONTO_MEDIO_CALCANHARES,
    /** Vistas laterais: ligeiramente anterior ao maléolo lateral. */
    ANTERIOR_MALEOLO_LATERAL,
    /** Teste de Adams. */
    LINHA_MEDIA_COLUNA,
    NENHUMA,
}

/** Medidas do MVP (seção 7). O cálculo é implementado na Etapa 6. */
enum class CodigoMedida {
    INCLINACAO_CABECA,
    DESNIVEL_OMBROS,
    DESNIVEL_PELVICO,
    ALINHAMENTO_JOELHOS,
    DESVIO_LATERAL_CORPO,
    DESNIVEL_ESCAPULAS,
    RETROPE,
    ALINHAMENTO_PRUMO,
    ANTERIORIZACAO_CABECA,
    ANGULO_JOELHO_LATERAL,
    INCLINACAO_PELVE_LATERAL,
    GIBOSIDADE,
}

data class SlotProtocolo(
    val id: Int,
    val nome: String,
    val vista: Vista,
    val instrucoesDeFoto: String,
    val pontosNecessarios: List<TipoPonto>,
    val medidas: List<CodigoMedida>,
    val regraLinhaPrumo: RegraLinhaPrumo,
)

/** Protocolo de fotos, configurável em `assets/protocol/protocolo_padrao.json`. */
data class Protocolo(
    val versao: String,
    val slots: List<SlotProtocolo>,
) {
    fun slot(id: Int): SlotProtocolo? = slots.firstOrNull { it.id == id }

    /** Lista de problemas encontrados; vazia = protocolo válido. */
    fun validar(): List<String> = buildList {
        if (versao.isBlank()) add("versão vazia")
        if (slots.size != TOTAL_SLOTS) add("esperados $TOTAL_SLOTS slots, encontrados ${slots.size}")
        val ids = slots.map { it.id }
        if (ids.toSet() != (1..TOTAL_SLOTS).toSet()) add("ids dos slots devem ser 1..$TOTAL_SLOTS sem repetição: $ids")
        slots.filter { it.nome.isBlank() }.forEach { add("slot ${it.id} sem nome") }
    }

    companion object {
        const val TOTAL_SLOTS = 8
    }
}

class ProtocoloInvalidoException(val problemas: List<String>) :
    IllegalStateException("Protocolo inválido: ${problemas.joinToString("; ")}")
