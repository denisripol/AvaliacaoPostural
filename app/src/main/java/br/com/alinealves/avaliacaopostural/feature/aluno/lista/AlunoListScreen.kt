package br.com.alinealves.avaliacaopostural.feature.aluno.lista

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.alinealves.avaliacaopostural.R
import br.com.alinealves.avaliacaopostural.domain.model.Sexo
import br.com.alinealves.avaliacaopostural.ui.components.Cartao
import br.com.alinealves.avaliacaopostural.ui.components.FormaCartao
import br.com.alinealves.avaliacaopostural.ui.components.LinhaCartao
import br.com.alinealves.avaliacaopostural.ui.components.Seta
import br.com.alinealves.avaliacaopostural.ui.components.Textos
import br.com.alinealves.avaliacaopostural.ui.components.bordaCartao
import br.com.alinealves.avaliacaopostural.ui.components.fundoSimetrografo
import br.com.alinealves.avaliacaopostural.ui.theme.AvaliacaoPosturalTheme
import br.com.alinealves.avaliacaopostural.ui.theme.Paleta
import java.time.Instant

@Composable
fun AlunoListRoute(
    onVoltar: () -> Unit,
    onNovoAluno: () -> Unit,
    onAbrirAluno: (Long) -> Unit,
    viewModel: AlunoListViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val busca by viewModel.busca.collectAsStateWithLifecycle()
    AlunoListScreen(
        state = state,
        busca = busca,
        onBuscaAlterada = viewModel::onBuscaAlterada,
        onVoltar = onVoltar,
        onNovoAluno = onNovoAluno,
        onAbrirAluno = onAbrirAluno,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlunoListScreen(
    state: AlunoListUiState,
    busca: String,
    onBuscaAlterada: (String) -> Unit,
    onVoltar: () -> Unit,
    onNovoAluno: () -> Unit,
    onAbrirAluno: (Long) -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.alunos_titulo), fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(onClick = onVoltar) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.acao_voltar))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onNovoAluno,
                shape = FormaCartao,
                containerColor = Paleta.Destaque,
                contentColor = Paleta.Fundo,
            ) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.alunos_novo))
            }
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .fundoSimetrografo()
                .padding(padding)
        ) {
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
                        color = Paleta.TextoSecundario,
                        textAlign = TextAlign.Center,
                    )
                }
                state.alunos.isEmpty() -> Centralizado {
                    Text(stringResource(R.string.alunos_busca_vazia, state.busca.trim()))
                }
                else -> LazyColumn(
                    contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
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
    val forma = RoundedCornerShape(16.dp)
    Surface(
        shape = forma,
        color = Paleta.Cartao,
        border = bordaCartao(),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 8.dp),
    ) {
        TextField(
            value = busca,
            onValueChange = onBuscaAlterada,
            modifier = Modifier.fillMaxWidth(),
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
            shape = forma,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                unfocusedPlaceholderColor = Paleta.TextoSecundario,
                focusedPlaceholderColor = Paleta.TextoSecundario,
                unfocusedLeadingIconColor = Paleta.TextoSecundario,
                focusedLeadingIconColor = Paleta.Destaque,
            ),
        )
    }
}

@Composable
private fun AlunoCard(aluno: AlunoItemUi, onClick: () -> Unit) {
    val idade = pluralStringResource(R.plurals.alunos_idade, aluno.idade, aluno.idade)
    Cartao(onClick = onClick) {
        LinhaCartao {
            Avatar(aluno.nome)
            Column(Modifier.weight(1f)) {
                Text(aluno.nome, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    stringResource(
                        R.string.alunos_item_detalhe,
                        idade,
                        stringResource(Textos.sexoAbreviado(aluno.sexo)),
                        Textos.decimal(aluno.alturaCm),
                        Textos.decimal(aluno.pesoKg),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Paleta.TextoSecundario,
                )
                Text(
                    aluno.ultimaAvaliacao?.let { stringResource(R.string.alunos_ultima_avaliacao, Textos.data(it)) }
                        ?: stringResource(R.string.alunos_sem_avaliacoes),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (aluno.ultimaAvaliacao != null) Paleta.Texto else Paleta.TextoSecundario,
                )
            }
            Seta()
        }
    }
}

/** Círculo com a inicial do nome. */
@Composable
private fun Avatar(nome: String) {
    Surface(shape = CircleShape, color = Paleta.Grade.copy(alpha = 0.6f), modifier = Modifier.size(44.dp)) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                nome.trim().take(1).uppercase(Textos.LOCALE_BR),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = Paleta.Destaque,
            )
        }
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

@Preview(showBackground = true, backgroundColor = 0xFF0E3A47)
@Composable
private fun AlunoListPreview() {
    AvaliacaoPosturalTheme {
        AlunoListScreen(
            state = AlunoListUiState(
                carregando = false,
                temAlunos = true,
                alunos = listOf(
                    AlunoItemUi(1, "Ana Souza", 26, Sexo.FEMININO, 160.0, 55.5, Instant.parse("2026-12-10T12:00:00Z")),
                    AlunoItemUi(2, "João Pereira", 41, Sexo.MASCULINO, 178.0, 82.0),
                ),
            ),
            busca = "",
            onBuscaAlterada = {},
            onVoltar = {},
            onNovoAluno = {},
            onAbrirAluno = {},
        )
    }
}
