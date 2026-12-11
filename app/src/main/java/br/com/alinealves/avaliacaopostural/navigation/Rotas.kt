package br.com.alinealves.avaliacaopostural.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/** Destinos do app (Navigation 3). Serializáveis para sobreviver à recriação do processo. */
sealed interface Rota : NavKey

/** Cadastro do profissional no 1º acesso (sem perfil gravado). Sai da pilha ao concluir. */
@Serializable
data object CadastroProfissional : Rota

/** Abertura em 2 páginas (boas-vindas e "Iniciar avaliação"). */
@Serializable
data object Abertura : Rota

/** Avaliações (antiga tela inicial): "Novo aluno" e "Alunos cadastrados". */
@Serializable
data object Avaliacoes : Rota

@Serializable
data object ListaAlunos : Rota

@Serializable
data class DetalheAluno(val alunoId: Long) : Rota

/** @param alunoId null = novo aluno. */
@Serializable
data class FormularioAluno(val alunoId: Long? = null) : Rota

/** Termo de consentimento: obrigatório antes de criar a avaliação e carregar fotos. */
@Serializable
data class NovaAvaliacao(val alunoId: Long) : Rota

@Serializable
data class FotosAvaliacao(val avaliacaoId: Long) : Rota

/** Foto com os pontos detectados pela IA desenhados por cima. */
@Serializable
data class PontosFoto(val avaliacaoId: Long, val slot: Int) : Rota

/** Medidas, classificação e achados de todas as fotos da avaliação (Etapa 6). */
@Serializable
data class AchadosAvaliacao(val avaliacaoId: Long) : Rota

/** Revisão item a item, texto da conclusão e aprovação (Etapa 7). */
@Serializable
data class ConclusaoAvaliacao(val avaliacaoId: Long) : Rota

/** Recorte de segmentos corporais de uma foto (seção 5A). */
@Serializable
data class RecorteFoto(val avaliacaoId: Long, val slot: Int) : Rota

/** Laudo em PDF de uma avaliação aprovada (Etapa 8). */
@Serializable
data class LaudoAvaliacao(val avaliacaoId: Long) : Rota

/** Histórico: comparação lado a lado de duas avaliações aprovadas do aluno (Etapa 8). */
@Serializable
data class ComparacaoAvaliacoes(val alunoId: Long) : Rota
