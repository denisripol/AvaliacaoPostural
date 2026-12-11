package br.com.alinealves.avaliacaopostural.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import br.com.alinealves.avaliacaopostural.R
import br.com.alinealves.avaliacaopostural.ui.theme.Paleta
import kotlin.math.max

/**
 * Fundo comum do cadastro e da abertura (docs/PROMPT_CADASTRO_E_ABERTURA.md, seção 0): gradiente vertical quase
 * preto, três brilhos verde-azulados, grade opcional (página 2 da abertura) e os arcos dourados dos cantos.
 * Tudo estático e desenhado atrás do conteúdo.
 */
fun Modifier.fundoDoxa(comGrade: Boolean = false): Modifier = drawWithCache {
    val w = size.width
    val h = size.height
    val vertical = Brush.verticalGradient(listOf(Paleta.BgTop, Paleta.BgMid, Paleta.BgBottom))
    val brilho = Paleta.Glow.copy(alpha = 0.5f)
    fun luz(cx: Float, cy: Float, raio: Float) =
        Brush.radialGradient(listOf(brilho, Color.Transparent), center = Offset(cx, cy), radius = raio)
    val brilhos = listOf(
        luz(w * 0.02f, h * 0.76f, max(w, h) * 0.38f), // esquerda, embaixo
        luz(w * 1.0f, h * 0.28f, max(w, h) * 0.32f),  // direita, no alto
        luz(w * 0.5f, h * 1.04f, max(w, h) * 0.30f),  // rodapé, centro
    )
    val passoGrade = 46.dp.toPx()
    val linhaGrade = 1.5.dp.toPx()
    val arcos = ArcosDourados(this)
    onDrawBehind {
        drawRect(vertical)
        brilhos.forEach { drawRect(it) }
        if (comGrade) {
            var x = 0f
            while (x <= w) {
                drawLine(Paleta.GridLine, Offset(x, 0f), Offset(x, h), linhaGrade)
                x += passoGrade
            }
            var y = 0f
            while (y <= h) {
                drawLine(Paleta.GridLine, Offset(0f, y), Offset(w, y), linhaGrade)
                y += passoGrade
            }
        }
        arcos.desenhar(this)
    }
}

/**
 * Dois pares de arcos paralelos: um saindo do canto superior esquerdo, outro do inferior direito.
 * Pontas esmaecidas (transparente → dourado → transparente), brilho leve (traço largo e translúcido por baixo).
 * Ficam bem encostados nos cantos (até ~37% da largura e ~15% da altura), fora da área de textos e campos.
 */
private class ArcosDourados(escopo: androidx.compose.ui.draw.CacheDrawScope) {
    private val principal = with(escopo) { 2.4.dp.toPx() }
    private val secundario = with(escopo) { 1.2.dp.toPx() }
    private val brilho = with(escopo) { 6.dp.toPx() }
    private val afastamento = with(escopo) { 9.dp.toPx() }
    private val w = escopo.size.width
    private val h = escopo.size.height

    // Cada arco: início numa borda, controle perto do canto, fim na outra borda.
    private fun arcoSuperior(d: Float) = Path().apply {
        moveTo(-d, h * 0.15f - d)
        quadraticTo(w * 0.04f - d, h * 0.035f - d, w * 0.37f - d, -d)
    }

    private fun arcoInferior(d: Float) = Path().apply {
        moveTo(w + d, h * 0.84f + d)
        quadraticTo(w * 0.96f + d, h * 0.965f + d, w * 0.55f + d, h + d)
    }

    private val superior = arcoSuperior(0f) to arcoSuperior(afastamento)
    private val inferior = arcoInferior(0f) to arcoInferior(afastamento)
    private val corSuperior = esmaecido(Offset(0f, h * 0.15f), Offset(w * 0.37f, 0f))
    private val corInferior = esmaecido(Offset(w, h * 0.84f), Offset(w * 0.55f, h))

    private fun esmaecido(de: Offset, ate: Offset) =
        Brush.linearGradient(
            0f to Color.Transparent,
            0.45f to Paleta.GoldArc,
            1f to Color.Transparent,
            start = de,
            end = ate,
        )

    fun desenhar(d: DrawScope) = with(d) {
        for ((par, cor) in listOf(superior to corSuperior, inferior to corInferior)) {
            drawPath(par.first, cor, alpha = 0.18f, style = Stroke(brilho, cap = StrokeCap.Round))
            drawPath(par.first, cor, style = Stroke(principal, cap = StrokeCap.Round))
            drawPath(par.second, cor, alpha = 0.7f, style = Stroke(secundario, cap = StrokeCap.Round))
        }
    }
}

/** Logo em texto: "DOXA" extra-bold branco com o último "A" dourado + "POSTURE" light espaçado. */
@Composable
fun LogoDoxa(modifier: Modifier = Modifier, tamanho: TextUnit = 30.sp) {
    val doxa = stringResource(R.string.abertura_logo_doxa)
    val posture = stringResource(R.string.abertura_logo_posture)
    Text(
        buildAnnotatedString {
            withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold, color = Color.White)) { append(doxa.dropLast(1)) }
            withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold, color = Paleta.Gold)) { append(doxa.takeLast(1)) }
            append(" ")
            withStyle(SpanStyle(fontWeight = FontWeight.Light, color = Color.White, letterSpacing = 0.08.em)) {
                append(posture)
            }
        },
        fontSize = tamanho,
        maxLines = 1,
        softWrap = false,
        modifier = modifier,
    )
}

/** Cabeçalho centralizado da abertura: logo, barra dourada vertical e botão de perfil. */
@Composable
fun CabecalhoDoxa(perfilIncompleto: Boolean, onAbrirPerfil: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LogoDoxa(tamanho = 28.sp)
        Spacer(Modifier.width(14.dp))
        Box(
            Modifier
                .width(2.dp)
                .height(40.dp)
                .background(Brush.verticalGradient(listOf(Color.Transparent, Paleta.Gold, Color.Transparent)))
        )
        Spacer(Modifier.width(14.dp))
        BotaoPerfil(
            incompleto = perfilIncompleto,
            onClick = onAbrirPerfil,
            tamanho = 48.dp,
            corBorda = Paleta.ProfileBorder,
        )
    }
}

/** Linha divisória dourada com as pontas transparentes e um brilho suave. */
@Composable
fun LinhaDourada(modifier: Modifier = Modifier) {
    Box(
        modifier
            .height(8.dp)
            .drawBehind {
                val cor = Brush.horizontalGradient(listOf(Color.Transparent, Paleta.Gold, Color.Transparent))
                val meio = size.height / 2f
                drawLine(cor, Offset(0f, meio), Offset(size.width, meio), strokeWidth = size.height, alpha = 0.12f)
                drawLine(cor, Offset(0f, meio), Offset(size.width, meio), strokeWidth = 2.dp.toPx())
            }
    )
}

/** Botão principal: pílula dourada de 60 dp, texto extra-bold espaçado e brilho dourado ao redor. */
@Composable
fun BotaoDourado(texto: String, onClick: () -> Unit, modifier: Modifier = Modifier, habilitado: Boolean = true) {
    val forma = RoundedCornerShape(percent = 50)
    Row(
        modifier
            .fillMaxWidth()
            .height(60.dp)
            .shadow(if (habilitado) 18.dp else 0.dp, forma, ambientColor = Paleta.Gold, spotColor = Paleta.Gold)
            .clip(forma)
            .background(Brush.verticalGradient(listOf(Paleta.BotaoTopo, Paleta.BotaoBase)))
            .alpha(if (habilitado) 1f else 0.45f)
            .clickable(enabled = habilitado, role = Role.Button, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "$texto  ›",
            color = Paleta.BotaoTexto,
            fontSize = 17.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.14.em,
            maxLines = 1,
        )
    }
}

/** Indicador de páginas: atual = pílula dourada; demais = ponto #2C6670. Tocar troca de página. */
@Composable
fun IndicadorPaginas(atual: Int, total: Int, onSelecionar: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(total) { i ->
            val descricao = pluralStringResource(R.plurals.abertura_pagina, i + 1, i + 1, total)
            Box(
                Modifier
                    .clip(CircleShape)
                    .clickable { onSelecionar(i) }
                    .semantics { contentDescription = descricao }
                    .padding(6.dp),
            ) {
                Box(
                    Modifier
                        .size(width = if (i == atual) 26.dp else 10.dp, height = 10.dp)
                        .background(if (i == atual) Paleta.Gold else Paleta.Grade, CircleShape)
                )
            }
        }
    }
}

/**
 * Estiliza a primeira ocorrência de [destaque] dentro de [texto] (já formatado com stringResource(id, destaque)).
 * Mantém a frase inteira em strings.xml, sem quebrá-la em pedaços soltos.
 */
fun textoComDestaque(
    texto: String,
    destaque: String,
    estilo: SpanStyle = SpanStyle(color = Paleta.GoldText, fontWeight = FontWeight.Bold),
): AnnotatedString = buildAnnotatedString {
    append(texto)
    val i = texto.indexOf(destaque)
    if (destaque.isNotEmpty() && i >= 0) addStyle(estilo, i, i + destaque.length)
}
