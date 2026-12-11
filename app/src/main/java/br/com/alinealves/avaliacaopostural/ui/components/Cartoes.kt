package br.com.alinealves.avaliacaopostural.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import br.com.alinealves.avaliacaopostural.domain.model.StatusAvaliacao
import br.com.alinealves.avaliacaopostural.ui.theme.Paleta

/** Cantos dos cartões e botões grandes do layout novo. */
val FormaCartao = RoundedCornerShape(16.dp)

/** Borda discreta dos cartões (#14495A sobre #0E3A47 precisa de um contorno leve para destacar). */
@Composable
fun bordaCartao(): BorderStroke = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)

/** Cartão padrão: fundo #14495A, cantos 16 dp, borda discreta; clicável quando [onClick] != null. */
@Composable
fun Cartao(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    conteudo: @Composable () -> Unit,
) {
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            shape = FormaCartao,
            color = Paleta.Cartao,
            border = bordaCartao(),
            content = conteudo,
        )
    } else {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = FormaCartao,
            color = Paleta.Cartao,
            border = bordaCartao(),
            content = conteudo,
        )
    }
}

/** Ícone dentro de um quadrado arredondado (botões grandes e cartões de navegação). */
@Composable
fun IconeQuadrado(icone: ImageVector, fundo: Color, cor: Color) {
    Surface(shape = RoundedCornerShape(10.dp), color = fundo, modifier = Modifier.size(40.dp)) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icone, contentDescription = null, tint = cor)
        }
    }
}

/** Botão principal grande (#BFE6E3) com "+" e subtítulo opcional: "Novo aluno", "Nova avaliação". */
@Composable
fun BotaoPrincipalGrande(
    titulo: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitulo: String? = null,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = 64.dp),
        shape = FormaCartao,
        color = Paleta.Destaque,
        contentColor = Paleta.Fundo,
    ) {
        LinhaCartao {
            IconeQuadrado(Icons.Filled.Add, fundo = Paleta.Fundo.copy(alpha = 0.12f), cor = Paleta.Fundo)
            Column(Modifier.weight(1f)) {
                Text(titulo, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                if (subtitulo != null) {
                    Text(subtitulo, style = MaterialTheme.typography.bodyMedium, color = Paleta.Fundo.copy(alpha = 0.75f))
                }
            }
        }
    }
}

/** Cartão com ícone, título, subtítulo e seta: leva a outra tela. */
@Composable
fun CartaoNavegacao(
    icone: ImageVector,
    titulo: String,
    subtitulo: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Cartao(modifier = modifier.heightIn(min = 64.dp), onClick = onClick) {
        LinhaCartao {
            IconeQuadrado(icone, fundo = Paleta.Grade.copy(alpha = 0.6f), cor = Paleta.Destaque)
            Column(Modifier.weight(1f)) {
                Text(titulo, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(subtitulo, style = MaterialTheme.typography.bodyMedium, color = Paleta.TextoSecundario)
            }
            Seta()
        }
    }
}

@Composable
fun LinhaCartao(conteudo: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        content = conteudo,
    )
}

@Composable
fun Seta() {
    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = Paleta.TextoSecundario)
}

/** Selo do status da avaliação: Rascunho (alerta), Em revisão (neutro), Aprovada (destaque). */
@Composable
fun SeloStatus(status: StatusAvaliacao) {
    val (fundo, cor) = when (status) {
        StatusAvaliacao.RASCUNHO -> Paleta.Alerta.copy(alpha = 0.18f) to Paleta.Alerta
        StatusAvaliacao.EM_REVISAO -> Paleta.Grade.copy(alpha = 0.7f) to Paleta.Texto
        StatusAvaliacao.APROVADA -> Paleta.Destaque.copy(alpha = 0.18f) to Paleta.Destaque
    }
    Surface(shape = RoundedCornerShape(8.dp), color = fundo, contentColor = cor) {
        Text(
            stringResource(Textos.status(status)),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}
