package br.com.alinealves.avaliacaopostural.feature.inicio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.alinealves.avaliacaopostural.R
import br.com.alinealves.avaliacaopostural.feature.profissional.PerfilProfissionalSheet
import br.com.alinealves.avaliacaopostural.ui.components.BotaoPerfil
import br.com.alinealves.avaliacaopostural.ui.components.BotaoPrincipalGrande
import br.com.alinealves.avaliacaopostural.ui.components.CartaoNavegacao
import br.com.alinealves.avaliacaopostural.ui.components.fundoAbertura
import br.com.alinealves.avaliacaopostural.ui.theme.AvaliacaoPosturalTheme
import br.com.alinealves.avaliacaopostural.ui.theme.Paleta

@Composable
fun AvaliacoesRoute(
    onVoltar: () -> Unit,
    onNovoAluno: () -> Unit,
    onAbrirAlunos: () -> Unit,
    viewModel: InicioViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var perfilAberto by rememberSaveable { mutableStateOf(false) }
    AvaliacoesScreen(
        state = state,
        onVoltar = onVoltar,
        onAbrirPerfil = { perfilAberto = true },
        onNovoAluno = onNovoAluno,
        onAbrirAlunos = onAbrirAlunos,
    )
    if (perfilAberto) {
        PerfilProfissionalSheet(onFechar = { perfilAberto = false })
    }
}

/**
 * Avaliações (a antiga tela inicial), aberta por "Iniciar avaliação": fundo da Abertura com a grade suave,
 * texto de apoio e os dois botões grandes no rodapé, na área do polegar.
 */
@Composable
fun AvaliacoesScreen(
    state: InicioUiState,
    onVoltar: () -> Unit,
    onAbrirPerfil: () -> Unit,
    onNovoAluno: () -> Unit,
    onAbrirAlunos: () -> Unit,
) {
    CompositionLocalProvider(LocalContentColor provides Paleta.Texto) {
        Column(
            Modifier
                .fillMaxSize()
                .fundoAbertura(alfaGrade = ALFA_GRADE)
                .safeDrawingPadding()
                .padding(horizontal = 24.dp),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onVoltar) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.acao_voltar))
                }
                Spacer(Modifier.width(4.dp))
                Text(
                    stringResource(R.string.avaliacoes_titulo),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                BotaoPerfil(incompleto = !state.perfilCompleto, onClick = onAbrirPerfil)
            }
            Spacer(Modifier.height(32.dp))
            Text(
                stringResource(R.string.avaliacoes_apoio),
                style = MaterialTheme.typography.bodyLarge,
                lineHeight = 24.sp,
                color = Paleta.TextoSecundario,
            )
            Spacer(Modifier.weight(1f))
            Column(
                Modifier.padding(top = 24.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                BotaoPrincipalGrande(
                    titulo = stringResource(R.string.alunos_novo),
                    subtitulo = stringResource(R.string.inicio_novo_aluno_apoio),
                    onClick = onNovoAluno,
                )
                CartaoNavegacao(
                    icone = Icons.AutoMirrored.Filled.List,
                    titulo = stringResource(R.string.inicio_alunos),
                    subtitulo = when {
                        state.carregando -> ""
                        state.totalAlunos == 0 -> stringResource(R.string.inicio_sem_alunos)
                        else -> pluralStringResource(
                            R.plurals.inicio_total_alunos,
                            state.totalAlunos,
                            state.totalAlunos,
                        )
                    },
                    onClick = onAbrirAlunos,
                )
            }
        }
    }
}

/** Grade mais suave que a da Abertura. */
private const val ALFA_GRADE = 0.35f

@Preview(widthDp = 360, heightDp = 760)
@Composable
private fun AvaliacoesPreview() {
    AvaliacaoPosturalTheme {
        AvaliacoesScreen(
            state = InicioUiState(carregando = false, totalAlunos = 3, perfilCompleto = false),
            onVoltar = {},
            onAbrirPerfil = {},
            onNovoAluno = {},
            onAbrirAlunos = {},
        )
    }
}
