package br.com.alinealves.avaliacaopostural.feature.profissional

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.alinealves.avaliacaopostural.R
import br.com.alinealves.avaliacaopostural.domain.model.Conselho
import br.com.alinealves.avaliacaopostural.domain.model.Profissao
import br.com.alinealves.avaliacaopostural.domain.usecase.profissional.ProfissionalInput
import br.com.alinealves.avaliacaopostural.ui.components.FormaCartao
import br.com.alinealves.avaliacaopostural.ui.theme.AvaliacaoPosturalTheme
import br.com.alinealves.avaliacaopostural.ui.theme.Paleta
import kotlinx.coroutines.launch

/**
 * Perfil do profissional em painel de baixo (bottom sheet), com os mesmos campos do cadastro. Mostrar só enquanto
 * deve estar aberto: fecha sozinho ao salvar (anima e chama [onFechar]) ou quando o usuário arrasta/toca fora.
 *
 * O ViewModel pertence à tela que mostra o painel e sobrevive a ele: ao fechar, [PerfilProfissionalViewModel.recarregar]
 * descarta edições não salvas e o "concluído", para a próxima abertura começar dos dados gravados.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PerfilProfissionalSheet(
    onFechar: () -> Unit,
    viewModel: PerfilProfissionalViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val fechar = {
        viewModel.recarregar()
        onFechar()
    }
    LaunchedEffect(state.concluido) {
        if (state.concluido) {
            scope.launch { sheetState.hide() }.invokeOnCompletion { fechar() }
        }
    }
    ModalBottomSheet(
        onDismissRequest = fechar,
        sheetState = sheetState,
        containerColor = Paleta.BgTop,
        contentColor = Paleta.Texto,
    ) {
        PerfilProfissionalConteudo(state = state, acoes = viewModel.acoes(), onSalvar = viewModel::salvar)
    }
}

@Composable
fun PerfilProfissionalConteudo(
    state: PerfilProfissionalUiState,
    acoes: AcoesPerfil,
    onSalvar: () -> Unit,
) {
    if (state.carregando) {
        Box(Modifier.fillMaxWidth().height(240.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column {
            Text(
                stringResource(R.string.perfil_titulo),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                stringResource(R.string.perfil_explicacao),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        FormularioProfissional(state, acoes)
        Button(
            onClick = onSalvar,
            enabled = state.podeConcluir,
            shape = FormaCartao,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
                .height(56.dp),
        ) { Text(stringResource(R.string.acao_salvar), style = MaterialTheme.typography.titleMedium) }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF05242B, heightDp = 900)
@Composable
private fun PerfilPreview() {
    AvaliacaoPosturalTheme {
        PerfilProfissionalConteudo(
            state = PerfilProfissionalUiState(
                carregando = false,
                dados = ProfissionalInput(
                    nome = "Paula Reis",
                    apelido = "Paula",
                    profissao = Profissao.FISIOTERAPEUTA,
                    conselho = Conselho.CREFITO,
                ),
            ),
            acoes = AcoesPerfil(),
            onSalvar = {},
        )
    }
}
