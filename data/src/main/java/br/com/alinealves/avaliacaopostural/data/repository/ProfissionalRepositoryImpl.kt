package br.com.alinealves.avaliacaopostural.data.repository

import br.com.alinealves.avaliacaopostural.data.local.db.dao.ProfissionalDao
import br.com.alinealves.avaliacaopostural.data.local.db.entity.ProfissionalEntity
import br.com.alinealves.avaliacaopostural.domain.model.Profissional
import br.com.alinealves.avaliacaopostural.domain.repository.ProfissionalRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class ProfissionalRepositoryImpl @Inject constructor(
    private val dao: ProfissionalDao,
) : ProfissionalRepository {

    override fun observar(): Flow<Profissional?> =
        dao.observar().map { it?.let { e -> Profissional(e.nome, e.numeroRegistro) } }

    override suspend fun salvar(profissional: Profissional) {
        dao.upsert(ProfissionalEntity(nome = profissional.nome, numeroRegistro = profissional.numeroRegistro))
    }
}
