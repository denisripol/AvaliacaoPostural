package br.com.alinealves.avaliacaopostural.data.protocolo

import android.content.Context
import br.com.alinealves.avaliacaopostural.domain.model.Protocolo
import br.com.alinealves.avaliacaopostural.domain.repository.ProtocoloRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ProtocoloRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
) : ProtocoloRepository {

    private val mutex = Mutex()
    private var cache: Protocolo? = null

    override suspend fun carregarPadrao(): Protocolo = mutex.withLock {
        cache ?: withContext(Dispatchers.IO) {
            val texto = context.assets.open(ARQUIVO).bufferedReader(Charsets.UTF_8).use { it.readText() }
            ProtocoloParser.parse(texto)
        }.also { cache = it }
    }

    companion object {
        const val ARQUIVO = "protocol/protocolo_padrao.json"
    }
}
