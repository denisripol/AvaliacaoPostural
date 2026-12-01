package br.com.alinealves.avaliacaopostural.data.local.db

import androidx.room.TypeConverter
import java.time.Instant
import java.time.LocalDate

/** Datas gravadas como números: LocalDate em dias desde a época, Instant em milissegundos. */
class Converters {
    @TypeConverter
    fun localDateParaLong(data: LocalDate?): Long? = data?.toEpochDay()

    @TypeConverter
    fun longParaLocalDate(dias: Long?): LocalDate? = dias?.let(LocalDate::ofEpochDay)

    @TypeConverter
    fun instantParaLong(instante: Instant?): Long? = instante?.toEpochMilli()

    @TypeConverter
    fun longParaInstant(millis: Long?): Instant? = millis?.let(Instant::ofEpochMilli)
}
