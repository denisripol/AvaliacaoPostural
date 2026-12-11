package br.com.alinealves.avaliacaopostural.feature.profissional

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.alinealves.avaliacaopostural.R
import br.com.alinealves.avaliacaopostural.ui.components.BotaoDourado
import br.com.alinealves.avaliacaopostural.ui.components.LinhaDourada
import br.com.alinealves.avaliacaopostural.ui.components.LogoDoxa
import br.com.alinealves.avaliacaopostural.ui.components.fundoDoxa
import br.com.alinealves.avaliacaopostural.ui.components.textoComDestaque
import br.com.alinealves.avaliacaopostural.ui.theme.AvaliacaoPosturalTheme
import br.com.alinealves.avaliacaopostural.ui.theme.Paleta

/** Cadastro do profissional no 1º acesso (sem perfil gravado). Ao concluir, [onConcluido] leva à abertura. */
@Composable
fun CadastroProfissionalRoute(
    onConcluido: () -> Unit,
    viewModel: PerfilProfissionalViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.concluido) {
        if (state.concluido) onConcluido()
    }
    CadastroProfissionalScreen(state = state, acoes = viewModel.acoes(), onConcluir = viewModel::salvar)
}

/**
 * Tela 0 (docs/tela0_cadastro.png). O conteúdo rola; o botão fica fixo embaixo e sobe com o teclado
 * (imePadding na raiz), então continua acessível enquanto se digita.
 */
@Composable
fun CadastroProfissionalScreen(
    state: PerfilProfissionalUiState,
    acoes: AcoesPerfil,
    onConcluir: () -> Unit,
) {
    CompositionLocalProvider(LocalContentColor provides Paleta.Texto) {
        Column(
            Modifier
                .fillMaxSize()
                .fundoDoxa()
                .safeDrawingPadding()
                .imePadding()
                .padding(horizontal = 28.dp),
        ) {
            if (state.carregando) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Paleta.Gold)
                }
                return@Column
            }
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(28.dp))
                LogoDoxa()
                Spacer(Modifier.height(40.dp))
                val destaque = stringResource(R.string.cadastro_titulo_destaque)
                Text(
                    textoComDestaque(stringResource(R.string.cadastro_titulo, destaque), destaque),
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                LinhaDourada(
                    Modifier
                        .fillMaxWidth(0.62f)
                        .padding(vertical = 14.dp)
                )
                Text(
                    stringResource(R.string.cadastro_apoio),
                    fontSize = 17.sp,
                    lineHeight = 24.sp,
                    color = Paleta.TextoClaro,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(16.dp))
                FormularioProfissional(state, acoes, Modifier.fillMaxWidth())
                Text(
                    stringResource(R.string.cadastro_alterar_depois),
                    fontSize = 14.sp,
                    color = Paleta.TextoSecundario,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 14.dp, bottom = 20.dp),
                )
            }
            BotaoDourado(
                texto = stringResource(R.string.cadastro_concluir),
                onClick = onConcluir,
                habilitado = state.podeConcluir,
                modifier = Modifier.padding(top = 8.dp, bottom = 16.dp),
            )
        }
    }
}

@Preview(widthDp = 380, heightDp = 860)
@Composable
private fun CadastroPreview() {
    AvaliacaoPosturalTheme {
        CadastroProfissionalScreen(state = PerfilProfissionalUiState(carregando = false), acoes = AcoesPerfil(), onConcluir = {})
    }
}
