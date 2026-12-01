package br.com.alinealves.avaliacaopostural.domain.usecase.aluno

import br.com.alinealves.avaliacaopostural.domain.model.Lateralidade
import br.com.alinealves.avaliacaopostural.domain.model.Sexo
import java.time.LocalDate
import javax.inject.Inject

/** Dados brutos do formulário de aluno (antes da validação). */
data class AlunoInput(
    val nome: String,
    val dataNascimento: LocalDate?,
    val sexo: Sexo?,
    /** Texto digitado; aceita vírgula ou ponto decimal. */
    val alturaCm: String,
    val pesoKg: String,
    val lateralidade: Lateralidade?,
    val observacoes: String,
)

enum class CampoAluno { NOME, DATA_NASCIMENTO, SEXO, ALTURA, PESO, LATERALIDADE, OBSERVACOES }

enum class ErroAluno {
    OBRIGATORIO,
    NOME_CURTO,
    NOME_LONGO,
    DATA_FUTURA,
    IDADE_INVALIDA,
    NUMERO_INVALIDO,
    ALTURA_FORA_DA_FAIXA,
    PESO_FORA_DA_FAIXA,
    TEXTO_LONGO,
}

data class AlunoValidado(
    val nome: String,
    val dataNascimento: LocalDate,
    val sexo: Sexo,
    val alturaCm: Double,
    val pesoKg: Double,
    val lateralidade: Lateralidade,
    val observacoes: String,
)

sealed interface ResultadoValidacaoAluno {
    data class Valido(val dados: AlunoValidado) : ResultadoValidacaoAluno
    data class Invalido(val erros: Map<CampoAluno, ErroAluno>) : ResultadoValidacaoAluno
}

/**
 * Regras de validação do cadastro de aluno.
 * As faixas de altura/peso servem só para evitar erro de digitação; não são critérios clínicos.
 */
class ValidarAluno @Inject constructor() {

    operator fun invoke(input: AlunoInput, hoje: LocalDate): ResultadoValidacaoAluno {
        val erros = linkedMapOf<CampoAluno, ErroAluno>()

        val nome = normalizarEspacos(input.nome)
        when {
            nome.isEmpty() -> erros[CampoAluno.NOME] = ErroAluno.OBRIGATORIO
            nome.length < NOME_MIN -> erros[CampoAluno.NOME] = ErroAluno.NOME_CURTO
            nome.length > NOME_MAX -> erros[CampoAluno.NOME] = ErroAluno.NOME_LONGO
        }

        val nascimento = input.dataNascimento
        when {
            nascimento == null -> erros[CampoAluno.DATA_NASCIMENTO] = ErroAluno.OBRIGATORIO
            nascimento.isAfter(hoje) -> erros[CampoAluno.DATA_NASCIMENTO] = ErroAluno.DATA_FUTURA
            nascimento.isBefore(hoje.minusYears(IDADE_MAX.toLong())) ->
                erros[CampoAluno.DATA_NASCIMENTO] = ErroAluno.IDADE_INVALIDA
        }

        if (input.sexo == null) erros[CampoAluno.SEXO] = ErroAluno.OBRIGATORIO

        val altura = validarNumero(input.alturaCm, ALTURA_MIN..ALTURA_MAX, ErroAluno.ALTURA_FORA_DA_FAIXA)
        altura.erro?.let { erros[CampoAluno.ALTURA] = it }

        val peso = validarNumero(input.pesoKg, PESO_MIN..PESO_MAX, ErroAluno.PESO_FORA_DA_FAIXA)
        peso.erro?.let { erros[CampoAluno.PESO] = it }

        if (input.lateralidade == null) erros[CampoAluno.LATERALIDADE] = ErroAluno.OBRIGATORIO

        val observacoes = input.observacoes.trim()
        if (observacoes.length > OBSERVACOES_MAX) erros[CampoAluno.OBSERVACOES] = ErroAluno.TEXTO_LONGO

        if (erros.isNotEmpty()) return ResultadoValidacaoAluno.Invalido(erros)

        return ResultadoValidacaoAluno.Valido(
            AlunoValidado(
                nome = nome,
                dataNascimento = requireNotNull(nascimento),
                sexo = requireNotNull(input.sexo),
                alturaCm = requireNotNull(altura.valor),
                pesoKg = requireNotNull(peso.valor),
                lateralidade = requireNotNull(input.lateralidade),
                observacoes = observacoes,
            )
        )
    }

    private class Numero(val valor: Double?, val erro: ErroAluno?)

    private fun validarNumero(
        texto: String,
        faixa: ClosedFloatingPointRange<Double>,
        erroFaixa: ErroAluno,
    ): Numero {
        if (texto.isBlank()) return Numero(null, ErroAluno.OBRIGATORIO)
        val valor = parseDecimal(texto) ?: return Numero(null, ErroAluno.NUMERO_INVALIDO)
        if (valor !in faixa) return Numero(null, erroFaixa)
        return Numero(valor, null)
    }

    companion object {
        const val NOME_MIN = 2
        const val NOME_MAX = 120
        const val IDADE_MAX = 120
        const val ALTURA_MIN = 50.0
        const val ALTURA_MAX = 250.0
        const val PESO_MIN = 10.0
        const val PESO_MAX = 350.0
        const val OBSERVACOES_MAX = 2000

        private val DECIMAL = Regex("""^\d{1,4}([.,]\d{1,2})?$""")
        private val ESPACOS = Regex("""\s+""")

        /** Aceita "172", "172.5" e "172,5". Rejeita separador de milhar, sinal e texto. */
        fun parseDecimal(texto: String): Double? {
            val limpo = texto.trim()
            if (!DECIMAL.matches(limpo)) return null
            return limpo.replace(',', '.').toDoubleOrNull()
        }

        fun normalizarEspacos(texto: String): String = texto.trim().replace(ESPACOS, " ")
    }
}
