package br.com.alinealves.avaliacaopostural.feature.avaliacao.conclusao

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.alinealves.avaliacaopostural.R
import br.com.alinealves.avaliacaopostural.domain.conclusion.ItemConclusao
import br.com.alinealves.avaliacaopostural.domain.conclusion.Pendencia
import br.com.alinealves.avaliacaopostural.domain.conclusion.TipoPendencia
import br.com.alinealves.avaliacaopostural.domain.model.StatusAchado
import br.com.alinealves.avaliacaopostural.domain.model.TipoAchado
import br.com.alinealves.avaliacaopostural.domain.usecase.conclusao.RevisaoAvaliacao
import br.com.alinealves.avaliacaopostural.feature.avaliacao.achados.SeloClassificacao
import br.com.alinealves.avaliacaopostural.feature.avaliacao.achados.nomeMedida
import br.com.alinealves.avaliacaopostural.feature.avaliacao.achados.pontosAConfirmar
import br.com.alinealves.avaliacaopostural.feature.profissional.PerfilProfissionalSheet
import br.com.alinealves.avaliacaopostural.ui.components.Textos

@Composable
fun ConclusaoRoute(
    avaliacaoId: Long,
    onVoltar: () -> Unit,
    onAbrirFoto: (slot: Int) -> Unit,
    onAbrirLaudo: () -> Unit,
    viewModel: ConclusaoViewModel = hiltViewModel<ConclusaoViewModel, ConclusaoViewModel.Factory>(
        key = "conclusao-$avaliacaoId",
        creationCallback = { it.create(avaliacaoId) },
    ),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // Sem perfil, a aprovação fica pendente: o perfil é preenchido aqui mesmo, no painel de baixo.
    var perfilAberto by rememberSaveable { mutableStateOf(false) }
    ConclusaoScreen(state, viewModel, onVoltar, onAbrirFoto, { perfilAberto = true }, onAbrirLaudo)
    if (perfilAberto) {
        PerfilProfissionalSheet(onFechar = { perfilAberto = false })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ConclusaoScreen(
    state: ConclusaoUiState,
    vm: ConclusaoViewModel,
    onVoltar: () -> Unit,
    onAbrirFoto: (Int) -> Unit,
    onAbrirPerfil: () -> Unit,
    onAbrirLaudo: () -> Unit,
) {
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    LaunchedEffect(state.mensagem) {
        val m = state.mensagem ?: return@LaunchedEffect
        snackbar.showSnackbar(
            resources.getString(
                when (m) {
                    MensagemConclusao.NAO_SALVO -> R.string.conclusao_nao_salvo
                    MensagemConclusao.APROVADA -> R.string.conclusao_aprovada
                }
            )
        )
        vm.mensagemExibida()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.conclusao_titulo)) },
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
            val revisao = state.revisao
            when {
                state.carregando -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                state.erro -> Text(stringResource(R.string.achados_erro_regras), Modifier.align(Alignment.Center).padding(24.dp))
                revisao == null -> Text(stringResource(R.string.fotos_nao_encontrada), Modifier.align(Alignment.Center))
                else -> Conteudo(state, revisao, vm, onAbrirFoto, onAbrirPerfil, onAbrirLaudo)
            }
        }
    }

    Dialogos(state, vm)
}

@Composable
private fun Conteudo(
    state: ConclusaoUiState,
    revisao: RevisaoAvaliacao,
    vm: ConclusaoViewModel,
    onAbrirFoto: (Int) -> Unit,
    onAbrirPerfil: () -> Unit,
    onAbrirLaudo: () -> Unit,
) {
    val editavel = state.editavel
    val pendentes = revisao.itens.count { it.pendente }
    LazyColumn(contentPadding = PaddingValues(bottom = 32.dp)) {
        if (!editavel) item { CartaoAprovada(revisao, onAbrirLaudo) }

        // ---------- itens ----------
        item {
            Titulo(stringResource(R.string.conclusao_itens))
            if (editavel) {
                Nota(
                    if (pendentes > 0) pluralStringResource(R.plurals.conclusao_pendentes, pendentes, pendentes)
                    else stringResource(R.string.conclusao_itens_ajuda)
                )
            }
        }
        if (revisao.itens.isEmpty()) item { Nota(stringResource(R.string.conclusao_sem_itens)) }
        items(revisao.itens, key = { it.chave }) { item ->
            CartaoItem(
                item = item,
                editavel = editavel,
                onAceitar = { vm.aceitar(item) },
                onEditar = { vm.abrirEdicao(item) },
                onRemover = { vm.remover(item) },
                onDesfazer = { vm.desfazer(item) },
                onAbrirFoto = item.achado?.let { a -> { onAbrirFoto(a.slot) } },
            )
        }
        if (editavel) {
            item {
                OutlinedButton(
                    onClick = vm::abrirNovaObservacao,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) { Text(stringResource(R.string.conclusao_adicionar_observacao)) }
            }
        }

        // ---------- texto ----------
        item {
            HorizontalDivider(Modifier.padding(top = 8.dp))
            Titulo(stringResource(R.string.conclusao_texto_titulo))
            if (editavel) Nota(stringResource(R.string.conclusao_texto_ajuda))
        }
        item {
            if (editavel) {
                Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = vm::pedirGeracao, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.conclusao_gerar))
                    }
                    OutlinedTextField(
                        value = state.texto,
                        onValueChange = vm::editarTexto,
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 8,
                    )
                }
            } else {
                Text(state.texto, Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.bodyMedium)
            }
        }

        // ---------- aprovação ----------
        if (editavel) {
            item {
                HorizontalDivider(Modifier.padding(top = 16.dp))
                Titulo(stringResource(R.string.conclusao_aprovacao_titulo))
                revisao.profissional?.let {
                    Nota(stringResource(R.string.conclusao_profissional, it.nome, it.numeroRegistro))
                }
                if (state.pendenciasAoAprovar.isNotEmpty()) Nota(stringResource(R.string.conclusao_mudou_ao_aprovar))
            }
            items(state.pendencias, key = { "pendencia-${it.tipo}" }) { p ->
                LinhaPendencia(p, onAbrirPerfil.takeIf { p.tipo == TipoPendencia.SEM_PROFISSIONAL })
            }
            item {
                if (state.pendencias.isEmpty()) Nota(stringResource(R.string.conclusao_pronta))
                Button(
                    onClick = vm::pedirAprovacao,
                    enabled = state.pendencias.isEmpty() && !state.aprovando,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    if (state.aprovando) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    else Text(stringResource(R.string.conclusao_aprovar))
                }
            }
        }
    }
}

@Composable
private fun CartaoAprovada(revisao: RevisaoAvaliacao, onAbrirLaudo: () -> Unit) {
    val a = revisao.avaliacao
    Card(
        Modifier
            .fillMaxWidth()
            .padding(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                stringResource(
                    R.string.conclusao_aprovada_info,
                    a.aprovadaEm?.let { Textos.dataHora(it) }.orEmpty(),
                    a.profissionalNome.orEmpty(),
                    a.profissionalRegistro.orEmpty(),
                ),
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                stringResource(R.string.conclusao_versoes, a.versaoApp.orEmpty(), a.regrasVersao.orEmpty()),
                style = MaterialTheme.typography.bodySmall,
            )
            Button(onClick = onAbrirLaudo, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.laudo_abrir_tela))
            }
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun CartaoItem(
    item: ItemConclusao,
    editavel: Boolean,
    onAceitar: () -> Unit,
    onEditar: () -> Unit,
    onRemover: () -> Unit,
    onDesfazer: () -> Unit,
    onAbrirFoto: (() -> Unit)?,
) {
    val removido = item.status == StatusAchado.REMOVIDO
    Card(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (item.pendente) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        ),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(origemItem(item), Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                item.achado?.let { SeloClassificacao(it.classificacao) }
            }
            Text(
                item.textoFinal.ifBlank { item.textoSugerido },
                style = MaterialTheme.typography.bodyLarge,
                color = if (removido) MaterialTheme.colorScheme.onSurfaceVariant else Color.Unspecified,
                textDecoration = if (removido) androidx.compose.ui.text.style.TextDecoration.LineThrough else null,
            )
            if (item.status == StatusAchado.EDITADO) {
                Text(
                    stringResource(R.string.conclusao_sugestao_original, item.textoSugerido),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(textoStatus(item.status), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            if (item.desatualizado) Aviso(stringResource(R.string.conclusao_desatualizado))
            if (item.bloqueado && !removido) {
                val pontos = item.achado?.let { pontosAConfirmar(it.medida) }.orEmpty()
                Aviso(
                    if (pontos.isNotEmpty()) stringResource(R.string.achados_bloqueado, pontos)
                    else stringResource(R.string.achados_padrao_bloqueado),
                    bloqueio = true,
                )
                Aviso(stringResource(R.string.conclusao_bloqueado_remover))
            }
            if (editavel) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    onAbrirFoto?.let { TextButton(onClick = it) { Text(stringResource(R.string.fotos_ver_pontos)) } }
                    val semDecisao = item.status == StatusAchado.SUGERIDO
                    when {
                        item.tipo == TipoAchado.OBSERVACAO -> {
                            TextButton(onClick = onEditar) { Text(stringResource(R.string.conclusao_editar)) }
                            TextButton(onClick = onRemover) { Text(stringResource(R.string.conclusao_remover)) }
                        }
                        semDecisao -> {
                            if (!item.bloqueado) {
                                Button(onClick = onAceitar) { Text(stringResource(R.string.conclusao_aceitar)) }
                                OutlinedButton(onClick = onEditar) { Text(stringResource(R.string.conclusao_editar)) }
                            }
                            OutlinedButton(onClick = onRemover) { Text(stringResource(R.string.conclusao_remover)) }
                        }
                        else -> {
                            if (!removido && !item.bloqueado) TextButton(onClick = onEditar) { Text(stringResource(R.string.conclusao_editar)) }
                            if (item.bloqueado && !removido) TextButton(onClick = onRemover) { Text(stringResource(R.string.conclusao_remover)) }
                            TextButton(onClick = onDesfazer) { Text(stringResource(R.string.conclusao_desfazer)) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun origemItem(item: ItemConclusao): String = when (item.tipo) {
    TipoAchado.REGRA -> item.achado?.let {
        stringResource(R.string.achados_foto, it.slot, stringResource(Textos.vista(it.vista))) + " · " + nomeMedida(it.medida)
    }.orEmpty()
    TipoAchado.PADRAO -> stringResource(R.string.conclusao_tipo_padrao)
    TipoAchado.OBSERVACAO -> stringResource(R.string.conclusao_tipo_observacao)
}

@Composable
private fun textoStatus(s: StatusAchado): String = stringResource(
    when (s) {
        StatusAchado.SUGERIDO -> R.string.conclusao_status_sugerido
        StatusAchado.ACEITO -> R.string.conclusao_status_aceito
        StatusAchado.EDITADO -> R.string.conclusao_status_editado
        StatusAchado.REMOVIDO -> R.string.conclusao_status_removido
    }
)

@Composable
private fun LinhaPendencia(p: Pendencia, onAcao: (() -> Unit)?) {
    val texto = when (p.tipo) {
        TipoPendencia.JA_APROVADA -> stringResource(R.string.pendencia_ja_aprovada)
        TipoPendencia.SEM_PROFISSIONAL -> stringResource(R.string.pendencia_sem_profissional)
        TipoPendencia.SEM_FOTOS -> stringResource(R.string.pendencia_sem_fotos)
        TipoPendencia.ITENS_PENDENTES -> pluralStringResource(R.plurals.pendencia_itens, p.quantidade, p.quantidade)
        TipoPendencia.ITENS_BLOQUEADOS -> pluralStringResource(R.plurals.pendencia_bloqueados, p.quantidade, p.quantidade)
        TipoPendencia.CONCLUSAO_VAZIA -> stringResource(R.string.pendencia_conclusao_vazia)
        TipoPendencia.TERMO_PROIBIDO -> stringResource(R.string.pendencia_termo_proibido)
    }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("• $texto", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
        onAcao?.let { TextButton(onClick = it) { Text(stringResource(R.string.conclusao_configurar_perfil)) } }
    }
}

@Composable
private fun Dialogos(state: ConclusaoUiState, vm: ConclusaoViewModel) {
    when (val d = state.dialogo) {
        is DialogoConclusao.EditarItem -> DialogoTexto(
            titulo = stringResource(if (d.item.tipo == TipoAchado.OBSERVACAO) R.string.conclusao_observacao_titulo else R.string.conclusao_editar_titulo),
            inicial = d.item.textoFinal,
            onSalvar = vm::salvarEdicao,
            onCancelar = vm::fecharDialogo,
        )
        DialogoConclusao.NovaObservacao -> DialogoTexto(
            titulo = stringResource(R.string.conclusao_observacao_titulo),
            inicial = "",
            onSalvar = vm::adicionarObservacao,
            onCancelar = vm::fecharDialogo,
        )
        DialogoConclusao.SubstituirTexto -> AlertDialog(
            onDismissRequest = vm::fecharDialogo,
            title = { Text(stringResource(R.string.conclusao_substituir_titulo)) },
            text = { Text(stringResource(R.string.conclusao_substituir_texto)) },
            confirmButton = { TextButton(onClick = vm::gerar) { Text(stringResource(R.string.conclusao_substituir)) } },
            dismissButton = { TextButton(onClick = vm::fecharDialogo) { Text(stringResource(R.string.acao_cancelar)) } },
        )
        DialogoConclusao.ConfirmarAprovacao -> {
            val p = state.revisao?.profissional
            AlertDialog(
                onDismissRequest = vm::fecharDialogo,
                title = { Text(stringResource(R.string.conclusao_aprovar_titulo)) },
                text = { Text(stringResource(R.string.conclusao_aprovar_texto, p?.nome.orEmpty(), p?.numeroRegistro.orEmpty())) },
                confirmButton = { TextButton(onClick = vm::aprovar) { Text(stringResource(R.string.conclusao_aprovar)) } },
                dismissButton = { TextButton(onClick = vm::fecharDialogo) { Text(stringResource(R.string.acao_cancelar)) } },
            )
        }
        null -> Unit
    }
}

@Composable
private fun DialogoTexto(titulo: String, inicial: String, onSalvar: (String) -> Unit, onCancelar: () -> Unit) {
    var texto by rememberSaveable(inicial) { mutableStateOf(inicial) }
    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text(titulo) },
        text = {
            OutlinedTextField(
                value = texto,
                onValueChange = { texto = it },
                label = { Text(stringResource(R.string.conclusao_texto_campo)) },
                minLines = 3,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(onClick = { onSalvar(texto) }, enabled = texto.isNotBlank()) { Text(stringResource(R.string.conclusao_salvar)) }
        },
        dismissButton = { TextButton(onClick = onCancelar) { Text(stringResource(R.string.acao_cancelar)) } },
    )
}

@Composable
private fun Aviso(texto: String, bloqueio: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (bloqueio) Icon(Icons.Filled.Lock, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.error)
        Text(
            texto,
            Modifier.padding(start = if (bloqueio) 4.dp else 0.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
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
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    )
}
