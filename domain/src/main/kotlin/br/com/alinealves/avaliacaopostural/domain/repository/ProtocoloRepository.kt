package br.com.alinealves.avaliacaopostural.domain.repository

import br.com.alinealves.avaliacaopostural.domain.model.Protocolo

interface ProtocoloRepository {
    /** @throws br.com.alinealves.avaliacaopostural.domain.model.ProtocoloInvalidoException */
    suspend fun carregarPadrao(): Protocolo
}
