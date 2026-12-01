package br.com.alinealves.avaliacaopostural.domain.usecase.recorte

import br.com.alinealves.avaliacaopostural.domain.common.Relogio
import br.com.alinealves.avaliacaopostural.domain.geometry.CalculoSimetrografo
import br.com.alinealves.avaliacaopostural.domain.geometry.DivisaoSegmentos
import br.com.alinealves.avaliacaopostural.domain.geometry.Mascara
import br.com.alinealves.avaliacaopostural.domain.geometry.Ponto
import br.com.alinealves.avaliacaopostural.domain.model.CamadaRecorte
import br.com.alinealves.avaliacaopostural.domain.model.CapturaAnalise
import br.com.alinealves.avaliacaopostural.domain.model.Segmento
import br.com.alinealves.avaliacaopostural.domain.pose.FalhaDeteccao
import br.com.alinealves.avaliacaopostural.domain.repository.ArmazenamentoRecortes
import br.com.alinealves.avaliacaopostural.domain.repository.AvaliacaoRepository
import br.com.alinealves.avaliacaopostural.domain.repository.RecorteRepository
import br.com.alinealves.avaliacaopostural.domain.repository.SegmentadorPessoa
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import javax.inject.Inject

class ObservarCamadas @Inject constructor(private val recortes: RecorteRepository) {
    operator fun invoke(fotoId: Long): Flow<List<CamadaRecorte>> = recortes.observarCamadas(fotoId)
}

/**
 * Recorte automático: máscara da pessoa (cache por foto) dividida nos 9 segmentos.
 * A segmentação roda uma vez por foto; as próximas chamadas leem a máscara gravada.
 */
class ObterSegmentos @Inject constructor(
    private val avaliacoes: AvaliacaoRepository,
    private val armazenamento: ArmazenamentoRecortes,
    private val segmentador: SegmentadorPessoa,
) {
    sealed interface Resultado {
        data class Sucesso(val segmentos: Map<Segmento, Mascara>) : Resultado
        data class Falha(val mensagem: String) : Resultado
        data object SemFoto : Resultado
    }

    suspend operator fun invoke(avaliacaoId: Long, slot: Int): Resultado {
        val foto = avaliacoes.buscarFoto(avaliacaoId, slot) ?: return Resultado.SemFoto
        val pontos = CalculoSimetrografo.pontosPreferidos(avaliacoes.observarPontos(foto.id).first())
        val caminho = armazenamento.caminhoPessoa(foto)
        val pessoa = armazenamento.lerMascara(caminho) ?: try {
            segmentador.segmentar(foto, pontos.values.toList()).also {
                armazenamento.salvarMascara(foto, NOME_PESSOA, it)
            }
        } catch (e: FalhaDeteccao) {
            return Resultado.Falha(e.message.orEmpty())
        }
        val px = pontos.mapValues { Ponto(it.value.x * foto.larguraPx, it.value.y * foto.alturaPx) }
        return Resultado.Sucesso(DivisaoSegmentos.dividir(pessoa, px))
    }

    companion object {
        const val NOME_PESSOA = "pessoa"
    }
}

/** Criação, edição e remoção de camadas de recorte. Bloqueado em avaliação aprovada. */
class EditarCamadas @Inject constructor(
    private val avaliacoes: AvaliacaoRepository,
    private val recortes: RecorteRepository,
    private val armazenamento: ArmazenamentoRecortes,
    private val relogio: Relogio,
) {
    /** Confirma um recorte (automático ou laço, já ajustado com o pincel) como nova camada. */
    suspend fun criar(avaliacaoId: Long, slot: Int, segmento: Segmento, mascara: Mascara): CamadaRecorte? {
        if (!editavel(avaliacaoId)) return null
        val foto = avaliacoes.buscarFoto(avaliacaoId, slot) ?: return null
        val recortada = mascara.recortada()
        if (recortada.vazia) return null
        val existentes = recortes.observarCamadas(foto.id).first()
        val numero = if (segmento == Segmento.LIVRE) existentes.count { it.segmento == Segmento.LIVRE } + 1 else 0
        val caminho = armazenamento.salvarMascara(foto, "camada_${relogio.agora().toEpochMilli()}_${existentes.size}", recortada)
        val camada = CamadaRecorte(
            fotoId = foto.id,
            segmento = segmento,
            numero = numero,
            caminhoMascara = caminho,
            mascaraX0 = recortada.x0,
            mascaraY0 = recortada.y0,
            mascaraLargura = recortada.largura,
            mascaraAltura = recortada.altura,
            ordem = (existentes.maxOfOrNull { it.ordem } ?: -1) + 1,
            criadaEm = relogio.agora(),
        )
        return camada.copy(id = recortes.salvarCamada(camada))
    }

    /** Posição, opacidade, espelho, visibilidade. */
    suspend fun atualizar(avaliacaoId: Long, camada: CamadaRecorte): Boolean {
        if (!editavel(avaliacaoId)) return false
        recortes.salvarCamada(
            camada.copy(
                opacidade = camada.opacidade.coerceIn(0.0, 1.0),
                transformacao = camada.transformacao.copy(escala = camada.transformacao.escala.coerceIn(ESCALA_MIN, ESCALA_MAX)),
            )
        )
        return true
    }

    suspend fun remover(avaliacaoId: Long, camada: CamadaRecorte): Boolean {
        if (!editavel(avaliacaoId)) return false
        recortes.removerCamada(camada.id)
        armazenamento.excluir(camada.caminhoMascara)
        return true
    }

    suspend fun mascara(camada: CamadaRecorte): Mascara? = armazenamento.lerMascara(camada.caminhoMascara)

    private suspend fun editavel(avaliacaoId: Long) = avaliacoes.buscar(avaliacaoId)?.editavel == true

    companion object {
        const val ESCALA_MIN = 0.25
        const val ESCALA_MAX = 4.0
    }
}

/** Captura da tela de análise para o PDF (Etapa 8). */
class SalvarCaptura @Inject constructor(
    private val avaliacoes: AvaliacaoRepository,
    private val recortes: RecorteRepository,
    private val armazenamento: ArmazenamentoRecortes,
    private val relogio: Relogio,
) {
    suspend operator fun invoke(avaliacaoId: Long, fotoId: Long?, jpeg: ByteArray, legenda: String): CapturaAnalise? {
        if (avaliacoes.buscar(avaliacaoId)?.editavel != true) return null
        val caminho = armazenamento.salvarCaptura(avaliacaoId, jpeg)
        val captura = CapturaAnalise(
            avaliacaoId = avaliacaoId,
            fotoId = fotoId,
            caminho = caminho,
            legenda = legenda.trim().take(LEGENDA_MAX),
            criadaEm = relogio.agora(),
        )
        return captura.copy(id = recortes.salvarCaptura(captura))
    }

    companion object {
        const val LEGENDA_MAX = 300
    }
}
