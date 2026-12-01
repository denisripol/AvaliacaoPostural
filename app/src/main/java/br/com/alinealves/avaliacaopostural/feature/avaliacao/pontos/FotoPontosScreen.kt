package br.com.alinealves.avaliacaopostural.feature.avaliacao.pontos

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.alinealves.avaliacaopostural.R
import br.com.alinealves.avaliacaopostural.domain.model.PontoAnatomico
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto
import br.com.alinealves.avaliacaopostural.domain.pose.ControleQualidade
import br.com.alinealves.avaliacaopostural.domain.usecase.analise.FotoComPontos
import br.com.alinealves.avaliacaopostural.ui.components.FotoCifrada
import br.com.alinealves.avaliacaopostural.ui.components.Textos
import kotlin.math.roundToInt

@Composable
fun FotoPontosRoute(
    avaliacaoId: Long,
    slot: Int,
    onVoltar: () -> Unit,
    viewModel: FotoPontosViewModel = hiltViewModel<FotoPontosViewModel, FotoPontosViewModel.Factory>(
        key = "pontos-$avaliacaoId-$slot",
        creationCallback = { it.create(avaliacaoId, slot) },
    ),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    FotoPontosScreen(
        state = state,
        onVoltar = onVoltar,
        onAlternarPontos = viewModel::alternarPontos,
        onAlternarEsqueleto = viewModel::alternarEsqueleto,
        onSelecionar = viewModel::selecionar,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FotoPontosScreen(
    state: FotoPontosUiState,
    onVoltar: () -> Unit,
    onAlternarPontos: () -> Unit,
    onAlternarEsqueleto: () -> Unit,
    onSelecionar: (TipoPonto) -> Unit,
) {
    val dados = state.dados
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(dados?.let { stringResource(R.string.fotos_slot_titulo, it.slot.id, it.slot.nome) }.orEmpty())
                },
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
                dados == null -> Text(stringResource(R.string.fotos_nao_encontrada), Modifier.align(Alignment.Center))
                else -> Column(Modifier.fillMaxSize()) {
                    FotoComSobreposicao(dados, state, Modifier.weight(0.6f))
                    Controles(state, onAlternarPontos, onAlternarEsqueleto)
                    HorizontalDivider()
                    ListaPontos(dados, state.selecionado, onSelecionar, Modifier.weight(0.4f))
                }
            }
        }
    }
}

@Composable
private fun FotoComSobreposicao(dados: FotoComPontos, state: FotoPontosUiState, modifier: Modifier) {
    val foto = dados.foto
    Box(
        modifier
            .fillMaxWidth()
            .background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        // Caixa com a MESMA proporção da imagem: foto e pontos compartilham o sistema de coordenadas.
        Box(Modifier.aspectRatio(foto.larguraPx.toFloat() / foto.alturaPx)) {
            FotoCifrada(
                caminho = foto.caminhoArquivo,
                contentDescription = dados.slot.nome,
                ladoMaximo = 2048,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize(),
            )
            SobreposicaoPontos(
                pontos = dados.pontos,
                mostrarPontos = state.mostrarPontos,
                mostrarEsqueleto = state.mostrarEsqueleto,
                selecionado = state.selecionado,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun Controles(state: FotoPontosUiState, onAlternarPontos: () -> Unit, onAlternarEsqueleto: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilterChip(selected = state.mostrarPontos, onClick = onAlternarPontos, label = { Text(stringResource(R.string.pontos_mostrar)) })
        FilterChip(
            selected = state.mostrarEsqueleto,
            onClick = onAlternarEsqueleto,
            label = { Text(stringResource(R.string.pontos_esqueleto)) },
        )
        Legenda(CoresPontos.normal, stringResource(R.string.pontos_legenda_ok))
        Legenda(CoresPontos.alerta, stringResource(R.string.pontos_legenda_baixa))
    }
}

@Composable
private fun Legenda(cor: Color, texto: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(10.dp)
                .background(cor, CircleShape)
        )
        Text(texto, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(start = 4.dp))
    }
}

@Composable
private fun ListaPontos(
    dados: FotoComPontos,
    selecionado: TipoPonto?,
    onSelecionar: (TipoPonto) -> Unit,
    modifier: Modifier,
) {
    LazyColumn(modifier.fillMaxWidth(), contentPadding = PaddingValues(bottom = 16.dp)) {
        if (dados.foto.motivosReprovacao.isNotEmpty()) {
            item {
                Card(
                    Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Text(stringResource(R.string.fotos_avisos), style = MaterialTheme.typography.titleSmall)
                        dados.foto.motivosReprovacao.forEach { Text("• " + stringResource(Textos.motivo(it))) }
                    }
                }
            }
        }
        item {
            Text(
                stringResource(R.string.pontos_aviso_ia),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
        item { Titulo(stringResource(R.string.pontos_ia_titulo)) }
        if (dados.pontos.isEmpty()) {
            item { Vazio(stringResource(R.string.pontos_nenhum)) }
        }
        items(dados.pontosIaDaVista, key = { "ia-${it.tipo}" }) { ponto ->
            ItemPontoIa(ponto, ponto.tipo == selecionado, onClick = { onSelecionar(ponto.tipo) })
        }
        if (dados.pontosManuaisPendentes.isNotEmpty()) {
            item { Titulo(stringResource(R.string.pontos_manuais_titulo)) }
            items(dados.pontosManuaisPendentes, key = { "manual-$it" }) { tipo ->
                ListItem(
                    supportingContent = { Text(stringResource(R.string.pontos_manual_pendente)) },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                ) { Text(stringResource(Textos.ponto(tipo))) }
            }
        }
    }
}

@Composable
private fun Titulo(texto: String) {
    Text(
        texto,
        style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
    )
}

@Composable
private fun Vazio(texto: String) {
    Text(texto, Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun ItemPontoIa(ponto: PontoAnatomico, selecionado: Boolean, onClick: () -> Unit) {
    val baixa = ControleQualidade.pontoBaixaConfianca(ponto)
    val percentual = ((ponto.confianca ?: 0.0) * 100).roundToInt()
    ListItem(
        modifier = Modifier.clickable(onClick = onClick),
        supportingContent = {
            Text(
                stringResource(
                    if (ponto.dentroDaImagem) R.string.pontos_confianca else R.string.pontos_confianca_fora,
                    percentual,
                )
            )
        },
        leadingContent = {
            Box(
                Modifier
                    .size(14.dp)
                    .background(if (baixa) CoresPontos.alerta else CoresPontos.normal, CircleShape)
            )
        },
        trailingContent = {
            if (baixa) Icon(Icons.Filled.Warning, stringResource(R.string.pontos_legenda_baixa), tint = CoresPontos.alerta)
        },
        colors = ListItemDefaults.colors(
            containerColor = if (selecionado) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
        ),
    ) { Text(stringResource(Textos.ponto(ponto.tipo))) }
}
