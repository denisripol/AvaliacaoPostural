package br.com.alinealves.avaliacaopostural.navigation

import br.com.alinealves.avaliacaopostural.domain.fakes.FakeProfissionalRepository
import br.com.alinealves.avaliacaopostural.domain.model.Profissional
import br.com.alinealves.avaliacaopostural.domain.usecase.profissional.ObservarProfissional
import br.com.alinealves.avaliacaopostural.testutil.MainDispatcherRule
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test

class DestinoInicialViewModelTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    @Test
    fun `sem perfil o destino inicial e o cadastro`() = runTest {
        val vm = DestinoInicialViewModel(ObservarProfissional(FakeProfissionalRepository()))
        assertThat(vm.destino.value).isEqualTo(CadastroProfissional)
    }

    @Test
    fun `com perfil o destino inicial e a abertura`() = runTest {
        val vm = DestinoInicialViewModel(ObservarProfissional(FakeProfissionalRepository(Profissional("Paula", "1"))))
        assertThat(vm.destino.value).isEqualTo(Abertura)
    }
}
