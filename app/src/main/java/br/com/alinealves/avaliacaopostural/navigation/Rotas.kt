package br.com.alinealves.avaliacaopostural.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/** Destinos do app (Navigation 3). Serializáveis para sobreviver à recriação do processo. */
sealed interface Rota : NavKey

@Serializable
data object ListaAlunos : Rota

/** @param alunoId null = novo aluno. */
@Serializable
data class FormularioAluno(val alunoId: Long? = null) : Rota

@Serializable
data object PerfilProfissional : Rota
