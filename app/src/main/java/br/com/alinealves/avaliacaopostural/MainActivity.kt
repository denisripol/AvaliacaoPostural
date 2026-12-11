package br.com.alinealves.avaliacaopostural

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import br.com.alinealves.avaliacaopostural.navigation.AppNavigation
import br.com.alinealves.avaliacaopostural.ui.theme.AvaliacaoPosturalTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Tema escuro fixo: ícones claros nas barras do sistema, independentemente do tema do aparelho.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            AvaliacaoPosturalTheme {
                AppNavigation()
            }
        }
    }
}
