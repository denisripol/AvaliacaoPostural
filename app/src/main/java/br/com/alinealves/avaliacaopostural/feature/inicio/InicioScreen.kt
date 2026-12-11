package br.com.alinealves.avaliacaopostural.feature.inicio

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.alinealves.avaliacaopostural.R
import br.com.alinealves.avaliacaopostural.feature.profissional.PerfilProfissionalSheet
import br.com.alinealves.avaliacaopostural.ui.components.BotaoPrincipalGrande
import br.com.alinealves.avaliacaopostural.ui.components.CartaoNavegacao
import br.com.alinealves.avaliacaopostural.ui.components.fundoSimetrografo
import br.com.alinealves.avaliacaopostural.ui.theme.AvaliacaoPosturalTheme
import br.com.alinealves.avaliacaopostural.ui.theme.Paleta

@Composable
fun InicioRoute(
    onNovoAluno: () -> Unit,
    onAbrirAlunos: () -> Unit,
    viewModel: InicioViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var perfilAberto by rememberSaveable { mutableStateOf(false) }
    InicioScreen(
        state = state,
        onAbrirPerfil = { perfilAberto = true },
        onNovoAluno = onNovoAluno,
        onAbrirAlunos = onAbrirAlunos,
    )
    if (perfilAberto) {
        PerfilProfissionalSheet(onFechar = { perfilAberto = false })
    }
}

/**
 * Tela inicial: fundo estático de simetrógrafo, saudação, ícone de perfil (ponto laranja = perfil incompleto)
 * e dois botões grandes no rodapé, na área do polegar.
 */
@Composable
fun InicioScreen(
    state: InicioUiState,
    onAbrirPerfil: () -> Unit,
    onNovoAluno: () -> Unit,
    onAbrirAlunos: () -> Unit,
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Paleta.Fundo)
            .fundoSimetrografo(comFigura = true)
            .safeDrawingPadding()
            .padding(horizontal = 24.dp)
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(top = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    stringResource(R.string.inicio_subtitulo) + " · " + (
                        state.primeiroNome?.let { stringResource(R.string.inicio_ola, it) }
                            ?: stringResource(R.string.inicio_ola_sem_nome)
                        ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Paleta.TextoSecundario,
                )
            }
            IconePerfil(incompleto = !state.perfilCompleto, onClick = onAbrirPerfil)
        }

        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = 16.dp),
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
                    else -> pluralStringResource(R.plurals.inicio_total_alunos, state.totalAlunos, state.totalAlunos)
                },
                onClick = onAbrirAlunos,
            )
        }
    }
}

@Composable
private fun IconePerfil(incompleto: Boolean, onClick: () -> Unit) {
    val descricao = stringResource(if (incompleto) R.string.inicio_perfil_incompleto else R.string.inicio_perfil)
    Box {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .size(48.dp)
                .background(Paleta.Cartao, CircleShape)
                .border(1.dp, Paleta.Grade, CircleShape),
        ) {
            Icon(Icons.Outlined.Person, contentDescription = descricao, tint = Paleta.Destaque)
        }
        if (incompleto) {
            Spacer(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 2.dp, end = 2.dp)
                    .size(10.dp)
                    .background(Paleta.Alerta, CircleShape)
            )
        }
    }
}

@Preview(widthDp = 360, heightDp = 760)
@Composable
private fun InicioPreview() {
    AvaliacaoPosturalTheme {
        InicioScreen(
            state = InicioUiState(carregando = false, totalAlunos = 3, perfilCompleto = false),
            onAbrirPerfil = {},
            onNovoAluno = {},
            onAbrirAlunos = {},
        )
    }
}
