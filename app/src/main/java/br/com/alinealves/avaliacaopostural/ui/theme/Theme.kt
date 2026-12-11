package br.com.alinealves.avaliacaopostural.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/**
 * Tema escuro fixo: não segue o tema do sistema nem a cor dinâmica do Android 12+.
 * Tons intermediários (contêineres, superfícies) são misturas das cores da [Paleta].
 */
private val Esquema = darkColorScheme(
    primary = Paleta.Destaque,
    onPrimary = Paleta.Fundo,
    primaryContainer = Paleta.Destaque,
    onPrimaryContainer = Paleta.Fundo,
    inversePrimary = Paleta.Fundo,
    secondary = Paleta.TextoSecundario,
    onSecondary = Paleta.Fundo,
    secondaryContainer = Paleta.Grade,
    onSecondaryContainer = Paleta.Texto,
    tertiary = Paleta.Alerta,
    onTertiary = Paleta.Texto,
    tertiaryContainer = lerp(Paleta.Cartao, Paleta.Alerta, 0.35f),
    onTertiaryContainer = Paleta.Texto,
    error = Paleta.Alerta,
    onError = Paleta.Texto,
    errorContainer = lerp(Paleta.Cartao, Paleta.Alerta, 0.35f),
    onErrorContainer = Paleta.Texto,
    background = Paleta.Fundo,
    onBackground = Paleta.Texto,
    surface = Paleta.Fundo,
    onSurface = Paleta.Texto,
    surfaceVariant = Paleta.Cartao,
    onSurfaceVariant = Paleta.TextoSecundario,
    surfaceTint = Color.Transparent,
    inverseSurface = Paleta.Texto,
    inverseOnSurface = Paleta.Fundo,
    outline = Paleta.Grade,
    outlineVariant = lerp(Paleta.Cartao, Paleta.Grade, 0.5f),
    scrim = Color.Black,
    surfaceBright = lerp(Paleta.Cartao, Paleta.Grade, 0.5f),
    surfaceDim = Paleta.Fundo,
    surfaceContainerLowest = Paleta.Fundo,
    surfaceContainerLow = lerp(Paleta.Fundo, Paleta.Cartao, 0.5f),
    surfaceContainer = Paleta.Cartao,
    surfaceContainerHigh = Paleta.Cartao,
    surfaceContainerHighest = lerp(Paleta.Cartao, Paleta.Grade, 0.35f),
)

@Composable
fun AvaliacaoPosturalTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = Esquema,
        typography = Typography,
        content = content,
    )
}
