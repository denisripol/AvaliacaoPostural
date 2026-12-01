package br.com.alinealves.avaliacaopostural.domain.usecase.laudo

import br.com.alinealves.avaliacaopostural.domain.geometry.CalculoMedidas
import br.com.alinealves.avaliacaopostural.domain.model.Avaliacao
import br.com.alinealves.avaliacaopostural.domain.model.CodigoMedida
import br.com.alinealves.avaliacaopostural.domain.model.ComponenteMedida
import br.com.alinealves.avaliacaopostural.domain.model.FotoAvaliacao
import br.com.alinealves.avaliacaopostural.domain.model.MedidaRegistrada
import br.com.alinealves.avaliacaopostural.domain.model.StatusAvaliacao
import br.com.alinealves.avaliacaopostural.domain.model.UnidadeMedida
import br.com.alinealves.avaliacaopostural.domain.model.Vista
import br.com.alinealves.avaliacaopostural.domain.repository.AvaliacaoRepository
import br.com.alinealves.avaliacaopostural.domain.repository.ConclusaoRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/** Uma medida nas duas avaliações (mesma vista, mesma medida, mesmo componente). */
data class LinhaComparacao(
    val vista: Vista,
    val codigo: CodigoMedida,
    val componente: ComponenteMedida,
    val unidade: UnidadeMedida,
    /** Avaliação mais antiga. */
    val a: MedidaRegistrada?,
    /** Avaliação mais recente. */
    val b: MedidaRegistrada?,
) {
    /** B − A, 1 casa. Para desvios é a variação da magnitude; no ângulo craniovertebral, do próprio ângulo. */
    val diferenca: Double?
        get() {
            val va = a?.valor ?: return null
            val vb = b?.valor ?: return null
            return CalculoMedidas.umaCasa(vb - va)
        }

    /** O desvio trocou de lado/sentido (ex.: ombro D mais baixo → E mais baixo): a diferença de magnitude engana. */
    val sentidoMudou: Boolean
        get() = a?.direcao != null && b?.direcao != null && a.direcao != b.direcao

    /** Variação de faixa (+1 = uma faixa acima). null se faltar classificação em alguma. */
    val variacaoClassificacao: Int?
        get() {
            val ca = a?.classificacao ?: return null
            val cb = b?.classificacao ?: return null
            return cb.ordinal - ca.ordinal
        }
}

object ComparacaoAvaliacoes {
    /**
     * Junta as medidas registradas das duas avaliações pela vista (não pelo slot: o protocolo pode mudar).
     * Ordem: vista, depois medida e componente na ordem das enums.
     */
    fun comparar(a: List<MedidaRegistrada>, b: List<MedidaRegistrada>): List<LinhaComparacao> {
        fun chave(m: MedidaRegistrada) = Triple(m.vista, m.codigo, m.componente)
        val porA = a.associateBy(::chave)
        val porB = b.associateBy(::chave)
        return (porA.keys + porB.keys)
            .sortedWith(compareBy({ it.first.ordinal }, { it.second.ordinal }, { it.third.ordinal }))
            .map { k ->
                val ma = porA[k]
                val mb = porB[k]
                LinhaComparacao(k.first, k.second, k.third, (ma ?: mb)!!.unidade, ma, mb)
            }
    }
}

data class Comparacao(
    val a: Avaliacao,
    val b: Avaliacao,
    val fotosA: Map<Vista, FotoAvaliacao>,
    val fotosB: Map<Vista, FotoAvaliacao>,
    val linhas: List<LinhaComparacao>,
) {
    val vistas: List<Vista> get() = linhas.map { it.vista }.distinct()
}

/** Histórico: avaliações APROVADAS do aluno, mais recente primeiro (só elas têm medidas registradas). */
class ObservarAvaliacoesAprovadas @Inject constructor(private val avaliacoes: AvaliacaoRepository) {
    operator fun invoke(alunoId: Long): Flow<List<Avaliacao>> = avaliacoes.observarPorAluno(alunoId).map { lista ->
        lista.map { it.avaliacao }.filter { it.status == StatusAvaliacao.APROVADA }.sortedByDescending { it.data }
    }
}

class CompararAvaliacoes @Inject constructor(
    private val avaliacoes: AvaliacaoRepository,
    private val conclusoes: ConclusaoRepository,
) {
    /** @return null se alguma não existir, não estiver aprovada ou forem de alunos diferentes. */
    suspend operator fun invoke(idA: Long, idB: Long): Comparacao? {
        val x = avaliacoes.buscar(idA) ?: return null
        val y = avaliacoes.buscar(idB) ?: return null
        if (x.status != StatusAvaliacao.APROVADA || y.status != StatusAvaliacao.APROVADA || x.alunoId != y.alunoId) return null
        val (a, b) = if (x.data <= y.data) x to y else y to x
        val medidasA = conclusoes.observarMedidasRegistradas(a.id).first()
        val medidasB = conclusoes.observarMedidasRegistradas(b.id).first()
        return Comparacao(
            a = a,
            b = b,
            fotosA = fotosPorVista(a.id, medidasA),
            fotosB = fotosPorVista(b.id, medidasB),
            linhas = ComparacaoAvaliacoes.comparar(medidasA, medidasB),
        )
    }

    /** A vista de cada slot vem das medidas registradas (independe do protocolo atual). */
    private suspend fun fotosPorVista(avaliacaoId: Long, medidas: List<MedidaRegistrada>): Map<Vista, FotoAvaliacao> {
        val vistaDoSlot = medidas.associate { it.slot to it.vista }
        return avaliacoes.observarFotos(avaliacaoId).first()
            .mapNotNull { f -> vistaDoSlot[f.slot]?.let { it to f } }
            .toMap()
    }
}
