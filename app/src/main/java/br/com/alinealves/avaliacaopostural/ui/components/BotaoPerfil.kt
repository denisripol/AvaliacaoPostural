package br.com.alinealves.avaliacaopostural.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import br.com.alinealves.avaliacaopostural.R
import br.com.alinealves.avaliacaopostural.ui.theme.Paleta

/** Botão circular do perfil profissional; ponto dourado quando o perfil está [incompleto]. */
@Composable
fun BotaoPerfil(
    incompleto: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tamanho: Dp = 50.dp,
    corBorda: Color = Paleta.Grade,
) {
    val descricao = stringResource(if (incompleto) R.string.inicio_perfil_incompleto else R.string.inicio_perfil)
    Box(modifier) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .size(tamanho)
                .border(1.5.dp, corBorda, CircleShape),
        ) {
            Icon(Icons.Outlined.Person, contentDescription = descricao, tint = Paleta.Texto)
        }
        if (incompleto) {
            Spacer(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 1.dp, end = 1.dp)
                    .size(11.dp)
                    .background(Paleta.Gold, CircleShape)
            )
        }
    }
}
