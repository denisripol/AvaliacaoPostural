package br.com.alinealves.avaliacaopostural.domain.usecase.analise

import br.com.alinealves.avaliacaopostural.domain.common.Relogio
import br.com.alinealves.avaliacaopostural.domain.geometry.CalculoSimetrografo
import br.com.alinealves.avaliacaopostural.domain.model.FotoAvaliacao
import br.com.alinealves.avaliacaopostural.domain.model.OrigemPonto
import br.com.alinealves.avaliacaopostural.domain.model.PontoAnatomico
import br.com.alinealves.avaliacaopostural.domain.model.SlotProtocolo
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto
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
        // Tipos já revisados pelo profissional não recebem um ponto novo da IA (evita duplicar).
        val revisados = avaliacoes.observarPontos(foto.id).first()
            .filter { it.origem != OrigemPonto.IA }
            .map { it.tipo }
            .toSet()
        val pontos = principal?.let { ControleQualidade.paraPontos(it, foto.id) }.orEmpty()
            .filterNot { it.tipo in revisados }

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

/** Situação de um ponto que a vista exige, para a lista de revisão. */
data class ItemRevisao(
    val tipo: TipoPonto,
    /** Pontos efetivos do tipo (1 para tipos simples; 0..n para a coluna). */
    val pontos: List<PontoAnatomico>,
) {
    val ponto: PontoAnatomico? get() = pontos.firstOrNull()
    val marcado: Boolean get() = pontos.isNotEmpty()
    val baixaConfianca: Boolean get() = pontos.any { ControleQualidade.pontoBaixaConfianca(it) }

    /** Precisa de ação do profissional: falta marcar, ou ponto da IA com confiança baixa. */
    val precisaRevisao: Boolean get() = !marcado || baixaConfianca
}

/** Uma foto com seu slot do protocolo e os pontos anatômicos. */
data class FotoComPontos(
    val slot: SlotProtocolo,
    val foto: FotoAvaliacao,
    val pontos: List<PontoAnatomico>,
) {
    /**
     * Pontos que valem: um por tipo (o do profissional tem prioridade sobre o da IA) e todos os
     * da coluna. É o que se desenha e o que entra nas medidas.
     */
    val pontosEfetivos: List<PontoAnatomico>
        get() = CalculoSimetrografo.pontosPreferidos(pontos).values.toList() +
            pontos.filter { it.tipo.multiplo }.sortedBy { it.ordem }

    /** Um item por ponto exigido pela vista (ou por ponto detectado, se a vista não define). */
    val itensRevisao: List<ItemRevisao>
        get() {
            val efetivos = pontosEfetivos
            val tipos = slot.pontosNecessarios.ifEmpty { efetivos.map { it.tipo }.distinct() }
            return tipos.map { t -> ItemRevisao(t, efetivos.filter { it.tipo == t }) }
        }

    val pendenciasRevisao: Int get() = itensRevisao.count { it.precisaRevisao }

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
