package br.com.alinealves.avaliacaopostural.feature.avaliacao.conclusao

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.alinealves.avaliacaopostural.domain.conclusion.ItemConclusao
import br.com.alinealves.avaliacaopostural.domain.conclusion.Pendencia
import br.com.alinealves.avaliacaopostural.domain.usecase.conclusao.AprovarAvaliacao
import br.com.alinealves.avaliacaopostural.domain.usecase.conclusao.DecidirAchado
import br.com.alinealves.avaliacaopostural.domain.usecase.conclusao.GerarTextoConclusao
import br.com.alinealves.avaliacaopostural.domain.usecase.conclusao.ObservarRevisao
import br.com.alinealves.avaliacaopostural.domain.usecase.conclusao.RevisaoAvaliacao
import br.com.alinealves.avaliacaopostural.domain.usecase.conclusao.SalvarTextoConclusao
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class MensagemConclusao { NAO_SALVO, APROVADA }

/** Diálogo aberto na tela. */
sealed interface DialogoConclusao {
    data class EditarItem(val item: ItemConclusao) : DialogoConclusao
    data object NovaObservacao : DialogoConclusao
    data object SubstituirTexto : DialogoConclusao
    data object ConfirmarAprovacao : DialogoConclusao
}

data class ConclusaoUiState(
    val carregando: Boolean = true,
    val erro: Boolean = false,
    val revisao: RevisaoAvaliacao? = null,
    /** Texto mostrado no campo (o que o profissional está digitando ou o gravado). */
    val texto: String = "",
    val dialogo: DialogoConclusao? = null,
    val aprovando: Boolean = false,
    /** Pendências devolvidas na última tentativa de aprovar (dados podem ter mudado). */
    val pendenciasAoAprovar: List<Pendencia> = emptyList(),
    val mensagem: MensagemConclusao? = null,
) {
    val editavel: Boolean get() = revisao?.avaliacao?.editavel == true
    val naoEncontrada: Boolean get() = !carregando && !erro && revisao == null
    val pendencias: List<Pendencia> get() = revisao?.pendencias.orEmpty()
}

private data class Local(
    /** null = usar o texto gravado. */
    val texto: String? = null,
    val dialogo: DialogoConclusao? = null,
    val aprovando: Boolean = false,
    val pendenciasAoAprovar: List<Pendencia> = emptyList(),
    val mensagem: MensagemConclusao? = null,
)

/** Revisão item a item, texto da conclusão e aprovação (Etapa 7). */
@HiltViewModel(assistedFactory = ConclusaoViewModel.Factory::class)
class ConclusaoViewModel @AssistedInject constructor(
    @Assisted private val avaliacaoId: Long,
    observarRevisao: ObservarRevisao,
    private val decidir: DecidirAchado,
    private val salvarTexto: SalvarTextoConclusao,
    private val gerarTexto: GerarTextoConclusao,
    private val aprovar: AprovarAvaliacao,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(avaliacaoId: Long): ConclusaoViewModel
    }

    private val local = MutableStateFlow(Local())
    private var salvarJob: Job? = null

    private val revisao = observarRevisao(avaliacaoId)
        .map<RevisaoAvaliacao?, Result<RevisaoAvaliacao?>> { Result.success(it) }
        .catch { emit(Result.failure(it)) }

    val state: StateFlow<ConclusaoUiState> = combine(revisao, local) { r, l ->
        val rev = r.getOrNull()
        ConclusaoUiState(
            carregando = false,
            erro = r.isFailure,
            revisao = rev,
            texto = l.texto ?: rev?.avaliacao?.conclusaoFinal.orEmpty(),
            dialogo = l.dialogo,
            aprovando = l.aprovando,
            pendenciasAoAprovar = l.pendenciasAoAprovar,
            mensagem = l.mensagem,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ConclusaoUiState())

    // ---------- itens ----------

    fun aceitar(item: ItemConclusao) = acao { decidir.aceitar(avaliacaoId, item) }
    fun remover(item: ItemConclusao) = acao { decidir.remover(avaliacaoId, item) }
    fun desfazer(item: ItemConclusao) = acao { decidir.desfazer(avaliacaoId, item) }

    fun abrirEdicao(item: ItemConclusao) = local.update { it.copy(dialogo = DialogoConclusao.EditarItem(item)) }
    fun abrirNovaObservacao() = local.update { it.copy(dialogo = DialogoConclusao.NovaObservacao) }
    fun fecharDialogo() = local.update { it.copy(dialogo = null) }

    fun salvarEdicao(texto: String) {
        val item = (local.value.dialogo as? DialogoConclusao.EditarItem)?.item ?: return
        fecharDialogo()
        acao { decidir.editar(avaliacaoId, item, texto) }
    }

    fun adicionarObservacao(texto: String) {
        fecharDialogo()
        acao { decidir.adicionarObservacao(avaliacaoId, texto) }
    }

    // ---------- texto ----------

    /** Digitação: grava depois de uma pausa curta (sem botão "salvar"). */
    fun editarTexto(texto: String) {
        if (!state.value.editavel) return
        local.update { it.copy(texto = texto) }
        salvarJob?.cancel()
        salvarJob = viewModelScope.launch {
            delay(ESPERA_SALVAR_MS)
            gravarTexto(texto)
        }
    }

    /** Gera a partir dos itens aceitos; pede confirmação se já houver texto. */
    fun pedirGeracao() {
        if (state.value.texto.isBlank()) gerar() else local.update { it.copy(dialogo = DialogoConclusao.SubstituirTexto) }
    }

    fun gerar() {
        val itens = state.value.revisao?.itens ?: return
        fecharDialogo()
        salvarJob?.cancel()
        viewModelScope.launch {
            val texto = gerarTexto(avaliacaoId, itens)
            local.update { if (texto == null) it.copy(mensagem = MensagemConclusao.NAO_SALVO) else it.copy(texto = texto) }
        }
    }

    // ---------- aprovação ----------

    fun pedirAprovacao() {
        if (state.value.pendencias.isEmpty()) local.update { it.copy(dialogo = DialogoConclusao.ConfirmarAprovacao, pendenciasAoAprovar = emptyList()) }
    }

    fun aprovar() {
        fecharDialogo()
        local.update { it.copy(aprovando = true) }
        viewModelScope.launch {
            // Garante que o texto digitado por último está gravado antes de conferir.
            salvarJob?.cancel()
            local.value.texto?.let { gravarTexto(it) }
            when (val r = aprovar(avaliacaoId)) {
                AprovarAvaliacao.Resultado.Aprovada ->
                    local.update { it.copy(aprovando = false, texto = null, mensagem = MensagemConclusao.APROVADA) }
                is AprovarAvaliacao.Resultado.ComPendencias ->
                    local.update { it.copy(aprovando = false, pendenciasAoAprovar = r.pendencias) }
                AprovarAvaliacao.Resultado.NaoEncontrada -> local.update { it.copy(aprovando = false) }
            }
        }
    }

    fun mensagemExibida() = local.update { it.copy(mensagem = null) }

    // ---------- internos ----------

    private suspend fun gravarTexto(texto: String) {
        if (!salvarTexto(avaliacaoId, texto)) local.update { it.copy(mensagem = MensagemConclusao.NAO_SALVO) }
    }

    private fun acao(bloco: suspend () -> Boolean) {
        viewModelScope.launch {
            if (!bloco()) local.update { it.copy(mensagem = MensagemConclusao.NAO_SALVO) }
        }
    }

    override fun onCleared() {
        // Sai da tela com digitação pendente: grava o que estiver no campo.
        val pendente = local.value.texto
        if (salvarJob?.isActive == true && pendente != null) {
            salvarJob?.cancel()
            // viewModelScope já foi cancelado: escopo próprio, só para esta gravação curta.
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch { salvarTexto(avaliacaoId, pendente) }
        }
    }

    companion object {
        const val ESPERA_SALVAR_MS = 800L
    }
}
