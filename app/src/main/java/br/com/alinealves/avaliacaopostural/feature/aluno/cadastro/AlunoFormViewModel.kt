package br.com.alinealves.avaliacaopostural.feature.aluno.cadastro

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.alinealves.avaliacaopostural.domain.common.Relogio
import br.com.alinealves.avaliacaopostural.domain.model.Lateralidade
import br.com.alinealves.avaliacaopostural.domain.model.Sexo
import br.com.alinealves.avaliacaopostural.domain.usecase.aluno.AlunoInput
import br.com.alinealves.avaliacaopostural.domain.usecase.aluno.CampoAluno
import br.com.alinealves.avaliacaopostural.domain.usecase.aluno.ErroAluno
import br.com.alinealves.avaliacaopostural.domain.usecase.aluno.ExcluirAluno
import br.com.alinealves.avaliacaopostural.domain.usecase.aluno.ObterAluno
import br.com.alinealves.avaliacaopostural.domain.usecase.aluno.SalvarAluno
import br.com.alinealves.avaliacaopostural.ui.components.Textos
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

data class AlunoFormUiState(
    val edicao: Boolean = false,
    val carregando: Boolean = false,
    val naoEncontrado: Boolean = false,
    val nome: String = "",
    val dataNascimento: LocalDate? = null,
    val sexo: Sexo? = null,
    val alturaCm: String = "",
    val pesoKg: String = "",
    val lateralidade: Lateralidade? = null,
    val observacoes: String = "",
    val erros: Map<CampoAluno, ErroAluno> = emptyMap(),
    val salvando: Boolean = false,
    val confirmandoExclusao: Boolean = false,
    /** Preenchido depois de salvar ou excluir: a tela deve fechar. */
    val concluido: Conclusao? = null,
    /** Id do aluno gravado (com [Conclusao.SALVO]); num cadastro novo, é o id recém-criado. */
    val salvoId: Long? = null,
) {
    val ocupado: Boolean get() = carregando || salvando
}

enum class Conclusao { SALVO, EXCLUIDO }

@HiltViewModel(assistedFactory = AlunoFormViewModel.Factory::class)
class AlunoFormViewModel @AssistedInject constructor(
    @Assisted private val alunoId: Long?,
    private val obterAluno: ObterAluno,
    private val salvarAluno: SalvarAluno,
    private val excluirAluno: ExcluirAluno,
    private val relogio: Relogio,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(alunoId: Long?): AlunoFormViewModel
    }

    private val _state = MutableStateFlow(AlunoFormUiState(edicao = alunoId != null, carregando = alunoId != null))
    val state: StateFlow<AlunoFormUiState> = _state.asStateFlow()

    /** Data máxima aceita no seletor (hoje). */
    val hoje: LocalDate get() = relogio.hoje()

    init {
        if (alunoId != null) carregar(alunoId)
    }

    private fun carregar(id: Long) = viewModelScope.launch {
        val aluno = obterAluno(id)
        _state.update {
            if (aluno == null) {
                it.copy(carregando = false, naoEncontrado = true)
            } else {
                it.copy(
                    carregando = false,
                    nome = aluno.nome,
                    dataNascimento = aluno.dataNascimento,
                    sexo = aluno.sexo,
                    alturaCm = Textos.decimal(aluno.alturaCm),
                    pesoKg = Textos.decimal(aluno.pesoKg),
                    lateralidade = aluno.lateralidade,
                    observacoes = aluno.observacoes,
                )
            }
        }
    }

    fun onNome(v: String) = editar(CampoAluno.NOME) { copy(nome = v) }
    fun onDataNascimento(v: LocalDate) = editar(CampoAluno.DATA_NASCIMENTO) { copy(dataNascimento = v) }
    fun onSexo(v: Sexo) = editar(CampoAluno.SEXO) { copy(sexo = v) }
    fun onAltura(v: String) = editar(CampoAluno.ALTURA) { copy(alturaCm = v) }
    fun onPeso(v: String) = editar(CampoAluno.PESO) { copy(pesoKg = v) }
    fun onLateralidade(v: Lateralidade) = editar(CampoAluno.LATERALIDADE) { copy(lateralidade = v) }
    fun onObservacoes(v: String) = editar(CampoAluno.OBSERVACOES) { copy(observacoes = v) }

    /** Aplica a alteração e limpa o erro do campo editado. */
    private inline fun editar(campo: CampoAluno, crossinline f: AlunoFormUiState.() -> AlunoFormUiState) {
        _state.update { it.f().copy(erros = it.erros - campo) }
    }

    fun salvar() {
        val s = _state.value
        if (s.ocupado || s.concluido != null) return
        _state.update { it.copy(salvando = true) }
        viewModelScope.launch {
            val input = AlunoInput(s.nome, s.dataNascimento, s.sexo, s.alturaCm, s.pesoKg, s.lateralidade, s.observacoes)
            when (val r = salvarAluno(alunoId, input)) {
                is SalvarAluno.Resultado.Sucesso ->
                    _state.update { it.copy(salvando = false, concluido = Conclusao.SALVO, salvoId = r.id) }
                is SalvarAluno.Resultado.Invalido -> _state.update { it.copy(salvando = false, erros = r.erros) }
                SalvarAluno.Resultado.NaoEncontrado -> _state.update { it.copy(salvando = false, naoEncontrado = true) }
            }
        }
    }

    fun pedirExclusao() {
        if (alunoId != null) _state.update { it.copy(confirmandoExclusao = true) }
    }

    fun cancelarExclusao() = _state.update { it.copy(confirmandoExclusao = false) }

    fun confirmarExclusao() {
        val id = alunoId ?: return
        _state.update { it.copy(confirmandoExclusao = false, salvando = true) }
        viewModelScope.launch {
            excluirAluno(id)
            _state.update { it.copy(salvando = false, concluido = Conclusao.EXCLUIDO) }
        }
    }
}
