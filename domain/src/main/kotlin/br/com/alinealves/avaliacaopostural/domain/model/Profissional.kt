package br.com.alinealves.avaliacaopostural.domain.model

/** Profissão declarada no cadastro. [OUTRA] usa o texto livre [Profissional.profissaoOutra]. */
enum class Profissao { EDUCADOR_FISICO, FISIOTERAPEUTA, OUTRA }

/** Conselho profissional. [OUTRO] usa a sigla digitada em [Profissional.conselhoOutro] (ex.: CRM). */
enum class Conselho(val sigla: String?) {
    CREF("CREF"),
    CREFITO("CREFITO"),
    OUTRO(null);

    companion object {
        /** Conselho sugerido ao escolher a profissão (o profissional pode trocar). */
        fun sugeridoPara(profissao: Profissao): Conselho = when (profissao) {
            Profissao.EDUCADOR_FISICO -> CREF
            Profissao.FISIOTERAPEUTA -> CREFITO
            Profissao.OUTRA -> OUTRO
        }
    }
}

/**
 * Profissional responsável pelas avaliações (um por aparelho).
 * Pode ser educador físico, fisioterapeuta ou outro profissional da saúde, por isso o conselho é genérico.
 *
 * Perfis gravados antes da versão 7 do banco não têm [profissao] nem [conselho] (null): o número antigo
 * (que podia já trazer a sigla) fica em [numeroRegistro] e [registroCompleto] o devolve como estava.
 *
 * @param apelido como prefere ser chamado(a): usado na saudação ("Olá, {apelido}!").
 * @param contato e-mail ou telefone, opcional; só é guardado (não vai para o laudo).
 */
data class Profissional(
    val nome: String,
    val numeroRegistro: String,
    val apelido: String = "",
    val profissao: Profissao? = null,
    val profissaoOutra: String = "",
    val conselho: Conselho? = null,
    val conselhoOutro: String = "",
    val contato: String = "",
) {
    /** Sigla do conselho para o laudo; null quando não informado. */
    val siglaConselho: String?
        get() = when (conselho) {
            null -> null
            Conselho.OUTRO -> conselhoOutro.ifBlank { null }
            else -> conselho.sigla
        }

    /** Registro como vai para a aprovação e o laudo: "CREF 000000-G/MT". */
    val registroCompleto: String
        get() = listOfNotNull(siglaConselho, numeroRegistro.ifBlank { null }).joinToString(" ")

    /** Nome usado na saudação: o apelido ou, se vazio, o primeiro nome. */
    val nomeSaudacao: String
        get() = apelido.ifBlank { primeiroNome(nome) }

    companion object {
        fun primeiroNome(nome: String): String = nome.trim().substringBefore(' ')
    }
}
