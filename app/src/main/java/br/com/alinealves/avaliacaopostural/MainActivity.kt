package br.com.alinealves.avaliacaopostural

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import br.com.alinealves.avaliacaopostural.navigation.AppNavigation
import br.com.alinealves.avaliacaopostural.ui.theme.AvaliacaoPosturalTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AvaliacaoPosturalTheme {
                AppNavigation()
            }
        }
    }
}
