package br.com.alinealves.avaliacaopostural.domain.conclusion

import br.com.alinealves.avaliacaopostural.domain.model.Avaliacao
import br.com.alinealves.avaliacaopostural.domain.model.Profissional

/** O que impede a aprovação. */
enum class TipoPendencia {
    JA_APROVADA,
    /** Perfil do profissional (nome e registro) não preenchido. */
    SEM_PROFISSIONAL,
    SEM_FOTOS,
    /** Achados sem decisão (aceitar, editar ou remover). */
    ITENS_PENDENTES,
    /** Achados que dependem de ponto com confiança < 0,6: confirmar o ponto ou remover o achado. */
    ITENS_BLOQUEADOS,
    CONCLUSAO_VAZIA,
    /** O texto final usa "diagnóstico" (seção 8). */
    TERMO_PROIBIDO,
}

data class Pendencia(val tipo: TipoPendencia, val quantidade: Int = 0)

object VerificacaoAprovacao {

    private val PROIBIDOS = listOf("diagnóstic", "diagnostic")

    fun pendencias(
        avaliacao: Avaliacao,
        profissional: Profissional?,
        totalFotos: Int,
        itens: List<ItemConclusao>,
        texto: String?,
    ): List<Pendencia> = buildList {
        if (!avaliacao.editavel) {
            add(Pendencia(TipoPendencia.JA_APROVADA))
            return@buildList
        }
        if (profissional == null || profissional.nome.isBlank() || profissional.numeroRegistro.isBlank()) {
            add(Pendencia(TipoPendencia.SEM_PROFISSIONAL))
        }
        if (totalFotos == 0) add(Pendencia(TipoPendencia.SEM_FOTOS))
        val bloqueados = itens.count { it.pendente && it.bloqueado }
        val pendentes = itens.count { it.pendente && !it.bloqueado }
        if (pendentes > 0) add(Pendencia(TipoPendencia.ITENS_PENDENTES, pendentes))
        if (bloqueados > 0) add(Pendencia(TipoPendencia.ITENS_BLOQUEADOS, bloqueados))
        if (texto.isNullOrBlank()) add(Pendencia(TipoPendencia.CONCLUSAO_VAZIA))
        else if (usaTermoProibido(texto)) add(Pendencia(TipoPendencia.TERMO_PROIBIDO))
    }

    fun usaTermoProibido(texto: String): Boolean {
        val t = texto.lowercase()
        return PROIBIDOS.any { it in t }
    }
}
