package br.com.alinealves.avaliacaopostural.data.local.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import br.com.alinealves.avaliacaopostural.domain.model.Lateralidade
import br.com.alinealves.avaliacaopostural.domain.model.Sexo
import java.time.Instant
import java.time.LocalDate

@Entity(tableName = "aluno")
data class AlunoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nome: String,
    @ColumnInfo(name = "data_nascimento") val dataNascimento: LocalDate,
    val sexo: Sexo,
    @ColumnInfo(name = "altura_cm") val alturaCm: Double,
    @ColumnInfo(name = "peso_kg") val pesoKg: Double,
    val lateralidade: Lateralidade,
    val observacoes: String,
    @ColumnInfo(name = "criado_em") val criadoEm: Instant,
)
