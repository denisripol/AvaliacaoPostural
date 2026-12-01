package br.com.alinealves.avaliacaopostural.domain.repository

import br.com.alinealves.avaliacaopostural.domain.rules.ConjuntoRegras

interface RegrasRepository {
    /** Regras de classificação (`assets/rules/regras_v1.json`). @throws br.com.alinealves.avaliacaopostural.domain.rules.RegrasInvalidasException */
    suspend fun carregar(): ConjuntoRegras
}
