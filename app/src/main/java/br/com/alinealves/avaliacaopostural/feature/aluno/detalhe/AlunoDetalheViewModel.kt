package br.com.alinealves.avaliacaopostural.feature.aluno.detalhe

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.alinealves.avaliacaopostural.domain.common.Relogio
import br.com.alinealves.avaliacaopostural.domain.model.Aluno
import br.com.alinealves.avaliacaopostural.domain.model.ResumoAvaliacao
import br.com.alinealves.avaliacaopostural.domain.usecase.aluno.ObterAluno
import br.com.alinealves.avaliacaopostural.domain.usecase.avaliacao.ObservarAvaliacoesDoAluno
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class AlunoDetalheUiState(
    val carregando: Boolean = true,
    val aluno: Aluno? = null,
    val idade: Int = 0,
    val avaliacoes: List<ResumoAvaliacao> = emptyList(),
) {
    val naoEncontrado: Boolean get() = !carregando && aluno == null
}

@HiltViewModel(assistedFactory = AlunoDetalheViewModel.Factory::class)
class AlunoDetalheViewModel @AssistedInject constructor(
    @Assisted alunoId: Long,
    obterAluno: ObterAluno,
    observarAvaliacoes: ObservarAvaliacoesDoAluno,
    relogio: Relogio,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(alunoId: Long): AlunoDetalheViewModel
    }

    val state: StateFlow<AlunoDetalheUiState> = combine(
        obterAluno.observar(alunoId),
        observarAvaliacoes(alunoId),
    ) { aluno, avaliacoes ->
        AlunoDetalheUiState(
            carregando = false,
            aluno = aluno,
            idade = aluno?.idadeEm(relogio.hoje()) ?: 0,
            avaliacoes = avaliacoes,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AlunoDetalheUiState())
}
