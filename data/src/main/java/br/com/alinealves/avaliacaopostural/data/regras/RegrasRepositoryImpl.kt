package br.com.alinealves.avaliacaopostural.data.regras

import android.content.Context
import br.com.alinealves.avaliacaopostural.domain.repository.RegrasRepository
import br.com.alinealves.avaliacaopostural.domain.rules.ConjuntoRegras
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RegrasRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
) : RegrasRepository {

    private val mutex = Mutex()
    private var cache: ConjuntoRegras? = null

    override suspend fun carregar(): ConjuntoRegras = mutex.withLock {
        cache ?: withContext(Dispatchers.IO) {
            val texto = context.assets.open(ARQUIVO).bufferedReader(Charsets.UTF_8).use { it.readText() }
            RegrasParser.parse(texto)
        }.also { cache = it }
    }

    companion object {
        /** Trocar de versão = novo arquivo (regras_v2.json); a versão usada fica gravada na avaliação. */
        const val ARQUIVO = "rules/regras_v1.json"
    }
}
