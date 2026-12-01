package br.com.alinealves.avaliacaopostural.domain.usecase.analise

import br.com.alinealves.avaliacaopostural.domain.model.OrigemPonto
import br.com.alinealves.avaliacaopostural.domain.model.PontoAnatomico
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto
import br.com.alinealves.avaliacaopostural.domain.repository.AvaliacaoRepository
import javax.inject.Inject

/**
 * Edição de pontos pelo profissional (Etapa 5). Regras:
 * - só em avaliação editável (não aprovada);
 * - ponto da IA movido ou confirmado passa a AJUSTADO (revisado pelo profissional) e deixa de
 *   contar como "baixa confiança";
 * - ponto marcado à mão é MANUAL e não tem confiança;
 * - coordenadas normalizadas na imagem original, limitadas a 0–1.
 */
class EditarPontos @Inject constructor(private val avaliacoes: AvaliacaoRepository) {

    /** Move um ponto existente. @return o ponto gravado, ou null se não for permitido. */
    suspend fun mover(avaliacaoId: Long, ponto: PontoAnatomico, x: Double, y: Double): PontoAnatomico? {
        if (!editavel(avaliacaoId)) return null
        val movido = ponto.copy(
            x = x.coerceIn(0.0, 1.0),
            y = y.coerceIn(0.0, 1.0),
            origem = if (ponto.origem == OrigemPonto.IA) OrigemPonto.AJUSTADO else ponto.origem,
        )
        return movido.copy(id = avaliacoes.salvarPonto(movido))
    }

    /** Profissional confirma que o ponto da IA está certo, sem movê-lo. */
    suspend fun confirmar(avaliacaoId: Long, ponto: PontoAnatomico): PontoAnatomico? {
        if (!editavel(avaliacaoId) || ponto.origem != OrigemPonto.IA) return null
        val confirmado = ponto.copy(origem = OrigemPonto.AJUSTADO)
        avaliacoes.salvarPonto(confirmado)
        return confirmado
    }

    /**
     * Marca um ponto tocando na foto. Para tipos de ponto único, se já existir um ponto do tipo,
     * ele é movido (não duplica). Para tipos múltiplos (coluna), acrescenta um novo na sequência.
     */
    suspend fun marcar(
        avaliacaoId: Long,
        slot: Int,
        tipo: TipoPonto,
        x: Double,
        y: Double,
        existentes: List<PontoAnatomico>,
    ): PontoAnatomico? {
        if (!editavel(avaliacaoId)) return null
        val foto = avaliacoes.buscarFoto(avaliacaoId, slot) ?: return null
        val doTipo = existentes.filter { it.tipo == tipo && it.fotoId == foto.id }
        if (!tipo.multiplo) {
            // Prefere mover o que o profissional já revisou; senão o da IA.
            val atual = doTipo.firstOrNull { it.origem != OrigemPonto.IA } ?: doTipo.firstOrNull()
            if (atual != null) return mover(avaliacaoId, atual, x, y)
        }
        val novo = PontoAnatomico(
            fotoId = foto.id,
            tipo = tipo,
            x = x.coerceIn(0.0, 1.0),
            y = y.coerceIn(0.0, 1.0),
            confianca = null,
            origem = OrigemPonto.MANUAL,
            ordem = if (tipo.multiplo) (doTipo.maxOfOrNull { it.ordem } ?: -1) + 1 else 0,
        )
        return novo.copy(id = avaliacoes.salvarPonto(novo))
    }

    /** Só pontos marcados à mão podem ser apagados (os da IA voltariam na próxima análise). */
    suspend fun remover(avaliacaoId: Long, ponto: PontoAnatomico): Boolean {
        if (!editavel(avaliacaoId) || ponto.origem != OrigemPonto.MANUAL) return false
        avaliacoes.removerPonto(ponto.id)
        return true
    }

    private suspend fun editavel(avaliacaoId: Long) = avaliacoes.buscar(avaliacaoId)?.editavel == true
}
