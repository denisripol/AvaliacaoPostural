package br.com.alinealves.avaliacaopostural.feature.avaliacao.laudo

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.alinealves.avaliacaopostural.domain.laudo.ArquivoLaudo
import br.com.alinealves.avaliacaopostural.domain.laudo.OpcoesLaudo
import br.com.alinealves.avaliacaopostural.domain.usecase.laudo.GerarLaudo
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ErroLaudo { NAO_APROVADA, NAO_ENCONTRADA, FALHA, EXPORTACAO }

data class LaudoUiState(
    val opcoes: OpcoesLaudo = OpcoesLaudo(),
    val gerando: Boolean = false,
    val arquivo: ArquivoLaudo? = null,
    val erro: ErroLaudo? = null,
    val salvo: Boolean = false,
)

/**
 * Gera o PDF (só para avaliação aprovada) e entrega para compartilhar/salvar.
 * O arquivo temporário NÃO é apagado ao sair da tela: o app que recebeu o compartilhamento pode lê-lo
 * depois (ex.: e-mail). Ele é apagado na próxima geração e na abertura do app.
 */
@HiltViewModel(assistedFactory = LaudoViewModel.Factory::class)
class LaudoViewModel @AssistedInject constructor(
    @Assisted private val avaliacaoId: Long,
    private val gerarLaudo: GerarLaudo,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(avaliacaoId: Long): LaudoViewModel
    }

    private val _state = MutableStateFlow(LaudoUiState())
    val state: StateFlow<LaudoUiState> = _state.asStateFlow()

    /** Mudar uma opção invalida o PDF já gerado (precisa gerar de novo). */
    fun alterarOpcoes(opcoes: OpcoesLaudo) = _state.update { it.copy(opcoes = opcoes, arquivo = null, salvo = false) }

    fun gerar() {
        if (_state.value.gerando) return
        _state.update { it.copy(gerando = true, erro = null, arquivo = null, salvo = false) }
        viewModelScope.launch {
            val r = gerarLaudo(avaliacaoId, _state.value.opcoes)
            _state.update {
                when (r) {
                    is GerarLaudo.Resultado.Gerado -> it.copy(gerando = false, arquivo = r.arquivo)
                    GerarLaudo.Resultado.NaoAprovada -> it.copy(gerando = false, erro = ErroLaudo.NAO_APROVADA)
                    GerarLaudo.Resultado.NaoEncontrada -> it.copy(gerando = false, erro = ErroLaudo.NAO_ENCONTRADA)
                    is GerarLaudo.Resultado.Falha -> it.copy(gerando = false, erro = ErroLaudo.FALHA)
                }
            }
        }
    }

    fun exportado(ok: Boolean) = _state.update { if (ok) it.copy(salvo = true) else it.copy(erro = ErroLaudo.EXPORTACAO) }

    fun erroExibido() = _state.update { it.copy(erro = null) }
}
