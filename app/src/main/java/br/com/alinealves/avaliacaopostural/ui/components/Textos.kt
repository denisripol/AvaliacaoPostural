package br.com.alinealves.avaliacaopostural.ui.components

import androidx.annotation.StringRes
import br.com.alinealves.avaliacaopostural.R
import br.com.alinealves.avaliacaopostural.domain.model.Lateralidade
import br.com.alinealves.avaliacaopostural.domain.model.MotivoReprovacao
import br.com.alinealves.avaliacaopostural.domain.model.Sexo
import br.com.alinealves.avaliacaopostural.domain.model.StatusAvaliacao
import br.com.alinealves.avaliacaopostural.domain.model.Vista
import br.com.alinealves.avaliacaopostural.domain.repository.FalhaImportacaoFoto
import br.com.alinealves.avaliacaopostural.domain.usecase.aluno.ErroAluno
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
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

    private val formatoDataHora = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", LOCALE_BR)

    fun dataHora(instante: Instant, zona: ZoneId = ZoneId.systemDefault()): String =
        instante.atZone(zona).format(formatoDataHora)

    @StringRes
    fun status(status: StatusAvaliacao): Int = when (status) {
        StatusAvaliacao.RASCUNHO -> R.string.status_rascunho
        StatusAvaliacao.EM_REVISAO -> R.string.status_em_revisao
        StatusAvaliacao.APROVADA -> R.string.status_aprovada
    }

    @StringRes
    fun vista(vista: Vista): Int = when (vista) {
        Vista.ANTERIOR -> R.string.vista_anterior
        Vista.POSTERIOR -> R.string.vista_posterior
        Vista.LATERAL_D -> R.string.vista_lateral_d
        Vista.LATERAL_E -> R.string.vista_lateral_e
        Vista.ADAMS -> R.string.vista_adams
        Vista.OUTRA -> R.string.vista_outra
    }

    @StringRes
    fun motivo(motivo: MotivoReprovacao): Int = when (motivo) {
        MotivoReprovacao.RESOLUCAO_BAIXA -> R.string.motivo_resolucao_baixa
        MotivoReprovacao.ORIENTACAO_PAISAGEM -> R.string.motivo_orientacao_paisagem
        MotivoReprovacao.PESSOA_INCOMPLETA -> R.string.motivo_pessoa_incompleta
        MotivoReprovacao.MULTIPLAS_PESSOAS -> R.string.motivo_multiplas_pessoas
        MotivoReprovacao.NENHUMA_PESSOA -> R.string.motivo_nenhuma_pessoa
        MotivoReprovacao.CONFIANCA_BAIXA -> R.string.motivo_confianca_baixa
        MotivoReprovacao.IMAGEM_ESCURA -> R.string.motivo_imagem_escura
        MotivoReprovacao.IMAGEM_BORRADA -> R.string.motivo_imagem_borrada
    }

    @StringRes
    fun falha(motivo: FalhaImportacaoFoto.Motivo): Int = when (motivo) {
        FalhaImportacaoFoto.Motivo.ARQUIVO_ILEGIVEL -> R.string.falha_ilegivel
        FalhaImportacaoFoto.Motivo.FORMATO_NAO_SUPORTADO -> R.string.falha_formato
        FalhaImportacaoFoto.Motivo.ARQUIVO_GRANDE_DEMAIS -> R.string.falha_grande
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
