package br.com.alinealves.avaliacaopostural.ui.components

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import br.com.alinealves.avaliacaopostural.data.imagem.CarregadorImagens
import br.com.alinealves.avaliacaopostural.data.recorte.CarregadorRecortes
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface ImagensEntryPoint {
    fun carregadorImagens(): CarregadorImagens
    fun carregadorRecortes(): CarregadorRecortes
}

fun carregadorRecortes(context: Context): CarregadorRecortes =
    EntryPointAccessors.fromApplication(context.applicationContext, ImagensEntryPoint::class.java).carregadorRecortes()

private sealed interface EstadoImagem {
    data object Carregando : EstadoImagem
    data class Pronta(val bitmap: ImageBitmap) : EstadoImagem
    data object Falhou : EstadoImagem
}

/**
 * Exibe uma foto armazenada cifrada. A decifragem acontece só em memória.
 * @param ladoMaximo tamanho de decodificação (miniaturas: ~512; tela cheia: 2048+).
 */
@Composable
fun FotoCifrada(
    caminho: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    ladoMaximo: Int = 512,
    contentScale: ContentScale = ContentScale.Crop,
) {
    if (LocalInspectionMode.current) {
        Box(modifier) // Preview do Android Studio: sem Hilt
        return
    }
    val context = LocalContext.current
    val carregador = remember(context) { carregador(context) }
    val estado by produceState<EstadoImagem>(EstadoImagem.Carregando, caminho, ladoMaximo) {
        value = carregador.carregar(caminho, ladoMaximo)
            ?.let { EstadoImagem.Pronta(it.asImageBitmap()) }
            ?: EstadoImagem.Falhou
    }
    when (val e = estado) {
        is EstadoImagem.Pronta -> Image(e.bitmap, contentDescription, modifier, contentScale = contentScale)
        EstadoImagem.Carregando -> Box(modifier, contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        EstadoImagem.Falhou -> Box(modifier, contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Warning, contentDescription, tint = MaterialTheme.colorScheme.error)
        }
    }
}

private fun carregador(context: Context): CarregadorImagens =
    EntryPointAccessors.fromApplication(context.applicationContext, ImagensEntryPoint::class.java).carregadorImagens()
