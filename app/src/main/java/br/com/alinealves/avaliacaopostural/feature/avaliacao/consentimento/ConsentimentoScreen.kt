package br.com.alinealves.avaliacaopostural.feature.avaliacao.consentimento

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.alinealves.avaliacaopostural.R
import br.com.alinealves.avaliacaopostural.ui.theme.AvaliacaoPosturalTheme

@Composable
fun ConsentimentoRoute(
    alunoId: Long,
    onVoltar: () -> Unit,
    onAvaliacaoCriada: (Long) -> Unit,
    viewModel: ConsentimentoViewModel = hiltViewModel<ConsentimentoViewModel, ConsentimentoViewModel.Factory>(
        creationCallback = { it.create(alunoId) },
    ),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.avaliacaoCriada) {
        state.avaliacaoCriada?.let(onAvaliacaoCriada)
    }
    ConsentimentoScreen(state, viewModel::onAceite, viewModel::iniciar, onVoltar)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConsentimentoScreen(
    state: ConsentimentoUiState,
    onAceite: (Boolean) -> Unit,
    onIniciar: () -> Unit,
    onVoltar: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.consentimento_titulo)) },
                navigationIcon = {
                    IconButton(onClick = onVoltar) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.acao_voltar))
                    }
                },
            )
        },
    ) { padding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when {
                state.carregando -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                state.alunoNaoEncontrado -> Text(
                    stringResource(R.string.aluno_nao_encontrado),
                    Modifier.align(Alignment.Center),
                )
                else -> Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text(
                        stringResource(R.string.consentimento_aluno, state.nomeAluno),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Card(Modifier.fillMaxWidth()) {
                        Text(
                            stringResource(R.string.consentimento_texto),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                    if (state.menorDeIdade) {
                        Card(
                            Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            ),
                        ) {
                            Text(
                                stringResource(R.string.consentimento_menor),
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .toggleable(value = state.aceito, onValueChange = onAceite, role = Role.Checkbox),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = state.aceito, onCheckedChange = null)
                        Text(
                            stringResource(R.string.consentimento_aceite),
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                    Text(
                        stringResource(R.string.consentimento_registro),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        onClick = onIniciar,
                        enabled = state.podeIniciar,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(stringResource(R.string.consentimento_iniciar)) }
                }
            }
        }
    }
}

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun ConsentimentoPreview() {
    AvaliacaoPosturalTheme {
        ConsentimentoScreen(
            ConsentimentoUiState(carregando = false, nomeAluno = "Ana Souza", menorDeIdade = true),
            {}, {}, {},
        )
    }
}
