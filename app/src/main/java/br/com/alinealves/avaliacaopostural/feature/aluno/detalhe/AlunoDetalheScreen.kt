package br.com.alinealves.avaliacaopostural.feature.aluno.detalhe

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.alinealves.avaliacaopostural.R
import br.com.alinealves.avaliacaopostural.domain.model.Aluno
import br.com.alinealves.avaliacaopostural.domain.model.Protocolo
import br.com.alinealves.avaliacaopostural.domain.model.ResumoAvaliacao
import br.com.alinealves.avaliacaopostural.domain.model.StatusAvaliacao
import br.com.alinealves.avaliacaopostural.ui.components.BotaoPrincipalGrande
import br.com.alinealves.avaliacaopostural.ui.components.Cartao
import br.com.alinealves.avaliacaopostural.ui.components.LinhaCartao
import br.com.alinealves.avaliacaopostural.ui.components.SeloStatus
import br.com.alinealves.avaliacaopostural.ui.components.Textos
import br.com.alinealves.avaliacaopostural.ui.components.fundoSimetrografo
import br.com.alinealves.avaliacaopostural.ui.theme.Paleta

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

/** Avaliações do aluno: resumo com "Nova avaliação", histórico (mais recente primeiro) e comparação. */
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
                title = {
                    Text(
                        state.aluno?.nome.orEmpty(),
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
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
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
    ) { padding ->
        Box(
            Modifier
                .fillMaxSize()
                .fundoSimetrografo()
                .padding(padding)
        ) {
            val aluno = state.aluno
            when {
                state.carregando -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                aluno == null -> Text(stringResource(R.string.aluno_nao_encontrado), Modifier.align(Alignment.Center))
                else -> LazyColumn(
                    contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item { ResumoAluno(aluno, state.idade, onNovaAvaliacao) }
                    item {
                        Text(
                            stringResource(R.string.aluno_detalhe_historico).uppercase(Textos.LOCALE_BR),
                            style = MaterialTheme.typography.labelLarge,
                            letterSpacing = 1.5.sp,
                            color = Paleta.TextoSecundario,
                            modifier = Modifier.padding(top = 12.dp, start = 4.dp),
                        )
                    }
                    if (state.avaliacoes.isEmpty()) {
                        item {
                            Text(
                                stringResource(R.string.aluno_detalhe_sem_avaliacoes),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Paleta.TextoSecundario,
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
                    // Comparação só entre avaliações aprovadas (medidas registradas na aprovação).
                    if (state.avaliacoes.count { it.avaliacao.status == StatusAvaliacao.APROVADA } >= 2) {
                        item { BotaoComparar(onComparar) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ResumoAluno(aluno: Aluno, idade: Int, onNovaAvaliacao: () -> Unit) {
    Cartao {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(aluno.nome, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Text(
                stringResource(
                    R.string.aluno_detalhe_dados,
                    pluralStringResource(R.plurals.alunos_idade, idade, idade),
                    stringResource(Textos.sexo(aluno.sexo)),
                    Textos.decimal(aluno.alturaCm),
                    Textos.decimal(aluno.pesoKg),
                    stringResource(Textos.lateralidade(aluno.lateralidade)),
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = Paleta.TextoSecundario,
            )
            if (aluno.observacoes.isNotBlank()) {
                Text(aluno.observacoes, style = MaterialTheme.typography.bodyMedium)
            }
            BotaoPrincipalGrande(
                titulo = stringResource(R.string.aluno_detalhe_nova_avaliacao),
                onClick = onNovaAvaliacao,
                modifier = Modifier.padding(top = 12.dp),
            )
        }
    }
}

@Composable
private fun AvaliacaoCard(resumo: ResumoAvaliacao, onClick: () -> Unit) {
    val av = resumo.avaliacao
    val detalhe = if (av.status == StatusAvaliacao.APROVADA) {
        pluralStringResource(R.plurals.avaliacao_item_fotos_total, resumo.totalFotos, resumo.totalFotos) + " · " +
            pluralStringResource(R.plurals.avaliacao_item_achados, resumo.totalAchados, resumo.totalAchados)
    } else {
        stringResource(R.string.avaliacao_item_fotos, resumo.totalFotos, Protocolo.TOTAL_SLOTS)
    }
    Cartao(onClick = onClick) {
        LinhaCartao {
            Column(Modifier.weight(1f)) {
                Text(
                    Textos.data(av.data),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(detalhe, style = MaterialTheme.typography.bodyMedium, color = Paleta.TextoSecundario)
            }
            SeloStatus(av.status)
        }
    }
}

@Composable
private fun BotaoComparar(onClick: () -> Unit) {
    Cartao(modifier = Modifier.heightIn(min = 56.dp), onClick = onClick) {
        Box(Modifier.padding(16.dp), contentAlignment = Alignment.Center) {
            Text(
                stringResource(R.string.comparacao_abrir),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
            )
        }
    }
}
