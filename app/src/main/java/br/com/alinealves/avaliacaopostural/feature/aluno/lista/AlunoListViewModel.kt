package br.com.alinealves.avaliacaopostural.feature.aluno.lista

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.alinealves.avaliacaopostural.domain.common.Relogio
import br.com.alinealves.avaliacaopostural.domain.model.Aluno
import br.com.alinealves.avaliacaopostural.domain.model.Sexo
import br.com.alinealves.avaliacaopostural.domain.usecase.aluno.ObservarAlunos
import br.com.alinealves.avaliacaopostural.domain.usecase.avaliacao.ObservarUltimaAvaliacaoPorAluno
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.Instant
import javax.inject.Inject

data class AlunoItemUi(
    val id: Long,
    val nome: String,
    val idade: Int,
    val sexo: Sexo,
    val alturaCm: Double,
    val pesoKg: Double,
    /** null = aluno sem avaliações. */
    val ultimaAvaliacao: Instant? = null,
)

data class AlunoListUiState(
    val carregando: Boolean = true,
    val busca: String = "",
    val alunos: List<AlunoItemUi> = emptyList(),
    /** false quando ainda não há nenhum aluno (independe da busca). */
    val temAlunos: Boolean = false,
)

@HiltViewModel
class AlunoListViewModel @Inject constructor(
    observarAlunos: ObservarAlunos,
    observarUltimaAvaliacao: ObservarUltimaAvaliacaoPorAluno,
    private val relogio: Relogio,
) : ViewModel() {

    private val _busca = MutableStateFlow("")

    /** Fonte direta para o campo de texto (evita saltos de cursor causados por emissões assíncronas). */
    val busca: StateFlow<String> = _busca

    val uiState: StateFlow<AlunoListUiState> = combine(
        observarAlunos(),
        observarUltimaAvaliacao(),
        busca,
    ) { todos, ultimas, termo ->
        AlunoListUiState(
            carregando = false,
            busca = termo,
            alunos = ObservarAlunos.filtrar(todos, termo).map { it.paraItem(ultimas[it.id]) },
            temAlunos = todos.isNotEmpty(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AlunoListUiState())

    fun onBuscaAlterada(texto: String) {
        _busca.value = texto
    }

    private fun Aluno.paraItem(ultima: Instant?) = AlunoItemUi(
        id = id,
        nome = nome,
        idade = idadeEm(relogio.hoje()),
        sexo = sexo,
        alturaCm = alturaCm,
        pesoKg = pesoKg,
        ultimaAvaliacao = ultima,
    )
}
