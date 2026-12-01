package br.com.alinealves.avaliacaopostural.domain.usecase.medidas

import br.com.alinealves.avaliacaopostural.domain.geometry.TamanhoGrade
import br.com.alinealves.avaliacaopostural.domain.model.Avaliacao
import br.com.alinealves.avaliacaopostural.domain.model.FotoAvaliacao
import br.com.alinealves.avaliacaopostural.domain.model.PontoAnatomico
import br.com.alinealves.avaliacaopostural.domain.model.Protocolo
import br.com.alinealves.avaliacaopostural.domain.model.SlotProtocolo
import br.com.alinealves.avaliacaopostural.domain.repository.AlunoRepository
import br.com.alinealves.avaliacaopostural.domain.repository.AvaliacaoRepository
import br.com.alinealves.avaliacaopostural.domain.repository.ProtocoloRepository
import br.com.alinealves.avaliacaopostural.domain.repository.RegrasRepository
import br.com.alinealves.avaliacaopostural.domain.rules.ConjuntoRegras
import br.com.alinealves.avaliacaopostural.domain.rules.MedidasFoto
import br.com.alinealves.avaliacaopostural.domain.rules.MotorRegras
import br.com.alinealves.avaliacaopostural.domain.rules.ResultadoRegras
import br.com.alinealves.avaliacaopostural.domain.usecase.analise.AnaliseFoto
import br.com.alinealves.avaliacaopostural.domain.usecase.analise.FotoComPontos
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/** Medidas e achados de todas as fotos de uma avaliação. */
data class ResultadoAvaliacao(
    val avaliacao: Avaliacao,
    /** Slots do protocolo que têm medidas, na ordem do protocolo. */
    val slotsComMedidas: List<SlotProtocolo>,
    /** Slots que já têm foto. */
    val slotsComFoto: Set<Int>,
    val resultado: ResultadoRegras,
) {
    val slotsSemFoto: List<SlotProtocolo> get() = slotsComMedidas.filter { it.id !in slotsComFoto }
}

/**
 * Recalcula medidas, classificação e achados sempre que um ponto, ajuste do simetrógrafo ou foto
 * muda. Nada é gravado aqui: a "fotografia" dos achados é feita na aprovação (Etapa 7).
 */
class ObservarResultadoAvaliacao @Inject constructor(
    private val avaliacoes: AvaliacaoRepository,
    private val protocolos: ProtocoloRepository,
    private val alunos: AlunoRepository,
    private val regras: RegrasRepository,
) {
    private class Fixos(val protocolo: Protocolo, val regras: ConjuntoRegras, val alturaCm: Double?)

    @OptIn(ExperimentalCoroutinesApi::class)
    operator fun invoke(avaliacaoId: Long): Flow<ResultadoAvaliacao?> {
        val fixos = flow {
            val altura = avaliacoes.buscar(avaliacaoId)?.alunoId?.let { alunos.buscarPorId(it) }?.alturaCm
            emit(Fixos(protocolos.carregarPadrao(), regras.carregar(), altura))
        }
        val fotosComPontos: Flow<List<Pair<FotoAvaliacao, List<PontoAnatomico>>>> =
            avaliacoes.observarFotos(avaliacaoId).flatMapLatest { fotos ->
                if (fotos.isEmpty()) {
                    flowOf(emptyList())
                } else {
                    combine(fotos.map { f -> avaliacoes.observarPontos(f.id).map { f to it } }) { it.toList() }
                }
            }
        return combine(avaliacoes.observar(avaliacaoId), fixos, fotosComPontos) { avaliacao, fx, fotos ->
            if (avaliacao == null) return@combine null
            val medidas = fotos.mapNotNull { (foto, pontos) ->
                val slot = fx.protocolo.slot(foto.slot)?.takeIf { it.medidas.isNotEmpty() } ?: return@mapNotNull null
                val analise = AnaliseFoto(FotoComPontos(slot, foto, pontos), fx.alturaCm, avaliacao.editavel)
                // O tamanho da grade não altera nenhuma medida.
                val sim = analise.simetrografo(foto.ajustes, TamanhoGrade.CINCO_CM)
                MedidasFoto(slot.id, slot.vista, analise.medidas(sim))
            }.sortedBy { it.slot }
            ResultadoAvaliacao(
                avaliacao = avaliacao,
                slotsComMedidas = fx.protocolo.slots.filter { it.medidas.isNotEmpty() },
                slotsComFoto = fotos.map { it.first.slot }.toSet(),
                resultado = MotorRegras.avaliar(fx.regras, medidas),
            )
        }
    }
}
