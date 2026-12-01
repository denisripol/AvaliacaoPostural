package br.com.alinealves.avaliacaopostural

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import java.io.File
import kotlin.concurrent.thread

@HiltAndroidApp
class AvaliacaoPosturalApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // LGPD: o PDF do laudo fica em claro só enquanto é compartilhado. Se o app foi fechado
        // antes de a tela apagá-lo, apaga aqui (mesma pasta de GeradorLaudoPdf).
        thread(name = "limpar-laudos") { File(cacheDir, "laudos").deleteRecursively() }
    }
}
