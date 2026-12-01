package br.com.alinealves.avaliacaopostural.feature.avaliacao.fotos

import android.content.res.Resources
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickMultipleVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.alinealves.avaliacaopostural.R
import br.com.alinealves.avaliacaopostural.domain.model.Protocolo
import br.com.alinealves.avaliacaopostural.domain.usecase.avaliacao.AvaliacaoComFotos
import br.com.alinealves.avaliacaopostural.domain.usecase.avaliacao.SlotComFoto
import br.com.alinealves.avaliacaopostural.ui.components.FotoCifrada
import br.com.alinealves.avaliacaopostural.ui.components.Textos

@Composable
fun FotosAvaliacaoRoute(
    avaliacaoId: Long,
    onVoltar: () -> Unit,
    onVerPontos: (slot: Int) -> Unit,
    onVerAchados: () -> Unit,
    onVerConclusao: () -> Unit,
    onVerLaudo: () -> Unit,
    viewModel: FotosAvaliacaoViewModel = hiltViewModel<FotosAvaliacaoViewModel, FotosAvaliacaoViewModel.Factory>(
        creationCallback = { it.create(avaliacaoId) },
    ),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    // Slot que pediu a galeria (sobrevive à rotação e à morte do processo enquanto o picker está aberto).
    var slotAlvo by rememberSaveable { mutableStateOf<Int?>(null) }
    val pickerUma = rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
        val slot = slotAlvo
        if (uri != null && slot != null) viewModel.onFotoEscolhida(slot, uri.toString())
        slotAlvo = null
    }
    val pickerVarias = rememberLauncherForActivityResult(PickMultipleVisualMedia(Protocolo.TOTAL_SLOTS)) { uris ->
        viewModel.onVariasFotosEscolhidas(uris.map { it.toString() })
    }
    val apenasImagens = PickVisualMediaRequest(PickVisualMedia.ImageOnly)

    LaunchedEffect(state.excluida) {
        if (state.excluida) onVoltar()
    }

    FotosAvaliacaoScreen(
        state = state,
        onVoltar = onVoltar,
        onEscolherFoto = { slot ->
            slotAlvo = slot
            pickerUma.launch(apenasImagens)
        },
        onEscolherVarias = { pickerVarias.launch(apenasImagens) },
        onRemover = viewModel::remover,
        onReanalisar = viewModel::reanalisar,
        onVerPontos = onVerPontos,
        onVerAchados = onVerAchados,
        onVerConclusao = onVerConclusao,
        onVerLaudo = onVerLaudo,
        onMensagemExibida = viewModel::mensagemExibida,
        onPedirExclusao = viewModel::pedirExclusao,
        onConfirmarExclusao = viewModel::confirmarExclusao,
        onCancelarExclusao = viewModel::cancelarExclusao,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FotosAvaliacaoScreen(
    state: FotosAvaliacaoUiState,
    onVoltar: () -> Unit,
    onEscolherFoto: (Int) -> Unit,
    onEscolherVarias: () -> Unit,
    onRemover: (Int) -> Unit,
    onReanalisar: (Int) -> Unit,
    onVerPontos: (Int) -> Unit,
    onVerAchados: () -> Unit,
    onVerConclusao: () -> Unit,
    onVerLaudo: () -> Unit,
    onMensagemExibida: () -> Unit,
    onPedirExclusao: () -> Unit,
    onConfirmarExclusao: () -> Unit,
    onCancelarExclusao: () -> Unit,
) {
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    LaunchedEffect(state.mensagem) {
        val m = state.mensagem ?: return@LaunchedEffect
        snackbar.showSnackbar(textoMensagem(resources, m))
        onMensagemExibida()
    }

    var slotAberto by rememberSaveable { mutableStateOf<Int?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(stringResource(R.string.fotos_titulo))
                        state.dados?.avaliacao?.let { a ->
                            Text(
                                stringResource(
                                    R.string.fotos_subtitulo,
                                    Textos.dataHora(a.data),
                                    stringResource(Textos.status(a.status)),
                                ),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onVoltar) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.acao_voltar))
                    }
                },
                actions = {
                    if (state.editavel) {
                        IconButton(onClick = onPedirExclusao) {
                            Icon(Icons.Filled.Delete, stringResource(R.string.fotos_excluir))
                        }
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            val dados = state.dados
            when {
                state.carregando -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                dados == null -> Text(stringResource(R.string.fotos_nao_encontrada), Modifier.align(Alignment.Center))
                else -> GradeSlots(
                    dados = dados,
                    importando = state.importando,
                    analisando = state.analisando,
                    editavel = state.editavel,
                    onEscolherVarias = onEscolherVarias,
                    onAbrirSlot = { slotAberto = it },
                    onVerAchados = onVerAchados,
                    onVerConclusao = onVerConclusao,
                    onVerLaudo = onVerLaudo,
                )
            }
        }
    }

    val aberto = state.dados?.slots?.firstOrNull { it.slot.id == slotAberto }
    if (aberto != null) {
        val id = aberto.slot.id
        DetalheSlotSheet(
            item = aberto,
            editavel = state.editavel,
            ocupado = state.ocupado(id),
            analisando = id in state.analisando,
            onEscolher = {
                slotAberto = null
                onEscolherFoto(id)
            },
            onRemover = {
                slotAberto = null
                onRemover(id)
            },
            onReanalisar = { onReanalisar(id) },
            onVerPontos = {
                slotAberto = null
                onVerPontos(id)
            },
            onFechar = { slotAberto = null },
        )
    }

    if (state.confirmandoExclusao) {
        AlertDialog(
            onDismissRequest = onCancelarExclusao,
            title = { Text(stringResource(R.string.fotos_excluir_titulo)) },
            text = { Text(stringResource(R.string.fotos_excluir_texto)) },
            confirmButton = {
                TextButton(onClick = onConfirmarExclusao) {
                    Text(stringResource(R.string.acao_excluir), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = onCancelarExclusao) { Text(stringResource(R.string.acao_cancelar)) } },
        )
    }
}

@Composable
private fun GradeSlots(
    dados: AvaliacaoComFotos,
    importando: Set<Int>,
    analisando: Set<Int>,
    editavel: Boolean,
    onEscolherVarias: () -> Unit,
    onAbrirSlot: (Int) -> Unit,
    onVerAchados: () -> Unit,
    onVerConclusao: () -> Unit,
    onVerLaudo: () -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 150.dp),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Cabecalho(dados, importando.isNotEmpty(), editavel, onEscolherVarias, onVerAchados, onVerConclusao, onVerLaudo)
        }
        items(dados.slots, key = { it.slot.id }) { item ->
            SlotCard(
                item,
                importando = item.slot.id in importando,
                analisando = item.slot.id in analisando,
                onClick = { onAbrirSlot(item.slot.id) },
            )
        }
    }
}

@Composable
private fun Cabecalho(
    dados: AvaliacaoComFotos,
    importando: Boolean,
    editavel: Boolean,
    onEscolherVarias: () -> Unit,
    onVerAchados: () -> Unit,
    onVerConclusao: () -> Unit,
    onVerLaudo: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(R.string.fotos_progresso, dados.totalFotos, dados.slots.size),
            style = MaterialTheme.typography.titleMedium,
        )
        LinearProgressIndicator(
            progress = { dados.totalFotos.toFloat() / dados.slots.size },
            modifier = Modifier.fillMaxWidth(),
        )
        if (dados.totalFotos > 0) {
            OutlinedButton(onClick = onVerAchados, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.achados_abrir))
            }
            Button(onClick = onVerConclusao, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.conclusao_abrir))
            }
            // Seção 12: laudo só para avaliação aprovada.
            if (!editavel) {
                Button(onClick = onVerLaudo, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.laudo_abrir_tela))
                }
            }
        }
        when {
            !editavel -> Aviso(stringResource(R.string.fotos_bloqueada))
            dados.completa -> Aviso(stringResource(R.string.fotos_completas))
            else -> {
                OutlinedButton(onClick = onEscolherVarias, enabled = !importando) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.size(8.dp))
                    Text(stringResource(R.string.fotos_escolher_varias))
                }
                Text(
                    stringResource(R.string.fotos_escolher_varias_dica),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun Aviso(texto: String) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Info, contentDescription = null)
            Text(texto, Modifier.padding(start = 8.dp), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun SlotCard(item: SlotComFoto, importando: Boolean, analisando: Boolean, onClick: () -> Unit) {
    val foto = item.foto
    Card(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(3f / 4f)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            if (foto != null) {
                FotoCifrada(
                    caminho = foto.caminhoArquivo,
                    contentDescription = item.slot.nome,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(40.dp))
                    Text(stringResource(R.string.fotos_slot_vazio), style = MaterialTheme.typography.bodySmall)
                }
            }
            if (importando || analisando) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.4f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator()
                        if (analisando) {
                            Text(
                                stringResource(R.string.fotos_analisando),
                                color = Color.White,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(top = 8.dp),
                            )
                        }
                    }
                }
            }
            if (foto != null && !importando && !analisando) {
                val selo = when {
                    !foto.analisada -> Selo.PENDENTE
                    foto.qualidadeOk == true -> Selo.OK
                    else -> Selo.VERIFICAR
                }
                SeloQualidade(selo, Modifier.align(Alignment.TopEnd).padding(6.dp))
            }
        }
        Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(
                stringResource(R.string.fotos_slot_titulo, item.slot.id, item.slot.nome),
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                stringResource(Textos.vista(item.slot.vista)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private enum class Selo { OK, VERIFICAR, PENDENTE }

@Composable
private fun SeloQualidade(selo: Selo, modifier: Modifier = Modifier) {
    val esquema = MaterialTheme.colorScheme
    val (fundo, cor) = when (selo) {
        Selo.OK -> esquema.primaryContainer to esquema.onPrimaryContainer
        Selo.VERIFICAR -> esquema.errorContainer to esquema.onErrorContainer
        Selo.PENDENTE -> esquema.surfaceContainerHighest to esquema.onSurfaceVariant
    }
    Row(
        modifier
            .background(fundo, MaterialTheme.shapes.small)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            when (selo) {
                Selo.OK -> Icons.Filled.CheckCircle
                Selo.VERIFICAR -> Icons.Filled.Warning
                Selo.PENDENTE -> Icons.Filled.Info
            },
            contentDescription = null,
            tint = cor,
            modifier = Modifier.size(16.dp),
        )
        Text(
            stringResource(
                when (selo) {
                    Selo.OK -> R.string.fotos_slot_ok
                    Selo.VERIFICAR -> R.string.fotos_slot_verificar
                    Selo.PENDENTE -> R.string.fotos_slot_pendente
                }
            ),
            color = cor,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(start = 4.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DetalheSlotSheet(
    item: SlotComFoto,
    editavel: Boolean,
    ocupado: Boolean,
    analisando: Boolean,
    onEscolher: () -> Unit,
    onRemover: () -> Unit,
    onReanalisar: () -> Unit,
    onVerPontos: () -> Unit,
    onFechar: () -> Unit,
) {
    val foto = item.foto
    ModalBottomSheet(onDismissRequest = onFechar) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(R.string.fotos_slot_titulo, item.slot.id, item.slot.nome),
                style = MaterialTheme.typography.titleLarge,
            )
            if (foto != null) {
                FotoCifrada(
                    caminho = foto.caminhoArquivo,
                    contentDescription = item.slot.nome,
                    ladoMaximo = 1024,
                    contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp),
                )
                if (foto.motivosReprovacao.isNotEmpty()) {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(stringResource(R.string.fotos_avisos), style = MaterialTheme.typography.titleSmall)
                            foto.motivosReprovacao.forEach { Text("• " + stringResource(Textos.motivo(it))) }
                            if (editavel) Text(stringResource(R.string.fotos_seguir_mesmo_assim))
                        }
                    }
                }
            }
            if (foto != null) {
                when {
                    analisando -> Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text(stringResource(R.string.fotos_analisando), Modifier.padding(start = 12.dp))
                    }
                    foto.analisada -> Button(onClick = onVerPontos, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.fotos_ver_pontos))
                    }
                    editavel -> OutlinedButton(onClick = onReanalisar, enabled = !ocupado, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.fotos_reanalisar))
                    }
                }
            }

            Text(stringResource(R.string.fotos_instrucoes), style = MaterialTheme.typography.titleSmall)
            Text(item.slot.instrucoesDeFoto, style = MaterialTheme.typography.bodyMedium)

            if (editavel) {
                val escolher = stringResource(if (foto == null) R.string.fotos_escolher else R.string.fotos_trocar)
                if (foto == null) {
                    Button(onClick = onEscolher, enabled = !ocupado, modifier = Modifier.fillMaxWidth()) { Text(escolher) }
                } else {
                    OutlinedButton(onClick = onEscolher, enabled = !ocupado, modifier = Modifier.fillMaxWidth()) {
                        Text(escolher)
                    }
                    OutlinedButton(onClick = onRemover, enabled = !ocupado, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.fotos_remover))
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

private fun textoMensagem(res: Resources, m: MensagemFotos): String = when (m) {
    is MensagemFotos.FalhaImportacao -> res.getString(R.string.fotos_falha, m.slot, res.getString(Textos.falha(m.motivo)))
    MensagemFotos.AvaliacaoBloqueada -> res.getString(R.string.fotos_bloqueada)
    is MensagemFotos.FotosExcedentes -> res.getQuantityString(R.plurals.fotos_excedentes, m.ignoradas, m.ignoradas)
    is MensagemFotos.FalhaAnalise -> res.getString(R.string.fotos_falha_analise, m.slot)
}
