package br.com.alinealves.avaliacaopostural.domain.model

/**
 * Profissional responsável pelas avaliações (um por aparelho).
 * Pode ser educador físico, fisioterapeuta ou outro profissional da saúde,
 * por isso o registro é genérico (CREF, CREFITO etc.).
 */
data class Profissional(
    val nome: String,
    val numeroRegistro: String,
)
