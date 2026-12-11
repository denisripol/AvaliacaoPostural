package br.com.alinealves.avaliacaopostural.domain.usecase.conclusao

import br.com.alinealves.avaliacaopostural.domain.common.InfoApp
import br.com.alinealves.avaliacaopostural.domain.common.Relogio
import br.com.alinealves.avaliacaopostural.domain.conclusion.ConclusionWriter
import br.com.alinealves.avaliacaopostural.domain.conclusion.EntradaConclusao
import br.com.alinealves.avaliacaopostural.domain.conclusion.ItemConclusao
import br.com.alinealves.avaliacaopostural.domain.conclusion.Pendencia
import br.com.alinealves.avaliacaopostural.domain.conclusion.TipoPendencia
import br.com.alinealves.avaliacaopostural.domain.conclusion.VerificacaoAprovacao
import br.com.alinealves.avaliacaopostural.domain.model.Aprovacao
import br.com.alinealves.avaliacaopostural.domain.model.DecisaoAchado
import br.com.alinealves.avaliacaopostural.domain.model.MedidaRegistrada
import br.com.alinealves.avaliacaopostural.domain.model.Profissional
import br.com.alinealves.avaliacaopostural.domain.model.StatusAchado
import br.com.alinealves.avaliacaopostural.domain.model.StatusAvaliacao
import br.com.alinealves.avaliacaopostural.domain.model.TipoAchado
import br.com.alinealves.avaliacaopostural.domain.repository.AvaliacaoRepository
import br.com.alinealves.avaliacaopostural.domain.repository.ConclusaoRepository
import br.com.alinealves.avaliacaopostural.domain.repository.ProfissionalRepository
import br.com.alinealves.avaliacaopostural.domain.usecase.medidas.ObservarResultadoAvaliacao
import br.com.alinealves.avaliacaopostural.domain.usecase.medidas.ResultadoAvaliacao
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import java.util.UUID
import javax.inject.Inject

/** Estado da revisão/conclusão de uma avaliação. */
data class RevisaoAvaliacao(
    val resultado: ResultadoAvaliacao,
    val itens: List<ItemConclusao>,
    val profissional: Profissional?,
    val pendencias: List<Pendencia>,
) {
    val avaliacao get() = resultado.avaliacao
    val podeAprovar: Boolean get() = pendencias.isEmpty()
}

class ObservarRevisao @Inject constructor(
    private val observarResultado: ObservarResultadoAvaliacao,
    private val conclusoes: ConclusaoRepository,
    private val profissionais: ProfissionalRepository,
) {
    operator fun invoke(avaliacaoId: Long): Flow<RevisaoAvaliacao?> = combine(
        observarResultado(avaliacaoId),
        conclusoes.observarDecisoes(avaliacaoId),
        profissionais.observar(),
    ) { resultado, decisoes, profissional ->
        if (resultado == null) return@combine null
        val itens = ItemConclusao.montar(resultado.resultado, decisoes)
        RevisaoAvaliacao(
            resultado = resultado,
            itens = itens,
            profissional = profissional,
            pendencias = VerificacaoAprovacao.pendencias(
                avaliacao = resultado.avaliacao,
                profissional = profissional,
                totalFotos = resultado.slotsComFoto.size,
                itens = itens,
                texto = resultado.avaliacao.conclusaoFinal,
            ),
        )
    }
}

/** Decisões item a item. Todas recusadas (false) se a avaliação já foi aprovada. */
class DecidirAchado @Inject constructor(
    private val avaliacoes: AvaliacaoRepository,
    private val conclusoes: ConclusaoRepository,
) {
    suspend fun aceitar(avaliacaoId: Long, item: ItemConclusao): Boolean {
        if (item.bloqueado || item.tipo == TipoAchado.OBSERVACAO) return false
        return salvar(avaliacaoId, item, StatusAchado.ACEITO, texto = null)
    }

    suspend fun editar(avaliacaoId: Long, item: ItemConclusao, texto: String): Boolean {
        val limpo = texto.trim()
        if (item.bloqueado || limpo.isEmpty() || limpo.length > TEXTO_MAX) return false
        if (item.tipo == TipoAchado.OBSERVACAO) return salvar(avaliacaoId, item, StatusAchado.ACEITO, limpo)
        // Editar para o mesmo texto da sugestão é aceitar.
        return if (limpo == item.textoSugerido) aceitar(avaliacaoId, item)
        else salvar(avaliacaoId, item, StatusAchado.EDITADO, limpo)
    }

    /** Remover um achado sugerido = registrar REMOVIDO; remover uma observação = apagá-la. */
    suspend fun remover(avaliacaoId: Long, item: ItemConclusao): Boolean {
        if (!editavel(avaliacaoId)) return false
        if (item.tipo == TipoAchado.OBSERVACAO) {
            conclusoes.removerDecisao(avaliacaoId, item.chave)
            return true
        }
        return salvar(avaliacaoId, item, StatusAchado.REMOVIDO, texto = null)
    }

    /** Volta o item para "sugerido" (sem decisão). */
    suspend fun desfazer(avaliacaoId: Long, item: ItemConclusao): Boolean {
        if (!editavel(avaliacaoId) || item.tipo == TipoAchado.OBSERVACAO) return false
        conclusoes.removerDecisao(avaliacaoId, item.chave)
        return true
    }

    suspend fun adicionarObservacao(avaliacaoId: Long, texto: String): Boolean {
        val limpo = texto.trim()
        if (limpo.isEmpty() || limpo.length > TEXTO_MAX || !editavel(avaliacaoId)) return false
        val ordem = (conclusoes.observarDecisoes(avaliacaoId).first().maxOfOrNull { it.ordem } ?: 0) + 1
        conclusoes.salvarDecisao(
            DecisaoAchado(
                avaliacaoId = avaliacaoId,
                chave = ItemConclusao.PREFIXO_OBSERVACAO + UUID.randomUUID(),
                tipo = TipoAchado.OBSERVACAO,
                status = StatusAchado.ACEITO,
                texto = limpo,
                ordem = ordem,
            )
        )
        conclusoes.marcarEmRevisao(avaliacaoId)
        return true
    }

    private suspend fun salvar(avaliacaoId: Long, item: ItemConclusao, status: StatusAchado, texto: String?): Boolean {
        if (!editavel(avaliacaoId)) return false
        conclusoes.salvarDecisao(
            DecisaoAchado(
                avaliacaoId = avaliacaoId,
                chave = item.chave,
                tipo = item.tipo,
                status = status,
                texto = texto,
                textoSugerido = item.textoSugerido.takeIf { item.tipo != TipoAchado.OBSERVACAO },
                ordem = item.decisao?.ordem ?: 0,
            )
        )
        conclusoes.marcarEmRevisao(avaliacaoId)
        return true
    }

    private suspend fun editavel(avaliacaoId: Long) = avaliacoes.buscar(avaliacaoId)?.editavel == true

    companion object {
        const val TEXTO_MAX = 1000
    }
}

class SalvarTextoConclusao @Inject constructor(private val conclusoes: ConclusaoRepository) {
    suspend operator fun invoke(avaliacaoId: Long, texto: String): Boolean {
        if (texto.length > TEXTO_MAX) return false
        val ok = conclusoes.salvarTextoConclusao(avaliacaoId, texto)
        if (ok) conclusoes.marcarEmRevisao(avaliacaoId)
        return ok
    }

    companion object {
        const val TEXTO_MAX = 20_000
    }
}

/** Gera o texto pelo [ConclusionWriter] a partir dos itens aceitos/editados e grava como rascunho. */
class GerarTextoConclusao @Inject constructor(
    private val writer: ConclusionWriter,
    private val salvar: SalvarTextoConclusao,
) {
    suspend operator fun invoke(avaliacaoId: Long, itens: List<ItemConclusao>): String? {
        val texto = writer.redigir(EntradaConclusao.de(itens))
        return texto.takeIf { salvar(avaliacaoId, it) }
    }
}

class AprovarAvaliacao @Inject constructor(
    private val observarRevisao: ObservarRevisao,
    private val conclusoes: ConclusaoRepository,
    private val relogio: Relogio,
    private val infoApp: InfoApp,
) {
    sealed interface Resultado {
        data object Aprovada : Resultado
        data class ComPendencias(val pendencias: List<Pendencia>) : Resultado
        data object NaoEncontrada : Resultado
    }

    /** Confere as pendências com os dados MAIS RECENTES e grava tudo numa transação. */
    suspend operator fun invoke(avaliacaoId: Long): Resultado {
        val revisao = observarRevisao(avaliacaoId).first() ?: return Resultado.NaoEncontrada
        if (revisao.pendencias.isNotEmpty()) return Resultado.ComPendencias(revisao.pendencias)
        val profissional = revisao.profissional!!
        val r = revisao.resultado
        val aprovada = r.avaliacao.copy(
            status = StatusAvaliacao.APROVADA,
            aprovadaEm = relogio.agora(),
            profissionalNome = profissional.nome,
            profissionalRegistro = profissional.registroCompleto,
            conclusaoFinal = r.avaliacao.conclusaoFinal?.trim(),
            regrasVersao = r.resultado.versaoRegras,
            versaoApp = infoApp.versaoApp,
        )
        val decisoes = revisao.itens.mapIndexed { i, item ->
            DecisaoAchado(
                avaliacaoId = avaliacaoId,
                chave = item.chave,
                tipo = item.tipo,
                status = item.status,
                texto = item.textoFinal,
                textoSugerido = item.textoSugerido.takeIf { item.tipo != TipoAchado.OBSERVACAO },
                ordem = i,
                regraId = item.achado?.regra?.id ?: item.padrao?.padrao?.id,
                slot = item.achado?.slot,
                classificacao = item.achado?.classificacao,
            )
        }
        val medidas = r.resultado.medidas.map { mc ->
            val m = mc.medida
            MedidaRegistrada(
                avaliacaoId = avaliacaoId,
                slot = mc.slot,
                vista = mc.vista,
                codigo = m.codigo,
                componente = m.componente,
                unidade = m.unidade,
                valor = m.valor,
                direcao = m.direcao,
                valorCm = m.valorCm,
                classificacao = mc.classificacao,
                regraId = mc.regra?.id,
                origem = m.origem.takeIf { m.disponivel },
                aproximada = m.aproximada,
                motivo = m.motivo,
            )
        }
        return if (conclusoes.aprovar(Aprovacao(aprovada, decisoes, medidas))) {
            Resultado.Aprovada
        } else {
            Resultado.ComPendencias(listOf(Pendencia(TipoPendencia.JA_APROVADA)))
        }
    }
}
