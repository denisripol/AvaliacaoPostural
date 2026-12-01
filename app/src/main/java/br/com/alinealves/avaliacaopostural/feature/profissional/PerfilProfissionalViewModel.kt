package br.com.alinealves.avaliacaopostural.feature.profissional

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.alinealves.avaliacaopostural.domain.usecase.profissional.CampoProfissional
import br.com.alinealves.avaliacaopostural.domain.usecase.profissional.ObservarProfissional
import br.com.alinealves.avaliacaopostural.domain.usecase.profissional.SalvarProfissional
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PerfilProfissionalUiState(
    val carregando: Boolean = true,
    val nome: String = "",
    val numeroRegistro: String = "",
    val camposComErro: Set<CampoProfissional> = emptySet(),
    val salvando: Boolean = false,
    val concluido: Boolean = false,
)

@HiltViewModel
class PerfilProfissionalViewModel @Inject constructor(
    private val observarProfissional: ObservarProfissional,
    private val salvarProfissional: SalvarProfissional,
) : ViewModel() {

    private val _state = MutableStateFlow(PerfilProfissionalUiState())
    val state: StateFlow<PerfilProfissionalUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val atual = observarProfissional().first()
            _state.update {
                it.copy(
                    carregando = false,
                    nome = atual?.nome.orEmpty(),
                    numeroRegistro = atual?.numeroRegistro.orEmpty(),
                )
            }
        }
    }

    fun onNome(v: String) = _state.update { it.copy(nome = v, camposComErro = it.camposComErro - CampoProfissional.NOME) }

    fun onRegistro(v: String) =
        _state.update { it.copy(numeroRegistro = v, camposComErro = it.camposComErro - CampoProfissional.REGISTRO) }

    fun salvar() {
        val s = _state.value
        if (s.carregando || s.salvando || s.concluido) return
        _state.update { it.copy(salvando = true) }
        viewModelScope.launch {
            when (val r = salvarProfissional(s.nome, s.numeroRegistro)) {
                SalvarProfissional.Resultado.Sucesso -> _state.update { it.copy(salvando = false, concluido = true) }
                is SalvarProfissional.Resultado.Invalido ->
                    _state.update { it.copy(salvando = false, camposComErro = r.camposObrigatorios) }
            }
        }
    }
}
