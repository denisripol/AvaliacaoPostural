package br.com.alinealves.avaliacaopostural.domain.rules

import br.com.alinealves.avaliacaopostural.domain.model.Medida
import br.com.alinealves.avaliacaopostural.domain.model.UnidadeMedida
import br.com.alinealves.avaliacaopostural.domain.model.Vista
import java.util.Locale

/** Medidas de uma foto, com o slot e a vista de onde vieram. */
data class MedidasFoto(val slot: Int, val vista: Vista, val medidas: List<Medida>)

/** Medida com a regra que a classificou (null = nenhuma regra se aplica ou medida indisponível). */
data class MedidaClassificada(
    val slot: Int,
    val vista: Vista,
    val medida: Medida,
    val regra: Regra?,
    val classificacao: Classificacao?,
)

/** Achado sugerido pela regra (classificação diferente de NORMAL). */
data class Achado(
    val slot: Int,
    val vista: Vista,
    val medida: Medida,
    val regra: Regra,
    val classificacao: Classificacao,
    val texto: String,
) {
    /** Identifica o achado de forma estável entre recálculos (para a edição item a item da Etapa 7). */
    val chave: String get() = "${regra.id}|$slot|${medida.componente}"

    /** Depende de ponto da IA com confiança < 0,6 ainda não confirmado: não pode entrar na conclusão. */
    val bloqueado: Boolean get() = medida.bloqueada
}

/** Padrão sugerido pela combinação de achados. */
data class AchadoPadrao(val padrao: Padrao, val base: List<Achado>) {
    val texto: String get() = padrao.texto
    val bloqueado: Boolean get() = base.any { it.bloqueado }
}

data class ResultadoRegras(
    val versaoRegras: String,
    val medidas: List<MedidaClassificada>,
    val achados: List<Achado>,
    val padroes: List<AchadoPadrao>,
) {
    val bloqueados: Int get() = achados.count { it.bloqueado }
}

/**
 * Camada 2 do motor de conclusão (seção 8): classifica as medidas com as regras do JSON e combina
 * os achados em padrões. Determinístico e sem caixa-preta: cada achado aponta a medida e a regra.
 */
object MotorRegras {

    /** Placeholders aceitos nos textos das regras. `{valor_cm}` fica vazio quando a foto não está calibrada. */
    val PLACEHOLDERS = setOf("valor", "valor_cm", "componente", "classificacao")

    private val LOCALE = Locale.forLanguageTag("pt-BR")

    fun avaliar(conjunto: ConjuntoRegras, fotos: List<MedidasFoto>): ResultadoRegras {
        val classificadas = fotos.flatMap { f -> f.medidas.map { classificar(conjunto, f.slot, f.vista, it) } }
        val achados = classificadas.mapNotNull { c ->
            val regra = c.regra ?: return@mapNotNull null
            val classe = c.classificacao ?: return@mapNotNull null
            if (classe == Classificacao.NORMAL) return@mapNotNull null
            Achado(c.slot, c.vista, c.medida, regra, classe, texto(conjunto, regra, c.medida, classe))
        }
        return ResultadoRegras(conjunto.versao, classificadas, achados, padroes(conjunto, achados))
    }

    fun classificar(conjunto: ConjuntoRegras, slot: Int, vista: Vista, medida: Medida): MedidaClassificada {
        val valor = medida.valor ?: return MedidaClassificada(slot, vista, medida, null, null)
        val regra = regraPara(conjunto, medida) ?: return MedidaClassificada(slot, vista, medida, null, null)
        val faixa = regra.faixas.firstOrNull { it.contem(valor) }
        return MedidaClassificada(slot, vista, medida, regra, faixa?.classificacao)
    }

    /** Primeira regra do arquivo que vale para a medida, o componente e o sentido. */
    fun regraPara(conjunto: ConjuntoRegras, medida: Medida): Regra? = conjunto.regras.firstOrNull { r ->
        r.medida == medida.codigo &&
            (r.componentes.isEmpty() || medida.componente in r.componentes) &&
            // Sem sentido definido (valor zero) vale qualquer regra da medida.
            (r.direcoes.isEmpty() || medida.direcao == null || medida.direcao in r.direcoes)
    }

    fun padroes(conjunto: ConjuntoRegras, achados: List<Achado>): List<AchadoPadrao> =
        conjunto.padroes.mapNotNull { p ->
            val porCondicao = p.condicoes.map { c ->
                achados.filter { a ->
                    a.regra.id == c.regraId &&
                        a.classificacao >= c.minima &&
                        (c.direcoes.isEmpty() || a.medida.direcao in c.direcoes)
                }
            }
            if (porCondicao.any { it.isEmpty() }) null else AchadoPadrao(p, porCondicao.flatten().distinct())
        }

    fun texto(conjunto: ConjuntoRegras, regra: Regra, medida: Medida, classe: Classificacao): String {
        val modelo = medida.direcao?.let { regra.textosPorDirecao[it] } ?: regra.texto
        return modelo
            .replace("{valor}", formatar(medida.valor, medida.unidade))
            .replace("{valor_cm}", medida.valorCm?.let { formatar(it, UnidadeMedida.CM) }.orEmpty())
            .replace("{componente}", conjunto.nomesComponentes[medida.componente] ?: medida.componente.name.lowercase())
            .replace("{classificacao}", nomeClassificacao(classe))
            .trim()
    }

    fun formatar(valor: Double?, unidade: UnidadeMedida): String {
        if (valor == null) return ""
        val numero = String.format(LOCALE, "%.1f", valor)
        return when (unidade) {
            UnidadeMedida.GRAUS -> "$numero°"
            UnidadeMedida.CM -> "$numero cm"
        }
    }

    fun nomeClassificacao(c: Classificacao): String = when (c) {
        Classificacao.NORMAL -> "dentro da faixa de referência"
        Classificacao.LEVE -> "leve"
        Classificacao.MODERADO -> "moderado"
        Classificacao.ACENTUADO -> "acentuado"
    }
}
