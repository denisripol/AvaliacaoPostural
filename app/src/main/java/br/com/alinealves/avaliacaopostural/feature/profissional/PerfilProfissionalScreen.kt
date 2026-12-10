package br.com.alinealves.avaliacaopostural.feature.profissional

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.alinealves.avaliacaopostural.R
import br.com.alinealves.avaliacaopostural.ui.components.fundoCorpoGirando
import br.com.alinealves.avaliacaopostural.domain.usecase.profissional.CampoProfissional
import br.com.alinealves.avaliacaopostural.ui.theme.AvaliacaoPosturalTheme

@Composable
fun PerfilProfissionalRoute(
    onVoltar: () -> Unit,
    viewModel: PerfilProfissionalViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.concluido) {
        if (state.concluido) onVoltar()
    }
    PerfilProfissionalScreen(
        state = state,
        onNome = viewModel::onNome,
        onRegistro = viewModel::onRegistro,
        onSalvar = viewModel::salvar,
        onVoltar = onVoltar,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PerfilProfissionalScreen(
    state: PerfilProfissionalUiState,
    onNome: (String) -> Unit,
    onRegistro: (String) -> Unit,
    onSalvar: () -> Unit,
    onVoltar: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.perfil_titulo)) },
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
                .fundoCorpoGirando()
                .padding(padding)
        ) {
            if (state.carregando) {
                CircularProgressIndicator(Modifier.align(Alignment.Center))
                return@Box
            }
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .imePadding()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    stringResource(R.string.perfil_explicacao),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = state.nome,
                    onValueChange = onNome,
                    label = { Text(stringResource(R.string.perfil_nome)) },
                    isError = CampoProfissional.NOME in state.camposComErro,
                    supportingText = obrigatorio(CampoProfissional.NOME in state.camposComErro),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Next,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = state.numeroRegistro,
                    onValueChange = onRegistro,
                    label = { Text(stringResource(R.string.perfil_registro)) },
                    isError = CampoProfissional.REGISTRO in state.camposComErro,
                    supportingText = obrigatorio(CampoProfissional.REGISTRO in state.camposComErro)
                        ?: { Text(stringResource(R.string.perfil_registro_apoio)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        imeAction = ImeAction.Done,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(
                    onClick = onSalvar,
                    enabled = !state.salvando,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.acao_salvar)) }
            }
        }
    }
}

@Composable
private fun obrigatorio(comErro: Boolean): (@Composable () -> Unit)? =
    if (comErro) ({ Text(stringResource(R.string.erro_obrigatorio)) }) else null

@Preview(showBackground = true)
@Composable
private fun PerfilPreview() {
    AvaliacaoPosturalTheme {
        PerfilProfissionalScreen(
            state = PerfilProfissionalUiState(carregando = false, nome = "Paula Reis"),
            onNome = {},
            onRegistro = {},
            onSalvar = {},
            onVoltar = {},
        )
    }
}
