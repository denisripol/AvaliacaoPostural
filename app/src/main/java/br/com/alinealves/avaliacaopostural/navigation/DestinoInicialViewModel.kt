package br.com.alinealves.avaliacaopostural.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.alinealves.avaliacaopostural.domain.usecase.profissional.ObservarProfissional
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Decide a primeira tela: sem perfil profissional gravado = 1º acesso → cadastro; com perfil → abertura.
 * Usa o próprio perfil (Room), sem flag separada que possa ficar inconsistente com ele.
 * Lido uma vez por Activity: a pilha de navegação é criada a partir dele.
 */
@HiltViewModel
class DestinoInicialViewModel @Inject constructor(
    observarProfissional: ObservarProfissional,
) : ViewModel() {

    private val _destino = MutableStateFlow<Rota?>(null)

    /** null enquanto o banco não respondeu. */
    val destino: StateFlow<Rota?> = _destino.asStateFlow()

    init {
        viewModelScope.launch {
            _destino.value = if (observarProfissional().first() == null) CadastroProfissional else Abertura
        }
    }
}
