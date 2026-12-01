package br.com.alinealves.avaliacaopostural.feature.avaliacao.achados

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.alinealves.avaliacaopostural.R
import br.com.alinealves.avaliacaopostural.domain.rules.Achado
import br.com.alinealves.avaliacaopostural.domain.rules.AchadoPadrao
import br.com.alinealves.avaliacaopostural.domain.usecase.medidas.ResultadoAvaliacao
import br.com.alinealves.avaliacaopostural.ui.components.Textos

@Composable
fun AchadosRoute(
    avaliacaoId: Long,
    onVoltar: () -> Unit,
    onAbrirFoto: (slot: Int) -> Unit,
    viewModel: AchadosViewModel = hiltViewModel<AchadosViewModel, AchadosViewModel.Factory>(
        key = "achados-$avaliacaoId",
        creationCallback = { it.create(avaliacaoId) },
    ),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    AchadosScreen(state, onVoltar, onAbrirFoto)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AchadosScreen(state: AchadosUiState, onVoltar: () -> Unit, onAbrirFoto: (Int) -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.achados_titulo)) },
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
            val resultado = state.resultado
            when {
                state.carregando -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                state.erro -> Text(stringResource(R.string.achados_erro_regras), Modifier.align(Alignment.Center).padding(24.dp))
                resultado == null -> Text(stringResource(R.string.fotos_nao_encontrada), Modifier.align(Alignment.Center))
                else -> Conteudo(resultado, onAbrirFoto)
            }
        }
    }
}

@Composable
private fun Conteudo(r: ResultadoAvaliacao, onAbrirFoto: (Int) -> Unit) {
    val res = r.resultado
    LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            val provisorio = res.medidas.any { it.regra?.revisar == true } || res.medidas.none { it.regra != null }
            Cartao(
                texto = stringResource(
                    if (provisorio) R.string.achados_aviso_provisorio else R.string.achados_aviso_definitivo,
                    res.versaoRegras,
                ),
                cor = MaterialTheme.colorScheme.secondaryContainer,
            )
        }
        if (res.bloqueados > 0) {
            item {
                Cartao(
                    texto = pluralStringResource(R.plurals.achados_bloqueados, res.bloqueados, res.bloqueados),
                    cor = MaterialTheme.colorScheme.errorContainer,
                )
            }
        }

        if (res.padroes.isNotEmpty()) {
            item { Titulo(stringResource(R.string.achados_padroes)) }
            items(res.padroes, key = { "padrao-${it.padrao.id}" }) { LinhaPadrao(it) }
        }

        item { Titulo(pluralStringResource(R.plurals.achados_titulo_lista, res.achados.size, res.achados.size)) }
        if (res.achados.isEmpty()) item { Nota(stringResource(R.string.achados_nenhum)) }
        items(res.achados, key = { "achado-${it.chave}" }) { a ->
            LinhaAchado(a, nomeFoto = stringResource(R.string.achados_foto, a.slot, stringResource(Textos.vista(a.vista)))) {
                onAbrirFoto(a.slot)
            }
        }

        item {
            HorizontalDivider(Modifier.padding(top = 8.dp))
            Titulo(stringResource(R.string.achados_medidas_por_foto))
        }
        r.slotsComMedidas.forEach { slot ->
            item(key = "slot-${slot.id}") {
                Text(
                    stringResource(R.string.achados_foto, slot.id, stringResource(Textos.vista(slot.vista))),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = slot.id in r.slotsComFoto) { onAbrirFoto(slot.id) }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                )
            }
            if (slot.id !in r.slotsComFoto) {
                item(key = "sem-foto-${slot.id}") { Nota(stringResource(R.string.achados_sem_foto)) }
            } else {
                val medidas = res.medidas.filter { it.slot == slot.id }
                items(medidas, key = { "medida-${slot.id}-${it.medida.codigo}-${it.medida.componente}" }) { m ->
                    LinhaMedida(m, Modifier.clickable { onAbrirFoto(slot.id) })
                }
            }
        }
    }
}

@Composable
private fun LinhaAchado(a: Achado, nomeFoto: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(a.texto, style = MaterialTheme.typography.bodyLarge)
            val detalhes = buildList {
                add(nomeFoto)
                add(nomeMedida(a.medida))
                if (a.regra.revisar) add(stringResource(R.string.achados_provisorio))
            }.joinToString(" · ")
            Text(detalhes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (a.bloqueado) Bloqueio(stringResource(R.string.achados_bloqueado, pontosAConfirmar(a.medida)))
        }
        SeloClassificacao(a.classificacao)
    }
}

@Composable
private fun LinhaPadrao(p: AchadoPadrao) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(p.texto, style = MaterialTheme.typography.bodyLarge)
        Text(
            p.base.map { it.regra.id }.distinct().joinToString(" + "),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (p.bloqueado) Bloqueio(stringResource(R.string.achados_padrao_bloqueado))
    }
}

@Composable
private fun Bloqueio(texto: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.Lock, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.error)
        Text(texto, Modifier.padding(start = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    }
}

@Composable
private fun Cartao(texto: String, cor: Color) {
    Card(
        Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 12.dp),
        colors = CardDefaults.cardColors(containerColor = cor),
    ) {
        Text(texto, Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun Titulo(texto: String) {
    Text(
        texto,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
    )
}

@Composable
private fun Nota(texto: String) {
    Text(
        texto,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    )
}
