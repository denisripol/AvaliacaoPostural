package br.com.alinealves.avaliacaopostural.feature.avaliacao.consentimento

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.alinealves.avaliacaopostural.domain.common.Relogio
import br.com.alinealves.avaliacaopostural.domain.usecase.aluno.ObterAluno
import br.com.alinealves.avaliacaopostural.domain.usecase.avaliacao.CriarAvaliacao
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ConsentimentoUiState(
    val carregando: Boolean = true,
    val nomeAluno: String = "",
    /** Menor de 18 anos: o consentimento é do responsável legal. */
    val menorDeIdade: Boolean = false,
    val alunoNaoEncontrado: Boolean = false,
    val aceito: Boolean = false,
    val criando: Boolean = false,
    /** Preenchido quando a avaliação foi criada: navegar para as fotos. */
    val avaliacaoCriada: Long? = null,
) {
    val podeIniciar: Boolean get() = aceito && !carregando && !criando && !alunoNaoEncontrado
}

@HiltViewModel(assistedFactory = ConsentimentoViewModel.Factory::class)
class ConsentimentoViewModel @AssistedInject constructor(
    @Assisted private val alunoId: Long,
    private val obterAluno: ObterAluno,
    private val criarAvaliacao: CriarAvaliacao,
    private val relogio: Relogio,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(alunoId: Long): ConsentimentoViewModel
    }

    private val _state = MutableStateFlow(ConsentimentoUiState())
    val state: StateFlow<ConsentimentoUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val aluno = obterAluno(alunoId)
            _state.update {
                it.copy(
                    carregando = false,
                    nomeAluno = aluno?.nome.orEmpty(),
                    menorDeIdade = aluno != null && aluno.idadeEm(relogio.hoje()) < MAIORIDADE,
                    alunoNaoEncontrado = aluno == null,
                )
            }
        }
    }

    fun onAceite(aceito: Boolean) = _state.update { it.copy(aceito = aceito) }

    fun iniciar() {
        val s = _state.value
        if (!s.podeIniciar || s.avaliacaoCriada != null) return
        _state.update { it.copy(criando = true) }
        viewModelScope.launch {
            when (val r = criarAvaliacao(alunoId, consentimentoAceito = s.aceito)) {
                is CriarAvaliacao.Resultado.Sucesso ->
                    _state.update { it.copy(criando = false, avaliacaoCriada = r.avaliacaoId) }
                CriarAvaliacao.Resultado.AlunoNaoEncontrado ->
                    _state.update { it.copy(criando = false, alunoNaoEncontrado = true) }
                CriarAvaliacao.Resultado.SemConsentimento ->
                    _state.update { it.copy(criando = false, aceito = false) }
            }
        }
    }

    private companion object {
        const val MAIORIDADE = 18
    }
}
