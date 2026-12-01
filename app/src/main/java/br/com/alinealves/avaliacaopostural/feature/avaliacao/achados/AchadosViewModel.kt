package br.com.alinealves.avaliacaopostural.feature.avaliacao.achados

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.alinealves.avaliacaopostural.domain.usecase.medidas.ObservarResultadoAvaliacao
import br.com.alinealves.avaliacaopostural.domain.usecase.medidas.ResultadoAvaliacao
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class AchadosUiState(
    val carregando: Boolean = true,
    val resultado: ResultadoAvaliacao? = null,
    /** Arquivo de regras ilegível (não deve acontecer: o teste do parser lê o arquivo real). */
    val erro: Boolean = false,
) {
    val naoEncontrada: Boolean get() = !carregando && !erro && resultado == null
}

/** Medidas, classificação e achados de toda a avaliação. Só leitura: a edição item a item é da Etapa 7. */
@HiltViewModel(assistedFactory = AchadosViewModel.Factory::class)
class AchadosViewModel @AssistedInject constructor(
    @Assisted avaliacaoId: Long,
    observar: ObservarResultadoAvaliacao,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(avaliacaoId: Long): AchadosViewModel
    }

    val state: StateFlow<AchadosUiState> = observar(avaliacaoId)
        .map { AchadosUiState(carregando = false, resultado = it) }
        .catch { emit(AchadosUiState(carregando = false, erro = true)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AchadosUiState())
}
