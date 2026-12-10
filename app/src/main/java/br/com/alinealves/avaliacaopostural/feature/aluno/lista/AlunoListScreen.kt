package br.com.alinealves.avaliacaopostural.feature.aluno.lista

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.alinealves.avaliacaopostural.R
import br.com.alinealves.avaliacaopostural.ui.components.fundoCorpoGirando
import br.com.alinealves.avaliacaopostural.domain.model.Sexo
import br.com.alinealves.avaliacaopostural.ui.components.Textos
import br.com.alinealves.avaliacaopostural.ui.theme.AvaliacaoPosturalTheme

@Composable
fun AlunoListRoute(
    onNovoAluno: () -> Unit,
    onAbrirAluno: (Long) -> Unit,
    onAbrirPerfil: () -> Unit,
    viewModel: AlunoListViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val busca by viewModel.busca.collectAsStateWithLifecycle()
    AlunoListScreen(
        state = state,
        busca = busca,
        onBuscaAlterada = viewModel::onBuscaAlterada,
        onNovoAluno = onNovoAluno,
        onAbrirAluno = onAbrirAluno,
        onAbrirPerfil = onAbrirPerfil,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlunoListScreen(
    state: AlunoListUiState,
    busca: String,
    onBuscaAlterada: (String) -> Unit,
    onNovoAluno: () -> Unit,
    onAbrirAluno: (Long) -> Unit,
    onAbrirPerfil: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.alunos_titulo)) },
                actions = {
                    IconButton(onClick = onAbrirPerfil) {
                        Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.alunos_perfil))
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onNovoAluno,
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.alunos_novo)) },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .fundoCorpoGirando()
                .padding(padding)
        ) {
            if (!state.carregando && !state.perfilConfigurado) {
                PerfilPendenteCard(onClick = onAbrirPerfil)
            }
            if (state.temAlunos) {
                CampoBusca(busca, onBuscaAlterada)
            }
            when {
                state.carregando -> Centralizado { CircularProgressIndicator() }
                !state.temAlunos -> Centralizado {
                    Text(
                        stringResource(R.string.alunos_vazio_titulo),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        stringResource(R.string.alunos_vazio_texto),
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                    )
                }
                state.alunos.isEmpty() -> Centralizado {
                    Text(stringResource(R.string.alunos_busca_vazia, state.busca.trim()))
                }
                else -> LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(state.alunos, key = { it.id }) { aluno ->
                        AlunoCard(aluno, onClick = { onAbrirAluno(aluno.id) })
                    }
                }
            }
        }
    }
}

@Composable
private fun CampoBusca(busca: String, onBuscaAlterada: (String) -> Unit) {
    OutlinedTextField(
        value = busca,
        onValueChange = onBuscaAlterada,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        placeholder = { Text(stringResource(R.string.alunos_buscar)) },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        trailingIcon = {
            if (busca.isNotEmpty()) {
                IconButton(onClick = { onBuscaAlterada("") }) {
                    Icon(Icons.Filled.Clear, contentDescription = stringResource(R.string.acao_limpar))
                }
            }
        },
        singleLine = true,
    )
}

@Composable
private fun PerfilPendenteCard(onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
    ) {
        ListItem(
            supportingContent = { Text(stringResource(R.string.alunos_perfil_pendente_texto)) },
            leadingContent = { Icon(Icons.Filled.Settings, contentDescription = null) },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        ) { Text(stringResource(R.string.alunos_perfil_pendente_titulo)) }
    }
}

@Composable
private fun AlunoCard(aluno: AlunoItemUi, onClick: () -> Unit) {
    val idade = pluralStringResource(R.plurals.alunos_idade, aluno.idade, aluno.idade)
    Card(modifier = Modifier
        .fillMaxWidth()
        .clickable(onClick = onClick)) {
        ListItem(
            supportingContent = {
                Text(
                    stringResource(
                        R.string.alunos_item_detalhe,
                        idade,
                        stringResource(Textos.sexo(aluno.sexo)),
                        Textos.decimal(aluno.alturaCm),
                        Textos.decimal(aluno.pesoKg),
                    )
                )
            },
            leadingContent = { Icon(Icons.Filled.Person, contentDescription = null) },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        ) { Text(aluno.nome, style = MaterialTheme.typography.titleMedium) }
    }
}

@Composable
private fun Centralizado(conteudo: @Composable () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) { conteudo() }
    }
}

@Preview(showBackground = true)
@Composable
private fun AlunoListPreview() {
    AvaliacaoPosturalTheme {
        AlunoListScreen(
            state = AlunoListUiState(
                carregando = false,
                temAlunos = true,
                perfilConfigurado = false,
                alunos = listOf(
                    AlunoItemUi(1, "Ana Souza", 26, Sexo.FEMININO, 160.0, 55.5),
                    AlunoItemUi(2, "João Pereira", 41, Sexo.MASCULINO, 178.0, 82.0),
                ),
            ),
            busca = "",
            onBuscaAlterada = {},
            onNovoAluno = {},
            onAbrirAluno = {},
            onAbrirPerfil = {},
        )
    }
}
