package br.com.alinealves.avaliacaopostural.feature.avaliacao.pontos

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.alinealves.avaliacaopostural.R
import br.com.alinealves.avaliacaopostural.domain.geometry.OrigemPrumo
import br.com.alinealves.avaliacaopostural.domain.geometry.Simetrografo
import br.com.alinealves.avaliacaopostural.domain.geometry.TamanhoGrade
import br.com.alinealves.avaliacaopostural.domain.model.PontoAnatomico
import br.com.alinealves.avaliacaopostural.domain.model.RegraLinhaPrumo
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto
import br.com.alinealves.avaliacaopostural.domain.model.Vista
import br.com.alinealves.avaliacaopostural.domain.pose.ControleQualidade
import br.com.alinealves.avaliacaopostural.domain.usecase.analise.AnaliseFoto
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
    FotoPontosScreen(state, viewModel, onVoltar)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FotoPontosScreen(state: FotoPontosUiState, vm: FotoPontosViewModel, onVoltar: () -> Unit) {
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
                    Painel(analise, sim, state, vm, Modifier.weight(0.42f))
                }
            }
        }
    }
}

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
    Box(
        modifier
            .fillMaxWidth()
            .background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        // Caixa com a MESMA proporção da imagem: foto, pontos e simetrógrafo compartilham as coordenadas.
        Box(
            Modifier
                .aspectRatio(foto.larguraPx.toFloat() / foto.alturaPx)
                .pointerInput(foto.larguraPx, state.editavel) {
                    if (!state.editavel) return@pointerInput
                    var pegou = false
                    detectDragGestures(
                        onDragStart = { inicio ->
                            val k = size.width.toFloat() / foto.larguraPx
                            val tolerancia = TOLERANCIA_TOQUE_DP.dp.toPx() / k
                            pegou = vmAtual.iniciarArraste(
                                telaParaImagem(inicio, size.width.toFloat(), foto.larguraPx),
                                tolerancia.toDouble(),
                            )
                        },
                        onDrag = { mudanca, _ ->
                            if (pegou) {
                                mudanca.consume()
                                vmAtual.arrastar(telaParaImagem(mudanca.position, size.width.toFloat(), foto.larguraPx))
                            }
                        },
                        onDragEnd = { if (pegou) vmAtual.finalizarArraste() },
                        onDragCancel = { if (pegou) vmAtual.finalizarArraste() },
                    )
                },
        ) {
            FotoCifrada(
                caminho = foto.caminhoArquivo,
                contentDescription = analise.fotoComPontos.slot.nome,
                ladoMaximo = 2048,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize(),
            )
            SimetrografoCanvas(
                sim = sim,
                pontos = analise.fotoComPontos.pontos,
                mostrarGrade = state.visivel(Camada.GRADE),
                mostrarPrumo = state.visivel(Camada.PRUMO),
                mostrarNiveis = state.visivel(Camada.NIVEIS),
                ferramenta = state.ferramenta,
                modifier = Modifier.fillMaxSize(),
            )
            SobreposicaoPontos(
                pontos = analise.fotoComPontos.pontos,
                mostrarPontos = state.visivel(Camada.PONTOS),
                mostrarEsqueleto = state.visivel(Camada.ESQUELETO),
                selecionado = state.selecionado,
                modifier = Modifier.fillMaxSize(),
            )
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
    modifier: Modifier,
) {
    val dados = analise.fotoComPontos
    LazyColumn(modifier.fillMaxWidth(), contentPadding = PaddingValues(bottom = 24.dp)) {
        if (!state.editavel) item { Nota(stringResource(R.string.sim_somente_leitura)) }

        when (val f = state.ferramenta) {
            is Ferramenta.Inclinacao -> item { CartaoInclinacao(f, vm) }
            Ferramenta.Calibracao -> item { CartaoCalibracao(sim, vm) }
            Ferramenta.Nenhuma -> Unit
        }

        item {
            FlowRow(
                Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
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

        item { HorizontalDivider(Modifier.padding(top = 8.dp)) }
        pontosDetectados(dados.foto.motivosReprovacao.isNotEmpty(), analise, state.selecionado, vm::selecionar)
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
        escala != null -> stringResource(
            R.string.sim_escala_calibrada, sim.tamanhoGrade.cm, Textos.decimal(escala.alturaCm),
        )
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

// ---------- lista de pontos (Etapa 3) ----------

private fun androidx.compose.foundation.lazy.LazyListScope.pontosDetectados(
    temAvisos: Boolean,
    analise: AnaliseFoto,
    selecionado: TipoPonto?,
    onSelecionar: (TipoPonto) -> Unit,
) {
    val dados = analise.fotoComPontos
    if (temAvisos) {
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
    item { Nota(stringResource(R.string.pontos_aviso_ia)) }
    item { Titulo(stringResource(R.string.pontos_ia_titulo)) }
    if (dados.pontos.isEmpty()) item { Nota(stringResource(R.string.pontos_nenhum)) }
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

@Composable
private fun Titulo(texto: String) {
    Text(
        texto,
        style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
    )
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

private val VISTAS_COM_CALIBRACAO = setOf(Vista.ANTERIOR, Vista.POSTERIOR, Vista.LATERAL_D, Vista.LATERAL_E)

/** Distância do dedo até uma linha para conseguir pegá-la. */
private const val TOLERANCIA_TOQUE_DP = 24
