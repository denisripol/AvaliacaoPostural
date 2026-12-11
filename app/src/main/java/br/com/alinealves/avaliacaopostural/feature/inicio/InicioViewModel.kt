package br.com.alinealves.avaliacaopostural.feature.inicio

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.alinealves.avaliacaopostural.domain.usecase.aluno.ObservarAlunos
import br.com.alinealves.avaliacaopostural.domain.usecase.profissional.ObservarProfissional
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** Estado da Abertura e de Avaliações (cada tela tem sua instância do ViewModel). */
data class InicioUiState(
    val carregando: Boolean = true,
    val totalAlunos: Int = 0,
    /** Primeiro nome do profissional, para a saudação; null sem perfil. */
    val primeiroNome: String? = null,
    /** false = mostrar o ponto dourado no ícone de perfil. Começa true para não piscar o aviso ao abrir. */
    val perfilCompleto: Boolean = true,
)

@HiltViewModel
class InicioViewModel @Inject constructor(
    observarAlunos: ObservarAlunos,
    observarProfissional: ObservarProfissional,
) : ViewModel() {

    val state: StateFlow<InicioUiState> = combine(observarAlunos(), observarProfissional()) { alunos, profissional ->
        InicioUiState(
            carregando = false,
            totalAlunos = alunos.size,
            primeiroNome = profissional?.nome?.trim()?.substringBefore(' ')?.takeIf { it.isNotEmpty() },
            // SalvarProfissional só grava com nome e registro preenchidos.
            perfilCompleto = profissional != null,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), InicioUiState())
}
