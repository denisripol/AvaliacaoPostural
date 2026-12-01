package br.com.alinealves.avaliacaopostural.feature.avaliacao.laudo

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.alinealves.avaliacaopostural.R
import br.com.alinealves.avaliacaopostural.domain.laudo.ArquivoLaudo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun LaudoRoute(
    avaliacaoId: Long,
    onVoltar: () -> Unit,
    viewModel: LaudoViewModel = hiltViewModel<LaudoViewModel, LaudoViewModel.Factory>(
        key = "laudo-$avaliacaoId",
        creationCallback = { it.create(avaliacaoId) },
    ),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val escopo = rememberCoroutineScope()
    val salvar = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(MIME_PDF)) { destino ->
        val origem = state.arquivo ?: return@rememberLauncherForActivityResult
        if (destino == null) return@rememberLauncherForActivityResult
        escopo.launch { viewModel.exportado(copiar(context, origem, destino)) }
    }
    LaudoScreen(
        state = state,
        vm = viewModel,
        onVoltar = onVoltar,
        onCompartilhar = { a -> if (!compartilhar(context, a)) viewModel.exportado(false) },
        onAbrir = { a -> if (!abrir(context, a)) viewModel.exportado(false) },
        onSalvar = { a -> salvar.launch(a.nomeSugerido) },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LaudoScreen(
    state: LaudoUiState,
    vm: LaudoViewModel,
    onVoltar: () -> Unit,
    onCompartilhar: (ArquivoLaudo) -> Unit,
    onAbrir: (ArquivoLaudo) -> Unit,
    onSalvar: (ArquivoLaudo) -> Unit,
) {
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    LaunchedEffect(state.erro) {
        val e = state.erro ?: return@LaunchedEffect
        snackbar.showSnackbar(
            resources.getString(
                when (e) {
                    ErroLaudo.NAO_APROVADA -> R.string.laudo_erro_nao_aprovada
                    ErroLaudo.NAO_ENCONTRADA -> R.string.fotos_nao_encontrada
                    ErroLaudo.FALHA -> R.string.laudo_erro_falha
                    ErroLaudo.EXPORTACAO -> R.string.laudo_erro_exportar
                }
            )
        )
        vm.erroExibido()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.laudo_titulo)) },
                navigationIcon = {
                    IconButton(onClick = onVoltar) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.acao_voltar))
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.laudo_explicacao), style = MaterialTheme.typography.bodyMedium)
            Opcao(
                titulo = stringResource(R.string.laudo_borrar_rosto),
                detalhe = stringResource(R.string.laudo_borrar_rosto_detalhe),
                marcado = state.opcoes.borrarRosto,
                habilitado = !state.gerando,
            ) { vm.alterarOpcoes(state.opcoes.copy(borrarRosto = it)) }
            Opcao(
                titulo = stringResource(R.string.laudo_incluir_capturas),
                detalhe = null,
                marcado = state.opcoes.incluirCapturas,
                habilitado = !state.gerando,
            ) { vm.alterarOpcoes(state.opcoes.copy(incluirCapturas = it)) }

            Button(onClick = vm::gerar, enabled = !state.gerando, modifier = Modifier.fillMaxWidth()) {
                if (state.gerando) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                else Text(stringResource(R.string.laudo_gerar))
            }

            state.arquivo?.let { a ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.laudo_pronto, a.nomeSugerido, a.paginas), style = MaterialTheme.typography.titleSmall)
                        FilledTonalButton(onClick = { onAbrir(a) }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.laudo_abrir)) }
                        FilledTonalButton(onClick = { onCompartilhar(a) }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.laudo_compartilhar)) }
                        OutlinedButton(onClick = { onSalvar(a) }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.laudo_salvar)) }
                        if (state.salvo) Text(stringResource(R.string.laudo_salvo), style = MaterialTheme.typography.bodySmall)
                        Text(stringResource(R.string.laudo_aviso_dados), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun Opcao(titulo: String, detalhe: String?, marcado: Boolean, habilitado: Boolean, onMudar: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(titulo, style = MaterialTheme.typography.bodyLarge)
            detalhe?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        Switch(checked = marcado, onCheckedChange = onMudar, enabled = habilitado)
    }
}

private const val MIME_PDF = "application/pdf"

private fun uri(context: Context, a: ArquivoLaudo): Uri =
    FileProvider.getUriForFile(context, "${context.packageName}.arquivos", File(a.caminhoAbsoluto))

/** O app escolhido recebe permissão de leitura só deste arquivo, temporariamente. */
private fun compartilhar(context: Context, a: ArquivoLaudo): Boolean {
    val envio = Intent(Intent.ACTION_SEND)
        .setType(MIME_PDF)
        .putExtra(Intent.EXTRA_STREAM, uri(context, a))
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    return iniciar(context, Intent.createChooser(envio, null))
}

private fun abrir(context: Context, a: ArquivoLaudo): Boolean = iniciar(
    context,
    Intent(Intent.ACTION_VIEW).setDataAndType(uri(context, a), MIME_PDF).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
)

private fun iniciar(context: Context, intent: Intent): Boolean = try {
    context.startActivity(intent)
    true
} catch (_: ActivityNotFoundException) {
    false
}

/** Copia o PDF para o local escolhido pelo profissional (Storage Access Framework). */
private suspend fun copiar(context: Context, a: ArquivoLaudo, destino: Uri): Boolean = withContext(Dispatchers.IO) {
    runCatching {
        context.contentResolver.openOutputStream(destino)?.use { saida ->
            File(a.caminhoAbsoluto).inputStream().use { it.copyTo(saida) }
        } ?: error("destino indisponível")
    }.isSuccess
}
