package br.com.alinealves.avaliacaopostural.feature.avaliacao.pontos

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SmallFloatingActionButton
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.alinealves.avaliacaopostural.R
import br.com.alinealves.avaliacaopostural.domain.geometry.OrigemPrumo
import br.com.alinealves.avaliacaopostural.domain.geometry.Simetrografo
import br.com.alinealves.avaliacaopostural.domain.geometry.TamanhoGrade
import br.com.alinealves.avaliacaopostural.domain.model.OrigemPonto
import br.com.alinealves.avaliacaopostural.domain.model.RegraLinhaPrumo
import br.com.alinealves.avaliacaopostural.domain.model.Vista
import br.com.alinealves.avaliacaopostural.domain.usecase.analise.AnaliseFoto
import br.com.alinealves.avaliacaopostural.domain.usecase.analise.ItemRevisao
import br.com.alinealves.avaliacaopostural.feature.avaliacao.achados.LinhaMedida
import br.com.alinealves.avaliacaopostural.ui.components.FotoCifrada
import br.com.alinealves.avaliacaopostural.ui.components.Textos
import kotlin.math.roundToInt

@Composable
fun FotoPontosRoute(
    avaliacaoId: Long,
    slot: Int,
    onVoltar: () -> Unit,
    onRecortar: () -> Unit,
    viewModel: FotoPontosViewModel = hiltViewModel<FotoPontosViewModel, FotoPontosViewModel.Factory>(
        key = "pontos-$avaliacaoId-$slot",
        creationCallback = { it.create(avaliacaoId, slot) },
    ),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    FotoPontosScreen(state, viewModel, onVoltar, onRecortar)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FotoPontosScreen(state: FotoPontosUiState, vm: FotoPontosViewModel, onVoltar: () -> Unit, onRecortar: () -> Unit) {
    val analise = state.analise
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    LaunchedEffect(state.aviso) {
        val aviso = state.aviso ?: return@LaunchedEffect
        snackbar.showSnackbar(
            resources.getString(
                when (aviso) {
                    AvisoSimetrografo.INCLINACAO_LIMITADA -> R.string.sim_inclinacao_limitada
                    AvisoSimetrografo.NAO_SALVO -> R.string.sim_nao_salvo
                }
            )
        )
        vm.avisoExibido()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(analise?.let { stringResource(R.string.fotos_slot_titulo, it.fotoComPontos.slot.id, it.fotoComPontos.slot.nome) }.orEmpty())
                },
                navigationIcon = {
                    IconButton(onClick = onVoltar) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.acao_voltar))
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
            val sim = state.simetrografo
            when {
                state.carregando -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                analise == null || sim == null ->
                    Text(stringResource(R.string.fotos_nao_encontrada), Modifier.align(Alignment.Center))
                else -> Column(Modifier.fillMaxSize()) {
                    AreaFoto(analise, sim, state, vm, Modifier.weight(0.58f))
                    HorizontalDivider()
                    Painel(analise, sim, state, vm, onRecortar, Modifier.weight(0.42f))
                }
            }
        }
    }
}

/**
 * Foto com zoom/pan e edição por toque.
 * Um dedo sobre ponto/linha = arrasta; um dedo no vazio (com zoom) ou dois dedos = move/amplia;
 * toque rápido = seleciona ponto, ou marca o ponto na marcação manual.
 */
@Composable
private fun AreaFoto(
    analise: AnaliseFoto,
    sim: Simetrografo,
    state: FotoPontosUiState,
    vm: FotoPontosViewModel,
    modifier: Modifier,
) {
    val foto = analise.fotoComPontos.foto
    val vmAtual by rememberUpdatedState(vm)
    var zoom by remember(foto.caminhoArquivo) { mutableStateOf(EstadoZoom()) }
    var tamanhoArea by remember { mutableStateOf(IntSize.Zero) }
    var tamanhoFoto by remember { mutableStateOf(IntSize.Zero) }
    val zoomAtual by rememberUpdatedState(zoom)
    val slop = LocalViewConfiguration.current.touchSlop

    Box(
        modifier
            .fillMaxWidth()
            .background(Color.Black)
            .clipToBounds()
            .onSizeChanged { tamanhoArea = it }
            .pointerInput(foto.larguraPx, state.editavel) {
                awaitEachGesture {
                    val primeiro = awaitFirstDown(requireUnconsumed = false)
                    // Valor local: vários eventos podem chegar antes da recomposição; acumula aqui.
                    var z = zoomAtual
                    // Canto da área da foto dentro da área total (a foto fica centralizada).
                    val origem = Offset(
                        (tamanhoArea.width - tamanhoFoto.width) / 2f,
                        (tamanhoArea.height - tamanhoFoto.height) / 2f,
                    )
                    fun naImagem(p: Offset) = toqueParaImagem(
                        p.x - origem.x, p.y - origem.y, z, tamanhoFoto.width.toFloat(), foto.larguraPx,
                    )
                    val k = tamanhoFoto.width.toFloat() / foto.larguraPx
                    val tolerancia = (TOLERANCIA_TOQUE_DP.dp.toPx() / (k * z.zoom)).toDouble()
                    val inicio = naImagem(primeiro.position)

                    var arrastando = state.editavel && vmAtual.iniciarArraste(inicio, tolerancia)
                    var moveu = false
                    var doisDedos = false
                    do {
                        val evento = awaitPointerEvent()
                        val pressionados = evento.changes.count { it.pressed }
                        if (pressionados > 1 && !doisDedos) {
                            doisDedos = true
                            if (arrastando) {
                                vmAtual.finalizarArraste()
                                arrastando = false
                            }
                        }
                        if (arrastando) {
                            val dedo = evento.changes.firstOrNull { it.id == primeiro.id } ?: break
                            if (dedo.positionChanged()) {
                                if ((dedo.position - primeiro.position).getDistance() > slop) moveu = true
                                if (moveu) vmAtual.arrastar(naImagem(dedo.position))
                                dedo.consume()
                            }
                        } else {
                            val fator = evento.calculateZoom()
                            val pan = evento.calculatePan()
                            if (pan.getDistance() > 0f || fator != 1f) {
                                if ((evento.changes.first().position - primeiro.position).getDistance() > slop || doisDedos) moveu = true
                                val c = evento.calculateCentroid() - origem
                                z = z.aplicar(c.x, c.y, pan.x, pan.y, fator, tamanhoFoto.width.toFloat(), tamanhoFoto.height.toFloat())
                                zoom = z
                                evento.changes.forEach { it.consume() }
                            }
                        }
                    } while (evento.changes.any { it.pressed })

                    if (arrastando) vmAtual.finalizarArraste()
                    if (!moveu && !doisDedos) vmAtual.tocar(inicio, tolerancia)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        // Caixa com a MESMA proporção da imagem: foto, pontos e simetrógrafo compartilham as coordenadas.
        Box(
            Modifier
                .aspectRatio(foto.larguraPx.toFloat() / foto.alturaPx)
                .onSizeChanged { tamanhoFoto = it }
                .graphicsLayer {
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = zoom.zoom
                    scaleY = zoom.zoom
                    translationX = zoom.dx
                    translationY = zoom.dy
                },
        ) {
            val escala = 1f / zoom.zoom
            FotoCifrada(
                caminho = foto.caminhoArquivo,
                contentDescription = analise.fotoComPontos.slot.nome,
                ladoMaximo = 2560,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize(),
            )
            val efetivos = analise.fotoComPontos.pontosEfetivos
            SimetrografoCanvas(
                sim = sim,
                pontos = efetivos,
                mostrarGrade = state.visivel(Camada.GRADE),
                mostrarPrumo = state.visivel(Camada.PRUMO),
                mostrarNiveis = state.visivel(Camada.NIVEIS),
                ferramenta = state.ferramenta,
                escala = escala,
                modifier = Modifier.fillMaxSize(),
            )
            SobreposicaoPontos(
                pontos = efetivos,
                mostrarPontos = state.visivel(Camada.PONTOS),
                mostrarEsqueleto = state.visivel(Camada.ESQUELETO),
                selecionado = state.selecionado,
                escala = escala,
                guia = state.guia,
                modifier = Modifier.fillMaxSize(),
            )
        }

        ControlesZoom(
            zoom = zoom,
            onZoom = { novo -> zoom = zoom.comZoom(novo, tamanhoFoto.width.toFloat(), tamanhoFoto.height.toFloat()) },
            onRestaurar = { zoom = EstadoZoom() },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(8.dp),
        )
    }
}

@Composable
private fun ControlesZoom(zoom: EstadoZoom, onZoom: (Float) -> Unit, onRestaurar: () -> Unit, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.End) {
        SmallFloatingActionButton(onClick = { onZoom(zoom.zoom * 1.5f) }) { Text("+", style = MaterialTheme.typography.titleLarge) }
        SmallFloatingActionButton(onClick = { onZoom(zoom.zoom / 1.5f) }) { Text("−", style = MaterialTheme.typography.titleLarge) }
        if (zoom.zoom > 1.01f) {
            SmallFloatingActionButton(onClick = onRestaurar) { Text(stringResource(R.string.zoom_ajustar)) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Painel(
    analise: AnaliseFoto,
    sim: Simetrografo,
    state: FotoPontosUiState,
    vm: FotoPontosViewModel,
    onRecortar: () -> Unit,
    modifier: Modifier,
) {
    val dados = analise.fotoComPontos
    LazyColumn(modifier.fillMaxWidth(), contentPadding = PaddingValues(bottom = 24.dp)) {
        if (!state.editavel) item { Nota(stringResource(R.string.sim_somente_leitura)) }

        when (val f = state.ferramenta) {
            is Ferramenta.Inclinacao -> item { CartaoInclinacao(f, vm) }
            Ferramenta.Calibracao -> item { CartaoCalibracao(sim, vm) }
            is Ferramenta.MarcarPonto -> item { CartaoMarcacao(f, vm) }
            Ferramenta.Nenhuma -> Unit
        }

        // ---------- medidas (recalculadas ao vivo) ----------
        if (state.medidas.isNotEmpty()) {
            item { Titulo(stringResource(R.string.medidas_titulo)) }
            item { Nota(stringResource(R.string.medidas_nota)) }
            items(state.medidas, key = { "medida-${it.medida.codigo}-${it.medida.componente}" }) { LinhaMedida(it) }
            item { HorizontalDivider(Modifier.padding(top = 8.dp)) }
        }

        // ---------- revisão de pontos ----------
        revisaoPontos(analise, state, vm)

        // ---------- simetrógrafo ----------
        item { HorizontalDivider(Modifier.padding(top = 8.dp)) }
        item { Titulo(stringResource(R.string.sim_titulo)) }
        item {
            FlowRow(
                Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    Camada.GRADE to R.string.camada_grade,
                    Camada.PRUMO to R.string.camada_prumo,
                    Camada.NIVEIS to R.string.camada_niveis,
                    Camada.PONTOS to R.string.camada_pontos,
                    Camada.ESQUELETO to R.string.camada_esqueleto,
                ).forEach { (camada, texto) ->
                    FilterChip(selected = state.visivel(camada), onClick = { vm.alternar(camada) }, label = { Text(stringResource(texto)) })
                }
            }
        }
        item {
            SingleChoiceSegmentedButtonRow(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                TamanhoGrade.entries.forEachIndexed { i, t ->
                    SegmentedButton(
                        selected = state.tamanhoGrade == t,
                        onClick = { vm.definirTamanhoGrade(t) },
                        shape = SegmentedButtonDefaults.itemShape(i, TamanhoGrade.entries.size),
                    ) {
                        Text(
                            if (sim.calibrado) stringResource(R.string.sim_grade_cm, t.cm)
                            else stringResource(if (t == TamanhoGrade.CINCO_CM) R.string.sim_grade_pequena else R.string.sim_grade_grande)
                        )
                    }
                }
            }
        }
        item { Nota(textoEscala(sim, dados.slot.vista)) }
        item {
            LinhaComAcao(
                texto = textoPrumo(sim, dados.slot.regraLinhaPrumo),
                acao = stringResource(R.string.sim_restaurar),
                mostrarAcao = state.editavel && sim.origemPrumo == OrigemPrumo.MANUAL,
                onAcao = vm::restaurarPrumo,
            )
        }
        item {
            LinhaComAcao(
                texto = stringResource(R.string.sim_inclinacao_atual, Textos.umaCasa(sim.rotacaoGraus)),
                acao = stringResource(R.string.sim_zerar),
                mostrarAcao = state.editavel && sim.rotacaoGraus != 0.0 && state.ferramenta !is Ferramenta.Inclinacao,
                onAcao = vm::zerarInclinacao,
            )
        }
        if (state.editavel && state.ferramenta == Ferramenta.Nenhuma) {
            item {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(onClick = vm::iniciarInclinacao, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.sim_corrigir_inclinacao))
                    }
                    if (dados.slot.vista in VISTAS_COM_CALIBRACAO) {
                        OutlinedButton(onClick = vm::iniciarCalibracao, modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.sim_calibrar))
                        }
                    }
                }
            }
        }
        if (state.ferramenta == Ferramenta.Nenhuma) {
            item {
                Button(
                    onClick = onRecortar,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) { Text(stringResource(R.string.recorte_abrir)) }
            }
        }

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
    }
}

private fun LazyListScope.revisaoPontos(analise: AnaliseFoto, state: FotoPontosUiState, vm: FotoPontosViewModel) {
    val dados = analise.fotoComPontos
    val itens = dados.itensRevisao
    val pendencias = dados.pendenciasRevisao
    item {
        Titulo(
            if (pendencias == 0) stringResource(R.string.revisao_titulo_ok)
            else pluralStringResource(R.plurals.revisao_titulo_pendencias, pendencias, pendencias)
        )
    }
    item { Nota(stringResource(R.string.pontos_aviso_ia)) }
    if (dados.pontos.isEmpty()) item { Nota(stringResource(R.string.pontos_nenhum)) }
    items(itens, key = { "item-${it.tipo}" }) { item ->
        ItemRevisaoLinha(
            item = item,
            selecionado = item.tipo == state.selecionado,
            editavel = state.editavel,
            marcandoEste = (state.ferramenta as? Ferramenta.MarcarPonto)?.tipo == item.tipo,
            onSelecionar = { vm.selecionar(item.tipo) },
            onMarcar = { vm.iniciarMarcacao(item.tipo) },
            onConfirmar = { item.ponto?.let(vm::confirmar) },
            onRemover = { item.pontos.lastOrNull { it.origem == OrigemPonto.MANUAL }?.let(vm::remover) },
        )
    }
}

@Composable
private fun ItemRevisaoLinha(
    item: ItemRevisao,
    selecionado: Boolean,
    editavel: Boolean,
    marcandoEste: Boolean,
    onSelecionar: () -> Unit,
    onMarcar: () -> Unit,
    onConfirmar: () -> Unit,
    onRemover: () -> Unit,
) {
    val ponto = item.ponto
    val status = when {
        item.tipo.multiplo -> pluralStringResource(R.plurals.revisao_coluna, item.pontos.size, item.pontos.size)
        ponto == null -> stringResource(if (item.tipo.detectadoPorIa) R.string.revisao_nao_detectado else R.string.revisao_a_marcar)
        ponto.origem == OrigemPonto.MANUAL -> stringResource(R.string.revisao_marcado)
        ponto.origem == OrigemPonto.AJUSTADO -> stringResource(R.string.revisao_ajustado)
        else -> stringResource(
            if (ponto.dentroDaImagem) R.string.pontos_confianca else R.string.pontos_confianca_fora,
            ((ponto.confianca ?: 0.0) * 100).roundToInt(),
        )
    }
    ListItem(
        modifier = Modifier.clickable(enabled = item.marcado, onClick = onSelecionar),
        supportingContent = { Text(status) },
        leadingContent = {
            Box(
                Modifier
                    .size(14.dp)
                    .background(ponto?.let(::corDoPonto) ?: MaterialTheme.colorScheme.outline, CircleShape)
            )
        },
        trailingContent = {
            if (editavel) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    when {
                        item.baixaConfianca -> FilledTonalButton(onClick = onConfirmar) { Text(stringResource(R.string.revisao_confirmar)) }
                        (!item.marcado || item.tipo.multiplo) && !marcandoEste ->
                            FilledTonalButton(onClick = onMarcar) { Text(stringResource(R.string.revisao_marcar)) }
                    }
                    if (item.pontos.any { it.origem == OrigemPonto.MANUAL }) {
                        IconButton(onClick = onRemover) { Icon(Icons.Filled.Delete, stringResource(R.string.revisao_remover)) }
                    }
                }
            } else if (item.precisaRevisao) {
                Icon(Icons.Filled.Warning, null, tint = CoresPontos.alerta)
            }
        },
        colors = ListItemDefaults.colors(
            containerColor = if (selecionado || marcandoEste) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
        ),
    ) { Text(stringResource(Textos.ponto(item.tipo))) }
}

@Composable
private fun CartaoMarcacao(f: Ferramenta.MarcarPonto, vm: FotoPontosViewModel) {
    CartaoFerramenta(
        instrucao = stringResource(R.string.revisao_marcar_instrucao, stringResource(Textos.ponto(f.tipo))),
        detalhe = Textos.dicaPonto(f.tipo)?.let { stringResource(it) },
        cor = CoresPontos.revisado,
    ) {
        if (!f.tipo.multiplo) TextButton(onClick = vm::proximoPonto) { Text(stringResource(R.string.revisao_pular)) }
        Button(onClick = vm::fecharFerramenta) { Text(stringResource(R.string.sim_concluir)) }
    }
}

@Composable
private fun CartaoInclinacao(f: Ferramenta.Inclinacao, vm: FotoPontosViewModel) {
    CartaoFerramenta(
        instrucao = stringResource(R.string.sim_inclinacao_instrucao),
        detalhe = stringResource(R.string.sim_inclinacao_rascunho, Textos.umaCasa(f.angulo)),
        cor = CoresSimetrografo.inclinacao,
    ) {
        TextButton(onClick = vm::fecharFerramenta) { Text(stringResource(R.string.acao_cancelar)) }
        Button(onClick = vm::aplicarInclinacao) { Text(stringResource(R.string.sim_aplicar)) }
    }
}

@Composable
private fun CartaoCalibracao(sim: Simetrografo, vm: FotoPontosViewModel) {
    CartaoFerramenta(
        instrucao = stringResource(R.string.sim_calibrar_instrucao),
        detalhe = if (sim.topoEstimado) stringResource(R.string.sim_topo_estimado) else null,
        cor = CoresSimetrografo.calibracao,
    ) {
        if (!sim.topoEstimado || !sim.baseEstimada) {
            TextButton(onClick = vm::restaurarCalibracao) { Text(stringResource(R.string.sim_restaurar)) }
        }
        Button(onClick = vm::fecharFerramenta) { Text(stringResource(R.string.sim_concluir)) }
    }
}

@Composable
private fun CartaoFerramenta(instrucao: String, detalhe: String?, cor: Color, acoes: @Composable () -> Unit) {
    Card(
        Modifier
            .fillMaxWidth()
            .padding(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(12.dp)
                        .background(cor, CircleShape)
                )
                Text(instrucao, Modifier.padding(start = 8.dp), style = MaterialTheme.typography.bodyMedium)
            }
            detalhe?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { acoes() }
        }
    }
}

@Composable
private fun LinhaComAcao(texto: String, acao: String, mostrarAcao: Boolean, onAcao: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(texto, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        if (mostrarAcao) TextButton(onClick = onAcao) { Text(acao) }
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
private fun Nota(texto: String) {
    Text(
        texto,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

@Composable
private fun textoEscala(sim: Simetrografo, vista: Vista): String {
    val escala = sim.escala
    return when {
        escala != null -> stringResource(R.string.sim_escala_calibrada, sim.tamanhoGrade.cm, Textos.decimal(escala.alturaCm))
        vista !in VISTAS_COM_CALIBRACAO -> stringResource(R.string.sim_escala_nao_se_aplica)
        else -> stringResource(R.string.sim_escala_indisponivel)
    }
}

@Composable
private fun textoPrumo(sim: Simetrografo, regra: RegraLinhaPrumo): String = when (sim.origemPrumo) {
    OrigemPrumo.MANUAL -> stringResource(R.string.sim_prumo_manual)
    OrigemPrumo.CENTRO_DA_IMAGEM -> stringResource(R.string.sim_prumo_centro)
    OrigemPrumo.REGRA_DA_VISTA -> stringResource(
        R.string.sim_prumo_auto,
        stringResource(
            when (regra) {
                RegraLinhaPrumo.PONTO_MEDIO_MALEOLOS_MEDIAIS -> R.string.regra_prumo_maleolos
                RegraLinhaPrumo.PONTO_MEDIO_CALCANHARES -> R.string.regra_prumo_calcanhares
                RegraLinhaPrumo.ANTERIOR_MALEOLO_LATERAL -> R.string.regra_prumo_lateral
                RegraLinhaPrumo.LINHA_MEDIA_COLUNA -> R.string.regra_prumo_coluna
                RegraLinhaPrumo.NENHUMA -> R.string.regra_prumo_nenhuma
            }
        ),
    )
}

private val VISTAS_COM_CALIBRACAO = setOf(Vista.ANTERIOR, Vista.POSTERIOR, Vista.LATERAL_D, Vista.LATERAL_E)

/** Distância do dedo até um ponto/linha para conseguir pegá-lo. */
private const val TOLERANCIA_TOQUE_DP = 24
