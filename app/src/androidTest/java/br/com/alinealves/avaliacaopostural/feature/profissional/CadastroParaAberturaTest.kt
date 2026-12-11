package br.com.alinealves.avaliacaopostural.feature.profissional

import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeAlunoRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeProfissionalRepository
import br.com.alinealves.avaliacaopostural.domain.usecase.aluno.ObservarAlunos
import br.com.alinealves.avaliacaopostural.domain.usecase.profissional.ObservarProfissional
import br.com.alinealves.avaliacaopostural.domain.usecase.profissional.SalvarProfissional
import br.com.alinealves.avaliacaopostural.feature.inicio.AberturaScreen
import br.com.alinealves.avaliacaopostural.feature.inicio.InicioViewModel
import br.com.alinealves.avaliacaopostural.feature.inicio.TAG_SAUDACAO
import br.com.alinealves.avaliacaopostural.ui.theme.AvaliacaoPosturalTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Teste instrumentado (precisa de aparelho/emulador): `./gradlew :app:connectedAndroidTest`.
 * Cadastro → abertura com os ViewModels reais sobre repositórios falsos (sem Hilt e sem banco):
 * o host troca de tela ao concluir, como a navegação faz com a pilha.
 */
@RunWith(AndroidJUnit4::class)
class CadastroParaAberturaTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun concluirCadastroLevaAAberturaComONomeNaSaudacao() {
        val profissional = FakeProfissionalRepository()
        val cadastro = PerfilProfissionalViewModel(ObservarProfissional(profissional), SalvarProfissional(profissional))
        val inicio = InicioViewModel(ObservarAlunos(FakeAlunoRepository()), ObservarProfissional(profissional))

        compose.setContent {
            AvaliacaoPosturalTheme {
                var concluido by remember { mutableStateOf(false) }
                if (!concluido) {
                    val s by cadastro.state.collectAsStateWithLifecycle()
                    if (s.concluido) concluido = true
                    CadastroProfissionalScreen(state = s, acoes = cadastro.acoes(), onConcluir = cadastro::salvar)
                } else {
                    val s by inicio.state.collectAsStateWithLifecycle()
                    AberturaScreen(
                        state = s,
                        pagerState = rememberPagerState { 2 },
                        onAbrirPerfil = {},
                        onIniciar = {},
                    )
                }
            }
        }

        // Campos de texto na ordem: nome, como prefere ser chamado(a), nº de registro, contato.
        compose.onAllNodes(hasSetTextAction())[0].performTextInput("Marina Costa")
        compose.onNodeWithText("Educador(a) físico(a)").performClick()
        compose.onAllNodes(hasSetTextAction())[2].performTextInput("000000-G/MT")
        compose.onNodeWithText("CONCLUIR CADASTRO", substring = true).performClick()

        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag(TAG_SAUDACAO)).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag(TAG_SAUDACAO).assertTextEquals("Olá, Marina!")
    }
}
