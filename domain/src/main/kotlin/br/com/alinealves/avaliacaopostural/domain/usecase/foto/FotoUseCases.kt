package br.com.alinealves.avaliacaopostural.domain.usecase.foto

import br.com.alinealves.avaliacaopostural.domain.common.Relogio
import br.com.alinealves.avaliacaopostural.domain.model.FotoAvaliacao
import br.com.alinealves.avaliacaopostural.domain.model.MotivoReprovacao
import br.com.alinealves.avaliacaopostural.domain.model.Protocolo
import br.com.alinealves.avaliacaopostural.domain.model.Vista
import br.com.alinealves.avaliacaopostural.domain.repository.ArmazenamentoFotos
import br.com.alinealves.avaliacaopostural.domain.repository.AvaliacaoRepository
import br.com.alinealves.avaliacaopostural.domain.repository.FalhaImportacaoFoto
import br.com.alinealves.avaliacaopostural.domain.repository.ProtocoloRepository
import javax.inject.Inject

/**
 * Verificação básica, feita na importação (sem IA).
 * Limiares TÉCNICOS (qualidade de imagem), não clínicos. A Etapa 3 acrescenta a verificação por pose.
 */
class ValidarFotoBasica @Inject constructor() {

    operator fun invoke(larguraPx: Int, alturaPx: Int, vista: Vista): List<MotivoReprovacao> = buildList {
        if (maxOf(larguraPx, alturaPx) < LADO_MAIOR_MINIMO || minOf(larguraPx, alturaPx) < LADO_MENOR_MINIMO) {
            add(MotivoReprovacao.RESOLUCAO_BAIXA)
        }
        // Corpo inteiro em pé pede foto em retrato. Adams e "outra" podem ser em paisagem.
        if (vista in VISTAS_EM_PE && larguraPx > alturaPx) add(MotivoReprovacao.ORIENTACAO_PAISAGEM)
    }

    companion object {
        const val LADO_MAIOR_MINIMO = 1000
        const val LADO_MENOR_MINIMO = 500
        val VISTAS_EM_PE = setOf(Vista.ANTERIOR, Vista.POSTERIOR, Vista.LATERAL_D, Vista.LATERAL_E)
    }
}

class ImportarFoto @Inject constructor(
    private val avaliacoes: AvaliacaoRepository,
    private val protocolos: ProtocoloRepository,
    private val armazenamento: ArmazenamentoFotos,
    private val validar: ValidarFotoBasica,
    private val relogio: Relogio,
) {
    sealed interface Resultado {
        data class Sucesso(val foto: FotoAvaliacao) : Resultado
        data class Falha(val motivo: FalhaImportacaoFoto.Motivo) : Resultado
        data object AvaliacaoNaoEditavel : Resultado
        data object SlotInvalido : Resultado
    }

    /** @param origem URI devolvida pelo Photo Picker. */
    suspend operator fun invoke(avaliacaoId: Long, slot: Int, origem: String): Resultado {
        val avaliacao = avaliacoes.buscar(avaliacaoId)
        if (avaliacao == null || !avaliacao.editavel) return Resultado.AvaliacaoNaoEditavel
        val slotProtocolo = protocolos.carregarPadrao().slot(slot) ?: return Resultado.SlotInvalido

        val importada = try {
            armazenamento.importar(origem, avaliacaoId, slot)
        } catch (e: FalhaImportacaoFoto) {
            return Resultado.Falha(e.motivo)
        }

        val motivos = validar(importada.larguraPx, importada.alturaPx, slotProtocolo.vista)
        val anterior = avaliacoes.buscarFoto(avaliacaoId, slot)
        val foto = FotoAvaliacao(
            avaliacaoId = avaliacaoId,
            slot = slot,
            caminhoArquivo = importada.caminho,
            larguraPx = importada.larguraPx,
            alturaPx = importada.alturaPx,
            qualidadeOk = motivos.isEmpty(),
            motivosReprovacao = motivos,
            importadaEm = relogio.agora(),
        )
        val id = try {
            avaliacoes.salvarFoto(foto)
        } catch (e: Exception) {
            armazenamento.excluir(importada.caminho) // não deixar arquivo órfão
            throw e
        }
        // Só apaga o arquivo antigo depois que o banco aponta para o novo.
        if (anterior != null && anterior.caminhoArquivo != importada.caminho) {
            armazenamento.excluir(anterior.caminhoArquivo)
        }
        return Resultado.Sucesso(foto.copy(id = id))
    }
}

class RemoverFoto @Inject constructor(
    private val avaliacoes: AvaliacaoRepository,
    private val armazenamento: ArmazenamentoFotos,
) {
    /** @return false se a avaliação já foi aprovada (fotos bloqueadas). */
    suspend operator fun invoke(avaliacaoId: Long, slot: Int): Boolean {
        val avaliacao = avaliacoes.buscar(avaliacaoId) ?: return false
        if (!avaliacao.editavel) return false
        val foto = avaliacoes.buscarFoto(avaliacaoId, slot) ?: return true
        avaliacoes.removerFoto(avaliacaoId, slot)
        armazenamento.excluir(foto.caminhoArquivo)
        return true
    }
}

/** Distribui várias fotos escolhidas de uma vez nos slots vazios, em ordem. */
object DistribuirFotos {
    fun emSlotsVazios(origens: List<String>, slotsVazios: List<Int>): List<Pair<Int, String>> =
        slotsVazios.sorted().zip(origens)

    fun maximoSelecao(slotsVazios: List<Int>): Int = slotsVazios.size.coerceIn(0, Protocolo.TOTAL_SLOTS)
}
