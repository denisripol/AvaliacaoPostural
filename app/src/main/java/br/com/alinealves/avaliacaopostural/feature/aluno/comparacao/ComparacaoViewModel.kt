package br.com.alinealves.avaliacaopostural.feature.aluno.comparacao

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.alinealves.avaliacaopostural.domain.model.Avaliacao
import br.com.alinealves.avaliacaopostural.domain.usecase.laudo.CompararAvaliacoes
import br.com.alinealves.avaliacaopostural.domain.usecase.laudo.Comparacao
import br.com.alinealves.avaliacaopostural.domain.usecase.laudo.ObservarAvaliacoesAprovadas
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

data class ComparacaoUiState(
    val carregando: Boolean = true,
    /** Avaliações aprovadas do aluno, mais recente primeiro. */
    val aprovadas: List<Avaliacao> = emptyList(),
    val idA: Long? = null,
    val idB: Long? = null,
    val comparacao: Comparacao? = null,
) {
    val insuficiente: Boolean get() = !carregando && aprovadas.size < 2
}

/** Histórico: compara duas avaliações aprovadas do aluno (por padrão, as duas mais recentes). */
@HiltViewModel(assistedFactory = ComparacaoViewModel.Factory::class)
class ComparacaoViewModel @AssistedInject constructor(
    @Assisted alunoId: Long,
    observarAprovadas: ObservarAvaliacoesAprovadas,
    private val comparar: CompararAvaliacoes,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(alunoId: Long): ComparacaoViewModel
    }

    private val escolha = MutableStateFlow<Pair<Long, Long>?>(null)
    private val aprovadas = observarAprovadas(alunoId)

    private val selecao = combine(aprovadas, escolha) { lista, e ->
        val ids = lista.map { it.id }.toSet()
        e?.takeIf { it.first in ids && it.second in ids } ?: if (lista.size >= 2) lista[1].id to lista[0].id else null
    }.distinctUntilChanged()

    @OptIn(ExperimentalCoroutinesApi::class)
    private val comparacao = selecao.flatMapLatest { s ->
        if (s == null) flowOf<Comparacao?>(null) else flow<Comparacao?> { emit(comparar(s.first, s.second)) }
    }

    val state: StateFlow<ComparacaoUiState> = combine(aprovadas, selecao, comparacao) { lista, s, c ->
        ComparacaoUiState(carregando = false, aprovadas = lista, idA = s?.first, idB = s?.second, comparacao = c)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ComparacaoUiState())

    /** Escolher no seletor 1 a avaliação que está no 2 troca as duas de lugar. */
    fun escolherA(id: Long) = escolha.update { atual(it).let { (a, b) -> if (id == b) b to a else id to b } }

    fun escolherB(id: Long) = escolha.update { atual(it).let { (a, b) -> if (id == a) b to a else a to id } }

    private fun atual(e: Pair<Long, Long>?): Pair<Long, Long> =
        e ?: state.value.let { (it.idA ?: 0L) to (it.idB ?: 0L) }
}
