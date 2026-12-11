package br.com.alinealves.avaliacaopostural.domain.usecase.profissional

import br.com.alinealves.avaliacaopostural.domain.model.Conselho
import br.com.alinealves.avaliacaopostural.domain.model.Profissao
import br.com.alinealves.avaliacaopostural.domain.model.Profissional
import br.com.alinealves.avaliacaopostural.domain.repository.ProfissionalRepository
import br.com.alinealves.avaliacaopostural.domain.usecase.aluno.ValidarAluno
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class ObservarProfissional @Inject constructor(private val repository: ProfissionalRepository) {
    operator fun invoke(): Flow<Profissional?> = repository.observar()
}

enum class CampoProfissional { NOME, APELIDO, PROFISSAO, PROFISSAO_OUTRA, CONSELHO, CONSELHO_OUTRO, REGISTRO }

/** Dados do formulário (cadastro e painel de perfil), como digitados. */
data class ProfissionalInput(
    val nome: String = "",
    val apelido: String = "",
    val profissao: Profissao? = null,
    val profissaoOutra: String = "",
    val conselho: Conselho? = null,
    val conselhoOutro: String = "",
    val numeroRegistro: String = "",
    val contato: String = "",
)

object ValidarProfissional {

    /** Campos obrigatórios ainda vazios. Vazio = pode concluir (o botão fica habilitado). */
    fun faltando(input: ProfissionalInput): Set<CampoProfissional> = buildSet {
        if (input.nome.isBlank()) add(CampoProfissional.NOME)
        if (input.apelido.isBlank()) add(CampoProfissional.APELIDO)
        when (input.profissao) {
            null -> add(CampoProfissional.PROFISSAO)
            Profissao.OUTRA -> if (input.profissaoOutra.isBlank()) add(CampoProfissional.PROFISSAO_OUTRA)
            else -> Unit
        }
        when (input.conselho) {
            null -> add(CampoProfissional.CONSELHO)
            Conselho.OUTRO -> if (input.conselhoOutro.isBlank()) add(CampoProfissional.CONSELHO_OUTRO)
            else -> Unit
        }
        if (input.numeroRegistro.isBlank()) add(CampoProfissional.REGISTRO)
    }

    fun podeConcluir(input: ProfissionalInput): Boolean = faltando(input).isEmpty()
}

class SalvarProfissional @Inject constructor(private val repository: ProfissionalRepository) {

    sealed interface Resultado {
        data object Sucesso : Resultado
        data class Invalido(val camposObrigatorios: Set<CampoProfissional>) : Resultado
    }

    suspend operator fun invoke(input: ProfissionalInput): Resultado {
        val faltando = ValidarProfissional.faltando(input)
        if (faltando.isNotEmpty()) return Resultado.Invalido(faltando)
        val n = { s: String -> ValidarAluno.normalizarEspacos(s) }
        val profissao = input.profissao!!
        val conselho = input.conselho!!
        repository.salvar(
            Profissional(
                nome = n(input.nome),
                numeroRegistro = n(input.numeroRegistro),
                apelido = n(input.apelido),
                profissao = profissao,
                // Texto livre só faz sentido com "Outra"/"Outro": não guardar sobra de uma escolha anterior.
                profissaoOutra = if (profissao == Profissao.OUTRA) n(input.profissaoOutra) else "",
                conselho = conselho,
                conselhoOutro = if (conselho == Conselho.OUTRO) n(input.conselhoOutro).uppercase() else "",
                contato = n(input.contato),
            )
        )
        return Resultado.Sucesso
    }
}
