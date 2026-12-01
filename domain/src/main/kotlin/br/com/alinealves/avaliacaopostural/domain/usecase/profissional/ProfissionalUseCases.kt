package br.com.alinealves.avaliacaopostural.domain.usecase.profissional

import br.com.alinealves.avaliacaopostural.domain.model.Profissional
import br.com.alinealves.avaliacaopostural.domain.repository.ProfissionalRepository
import br.com.alinealves.avaliacaopostural.domain.usecase.aluno.ValidarAluno
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class ObservarProfissional @Inject constructor(private val repository: ProfissionalRepository) {
    operator fun invoke(): Flow<Profissional?> = repository.observar()
}

enum class CampoProfissional { NOME, REGISTRO }

class SalvarProfissional @Inject constructor(private val repository: ProfissionalRepository) {

    sealed interface Resultado {
        data object Sucesso : Resultado
        data class Invalido(val camposObrigatorios: Set<CampoProfissional>) : Resultado
    }

    suspend operator fun invoke(nome: String, numeroRegistro: String): Resultado {
        val n = ValidarAluno.normalizarEspacos(nome)
        val r = ValidarAluno.normalizarEspacos(numeroRegistro)
        val faltando = buildSet {
            if (n.isEmpty()) add(CampoProfissional.NOME)
            if (r.isEmpty()) add(CampoProfissional.REGISTRO)
        }
        if (faltando.isNotEmpty()) return Resultado.Invalido(faltando)
        repository.salvar(Profissional(nome = n, numeroRegistro = r))
        return Resultado.Sucesso
    }
}
