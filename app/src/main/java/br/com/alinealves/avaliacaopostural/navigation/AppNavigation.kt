package br.com.alinealves.avaliacaopostural.navigation

import androidx.compose.runtime.Composable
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
                    onAbrirAluno = { id -> backStack.add(DetalheAluno(id)) },
                    onAbrirPerfil = { backStack.add(PerfilProfissional) },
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
                    // Aluno excluído: as telas dele (detalhe, avaliações) deixam de existir.
                    onExcluido = { backStack.voltarPara(ListaAlunos) },
                )
            }
            entry<PerfilProfissional> {
                PerfilProfissionalRoute(onVoltar = voltar)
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
                    onAbrirPerfil = { backStack.add(PerfilProfissional) },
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

private fun NavBackStack<NavKey>.voltarPara(destino: NavKey) {
    while (size > 1 && last() != destino) removeAt(lastIndex)
}

private fun NavBackStack<NavKey>.substituirTopo(destino: NavKey) {
    if (isNotEmpty()) removeAt(lastIndex)
    add(destino)
}
