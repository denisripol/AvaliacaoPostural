package br.com.alinealves.avaliacaopostural.domain.usecase.analise

import br.com.alinealves.avaliacaopostural.domain.common.Relogio
import br.com.alinealves.avaliacaopostural.domain.model.FotoAvaliacao
import br.com.alinealves.avaliacaopostural.domain.model.PontoAnatomico
import br.com.alinealves.avaliacaopostural.domain.model.SlotProtocolo
import br.com.alinealves.avaliacaopostural.domain.pose.AnalisadorImagem
import br.com.alinealves.avaliacaopostural.domain.pose.ControleQualidade
import br.com.alinealves.avaliacaopostural.domain.pose.FalhaDeteccao
import br.com.alinealves.avaliacaopostural.domain.pose.PoseDetector
import br.com.alinealves.avaliacaopostural.domain.repository.AvaliacaoRepository
import br.com.alinealves.avaliacaopostural.domain.repository.ProtocoloRepository
import br.com.alinealves.avaliacaopostural.domain.usecase.foto.ValidarFotoBasica
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/**
 * Analisa uma foto: detecta a pose, mede brilho/nitidez, aplica o controle de qualidade e grava
 * os pontos estimados pela IA. Roda 100% no aparelho.
 */
class AnalisarFoto @Inject constructor(
    private val avaliacoes: AvaliacaoRepository,
    private val protocolos: ProtocoloRepository,
    private val detector: PoseDetector,
    private val analisador: AnalisadorImagem,
    private val validarBasica: ValidarFotoBasica,
    private val relogio: Relogio,
) {
    sealed interface Resultado {
        data class Sucesso(val foto: FotoAvaliacao, val pontos: List<PontoAnatomico>) : Resultado
        data class Falha(val mensagem: String) : Resultado
        /** Foto removida/trocada durante a análise, ou avaliação aprovada. Nada foi gravado. */
        data object Ignorada : Resultado
    }

    suspend operator fun invoke(avaliacaoId: Long, slot: Int): Resultado {
        val avaliacao = avaliacoes.buscar(avaliacaoId)
        if (avaliacao == null || !avaliacao.editavel) return Resultado.Ignorada
        val foto = avaliacoes.buscarFoto(avaliacaoId, slot) ?: return Resultado.Ignorada
        val slotProtocolo = protocolos.carregarPadrao().slot(slot) ?: return Resultado.Ignorada

        val (deteccao, metricas) = try {
            detector.detectar(foto) to analisador.metricas(foto)
        } catch (e: FalhaDeteccao) {
            return Resultado.Falha(e.message.orEmpty())
        }

        val motivos = (
            validarBasica(foto.larguraPx, foto.alturaPx, slotProtocolo.vista) +
                ControleQualidade.avaliar(deteccao, metricas, slotProtocolo)
            ).distinct()
        val principal = ControleQualidade.principal(ControleQualidade.pessoasDistintas(deteccao.pessoas))
        val pontos = principal?.let { ControleQualidade.paraPontos(it, foto.id) }.orEmpty()

        val analisada = foto.copy(
            qualidadeOk = motivos.isEmpty(),
            motivosReprovacao = motivos,
            analisadaEm = relogio.agora(),
            modeloPose = detector.versaoModelo,
        )
        return if (avaliacoes.salvarAnalise(analisada, pontos)) {
            Resultado.Sucesso(analisada, pontos)
        } else {
            Resultado.Ignorada
        }
    }
}

/** Slots com foto ainda não analisada (ex.: importadas antes desta versão ou análise que falhou). */
class SlotsPendentesDeAnalise @Inject constructor(private val avaliacoes: AvaliacaoRepository) {
    suspend operator fun invoke(avaliacaoId: Long): List<Int> {
        val avaliacao = avaliacoes.buscar(avaliacaoId) ?: return emptyList()
        if (!avaliacao.editavel) return emptyList()
        return avaliacoes.observarFotos(avaliacaoId).first().filterNot { it.analisada }.map { it.slot }
    }
}

/** Uma foto com seu slot do protocolo e os pontos anatômicos. */
data class FotoComPontos(
    val slot: SlotProtocolo,
    val foto: FotoAvaliacao,
    val pontos: List<PontoAnatomico>,
) {
    /** Pontos que esta vista exige e que só o profissional pode marcar (Etapa 5). */
    val pontosManuaisPendentes get() = slot.pontosNecessarios
        .filter { !it.detectadoPorIa }
        .filter { tipo -> pontos.none { it.tipo == tipo } }

    /** Pontos da IA que esta vista usa (todos, se o slot não define pontos). */
    val pontosIaDaVista: List<PontoAnatomico>
        get() {
            val necessarios = slot.pontosNecessarios.filter { it.detectadoPorIa }
            val daIa = pontos.filter { it.tipo.detectadoPorIa }
            return if (necessarios.isEmpty()) daIa else necessarios.mapNotNull { t -> daIa.firstOrNull { it.tipo == t } }
        }
}

class ObservarFotoComPontos @Inject constructor(
    private val avaliacoes: AvaliacaoRepository,
    private val protocolos: ProtocoloRepository,
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    operator fun invoke(avaliacaoId: Long, slot: Int): Flow<FotoComPontos?> =
        combine(
            avaliacoes.observarFoto(avaliacaoId, slot),
            flow { emit(protocolos.carregarPadrao().slot(slot)) },
        ) { foto, slotProtocolo -> foto to slotProtocolo }
            .flatMapLatest { (foto, slotProtocolo) ->
                if (foto == null || slotProtocolo == null) {
                    flowOf(null)
                } else {
                    avaliacoes.observarPontos(foto.id).map { pontos -> FotoComPontos(slotProtocolo, foto, pontos) }
                }
            }
}
