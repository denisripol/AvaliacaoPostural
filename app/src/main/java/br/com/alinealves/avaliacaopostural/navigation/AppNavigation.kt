package br.com.alinealves.avaliacaopostural.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import br.com.alinealves.avaliacaopostural.feature.aluno.cadastro.AlunoFormRoute
import br.com.alinealves.avaliacaopostural.feature.aluno.detalhe.AlunoDetalheRoute
import br.com.alinealves.avaliacaopostural.feature.aluno.lista.AlunoListRoute
import br.com.alinealves.avaliacaopostural.feature.avaliacao.achados.AchadosRoute
import br.com.alinealves.avaliacaopostural.feature.avaliacao.conclusao.ConclusaoRoute
import br.com.alinealves.avaliacaopostural.feature.avaliacao.laudo.LaudoRoute
import br.com.alinealves.avaliacaopostural.feature.aluno.comparacao.ComparacaoRoute
import br.com.alinealves.avaliacaopostural.feature.avaliacao.consentimento.ConsentimentoRoute
import br.com.alinealves.avaliacaopostural.feature.avaliacao.fotos.FotosAvaliacaoRoute
import br.com.alinealves.avaliacaopostural.feature.avaliacao.pontos.FotoPontosRoute
import br.com.alinealves.avaliacaopostural.feature.avaliacao.recorte.RecorteRoute
import br.com.alinealves.avaliacaopostural.feature.inicio.AberturaRoute
import br.com.alinealves.avaliacaopostural.feature.inicio.AvaliacoesRoute
import br.com.alinealves.avaliacaopostural.feature.profissional.CadastroProfissionalRoute
import br.com.alinealves.avaliacaopostural.ui.components.fundoDoxa

/**
 * Raiz da navegação. A primeira tela depende de haver perfil profissional ([DestinoInicialViewModel]);
 * enquanto o banco responde, mostra só o fundo.
 */
@Composable
fun AppNavigation(destinoInicial: DestinoInicialViewModel = hiltViewModel()) {
    val destino by destinoInicial.destino.collectAsStateWithLifecycle()
    val inicial = destino
    if (inicial == null) {
        Box(Modifier.fillMaxSize().fundoDoxa())
        return
    }
    Navegacao(inicial)
}

@Composable
private fun Navegacao(inicial: Rota) {
    val backStack = rememberNavBackStack(inicial)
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
            entry<CadastroProfissional> {
                // Concluído: a pilha passa a ser só [Abertura] (popUpTo(cadastro) inclusive); voltar nunca retorna aqui.
                CadastroProfissionalRoute(onConcluido = { backStack.substituirPilha(Abertura) })
            }
            entry<Abertura> {
                AberturaRoute(onIniciar = { backStack.add(Avaliacoes) })
            }
            entry<Avaliacoes> {
                AvaliacoesRoute(
                    onVoltar = voltar,
                    onNovoAluno = { backStack.add(FormularioAluno()) },
                    onAbrirAlunos = { backStack.add(ListaAlunos) },
                )
            }
            entry<ListaAlunos> {
                AlunoListRoute(
                    onVoltar = voltar,
                    onNovoAluno = { backStack.add(FormularioAluno()) },
                    onAbrirAluno = { id -> backStack.add(DetalheAluno(id)) },
                )
            }
            entry<DetalheAluno> { rota ->
                AlunoDetalheRoute(
                    alunoId = rota.alunoId,
                    onVoltar = voltar,
                    onEditar = { backStack.add(FormularioAluno(rota.alunoId)) },
                    onNovaAvaliacao = { backStack.add(NovaAvaliacao(rota.alunoId)) },
                    onAbrirAvaliacao = { id -> backStack.add(FotosAvaliacao(id)) },
                    onComparar = { backStack.add(ComparacaoAvaliacoes(rota.alunoId)) },
                )
            }
            entry<FormularioAluno> { rota ->
                AlunoFormRoute(
                    alunoId = rota.alunoId,
                    onVoltar = voltar,
                    // Cadastro novo: segue para as avaliações do aluno ("Cadastrar e iniciar avaliação");
                    // o voltar de lá leva a quem abriu o formulário. Edição: só fecha.
                    onSalvo = { id ->
                        if (rota.alunoId == null) backStack.substituirTopo(DetalheAluno(id)) else voltar()
                    },
                    // Aluno excluído: as telas dele (detalhe, avaliações) deixam de existir.
                    onExcluido = { backStack.voltarDaExclusao(rota.alunoId) },
                )
            }
            entry<NovaAvaliacao> { rota ->
                ConsentimentoRoute(
                    alunoId = rota.alunoId,
                    onVoltar = voltar,
                    // Substitui o termo pelas fotos: "voltar" das fotos leva ao aluno, não ao termo.
                    onAvaliacaoCriada = { id -> backStack.substituirTopo(FotosAvaliacao(id)) },
                )
            }
            entry<FotosAvaliacao> { rota ->
                FotosAvaliacaoRoute(
                    avaliacaoId = rota.avaliacaoId,
                    onVoltar = voltar,
                    onVerPontos = { slot -> backStack.add(PontosFoto(rota.avaliacaoId, slot)) },
                    onVerAchados = { backStack.add(AchadosAvaliacao(rota.avaliacaoId)) },
                    onVerConclusao = { backStack.add(ConclusaoAvaliacao(rota.avaliacaoId)) },
                    onVerLaudo = { backStack.add(LaudoAvaliacao(rota.avaliacaoId)) },
                )
            }
            entry<ConclusaoAvaliacao> { rota ->
                ConclusaoRoute(
                    avaliacaoId = rota.avaliacaoId,
                    onVoltar = voltar,
                    onAbrirFoto = { slot -> backStack.add(PontosFoto(rota.avaliacaoId, slot)) },
                    onAbrirLaudo = { backStack.add(LaudoAvaliacao(rota.avaliacaoId)) },
                )
            }
            entry<AchadosAvaliacao> { rota ->
                AchadosRoute(
                    avaliacaoId = rota.avaliacaoId,
                    onVoltar = voltar,
                    onAbrirFoto = { slot -> backStack.add(PontosFoto(rota.avaliacaoId, slot)) },
                )
            }
            entry<PontosFoto> { rota ->
                FotoPontosRoute(
                    avaliacaoId = rota.avaliacaoId,
                    slot = rota.slot,
                    onVoltar = voltar,
                    onRecortar = { backStack.add(RecorteFoto(rota.avaliacaoId, rota.slot)) },
                )
            }
            entry<LaudoAvaliacao> { rota ->
                LaudoRoute(avaliacaoId = rota.avaliacaoId, onVoltar = voltar)
            }
            entry<ComparacaoAvaliacoes> { rota ->
                ComparacaoRoute(alunoId = rota.alunoId, onVoltar = voltar)
            }
            entry<RecorteFoto> { rota ->
                RecorteRoute(avaliacaoId = rota.avaliacaoId, slot = rota.slot, onVoltar = voltar)
            }
        },
    )
}

/** Remove do topo da pilha todas as telas do aluno excluído (formulário, detalhe e o que estiver acima). */
private fun NavBackStack<NavKey>.voltarDaExclusao(alunoId: Long?) {
    val detalhe = indexOfFirst { it is DetalheAluno && it.alunoId == alunoId }
    val ate = if (detalhe >= 1) detalhe else lastIndex
    while (size > 1 && lastIndex >= ate) removeAt(lastIndex)
}

/** Troca a pilha inteira por [destino] (adiciona antes de remover: a pilha nunca fica vazia). */
private fun NavBackStack<NavKey>.substituirPilha(destino: NavKey) {
    add(destino)
    while (size > 1) removeAt(0)
}

private fun NavBackStack<NavKey>.substituirTopo(destino: NavKey) {
    if (isNotEmpty()) removeAt(lastIndex)
    add(destino)
}
