package br.com.alinealves.avaliacaopostural.feature.avaliacao.fotos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.alinealves.avaliacaopostural.domain.repository.FalhaImportacaoFoto
import br.com.alinealves.avaliacaopostural.domain.usecase.analise.AnalisarFoto
import br.com.alinealves.avaliacaopostural.domain.usecase.analise.SlotsPendentesDeAnalise
import br.com.alinealves.avaliacaopostural.domain.usecase.avaliacao.AvaliacaoComFotos
import br.com.alinealves.avaliacaopostural.domain.usecase.avaliacao.ExcluirAvaliacao
import br.com.alinealves.avaliacaopostural.domain.usecase.avaliacao.ObservarAvaliacaoComFotos
import br.com.alinealves.avaliacaopostural.domain.usecase.foto.DistribuirFotos
import br.com.alinealves.avaliacaopostural.domain.usecase.foto.ImportarFoto
import br.com.alinealves.avaliacaopostural.domain.usecase.foto.RemoverFoto
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Mensagens pontuais exibidas em snackbar e depois descartadas. */
sealed interface MensagemFotos {
    data class FalhaImportacao(val slot: Int, val motivo: FalhaImportacaoFoto.Motivo) : MensagemFotos
    data object AvaliacaoBloqueada : MensagemFotos
    data class FotosExcedentes(val ignoradas: Int) : MensagemFotos
    data class FalhaAnalise(val slot: Int) : MensagemFotos
}

data class FotosAvaliacaoUiState(
    val carregando: Boolean = true,
    val dados: AvaliacaoComFotos? = null,
    val importando: Set<Int> = emptySet(),
    val analisando: Set<Int> = emptySet(),
    val mensagem: MensagemFotos? = null,
    val confirmandoExclusao: Boolean = false,
    val excluida: Boolean = false,
) {
    val naoEncontrada: Boolean get() = !carregando && dados == null && !excluida
    val editavel: Boolean get() = dados?.avaliacao?.editavel == true
    fun ocupado(slot: Int): Boolean = slot in importando || slot in analisando
}

private data class Transitorio(
    val importando: Set<Int> = emptySet(),
    val analisando: Set<Int> = emptySet(),
    val mensagem: MensagemFotos? = null,
    val confirmandoExclusao: Boolean = false,
    val excluida: Boolean = false,
)

@HiltViewModel(assistedFactory = FotosAvaliacaoViewModel.Factory::class)
class FotosAvaliacaoViewModel @AssistedInject constructor(
    @Assisted private val avaliacaoId: Long,
    private val observarAvaliacao: ObservarAvaliacaoComFotos,
    private val importarFoto: ImportarFoto,
    private val removerFoto: RemoverFoto,
    private val excluirAvaliacao: ExcluirAvaliacao,
    private val analisarFoto: AnalisarFoto,
    private val slotsPendentes: SlotsPendentesDeAnalise,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(avaliacaoId: Long): FotosAvaliacaoViewModel
    }

    private val transitorio = MutableStateFlow(Transitorio())

    /**
     * Importação e análise em fila única: decodificar várias fotos grandes ao mesmo tempo
     * estoura a memória, e o detector de pose processa uma imagem por vez.
     */
    private val fila = Mutex()

    val state: StateFlow<FotosAvaliacaoUiState> = combine(
        observarAvaliacao(avaliacaoId),
        transitorio,
    ) { dados, t ->
        FotosAvaliacaoUiState(
            carregando = false,
            dados = dados,
            importando = t.importando,
            analisando = t.analisando,
            mensagem = t.mensagem,
            confirmandoExclusao = t.confirmandoExclusao,
            excluida = t.excluida,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FotosAvaliacaoUiState())

    init {
        // Fotos importadas sem análise (versão anterior do app, ou análise interrompida).
        viewModelScope.launch {
            val pendentes = slotsPendentes(avaliacaoId)
            transitorio.update { it.copy(analisando = it.analisando + pendentes) }
            pendentes.forEach { analisar(it) }
        }
    }

    /** Roda a análise de novo (ex.: depois de uma falha). */
    fun reanalisar(slot: Int) {
        if (state.value.ocupado(slot)) return
        transitorio.update { it.copy(analisando = it.analisando + slot) }
        viewModelScope.launch { analisar(slot) }
    }

    private suspend fun analisar(slot: Int) {
        val resultado = fila.withLock { analisarFoto(avaliacaoId, slot) }
        transitorio.update {
            it.copy(
                analisando = it.analisando - slot,
                mensagem = if (resultado is AnalisarFoto.Resultado.Falha) MensagemFotos.FalhaAnalise(slot) else it.mensagem,
            )
        }
    }

    /** Foto escolhida no Photo Picker para um slot específico. */
    fun onFotoEscolhida(slot: Int, uri: String) {
        transitorio.update { it.copy(importando = it.importando + slot) }
        viewModelScope.launch { importar(slot, uri) }
    }

    /**
     * Várias fotos de uma vez: preenchem os slots vazios em ordem.
     * Os slots vazios são lidos do banco (e não de [state]) porque o processo pode ter sido
     * encerrado enquanto a galeria estava aberta; nesse caso o estado em memória ainda está vazio.
     */
    fun onVariasFotosEscolhidas(uris: List<String>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val dados = observarAvaliacao(avaliacaoId).first() ?: return@launch
            val vazios = dados.slotsVazios.filterNot { it in transitorio.value.importando }
            val distribuicao = DistribuirFotos.emSlotsVazios(uris, vazios)
            val excedentes = uris.size - distribuicao.size
            transitorio.update {
                it.copy(
                    importando = it.importando + distribuicao.map { (slot, _) -> slot },
                    mensagem = if (excedentes > 0) MensagemFotos.FotosExcedentes(excedentes) else it.mensagem,
                )
            }
            distribuicao.forEach { (slot, uri) -> importar(slot, uri) }
        }
    }

    /** Importa e, se deu certo, já analisa (controle de qualidade automático). */
    private suspend fun importar(slot: Int, uri: String) {
        val resultado = fila.withLock { importarFoto(avaliacaoId, slot, uri) }
        val sucesso = resultado is ImportarFoto.Resultado.Sucesso
        val mensagem = when (resultado) {
            is ImportarFoto.Resultado.Sucesso -> null
            is ImportarFoto.Resultado.Falha -> MensagemFotos.FalhaImportacao(slot, resultado.motivo)
            ImportarFoto.Resultado.AvaliacaoNaoEditavel -> MensagemFotos.AvaliacaoBloqueada
            ImportarFoto.Resultado.SlotInvalido -> null
        }
        transitorio.update {
            it.copy(
                importando = it.importando - slot,
                analisando = if (sucesso) it.analisando + slot else it.analisando,
                mensagem = mensagem ?: it.mensagem,
            )
        }
        if (sucesso) analisar(slot)
    }

    fun remover(slot: Int) {
        viewModelScope.launch {
            if (!removerFoto(avaliacaoId, slot)) {
                transitorio.update { it.copy(mensagem = MensagemFotos.AvaliacaoBloqueada) }
            }
        }
    }

    fun mensagemExibida() = transitorio.update { it.copy(mensagem = null) }

    fun pedirExclusao() = transitorio.update { it.copy(confirmandoExclusao = true) }

    fun cancelarExclusao() = transitorio.update { it.copy(confirmandoExclusao = false) }

    fun confirmarExclusao() {
        transitorio.update { it.copy(confirmandoExclusao = false) }
        viewModelScope.launch {
            excluirAvaliacao(avaliacaoId)
            transitorio.update { it.copy(excluida = true) }
        }
    }
}
