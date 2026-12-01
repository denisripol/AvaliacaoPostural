package br.com.alinealves.avaliacaopostural.data.conclusao

import br.com.alinealves.avaliacaopostural.domain.conclusion.ConclusionWriter
import br.com.alinealves.avaliacaopostural.domain.conclusion.EntradaConclusao
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * FASE 2 — NÃO usado no MVP (o binding do Hilt aponta para o template).
 *
 * Vai chamar o NOSSO backend, que fala com o provedor de LLM; o app nunca contém chave de API.
 * Envia só [EntradaConclusao] (achados estruturados): sem fotos, sem nome, sem dados do aluno.
 * O texto devolvido passa pelas mesmas regras do template (sem "diagnóstico") e pela revisão do profissional.
 */
class LlmConclusionWriter : ConclusionWriter {

    override suspend fun redigir(entrada: EntradaConclusao): String =
        throw UnsupportedOperationException("Redação por LLM é da fase 2 (requer backend próprio).")

    /** Corpo da requisição ao backend. Público para teste: garante que nada pessoal é enviado. */
    fun corpoRequisicao(entrada: EntradaConclusao): String = json.encodeToString(
        RequisicaoConclusao.serializer(),
        RequisicaoConclusao(
            achados = entrada.achados.map {
                AchadoJson(
                    vista = it.vista.name,
                    regra = it.regraId,
                    medida = it.medida.name,
                    componente = it.componente.name,
                    valor = it.valor,
                    unidade = it.unidade.name,
                    direcao = it.direcao?.name,
                    classificacao = it.classificacao.name,
                    origem = it.origem.name,
                    texto = it.texto,
                )
            },
            padroes = entrada.padroes.map { it.texto },
            observacoes = entrada.observacoes,
        ),
    )

    @Serializable
    private data class RequisicaoConclusao(
        val achados: List<AchadoJson>,
        val padroes: List<String>,
        val observacoes: List<String>,
    )

    @Serializable
    private data class AchadoJson(
        val vista: String,
        val regra: String,
        val medida: String,
        val componente: String,
        val valor: Double?,
        val unidade: String,
        val direcao: String?,
        val classificacao: String,
        val origem: String,
        val texto: String,
    )

    private companion object {
        val json = Json { encodeDefaults = true }
    }
}
