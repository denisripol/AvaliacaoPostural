package br.com.alinealves.avaliacaopostural.feature.inicio

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.alinealves.avaliacaopostural.R
import br.com.alinealves.avaliacaopostural.feature.profissional.PerfilProfissionalSheet
import br.com.alinealves.avaliacaopostural.ui.components.BotaoPerfil
import br.com.alinealves.avaliacaopostural.ui.components.fundoAbertura
import br.com.alinealves.avaliacaopostural.ui.theme.AvaliacaoPosturalTheme
import br.com.alinealves.avaliacaopostural.ui.theme.Paleta

@Composable
fun AberturaRoute(
    onIniciar: () -> Unit,
    viewModel: InicioViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var perfilAberto by rememberSaveable { mutableStateOf(false) }
    AberturaScreen(state = state, onAbrirPerfil = { perfilAberto = true }, onIniciar = onIniciar)
    if (perfilAberto) {
        PerfilProfissionalSheet(onFechar = { perfilAberto = false })
    }
}

/**
 * Primeira tela do app (docs/layout_abertura_doxa_posture.png): logo, saudação, símbolo do app dentro de
 * cantoneiras, botão dourado "Iniciar avaliação" e rodapé. Estática.
 *
 * Em telas baixas só o quadro central encolhe (peso 1 na coluna); textos e botão mantêm o tamanho.
 */
@Composable
fun AberturaScreen(
    state: InicioUiState,
    onAbrirPerfil: () -> Unit,
    onIniciar: () -> Unit,
) {
    CompositionLocalProvider(LocalContentColor provides Paleta.Texto) {
        Column(
            Modifier
                .fillMaxSize()
                .fundoAbertura()
                .safeDrawingPadding()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Logo(Modifier.weight(1f))
                BotaoPerfil(incompleto = !state.perfilCompleto, onClick = onAbrirPerfil)
            }

            Spacer(Modifier.height(28.dp))
            Text(
                state.primeiroNome?.let { stringResource(R.string.inicio_ola, it) }
                    ?: stringResource(R.string.inicio_ola_sem_nome),
                fontSize = 25.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                stringResource(R.string.abertura_boas_vindas),
                fontSize = 16.sp,
                lineHeight = 22.sp,
                color = Paleta.TextoClaro,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 16.dp),
            )

            QuadroSimbolo(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 20.dp)
            )

            BotaoIniciar(onIniciar)
            Spacer(Modifier.height(24.dp))
            Rodape()
            Spacer(Modifier.height(16.dp))
        }
    }
}

/** "DOXA" em negrito com o último "A" dourado, seguido de "POSTURE" em fonte fina. */
@Composable
private fun Logo(modifier: Modifier = Modifier) {
    val doxa = stringResource(R.string.abertura_logo_doxa)
    val posture = stringResource(R.string.abertura_logo_posture)
    Text(
        buildAnnotatedString {
            withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Paleta.Texto)) { append(doxa.dropLast(1)) }
            withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Paleta.Gold)) { append(doxa.takeLast(1)) }
            append(" ")
            withStyle(SpanStyle(fontWeight = FontWeight.Light, color = Paleta.Texto)) { append(posture) }
        },
        fontSize = 28.sp,
        maxLines = 1,
        softWrap = false,
        modifier = modifier,
    )
}

/** Quadro quadrado (o maior que cabe) com quatro cantoneiras e o símbolo do app no centro. */
@Composable
private fun QuadroSimbolo(modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val lado = min(maxWidth, maxHeight)
        Box(Modifier.size(lado), contentAlignment = Alignment.Center) {
            Image(
                painter = painterResource(R.drawable.simbolo_postural),
                contentDescription = null,
                // O PNG tem ~25% de margem transparente: ampliar para o desenho ocupar a maior parte do quadro.
                modifier = Modifier
                    .fillMaxSize()
                    .scale(ESCALA_SIMBOLO),
            )
            Canvas(Modifier.fillMaxSize()) {
                val traco = 3.dp.toPx()
                val m = traco / 2f
                val braco = size.minDimension * 0.11f
                val raio = 6.dp.toPx()
                val w = size.width
                val h = size.height
                val estilo = Stroke(width = traco, cap = StrokeCap.Round, join = StrokeJoin.Round)
                // Cada canto: vértice e direções dos dois braços do "L".
                listOf(
                    Triple(Offset(m, m), 1f, 1f),
                    Triple(Offset(w - m, m), -1f, 1f),
                    Triple(Offset(m, h - m), 1f, -1f),
                    Triple(Offset(w - m, h - m), -1f, -1f),
                ).forEach { (v, dx, dy) ->
                    val path = Path().apply {
                        moveTo(v.x, v.y + dy * braco)
                        lineTo(v.x, v.y + dy * raio)
                        quadraticTo(v.x, v.y, v.x + dx * raio, v.y)
                        lineTo(v.x + dx * braco, v.y)
                    }
                    drawPath(path, Paleta.Cantoneira, style = estilo)
                }
            }
        }
    }
}

private const val ESCALA_SIMBOLO = 1.3f

@Composable
private fun BotaoIniciar(onClick: () -> Unit) {
    val forma = RoundedCornerShape(18.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .height(62.dp)
            .shadow(14.dp, forma, ambientColor = Paleta.Gold, spotColor = Paleta.Gold)
            .clip(forma)
            .background(Brush.horizontalGradient(listOf(Paleta.GoldLight, Paleta.GoldDark)))
            .clickable(role = Role.Button, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.abertura_iniciar),
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            color = Paleta.Background,
        )
        Spacer(Modifier.width(12.dp))
        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = Paleta.Background)
    }
}

/** Linhas douradas com o troféu no meio e a frase em duas linhas (a segunda dourada). */
@Composable
private fun Rodape() {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LinhaDourada(Modifier.weight(1f))
            Icon(
                painterResource(R.drawable.ic_trofeu),
                contentDescription = null,
                tint = Paleta.Gold,
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .size(30.dp),
            )
            LinhaDourada(Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        Text(
            stringResource(R.string.abertura_rodape_1),
            fontSize = 15.sp,
            color = Paleta.TextoClaro,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.abertura_rodape_2),
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = Paleta.Gold,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun LinhaDourada(modifier: Modifier) {
    Box(
        modifier
            .height(1.5.dp)
            .background(Paleta.Gold)
    )
}

@Preview(widthDp = 360, heightDp = 760)
@Composable
private fun AberturaPreview() {
    AvaliacaoPosturalTheme {
        AberturaScreen(state = InicioUiState(carregando = false, perfilCompleto = false), onAbrirPerfil = {}, onIniciar = {})
    }
}

@Preview(widthDp = 320, heightDp = 560, name = "Tela pequena")
@Composable
private fun AberturaPequenaPreview() {
    AvaliacaoPosturalTheme {
        AberturaScreen(state = InicioUiState(carregando = false, primeiroNome = "Paula"), onAbrirPerfil = {}, onIniciar = {})
    }
}
