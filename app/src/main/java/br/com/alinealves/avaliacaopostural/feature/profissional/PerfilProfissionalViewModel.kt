package br.com.alinealves.avaliacaopostural.feature.profissional

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.alinealves.avaliacaopostural.domain.model.Conselho
import br.com.alinealves.avaliacaopostural.domain.model.Profissao
import br.com.alinealves.avaliacaopostural.domain.model.Profissional
import br.com.alinealves.avaliacaopostural.domain.usecase.profissional.CampoProfissional
import br.com.alinealves.avaliacaopostural.domain.usecase.profissional.ObservarProfissional
import br.com.alinealves.avaliacaopostural.domain.usecase.profissional.ProfissionalInput
import br.com.alinealves.avaliacaopostural.domain.usecase.profissional.SalvarProfissional
import br.com.alinealves.avaliacaopostural.domain.usecase.profissional.ValidarProfissional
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
    val dados: ProfissionalInput = ProfissionalInput(),
    /**
     * true depois que o profissional mexe em "Como prefere ser chamado(a)": a partir daí o nome completo não
     * o sobrescreve mais. Volta a false se o campo for apagado (o preenchimento automático recomeça).
     */
    val apelidoEditado: Boolean = false,
    val camposComErro: Set<CampoProfissional> = emptySet(),
    val salvando: Boolean = false,
    val concluido: Boolean = false,
) {
    /** Botão "Concluir"/"Salvar" habilitado só com os obrigatórios preenchidos. */
    val podeConcluir: Boolean get() = !carregando && !salvando && ValidarProfissional.podeConcluir(dados)
}

/** Formulário do perfil: tela de cadastro (1º acesso) e painel de perfil (edição dos mesmos dados). */
@HiltViewModel
class PerfilProfissionalViewModel @Inject constructor(
    private val observarProfissional: ObservarProfissional,
    private val salvarProfissional: SalvarProfissional,
) : ViewModel() {

    private val _state = MutableStateFlow(PerfilProfissionalUiState())
    val state: StateFlow<PerfilProfissionalUiState> = _state.asStateFlow()

    init {
        recarregar()
    }

    /**
     * Volta aos dados gravados e limpa erros e o "concluído" (este já na chamada, sem esperar o banco).
     * Chamado ao fechar o painel: o ViewModel vive enquanto a tela que mostra o painel existir, então edições
     * descartadas não podem reaparecer na próxima abertura.
     */
    fun recarregar() {
        _state.value = PerfilProfissionalUiState()
        viewModelScope.launch {
            val atual = observarProfissional().first()
            _state.value = PerfilProfissionalUiState(
                carregando = false,
                dados = atual?.paraInput() ?: ProfissionalInput(),
                apelidoEditado = atual != null && atual.apelido.isNotBlank() &&
                    atual.apelido != Profissional.primeiroNome(atual.nome),
            )
        }
    }

    fun onNome(v: String) = editar(CampoProfissional.NOME) { s ->
        val apelido = if (s.apelidoEditado) s.dados.apelido else Profissional.primeiroNome(v)
        s.copy(
            dados = s.dados.copy(nome = v, apelido = apelido),
            camposComErro = if (apelido.isNotBlank()) s.camposComErro - CampoProfissional.APELIDO else s.camposComErro,
        )
    }

    fun onApelido(v: String) = editar(CampoProfissional.APELIDO) {
        it.copy(dados = it.dados.copy(apelido = v), apelidoEditado = v.isNotBlank())
    }

    /** Escolher a profissão sugere o conselho (Educador físico → CREF, Fisioterapeuta → CREFITO). */
    fun onProfissao(p: Profissao) = editar(CampoProfissional.PROFISSAO) {
        it.copy(
            dados = it.dados.copy(profissao = p, conselho = Conselho.sugeridoPara(p)),
            camposComErro = it.camposComErro - CampoProfissional.CONSELHO - CampoProfissional.PROFISSAO_OUTRA,
        )
    }

    fun onProfissaoOutra(v: String) =
        editar(CampoProfissional.PROFISSAO_OUTRA) { it.copy(dados = it.dados.copy(profissaoOutra = v)) }

    fun onConselho(c: Conselho) =
        editar(CampoProfissional.CONSELHO) { it.copy(dados = it.dados.copy(conselho = c)) }

    fun onConselhoOutro(v: String) =
        editar(CampoProfissional.CONSELHO_OUTRO) { it.copy(dados = it.dados.copy(conselhoOutro = v)) }

    fun onRegistro(v: String) =
        editar(CampoProfissional.REGISTRO) { it.copy(dados = it.dados.copy(numeroRegistro = v)) }

    fun onContato(v: String) = _state.update { it.copy(dados = it.dados.copy(contato = v)) }

    fun salvar() {
        val s = _state.value
        if (s.carregando || s.salvando || s.concluido) return
        _state.update { it.copy(salvando = true) }
        viewModelScope.launch {
            when (val r = salvarProfissional(s.dados)) {
                SalvarProfissional.Resultado.Sucesso -> _state.update { it.copy(salvando = false, concluido = true) }
                is SalvarProfissional.Resultado.Invalido ->
                    _state.update { it.copy(salvando = false, camposComErro = r.camposObrigatorios) }
            }
        }
    }

    /** Aplica a alteração e limpa o erro do campo editado. */
    private inline fun editar(
        campo: CampoProfissional,
        crossinline f: (PerfilProfissionalUiState) -> PerfilProfissionalUiState,
    ) = _state.update { f(it.copy(camposComErro = it.camposComErro - campo)) }

    private fun Profissional.paraInput() = ProfissionalInput(
        nome = nome,
        apelido = apelido,
        profissao = profissao,
        profissaoOutra = profissaoOutra,
        conselho = conselho,
        conselhoOutro = conselhoOutro,
        numeroRegistro = numeroRegistro,
        contato = contato,
    )
}
