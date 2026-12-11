package br.com.alinealves.avaliacaopostural.ui.components

import androidx.annotation.StringRes
import br.com.alinealves.avaliacaopostural.R
import br.com.alinealves.avaliacaopostural.domain.model.CodigoMedida
import br.com.alinealves.avaliacaopostural.domain.model.ComponenteMedida
import br.com.alinealves.avaliacaopostural.domain.model.Direcao
import br.com.alinealves.avaliacaopostural.domain.model.Lateralidade
import br.com.alinealves.avaliacaopostural.domain.model.OrigemMedida
import br.com.alinealves.avaliacaopostural.domain.model.UnidadeMedida
import br.com.alinealves.avaliacaopostural.domain.rules.Classificacao
import br.com.alinealves.avaliacaopostural.domain.model.MotivoReprovacao
import br.com.alinealves.avaliacaopostural.domain.model.Sexo
import br.com.alinealves.avaliacaopostural.domain.model.StatusAvaliacao
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto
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

    /** Uma casa decimal fixa, pt-BR: 3.0 → "3,0"; -1.25 → "-1,3". */
    fun umaCasa(valor: Double): String =
        NumberFormat.getNumberInstance(LOCALE_BR).apply {
            minimumFractionDigits = 1
            maximumFractionDigits = 1
            isGroupingUsed = false
        }.format(valor)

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

    /** "M" / "F", para listas compactas. */
    @StringRes
    fun sexoAbreviado(sexo: Sexo): Int = when (sexo) {
        Sexo.MASCULINO -> R.string.sexo_masculino_abrev
        Sexo.FEMININO -> R.string.sexo_feminino_abrev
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

    /** Só a data (dd/MM/aaaa) de um instante, no fuso do aparelho. */
    fun data(instante: Instant, zona: ZoneId = ZoneId.systemDefault()): String =
        instante.atZone(zona).format(formatoData)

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
    fun ponto(tipo: TipoPonto): Int = when (tipo) {
        TipoPonto.NARIZ -> R.string.ponto_nariz
        TipoPonto.OLHO_D -> R.string.ponto_olho_d
        TipoPonto.OLHO_E -> R.string.ponto_olho_e
        TipoPonto.ORELHA_D -> R.string.ponto_orelha_d
        TipoPonto.ORELHA_E -> R.string.ponto_orelha_e
        TipoPonto.OMBRO_D_CENTRO_ARTICULAR -> R.string.ponto_ombro_d
        TipoPonto.OMBRO_E_CENTRO_ARTICULAR -> R.string.ponto_ombro_e
        TipoPonto.COTOVELO_D -> R.string.ponto_cotovelo_d
        TipoPonto.COTOVELO_E -> R.string.ponto_cotovelo_e
        TipoPonto.PUNHO_D -> R.string.ponto_punho_d
        TipoPonto.PUNHO_E -> R.string.ponto_punho_e
        TipoPonto.QUADRIL_D_CENTRO_ARTICULAR -> R.string.ponto_quadril_d
        TipoPonto.QUADRIL_E_CENTRO_ARTICULAR -> R.string.ponto_quadril_e
        TipoPonto.JOELHO_D -> R.string.ponto_joelho_d
        TipoPonto.JOELHO_E -> R.string.ponto_joelho_e
        TipoPonto.TORNOZELO_D -> R.string.ponto_tornozelo_d
        TipoPonto.TORNOZELO_E -> R.string.ponto_tornozelo_e
        TipoPonto.CALCANHAR_D -> R.string.ponto_calcanhar_d
        TipoPonto.CALCANHAR_E -> R.string.ponto_calcanhar_e
        TipoPonto.PONTA_PE_D -> R.string.ponto_ponta_pe_d
        TipoPonto.PONTA_PE_E -> R.string.ponto_ponta_pe_e
        TipoPonto.C7 -> R.string.ponto_c7
        TipoPonto.EIAS_D -> R.string.ponto_eias_d
        TipoPonto.EIAS_E -> R.string.ponto_eias_e
        TipoPonto.EIPS_D -> R.string.ponto_eips_d
        TipoPonto.EIPS_E -> R.string.ponto_eips_e
        TipoPonto.ESCAPULA_ANGULO_INFERIOR_D -> R.string.ponto_escapula_d
        TipoPonto.ESCAPULA_ANGULO_INFERIOR_E -> R.string.ponto_escapula_e
        TipoPonto.PROCESSO_ESPINHOSO -> R.string.ponto_processo_espinhoso
        TipoPonto.TRONCO_ADAMS_D -> R.string.ponto_tronco_adams_d
        TipoPonto.TRONCO_ADAMS_E -> R.string.ponto_tronco_adams_e
    }

    /** Dica de "onde costuma ficar" para pontos que a IA não detecta. */
    @StringRes
    fun dicaPonto(tipo: TipoPonto): Int? = when (tipo) {
        TipoPonto.C7 -> R.string.dica_c7
        TipoPonto.EIAS_D, TipoPonto.EIAS_E -> R.string.dica_eias
        TipoPonto.EIPS_D, TipoPonto.EIPS_E -> R.string.dica_eips
        TipoPonto.ESCAPULA_ANGULO_INFERIOR_D, TipoPonto.ESCAPULA_ANGULO_INFERIOR_E -> R.string.dica_escapula
        TipoPonto.PROCESSO_ESPINHOSO -> R.string.dica_processos
        TipoPonto.TRONCO_ADAMS_D, TipoPonto.TRONCO_ADAMS_E -> R.string.dica_adams
        else -> if (tipo.detectadoPorIa) R.string.dica_ia else null
    }

    @StringRes
    fun medida(codigo: CodigoMedida): Int = when (codigo) {
        CodigoMedida.INCLINACAO_CABECA -> R.string.medida_inclinacao_cabeca
        CodigoMedida.DESNIVEL_OMBROS -> R.string.medida_desnivel_ombros
        CodigoMedida.DESNIVEL_PELVICO -> R.string.medida_desnivel_pelvico
        CodigoMedida.ALINHAMENTO_JOELHOS -> R.string.medida_alinhamento_joelhos
        CodigoMedida.DESVIO_LATERAL_CORPO -> R.string.medida_desvio_lateral
        CodigoMedida.DESNIVEL_ESCAPULAS -> R.string.medida_desnivel_escapulas
        CodigoMedida.RETROPE -> R.string.medida_retrope
        CodigoMedida.ALINHAMENTO_PRUMO -> R.string.medida_alinhamento_prumo
        CodigoMedida.ANTERIORIZACAO_CABECA -> R.string.medida_anteriorizacao_cabeca
        CodigoMedida.ANGULO_JOELHO_LATERAL -> R.string.medida_joelho_lateral
        CodigoMedida.INCLINACAO_PELVE_LATERAL -> R.string.medida_pelve_lateral
        CodigoMedida.GIBOSIDADE -> R.string.medida_gibosidade
    }

    /** null = medida de um valor só. */
    @StringRes
    fun componente(c: ComponenteMedida): Int? = when (c) {
        ComponenteMedida.UNICO -> null
        ComponenteMedida.DIREITO -> R.string.componente_direito
        ComponenteMedida.ESQUERDO -> R.string.componente_esquerdo
        ComponenteMedida.OMBROS -> R.string.componente_ombros
        ComponenteMedida.PELVE -> R.string.componente_pelve
        ComponenteMedida.ORELHA -> R.string.componente_orelha
        ComponenteMedida.OMBRO -> R.string.componente_ombro
        ComponenteMedida.QUADRIL -> R.string.componente_quadril
        ComponenteMedida.JOELHO -> R.string.componente_joelho
        ComponenteMedida.TORNOZELO -> R.string.componente_tornozelo
    }

    /** O sentido D/E significa coisas diferentes conforme a medida (ver [Direcao]). */
    @StringRes
    fun direcao(codigo: CodigoMedida, d: Direcao): Int = when (d) {
        Direcao.DIREITA -> when (codigo) {
            CodigoMedida.GIBOSIDADE -> R.string.direcao_mais_alto_d
            CodigoMedida.DESVIO_LATERAL_CORPO, CodigoMedida.INCLINACAO_CABECA -> R.string.direcao_para_direita
            else -> R.string.direcao_mais_baixo_d
        }
        Direcao.ESQUERDA -> when (codigo) {
            CodigoMedida.GIBOSIDADE -> R.string.direcao_mais_alto_e
            CodigoMedida.DESVIO_LATERAL_CORPO, CodigoMedida.INCLINACAO_CABECA -> R.string.direcao_para_esquerda
            else -> R.string.direcao_mais_baixo_e
        }
        Direcao.ANTERIOR -> R.string.direcao_anterior
        Direcao.POSTERIOR -> R.string.direcao_posterior
        Direcao.VALGO -> R.string.direcao_valgo
        Direcao.VARO -> R.string.direcao_varo
        Direcao.FLEXO -> R.string.direcao_flexo
        Direcao.HIPEREXTENSAO -> R.string.direcao_hiperextensao
        Direcao.ANTEVERSAO -> R.string.direcao_anteversao
        Direcao.RETROVERSAO -> R.string.direcao_retroversao
    }

    @StringRes
    fun classificacao(c: Classificacao): Int = when (c) {
        Classificacao.NORMAL -> R.string.classificacao_normal
        Classificacao.LEVE -> R.string.classificacao_leve
        Classificacao.MODERADO -> R.string.classificacao_moderado
        Classificacao.ACENTUADO -> R.string.classificacao_acentuado
    }

    @StringRes
    fun origem(o: OrigemMedida): Int = when (o) {
        OrigemMedida.IA -> R.string.medida_origem_ia
        OrigemMedida.PROFISSIONAL -> R.string.medida_origem_profissional
        OrigemMedida.MISTA -> R.string.medida_origem_mista
    }

    /** "4,5°" ou "2,0 cm". */
    fun valor(v: Double, unidade: UnidadeMedida): String = when (unidade) {
        UnidadeMedida.GRAUS -> "${umaCasa(v)}°"
        UnidadeMedida.CM -> "${umaCasa(v)} cm"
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
