package br.com.alinealves.avaliacaopostural.feature.avaliacao.recorte

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.rememberSliderState
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.alinealves.avaliacaopostural.R
import br.com.alinealves.avaliacaopostural.domain.geometry.Ponto
import br.com.alinealves.avaliacaopostural.domain.model.CamadaRecorte
import br.com.alinealves.avaliacaopostural.domain.model.Segmento
import br.com.alinealves.avaliacaopostural.feature.avaliacao.pontos.Ferramenta
import br.com.alinealves.avaliacaopostural.feature.avaliacao.pontos.SimetrografoCanvas
import br.com.alinealves.avaliacaopostural.ui.components.FotoCifrada
import br.com.alinealves.avaliacaopostural.ui.components.Textos
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.roundToInt

@Composable
fun RecorteRoute(
    avaliacaoId: Long,
    slot: Int,
    onVoltar: () -> Unit,
    viewModel: RecorteViewModel = hiltViewModel<RecorteViewModel, RecorteViewModel.Factory>(
        key = "recorte-$avaliacaoId-$slot",
        creationCallback = { it.create(avaliacaoId, slot) },
    ),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    RecorteScreen(state, viewModel, onVoltar)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecorteScreen(state: RecorteUiState, vm: RecorteViewModel, onVoltar: () -> Unit) {
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    LaunchedEffect(state.mensagem) {
        val m = state.mensagem ?: return@LaunchedEffect
        snackbar.showSnackbar(
            resources.getString(
                when (m) {
                    MensagemRecorte.FALHA_SEGMENTACAO -> R.string.recorte_falha_segmentacao
                    MensagemRecorte.RECORTE_VAZIO -> R.string.recorte_vazio
                    MensagemRecorte.NAO_SALVO -> R.string.recorte_nao_salvo
                    MensagemRecorte.CAPTURA_SALVA -> R.string.recorte_captura_salva
                }
            )
        )
        vm.mensagemExibida()
    }

    val camadaGrafica = rememberGraphicsLayer()
    val escopo = rememberCoroutineScope()
    var pedindoLegenda by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.recorte_titulo)) },
                navigationIcon = {
                    IconButton(onClick = onVoltar) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.acao_voltar)) }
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
            val analise = state.analise
            when {
                state.carregando -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                analise == null -> Text(stringResource(R.string.fotos_nao_encontrada), Modifier.align(Alignment.Center))
                else -> Column(Modifier.fillMaxSize()) {
                    AreaRecorte(
                        state = state,
                        vm = vm,
                        modifier = Modifier
                            .weight(0.6f)
                            .drawWithContent {
                                // Grava o que está na tela para a captura.
                                camadaGrafica.record { this@drawWithContent.drawContent() }
                                drawLayer(camadaGrafica)
                            },
                    )
                    HorizontalDivider()
                    Painel(state, vm, onCapturar = { pedindoLegenda = true }, modifier = Modifier.weight(0.4f))
                }
            }
        }
    }

    if (pedindoLegenda) {
        var legenda by rememberSaveable { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { pedindoLegenda = false },
            title = { Text(stringResource(R.string.recorte_captura_titulo)) },
            text = {
                OutlinedTextField(
                    value = legenda,
                    onValueChange = { legenda = it.take(300) },
                    label = { Text(stringResource(R.string.recorte_captura_legenda)) },
                    minLines = 2,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    pedindoLegenda = false
                    escopo.launch {
                        val jpeg = withContext(Dispatchers.Default) {
                            val img = camadaGrafica.toImageBitmap().asAndroidBitmap()
                            // Bitmaps de hardware não podem ser comprimidos direto.
                            val copia = img.copy(Bitmap.Config.ARGB_8888, false)
                            ByteArrayOutputStream().also { copia.compress(Bitmap.CompressFormat.JPEG, 90, it) }.toByteArray()
                        }
                        vm.salvarCaptura(jpeg, legenda)
                    }
                }) { Text(stringResource(R.string.acao_salvar)) }
            },
            dismissButton = { TextButton(onClick = { pedindoLegenda = false }) { Text(stringResource(R.string.acao_cancelar)) } },
        )
    }
}

/**
 * Foto + simetrógrafo por baixo + peças por cima.
 * 1 dedo: arrasta a peça (modo normal), desenha o laço ou pinta (ajuste). 2 dedos: gira e amplia a peça selecionada.
 */
@Composable
private fun AreaRecorte(state: RecorteUiState, vm: RecorteViewModel, modifier: Modifier) {
    val dados = state.analise?.fotoComPontos ?: return
    val foto = dados.foto
    val vmAtual by rememberUpdatedState(vm)
    val slop = LocalViewConfiguration.current.touchSlop
    val modoNormal = state.modo == ModoRecorte.Normal

    Box(
        modifier
            .fillMaxWidth()
            .background(Color.Black)
            .clipToBounds(),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .aspectRatio(foto.larguraPx.toFloat() / foto.alturaPx)
                .pointerInput(foto.larguraPx, state.editavel, modoNormal) {
                    awaitEachGesture {
                        val primeiro = awaitFirstDown(requireUnconsumed = false)
                        val k = size.width.toFloat() / foto.larguraPx
                        fun naImagem(x: Float, y: Float) = Ponto((x / k).toDouble(), (y / k).toDouble())
                        val inicio = naImagem(primeiro.position.x, primeiro.position.y)
                        val aceito = state.editavel && vmAtual.iniciarGesto(inicio)
                        var moveu = false
                        var doisDedos = false
                        do {
                            val evento = awaitPointerEvent()
                            if (evento.changes.count { it.pressed } > 1) {
                                doisDedos = true
                                if (modoNormal) {
                                    val pan = evento.calculatePan()
                                    vmAtual.transformar(
                                        Ponto((pan.x / k).toDouble(), (pan.y / k).toDouble()),
                                        evento.calculateZoom().toDouble(),
                                        evento.calculateRotation().toDouble(),
                                    )
                                }
                                evento.changes.forEach { it.consume() }
                            } else {
                                val dedo = evento.changes.firstOrNull { it.id == primeiro.id } ?: break
                                if (dedo.positionChanged()) {
                                    if ((dedo.position - primeiro.position).getDistance() > slop) moveu = true
                                    // Laço e pincel seguem o dedo desde o início; mover peça só depois do "slop".
                                    if (aceito && !doisDedos && (moveu || !modoNormal)) {
                                        vmAtual.moverGesto(naImagem(dedo.position.x, dedo.position.y))
                                    }
                                    if (aceito) dedo.consume()
                                }
                            }
                        } while (evento.changes.any { it.pressed })
                        if (aceito || doisDedos) vmAtual.finalizarGesto()
                        if (!moveu && !doisDedos && modoNormal) vmAtual.tocar(inicio)
                    }
                },
        ) {
            FotoCifrada(
                caminho = foto.caminhoArquivo,
                contentDescription = dados.slot.nome,
                ladoMaximo = 2560,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize(),
            )
            state.simetrografo?.let { sim ->
                // Grade e prumo continuam visíveis por baixo, para alinhar as peças.
                SimetrografoCanvas(
                    sim = sim,
                    pontos = emptyList(),
                    mostrarGrade = true,
                    mostrarPrumo = true,
                    mostrarNiveis = false,
                    ferramenta = Ferramenta.Nenhuma,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            ContornosFantasma(state.camadas, foto.larguraPx, Modifier.fillMaxSize())
            state.camadas.filter { it.camada.visivel }.forEach { c ->
                PecaCamada(
                    camada = c,
                    caminhoFoto = foto.caminhoArquivo,
                    larguraFoto = foto.larguraPx,
                    alturaFoto = foto.alturaPx,
                    selecionada = c.camada.id == state.selecionada,
                )
            }
            when (val m = state.modo) {
                is ModoRecorte.Ajuste -> RascunhoRecorte(m.base, m.pinceladas + listOfNotNull(m.tracoAtual), foto.larguraPx, Modifier.fillMaxSize())
                is ModoRecorte.Laco -> LacoEmDesenho(m.pontos, foto.larguraPx, Modifier.fillMaxSize())
                ModoRecorte.Normal -> Unit
            }
        }
        if (state.segmentando) CircularProgressIndicator()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Painel(state: RecorteUiState, vm: RecorteViewModel, onCapturar: () -> Unit, modifier: Modifier) {
    LazyColumn(modifier.fillMaxWidth(), contentPadding = PaddingValues(bottom = 24.dp)) {
        when (val m = state.modo) {
            is ModoRecorte.Laco -> item {
                CartaoModo(stringResource(R.string.recorte_laco_instrucao)) {
                    TextButton(onClick = vm::cancelar) { Text(stringResource(R.string.acao_cancelar)) }
                }
            }
            is ModoRecorte.Ajuste -> item { CartaoAjuste(m, vm) }
            ModoRecorte.Normal -> {
                if (!state.editavel) item { Nota(stringResource(R.string.sim_somente_leitura)) }
                if (state.editavel) {
                    item {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(onClick = vm::carregarSegmentos, enabled = !state.segmentando, modifier = Modifier.weight(1f)) {
                                Text(stringResource(R.string.recorte_automatico))
                            }
                            OutlinedButton(onClick = vm::iniciarLaco, modifier = Modifier.weight(1f)) {
                                Text(stringResource(R.string.recorte_laco))
                            }
                        }
                    }
                    state.segmentos?.let { segmentos ->
                        item {
                            FlowRow(
                                Modifier.padding(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Segmento.AUTOMATICOS.filter { it in segmentos }.forEach { s ->
                                    AssistChip(onClick = { vm.escolherSegmento(s) }, label = { Text(stringResource(textoSegmento(s))) })
                                }
                            }
                        }
                    }
                }
                state.camadaSelecionada?.let { item { ControlesCamada(it.camada, state.editavel, vm) } }
                item { Titulo(stringResource(R.string.recorte_camadas)) }
                if (state.camadas.isEmpty()) item { Nota(stringResource(R.string.recorte_sem_camadas)) }
                items(state.camadas.reversed(), key = { it.camada.id }) { c ->
                    ItemCamada(c.camada, c.camada.id == state.selecionada, state.editavel, vm)
                }
                item { Nota(stringResource(R.string.recorte_aviso_medidas)) }
                if (state.editavel) {
                    item {
                        OutlinedButton(onClick = onCapturar, modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)) {
                            Text(stringResource(R.string.recorte_capturar))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CartaoAjuste(m: ModoRecorte.Ajuste, vm: RecorteViewModel) {
    CartaoModo(stringResource(R.string.recorte_ajuste_instrucao, stringResource(textoSegmento(m.segmento)))) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                SegmentedButton(m.adicionar, onClick = { vm.pincelAdicionar(true) }, shape = SegmentedButtonDefaults.itemShape(0, 2)) {
                    Text(stringResource(R.string.recorte_pincel_adicionar))
                }
                SegmentedButton(!m.adicionar, onClick = { vm.pincelAdicionar(false) }, shape = SegmentedButtonDefaults.itemShape(1, 2)) {
                    Text(stringResource(R.string.recorte_pincel_remover))
                }
            }
            Text(stringResource(R.string.recorte_pincel_tamanho, m.raio.roundToInt()), style = MaterialTheme.typography.bodySmall)
            Deslizante(m.raio.toFloat(), { vm.raioPincel(it.toDouble()) }, 5f..120f)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = vm::desfazerPincelada, enabled = m.pinceladas.isNotEmpty()) { Text(stringResource(R.string.recorte_desfazer)) }
                TextButton(onClick = vm::cancelar) { Text(stringResource(R.string.acao_cancelar)) }
                Button(onClick = vm::confirmarAjuste) { Text(stringResource(R.string.recorte_confirmar)) }
            }
        }
    }
}

@Composable
private fun ControlesCamada(c: CamadaRecorte, editavel: Boolean, vm: RecorteViewModel) {
    Card(
        Modifier
            .fillMaxWidth()
            .padding(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(nomeCamada(c), style = MaterialTheme.typography.titleSmall)
            Text(
                stringResource(
                    R.string.recorte_posicao,
                    Textos.umaCasa(c.transformacao.rotacaoGraus),
                    Textos.decimal(c.transformacao.escala),
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
            if (editavel) {
                Text(stringResource(R.string.recorte_dica_gestos), style = MaterialTheme.typography.bodySmall)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.recorte_espelhar), Modifier.weight(1f))
                    Switch(checked = c.transformacao.espelhado, onCheckedChange = { vm.espelhar(c.id) })
                }
                val transparencia = 1 - c.opacidade
                Text(stringResource(R.string.recorte_transparencia, (transparencia * 100).roundToInt()), style = MaterialTheme.typography.bodySmall)
                Deslizante(
                    valor = transparencia.toFloat(),
                    onValor = { vm.definirTransparencia(c.id, it.toDouble()) },
                    onFim = vm::finalizarTransparencia,
                    faixa = 0f..1f,
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { vm.voltarAoOriginal(c.id) }, enabled = !c.transformacao.original) {
                        Text(stringResource(R.string.recorte_voltar_original))
                    }
                }
            }
        }
    }
}

@Composable
private fun ItemCamada(c: CamadaRecorte, selecionada: Boolean, editavel: Boolean, vm: RecorteViewModel) {
    ListItem(
        modifier = Modifier.clickable { vm.selecionar(c.id) },
        leadingContent = {
            Checkbox(checked = c.visivel, onCheckedChange = if (editavel) ({ vm.alternarVisibilidade(c.id) }) else null)
        },
        supportingContent = {
            if (!c.transformacao.original) Text(stringResource(R.string.recorte_movida))
        },
        trailingContent = {
            if (editavel) IconButton(onClick = { vm.remover(c.id) }) { Icon(Icons.Filled.Delete, stringResource(R.string.acao_excluir)) }
        },
        colors = ListItemDefaults.colors(
            containerColor = if (selecionada) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
        ),
    ) { Text(nomeCamada(c)) }
}

@Composable
private fun nomeCamada(c: CamadaRecorte): String =
    if (c.segmento == Segmento.LIVRE) stringResource(R.string.segmento_livre_n, c.numero) else stringResource(textoSegmento(c.segmento))

private fun textoSegmento(s: Segmento): Int = when (s) {
    Segmento.CABECA_PESCOCO -> R.string.segmento_cabeca
    Segmento.TRONCO -> R.string.segmento_tronco
    Segmento.BRACO_D -> R.string.segmento_braco_d
    Segmento.BRACO_E -> R.string.segmento_braco_e
    Segmento.PELVE -> R.string.segmento_pelve
    Segmento.PERNA_D -> R.string.segmento_perna_d
    Segmento.PERNA_E -> R.string.segmento_perna_e
    Segmento.PE_D -> R.string.segmento_pe_d
    Segmento.PE_E -> R.string.segmento_pe_e
    Segmento.LIVRE -> R.string.segmento_livre
}

@Composable
private fun CartaoModo(instrucao: String, conteudo: @Composable () -> Unit) {
    Card(
        Modifier
            .fillMaxWidth()
            .padding(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(instrucao, style = MaterialTheme.typography.bodyMedium)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { conteudo() }
        }
    }
}

@Composable
private fun Titulo(texto: String) {
    Text(texto, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp))
}

@Composable
private fun Nota(texto: String) {
    Text(
        texto,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

/** Slider controlado por um valor externo (API do Material 3 1.5 com SliderState). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Deslizante(
    valor: Float,
    onValor: (Float) -> Unit,
    faixa: ClosedFloatingPointRange<Float>,
    onFim: (() -> Unit)? = null,
) {
    val estado = rememberSliderState(valor, 0, faixa)
    LaunchedEffect(valor) { if (estado.value != valor) estado.value = valor }
    Slider(
        state = estado,
        onValueChange = {
            estado.value = it
            onValor(it)
        },
        onValueChangeFinished = onFim,
    )
}
