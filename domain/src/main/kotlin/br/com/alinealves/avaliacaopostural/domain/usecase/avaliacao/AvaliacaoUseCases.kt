package br.com.alinealves.avaliacaopostural.domain.usecase.avaliacao

import br.com.alinealves.avaliacaopostural.domain.common.Relogio
import br.com.alinealves.avaliacaopostural.domain.model.Avaliacao
import br.com.alinealves.avaliacaopostural.domain.model.FotoAvaliacao
import br.com.alinealves.avaliacaopostural.domain.model.Protocolo
import br.com.alinealves.avaliacaopostural.domain.model.ResumoAvaliacao
import br.com.alinealves.avaliacaopostural.domain.model.SlotProtocolo
import br.com.alinealves.avaliacaopostural.domain.model.StatusAvaliacao
import br.com.alinealves.avaliacaopostural.domain.repository.AlunoRepository
import br.com.alinealves.avaliacaopostural.domain.repository.ArmazenamentoFotos
import br.com.alinealves.avaliacaopostural.domain.repository.AvaliacaoRepository
import br.com.alinealves.avaliacaopostural.domain.repository.ProtocoloRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import java.time.Instant
import javax.inject.Inject

/** Versão do texto do termo de consentimento exibido na tela. Incrementar ao mudar o texto. */
const val TERMO_CONSENTIMENTO_VERSAO = "1"

class CriarAvaliacao @Inject constructor(
    private val alunos: AlunoRepository,
    private val avaliacoes: AvaliacaoRepository,
    private val protocolos: ProtocoloRepository,
    private val relogio: Relogio,
) {
    sealed interface Resultado {
        data class Sucesso(val avaliacaoId: Long) : Resultado
        /** Consentimento de uso de imagem é obrigatório (LGPD). */
        data object SemConsentimento : Resultado
        data object AlunoNaoEncontrado : Resultado
    }

    suspend operator fun invoke(alunoId: Long, consentimentoAceito: Boolean): Resultado {
        if (!consentimentoAceito) return Resultado.SemConsentimento
        alunos.buscarPorId(alunoId) ?: return Resultado.AlunoNaoEncontrado
        val protocolo = protocolos.carregarPadrao()
        val agora = relogio.agora()
        val id = avaliacoes.criar(
            Avaliacao(
                alunoId = alunoId,
                data = agora,
                status = StatusAvaliacao.RASCUNHO,
                protocoloVersao = protocolo.versao,
                consentimentoEm = agora,
                consentimentoVersao = TERMO_CONSENTIMENTO_VERSAO,
            )
        )
        return Resultado.Sucesso(id)
    }
}

class ObservarAvaliacoesDoAluno @Inject constructor(private val avaliacoes: AvaliacaoRepository) {
    operator fun invoke(alunoId: Long): Flow<List<ResumoAvaliacao>> = avaliacoes.observarPorAluno(alunoId)
}

/** Data da avaliação mais recente de cada aluno (para a lista de alunos). */
class ObservarUltimaAvaliacaoPorAluno @Inject constructor(private val avaliacoes: AvaliacaoRepository) {
    operator fun invoke(): Flow<Map<Long, Instant>> = avaliacoes.observarUltimaAvaliacaoPorAluno()
}

/** Um slot do protocolo com a foto escolhida (ou null). */
data class SlotComFoto(val slot: SlotProtocolo, val foto: FotoAvaliacao?)

data class AvaliacaoComFotos(
    val avaliacao: Avaliacao,
    val protocolo: Protocolo,
    val slots: List<SlotComFoto>,
) {
    val totalFotos: Int get() = slots.count { it.foto != null }
    val completa: Boolean get() = totalFotos == slots.size
    val slotsVazios: List<Int> get() = slots.filter { it.foto == null }.map { it.slot.id }
}

class ObservarAvaliacaoComFotos @Inject constructor(
    private val avaliacoes: AvaliacaoRepository,
    private val protocolos: ProtocoloRepository,
) {
    /** Emite null se a avaliação não existir (ex.: excluída). */
    operator fun invoke(avaliacaoId: Long): Flow<AvaliacaoComFotos?> = combine(
        avaliacoes.observar(avaliacaoId),
        avaliacoes.observarFotos(avaliacaoId),
        flow { emit(protocolos.carregarPadrao()) },
    ) { avaliacao, fotos, protocolo ->
        avaliacao?.let {
            val porSlot = fotos.associateBy { f -> f.slot }
            AvaliacaoComFotos(
                avaliacao = it,
                protocolo = protocolo,
                slots = protocolo.slots.sortedBy { s -> s.id }.map { s -> SlotComFoto(s, porSlot[s.id]) },
            )
        }
    }
}

/** Exclui a avaliação (banco, em cascata) e os arquivos de imagem. */
class ExcluirAvaliacao @Inject constructor(
    private val avaliacoes: AvaliacaoRepository,
    private val armazenamento: ArmazenamentoFotos,
) {
    suspend operator fun invoke(avaliacaoId: Long) {
        avaliacoes.excluir(avaliacaoId)
        armazenamento.excluirDaAvaliacao(avaliacaoId)
    }
}
