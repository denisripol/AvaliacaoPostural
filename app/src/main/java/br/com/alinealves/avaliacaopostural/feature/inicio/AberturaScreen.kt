package br.com.alinealves.avaliacaopostural.feature.inicio

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.alinealves.avaliacaopostural.R
import br.com.alinealves.avaliacaopostural.feature.profissional.PerfilProfissionalSheet
import br.com.alinealves.avaliacaopostural.ui.components.BonecoGirando
import br.com.alinealves.avaliacaopostural.ui.components.BotaoDourado
import br.com.alinealves.avaliacaopostural.ui.components.CabecalhoDoxa
import br.com.alinealves.avaliacaopostural.ui.components.IndicadorPaginas
import br.com.alinealves.avaliacaopostural.ui.components.LinhaDourada
import br.com.alinealves.avaliacaopostural.ui.components.MedalhaDourada
import br.com.alinealves.avaliacaopostural.ui.components.fundoDoxa
import br.com.alinealves.avaliacaopostural.ui.components.textoComDestaque
import br.com.alinealves.avaliacaopostural.ui.theme.AvaliacaoPosturalTheme
import br.com.alinealves.avaliacaopostural.ui.theme.Paleta
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
fun AberturaRoute(
    onIniciar: () -> Unit,
    viewModel: InicioViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var perfilAberto by rememberSaveable { mutableStateOf(false) }
    // Salvo com a entrada da navegação: ao voltar de Avaliações, a abertura reaparece na página 2.
    val pagerState = rememberPagerState(pageCount = { TOTAL_PAGINAS })
    AberturaScreen(
        state = state,
        pagerState = pagerState,
        onAbrirPerfil = { perfilAberto = true },
        onIniciar = onIniciar,
    )
    if (perfilAberto) {
        PerfilProfissionalSheet(onFechar = { perfilAberto = false })
    }
}

/**
 * Abertura em 2 páginas (docs/tela1_ola_profissional.png e docs/tela2_iniciar_avaliacao.png), com virada
 * de página "como livro": a folha gira em torno da borda (esquerda para a que sai, direita para a que entra),
 * acompanhando o dedo; o pager completa com snap ao soltar. O indicador também troca de página.
 */
@Composable
fun AberturaScreen(
    state: InicioUiState,
    pagerState: PagerState,
    onAbrirPerfil: () -> Unit,
    onIniciar: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    CompositionLocalProvider(LocalContentColor provides Paleta.Texto) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { pagina ->
                Box(
                    Modifier
                        .fillMaxSize()
                        .folhaDeLivro(pagerState, pagina)
                ) {
                    when (pagina) {
                        0 -> PaginaBoasVindas(state, onAbrirPerfil)
                        else -> PaginaIniciar(state, onAbrirPerfil, onIniciar)
                    }
                }
            }
            IndicadorPaginas(
                atual = pagerState.currentPage,
                total = TOTAL_PAGINAS,
                onSelecionar = { scope.launch { pagerState.animateScrollToPage(it) } },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 10.dp),
            )
        }
    }
}

/**
 * Efeito de folha virando: anula o deslize do pager (a página fica no lugar) e gira em Y em torno da borda,
 * até 90°, com leve escurecimento proporcional ao giro.
 * deslocamento > 0 = página à esquerda da atual (saindo); < 0 = à direita (entrando).
 */
private fun Modifier.folhaDeLivro(pagerState: PagerState, pagina: Int): Modifier {
    fun deslocamento() = (pagerState.currentPage - pagina) + pagerState.currentPageOffsetFraction
    return graphicsLayer {
        val d = deslocamento().coerceIn(-1f, 1f)
        translationX = d * size.width
        transformOrigin = if (d >= 0f) TransformOrigin(0f, 0.5f) else TransformOrigin(1f, 0.5f)
        rotationY = -90f * d
        cameraDistance = 12f * density
        alpha = if (abs(d) >= 1f) 0f else 1f
    }.drawWithContent {
        drawContent()
        val virada = abs(deslocamento()).coerceIn(0f, 1f)
        if (virada > 0f) drawRect(Color.Black, alpha = ESCURECIMENTO_MAX * virada)
    }
}

/** Estrutura comum das páginas: fundo, áreas seguras, cabeçalho e espaço para o indicador embaixo. */
@Composable
private fun Pagina(
    comGrade: Boolean,
    state: InicioUiState,
    onAbrirPerfil: () -> Unit,
    conteudo: @Composable ColumnScope.() -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .fundoDoxa(comGrade = comGrade)
            .safeDrawingPadding()
            .padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CabecalhoDoxa(
            perfilIncompleto = !state.perfilCompleto,
            onAbrirPerfil = onAbrirPerfil,
            modifier = Modifier.padding(top = 20.dp),
        )
        conteudo()
        Spacer(Modifier.height(ESPACO_INDICADOR))
    }
}

/** Página 1: saudação e textos, centralizados na vertical abaixo do cabeçalho (rolam se não couberem). */
@Composable
private fun PaginaBoasVindas(state: InicioUiState, onAbrirPerfil: () -> Unit) {
    Pagina(comGrade = false, state = state, onAbrirPerfil = onAbrirPerfil) {
        BoxWithConstraints(
            Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = maxHeight),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val nome = stringResource(
                    R.string.abertura_ola_nome,
                    state.nomeSaudacao ?: stringResource(R.string.abertura_ola_sem_nome),
                )
                Text(
                    textoComDestaque(stringResource(R.string.abertura_ola, nome), nome),
                    fontSize = 42.sp,
                    lineHeight = 48.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag(TAG_SAUDACAO),
                )
                LinhaDourada(
                    Modifier
                        .fillMaxWidth(0.62f)
                        .padding(vertical = 18.dp)
                )
                val marca = stringResource(R.string.abertura_bem_vindo_destaque)
                Texto(
                    textoComDestaque(
                        stringResource(R.string.abertura_bem_vindo, marca),
                        marca,
                        SpanStyle(color = Color.White, fontWeight = FontWeight.Bold),
                    ),
                )
                Spacer(Modifier.height(20.dp))
                val plataforma = stringResource(R.string.abertura_plataforma_destaque)
                Texto(textoComDestaque(stringResource(R.string.abertura_plataforma, plataforma), plataforma))
                LinhaDourada(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 26.dp)
                )
                val compromisso = stringResource(R.string.abertura_compromisso_destaque)
                Texto(textoComDestaque(stringResource(R.string.abertura_compromisso, compromisso), compromisso))
            }
        }
    }
}

@Composable
private fun Texto(texto: AnnotatedString) {
    Text(texto, fontSize = 19.sp, lineHeight = 28.sp, color = Paleta.TextoClaro, textAlign = TextAlign.Center)
}

/**
 * Página 2: grade, boneco girando (encolhe primeiro em telas pequenas), medalha, frases e "Iniciar avaliação".
 * Nada entre o boneco e a linha da medalha.
 */
@Composable
private fun PaginaIniciar(state: InicioUiState, onAbrirPerfil: () -> Unit, onIniciar: () -> Unit) {
    Pagina(comGrade = true, state = state, onAbrirPerfil = onAbrirPerfil) {
        BonecoGirando(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(vertical = 20.dp)
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            LinhaDourada(Modifier.weight(1f))
            MedalhaDourada(
                Modifier
                    .padding(horizontal = 16.dp)
                    .size(42.dp)
            )
            LinhaDourada(Modifier.weight(1f))
        }
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.abertura_frase_1), fontSize = 19.sp, color = Paleta.TextoClaro)
        Text(stringResource(R.string.abertura_frase_2), fontSize = 19.sp, color = Paleta.TextoClaro)
        Text(
            stringResource(R.string.abertura_frase_3),
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = Paleta.GoldText,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(20.dp))
        BotaoDourado(texto = stringResource(R.string.abertura_iniciar), onClick = onIniciar)
    }
}

const val TAG_SAUDACAO = "abertura_saudacao"
private const val TOTAL_PAGINAS = 2
private const val ESCURECIMENTO_MAX = 0.45f
private val ESPACO_INDICADOR = 44.dp

@Preview(widthDp = 380, heightDp = 830, name = "Página 1")
@Composable
private fun AberturaPagina1Preview() {
    AvaliacaoPosturalTheme {
        AberturaScreen(
            state = InicioUiState(carregando = false, nomeSaudacao = "Marina", perfilCompleto = false),
            pagerState = rememberPagerState { TOTAL_PAGINAS },
            onAbrirPerfil = {},
            onIniciar = {},
        )
    }
}

@Preview(widthDp = 380, heightDp = 830, name = "Página 2")
@Composable
private fun AberturaPagina2Preview() {
    AvaliacaoPosturalTheme {
        AberturaScreen(
            state = InicioUiState(carregando = false, nomeSaudacao = "Marina"),
            pagerState = rememberPagerState(initialPage = 1) { TOTAL_PAGINAS },
            onAbrirPerfil = {},
            onIniciar = {},
        )
    }
}

@Preview(widthDp = 320, heightDp = 560, name = "Tela pequena")
@Composable
private fun AberturaPequenaPreview() {
    AvaliacaoPosturalTheme {
        AberturaScreen(
            state = InicioUiState(carregando = false, nomeSaudacao = "Marina"),
            pagerState = rememberPagerState(initialPage = 1) { TOTAL_PAGINAS },
            onAbrirPerfil = {},
            onIniciar = {},
        )
    }
}
