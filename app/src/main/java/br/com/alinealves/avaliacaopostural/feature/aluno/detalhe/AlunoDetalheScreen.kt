package br.com.alinealves.avaliacaopostural.feature.aluno.detalhe

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.alinealves.avaliacaopostural.R
import br.com.alinealves.avaliacaopostural.ui.components.fundoCorpoGirando
import br.com.alinealves.avaliacaopostural.domain.model.Aluno
import br.com.alinealves.avaliacaopostural.domain.model.Protocolo
import br.com.alinealves.avaliacaopostural.domain.model.ResumoAvaliacao
import br.com.alinealves.avaliacaopostural.domain.model.StatusAvaliacao
import br.com.alinealves.avaliacaopostural.ui.components.Textos

@Composable
fun AlunoDetalheRoute(
    alunoId: Long,
    onVoltar: () -> Unit,
    onEditar: () -> Unit,
    onNovaAvaliacao: () -> Unit,
    onAbrirAvaliacao: (Long) -> Unit,
    onComparar: () -> Unit,
    viewModel: AlunoDetalheViewModel = hiltViewModel<AlunoDetalheViewModel, AlunoDetalheViewModel.Factory>(
        creationCallback = { it.create(alunoId) },
    ),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    AlunoDetalheScreen(state, onVoltar, onEditar, onNovaAvaliacao, onAbrirAvaliacao, onComparar)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlunoDetalheScreen(
    state: AlunoDetalheUiState,
    onVoltar: () -> Unit,
    onEditar: () -> Unit,
    onNovaAvaliacao: () -> Unit,
    onAbrirAvaliacao: (Long) -> Unit,
    onComparar: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.aluno?.nome.orEmpty()) },
                navigationIcon = {
                    IconButton(onClick = onVoltar) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.acao_voltar))
                    }
                },
                actions = {
                    if (state.aluno != null) {
                        IconButton(onClick = onEditar) {
                            Icon(Icons.Filled.Edit, stringResource(R.string.aluno_detalhe_editar))
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            if (state.aluno != null) {
                ExtendedFloatingActionButton(
                    onClick = onNovaAvaliacao,
                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    text = { Text(stringResource(R.string.aluno_detalhe_nova_avaliacao)) },
                )
            }
        },
    ) { padding ->
        Box(
            Modifier
                .fillMaxSize()
                .fundoCorpoGirando()
                .padding(padding)
        ) {
            val aluno = state.aluno
            when {
                state.carregando -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                aluno == null -> Text(stringResource(R.string.aluno_nao_encontrado), Modifier.align(Alignment.Center))
                else -> LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item { DadosAluno(aluno, state.idade) }
                    item {
                        Text(
                            stringResource(R.string.aluno_detalhe_avaliacoes),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(top = 16.dp, bottom = 4.dp),
                        )
                    }
                    // Histórico: comparação só entre avaliações aprovadas (medidas registradas na aprovação).
                    if (state.avaliacoes.count { it.avaliacao.status == StatusAvaliacao.APROVADA } >= 2) {
                        item {
                            OutlinedButton(onClick = onComparar, modifier = Modifier.fillMaxWidth()) {
                                Text(stringResource(R.string.comparacao_abrir))
                            }
                        }
                    }
                    if (state.avaliacoes.isEmpty()) {
                        item {
                            Text(
                                stringResource(R.string.aluno_detalhe_sem_avaliacoes),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                            )
                        }
                    }
                    items(state.avaliacoes, key = { it.avaliacao.id }) { resumo ->
                        AvaliacaoCard(resumo, onClick = { onAbrirAvaliacao(resumo.avaliacao.id) })
                    }
                }
            }
        }
    }
}

@Composable
private fun DadosAluno(aluno: Aluno, idade: Int) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                stringResource(
                    R.string.aluno_detalhe_dados,
                    pluralStringResource(R.plurals.alunos_idade, idade, idade),
                    stringResource(Textos.sexo(aluno.sexo)),
                    Textos.decimal(aluno.alturaCm),
                    Textos.decimal(aluno.pesoKg),
                    stringResource(Textos.lateralidade(aluno.lateralidade)),
                ),
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                stringResource(R.string.aluno_detalhe_nascimento, Textos.data(aluno.dataNascimento)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (aluno.observacoes.isNotBlank()) {
                Text(aluno.observacoes, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun AvaliacaoCard(resumo: ResumoAvaliacao, onClick: () -> Unit) {
    Card(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        ListItem(
            supportingContent = {
                Text(stringResource(R.string.avaliacao_item_fotos, resumo.totalFotos, Protocolo.TOTAL_SLOTS))
            },
            leadingContent = { Icon(Icons.Filled.DateRange, contentDescription = null) },
            trailingContent = {
                AssistChip(onClick = onClick, label = { Text(stringResource(Textos.status(resumo.avaliacao.status))) })
            },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        ) { Text(Textos.dataHora(resumo.avaliacao.data), style = MaterialTheme.typography.titleMedium) }
    }
}
