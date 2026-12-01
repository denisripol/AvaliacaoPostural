package br.com.alinealves.avaliacaopostural.navigation

import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import br.com.alinealves.avaliacaopostural.feature.aluno.cadastro.AlunoFormRoute
import br.com.alinealves.avaliacaopostural.feature.aluno.lista.AlunoListRoute
import br.com.alinealves.avaliacaopostural.feature.profissional.PerfilProfissionalRoute

@Composable
fun AppNavigation() {
    val backStack = rememberNavBackStack(ListaAlunos)
    val voltar: () -> Unit = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) }

    NavDisplay(
        backStack = backStack,
        onBack = voltar,
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            // Cada destino tem seu próprio ViewModelStore, limpo ao sair da pilha.
            rememberViewModelStoreNavEntryDecorator(),
        ),
        entryProvider = entryProvider {
            entry<ListaAlunos> {
                AlunoListRoute(
                    onNovoAluno = { backStack.add(FormularioAluno()) },
                    onAbrirAluno = { id -> backStack.add(FormularioAluno(id)) },
                    onAbrirPerfil = { backStack.add(PerfilProfissional) },
                )
            }
            entry<FormularioAluno> { rota ->
                AlunoFormRoute(alunoId = rota.alunoId, onVoltar = voltar)
            }
            entry<PerfilProfissional> {
                PerfilProfissionalRoute(onVoltar = voltar)
            }
        },
    )
}
