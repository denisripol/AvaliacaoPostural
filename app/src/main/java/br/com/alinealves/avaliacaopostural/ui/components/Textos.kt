package br.com.alinealves.avaliacaopostural.ui.components

import androidx.annotation.StringRes
import br.com.alinealves.avaliacaopostural.R
import br.com.alinealves.avaliacaopostural.domain.model.Lateralidade
import br.com.alinealves.avaliacaopostural.domain.model.Sexo
import br.com.alinealves.avaliacaopostural.domain.usecase.aluno.ErroAluno
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Conversões de valores do domínio para textos exibidos (pt-BR). */
object Textos {
    val LOCALE_BR: Locale = Locale.forLanguageTag("pt-BR")
    private val formatoData = DateTimeFormatter.ofPattern("dd/MM/yyyy", LOCALE_BR)

    fun data(data: LocalDate): String = data.format(formatoData)

    /** 172.0 → "172"; 72.5 → "72,5". */
    fun decimal(valor: Double): String =
        NumberFormat.getNumberInstance(LOCALE_BR).apply {
            maximumFractionDigits = 2
            isGroupingUsed = false
        }.format(valor)

    @StringRes
    fun sexo(sexo: Sexo): Int = when (sexo) {
        Sexo.MASCULINO -> R.string.sexo_masculino
        Sexo.FEMININO -> R.string.sexo_feminino
    }

    @StringRes
    fun lateralidade(l: Lateralidade): Int = when (l) {
        Lateralidade.DESTRO -> R.string.lateralidade_destro
        Lateralidade.CANHOTO -> R.string.lateralidade_canhoto
        Lateralidade.AMBIDESTRO -> R.string.lateralidade_ambidestro
    }

    @StringRes
    fun erro(erro: ErroAluno): Int = when (erro) {
        ErroAluno.OBRIGATORIO -> R.string.erro_obrigatorio
        ErroAluno.NOME_CURTO -> R.string.erro_nome_curto
        ErroAluno.NOME_LONGO -> R.string.erro_nome_longo
        ErroAluno.DATA_FUTURA -> R.string.erro_data_futura
        ErroAluno.IDADE_INVALIDA -> R.string.erro_idade_invalida
        ErroAluno.NUMERO_INVALIDO -> R.string.erro_numero_invalido
        ErroAluno.ALTURA_FORA_DA_FAIXA -> R.string.erro_altura_faixa
        ErroAluno.PESO_FORA_DA_FAIXA -> R.string.erro_peso_faixa
        ErroAluno.TEXTO_LONGO -> R.string.erro_texto_longo
    }
}
