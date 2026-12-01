package br.com.alinealves.avaliacaopostural.feature.aluno.comparacao

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.alinealves.avaliacaopostural.R
import br.com.alinealves.avaliacaopostural.domain.model.Avaliacao
import br.com.alinealves.avaliacaopostural.domain.model.FotoAvaliacao
import br.com.alinealves.avaliacaopostural.domain.model.MedidaRegistrada
import br.com.alinealves.avaliacaopostural.domain.usecase.laudo.Comparacao
import br.com.alinealves.avaliacaopostural.domain.usecase.laudo.LinhaComparacao
import br.com.alinealves.avaliacaopostural.feature.avaliacao.achados.SeloClassificacao
import br.com.alinealves.avaliacaopostural.ui.components.FotoCifrada
import br.com.alinealves.avaliacaopostural.ui.components.Textos

@Composable
fun ComparacaoRoute(
    alunoId: Long,
    onVoltar: () -> Unit,
    viewModel: ComparacaoViewModel = hiltViewModel<ComparacaoViewModel, ComparacaoViewModel.Factory>(
        key = "comparacao-$alunoId",
        creationCallback = { it.create(alunoId) },
    ),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ComparacaoScreen(state, onVoltar, viewModel::escolherA, viewModel::escolherB)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ComparacaoScreen(
    state: ComparacaoUiState,
    onVoltar: () -> Unit,
    onEscolherA: (Long) -> Unit,
    onEscolherB: (Long) -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.comparacao_titulo)) },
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
            val c = state.comparacao
            when {
                state.carregando -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                state.insuficiente -> Text(
                    stringResource(R.string.comparacao_insuficiente),
                    Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                    textAlign = TextAlign.Center,
                )
                else -> LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
                    item {
                        Row(
                            Modifier.padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Seletor(stringResource(R.string.comparacao_avaliacao_1), state.aprovadas, state.idA, onEscolherA, Modifier.weight(1f))
                            Seletor(stringResource(R.string.comparacao_avaliacao_2), state.aprovadas, state.idB, onEscolherB, Modifier.weight(1f))
                        }
                        Text(
                            stringResource(R.string.comparacao_explicacao),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                    if (c == null) {
                        item { CircularProgressIndicator(Modifier.padding(24.dp)) }
                    } else {
                        conteudo(c)
                    }
                }
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.conteudo(c: Comparacao) {
    if (c.linhas.isEmpty()) item { Text(stringResource(R.string.comparacao_sem_medidas), Modifier.padding(16.dp)) }
    c.vistas.forEach { vista ->
        item(key = "vista-$vista") {
            HorizontalDivider(Modifier.padding(top = 12.dp))
            Text(
                stringResource(Textos.vista(vista)),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp),
            )
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FotoLado(c.a, c.fotosA[vista], Modifier.weight(1f))
                FotoLado(c.b, c.fotosB[vista], Modifier.weight(1f))
            }
        }
        items(c.linhas.filter { it.vista == vista }, key = { "linha-${it.vista}-${it.codigo}-${it.componente}" }) { LinhaTabela(it) }
    }
}

@Composable
private fun FotoLado(avaliacao: Avaliacao, foto: FotoAvaliacao?, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(Textos.dataHora(avaliacao.data), style = MaterialTheme.typography.labelMedium)
        if (foto != null) {
            FotoCifrada(
                caminho = foto.caminhoArquivo,
                contentDescription = null,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(foto.larguraPx.toFloat() / foto.alturaPx),
                ladoMaximo = 720,
                contentScale = ContentScale.Fit,
            )
        } else {
            Text(stringResource(R.string.achados_sem_foto), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun LinhaTabela(l: LinhaComparacao) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val nome = stringResource(Textos.medida(l.codigo))
        Text(
            Textos.componente(l.componente)?.let { stringResource(R.string.medida_com_componente, nome, stringResource(it)) } ?: nome,
            style = MaterialTheme.typography.bodyLarge,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Celula(l.a, Modifier.weight(1f))
            Celula(l.b, Modifier.weight(1f))
        }
        val dif = l.diferenca
        if (dif != null) {
            val sinal = if (dif > 0) "+" else ""
            Text(
                stringResource(R.string.comparacao_diferenca, sinal + Textos.valor(dif, l.unidade)) +
                    if (l.sentidoMudou) " · " + stringResource(R.string.comparacao_sentido_mudou) else "",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Celula(m: MedidaRegistrada?, modifier: Modifier) {
    Column(modifier) {
        val valor = m?.valor
        if (m == null || valor == null) {
            Text("—", style = MaterialTheme.typography.bodyMedium)
        } else {
            val direcao = m.direcao?.let { stringResource(Textos.direcao(m.codigo, it)) }
            Text(listOfNotNull(Textos.valor(valor, m.unidade), direcao).joinToString(" · "), style = MaterialTheme.typography.bodyMedium)
            m.classificacao?.let { SeloClassificacao(it) }
        }
    }
}

@Composable
private fun Seletor(rotulo: String, opcoes: List<Avaliacao>, selecionada: Long?, onEscolher: (Long) -> Unit, modifier: Modifier) {
    var aberto by remember { mutableStateOf(false) }
    Box(modifier) {
        OutlinedButton(onClick = { aberto = true }, modifier = Modifier.fillMaxWidth()) {
            Column {
                Text(rotulo, style = MaterialTheme.typography.labelSmall)
                Text(opcoes.firstOrNull { it.id == selecionada }?.let { Textos.dataHora(it.data) }.orEmpty())
            }
        }
        DropdownMenu(expanded = aberto, onDismissRequest = { aberto = false }) {
            opcoes.forEach { a ->
                DropdownMenuItem(
                    text = { Text(Textos.dataHora(a.data)) },
                    onClick = {
                        aberto = false
                        onEscolher(a.id)
                    },
                )
            }
        }
    }
}
