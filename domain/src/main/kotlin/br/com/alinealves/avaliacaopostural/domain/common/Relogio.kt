package br.com.alinealves.avaliacaopostural.domain.common

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Abstração do relógio para permitir testes determinísticos. */
interface Relogio {
    fun agora(): Instant
    fun hoje(): LocalDate
}

class RelogioSistema(private val zona: ZoneId = ZoneId.systemDefault()) : Relogio {
    override fun agora(): Instant = Instant.now()
    override fun hoje(): LocalDate = LocalDate.now(zona)
}
