package br.com.alinealves.avaliacaopostural.domain.usecase.profissional

import br.com.alinealves.avaliacaopostural.domain.fakes.FakeProfissionalRepository
import br.com.alinealves.avaliacaopostural.domain.model.Profissional
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Test

class SalvarProfissionalTest {

    @Test
    fun `salva com espacos normalizados`() = runTest {
        val repo = FakeProfissionalRepository()
        val r = SalvarProfissional(repo)("  Dra.  Paula  Reis ", " CREFITO 12345-F ")
        assertThat(r).isEqualTo(SalvarProfissional.Resultado.Sucesso)
        assertThat(repo.atual.value).isEqualTo(Profissional("Dra. Paula Reis", "CREFITO 12345-F"))
    }

    @Test
    fun `nome e registro sao obrigatorios`() = runTest {
        val repo = FakeProfissionalRepository()
        val r = SalvarProfissional(repo)(" ", "")
        assertThat(r).isEqualTo(
            SalvarProfissional.Resultado.Invalido(setOf(CampoProfissional.NOME, CampoProfissional.REGISTRO))
        )
        assertThat(repo.atual.value).isNull()
    }
}
