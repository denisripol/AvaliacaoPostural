package br.com.alinealves.avaliacaopostural.feature.avaliacao.pontos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto
import br.com.alinealves.avaliacaopostural.domain.usecase.analise.FotoComPontos
import br.com.alinealves.avaliacaopostural.domain.usecase.analise.ObservarFotoComPontos
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

data class FotoPontosUiState(
    val carregando: Boolean = true,
    val dados: FotoComPontos? = null,
    val mostrarPontos: Boolean = true,
    val mostrarEsqueleto: Boolean = true,
    /** Ponto destacado na foto (tocado na lista). */
    val selecionado: TipoPonto? = null,
) {
    val naoEncontrada: Boolean get() = !carregando && dados == null
}

private data class Visualizacao(
    val mostrarPontos: Boolean = true,
    val mostrarEsqueleto: Boolean = true,
    val selecionado: TipoPonto? = null,
)

/** Visualização dos pontos detectados (somente leitura; edição dos pontos é a Etapa 5). */
@HiltViewModel(assistedFactory = FotoPontosViewModel.Factory::class)
class FotoPontosViewModel @AssistedInject constructor(
    @Assisted("avaliacaoId") avaliacaoId: Long,
    @Assisted("slot") slot: Int,
    observarFotoComPontos: ObservarFotoComPontos,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(@Assisted("avaliacaoId") avaliacaoId: Long, @Assisted("slot") slot: Int): FotoPontosViewModel
    }

    private val visualizacao = MutableStateFlow(Visualizacao())

    val state: StateFlow<FotoPontosUiState> = combine(
        observarFotoComPontos(avaliacaoId, slot),
        visualizacao,
    ) { dados, v ->
        FotoPontosUiState(
            carregando = false,
            dados = dados,
            mostrarPontos = v.mostrarPontos,
            mostrarEsqueleto = v.mostrarEsqueleto,
            selecionado = v.selecionado,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FotoPontosUiState())

    fun alternarPontos() = visualizacao.update { it.copy(mostrarPontos = !it.mostrarPontos) }

    fun alternarEsqueleto() = visualizacao.update { it.copy(mostrarEsqueleto = !it.mostrarEsqueleto) }

    /** Toca de novo no mesmo ponto = desmarca. Selecionar um ponto liga a exibição dos pontos. */
    fun selecionar(tipo: TipoPonto) = visualizacao.update {
        if (it.selecionado == tipo) it.copy(selecionado = null) else it.copy(selecionado = tipo, mostrarPontos = true)
    }
}
