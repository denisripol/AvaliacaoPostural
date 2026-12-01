package br.com.alinealves.avaliacaopostural.domain.repository

import br.com.alinealves.avaliacaopostural.domain.model.Profissional
import kotlinx.coroutines.flow.Flow

interface ProfissionalRepository {
    /** Emite null enquanto o perfil não foi configurado. */
    fun observar(): Flow<Profissional?>

    suspend fun salvar(profissional: Profissional)
}
