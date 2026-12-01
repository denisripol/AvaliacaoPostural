package br.com.alinealves.avaliacaopostural.domain.model

import java.time.Instant
import java.time.LocalDate
import java.time.Period

/**
 * Aluno/paciente avaliado.
 *
 * Altura e peso são obrigatórios: a altura calibra a escala do simetrógrafo (px/cm)
 * e ambos serão usados futuramente na sugestão de treino.
 */
data class Aluno(
    val id: Long = 0,
    val nome: String,
    val dataNascimento: LocalDate,
    val sexo: Sexo,
    val alturaCm: Double,
    val pesoKg: Double,
    val lateralidade: Lateralidade,
    val observacoes: String = "",
    val criadoEm: Instant,
) {
    fun idadeEm(data: LocalDate): Int = Period.between(dataNascimento, data).years
}

enum class Sexo { MASCULINO, FEMININO }

enum class Lateralidade { DESTRO, CANHOTO, AMBIDESTRO }
