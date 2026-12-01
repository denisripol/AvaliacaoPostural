package br.com.alinealves.avaliacaopostural.data.repository

import br.com.alinealves.avaliacaopostural.data.local.db.dao.ConclusaoDao
import br.com.alinealves.avaliacaopostural.data.local.db.entity.AchadoEntity
import br.com.alinealves.avaliacaopostural.data.local.db.entity.MedidaEntity
import br.com.alinealves.avaliacaopostural.domain.model.Aprovacao
import br.com.alinealves.avaliacaopostural.domain.model.DecisaoAchado
import br.com.alinealves.avaliacaopostural.domain.model.MedidaRegistrada
import br.com.alinealves.avaliacaopostural.domain.repository.ConclusaoRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class ConclusaoRepositoryImpl @Inject constructor(
    private val dao: ConclusaoDao,
) : ConclusaoRepository {

    override fun observarDecisoes(avaliacaoId: Long): Flow<List<DecisaoAchado>> =
        dao.observarAchados(avaliacaoId).map { l -> l.map { it.paraDominio() } }.distinctUntilChanged()

    override suspend fun salvarDecisao(decisao: DecisaoAchado) {
        dao.salvarAchado(decisao.paraEntity().copy(id = 0))
    }

    override suspend fun removerDecisao(avaliacaoId: Long, chave: String) = dao.removerAchado(avaliacaoId, chave)

    override suspend fun salvarTextoConclusao(avaliacaoId: Long, texto: String): Boolean = dao.salvarTexto(avaliacaoId, texto) > 0

    override suspend fun marcarEmRevisao(avaliacaoId: Long) = dao.marcarEmRevisao(avaliacaoId)

    override suspend fun aprovar(aprovacao: Aprovacao): Boolean = dao.aprovar(
        avaliacao = aprovacao.avaliacao.paraEntity(),
        achados = aprovacao.decisoes.map { it.paraEntity().copy(id = 0) },
        medidas = aprovacao.medidas.map { it.paraEntity().copy(id = 0) },
    )

    override fun observarMedidasRegistradas(avaliacaoId: Long): Flow<List<MedidaRegistrada>> =
        dao.observarMedidas(avaliacaoId).map { l -> l.map { it.paraDominio() } }.distinctUntilChanged()
}

internal fun AchadoEntity.paraDominio() = DecisaoAchado(
    id = id,
    avaliacaoId = avaliacaoId,
    chave = chave,
    tipo = tipo,
    status = status,
    texto = texto,
    textoSugerido = textoSugerido,
    ordem = ordem,
    regraId = regraId,
    slot = slot,
    classificacao = classificacao,
)

internal fun DecisaoAchado.paraEntity() = AchadoEntity(
    id = id,
    avaliacaoId = avaliacaoId,
    chave = chave,
    tipo = tipo,
    status = status,
    texto = texto,
    textoSugerido = textoSugerido,
    ordem = ordem,
    regraId = regraId,
    slot = slot,
    classificacao = classificacao,
)

internal fun MedidaEntity.paraDominio() = MedidaRegistrada(
    id = id,
    avaliacaoId = avaliacaoId,
    slot = slot,
    vista = vista,
    codigo = codigo,
    componente = componente,
    unidade = unidade,
    valor = valor,
    direcao = direcao,
    valorCm = valorCm,
    classificacao = classificacao,
    regraId = regraId,
    origem = origemPontos,
    aproximada = aproximada,
    motivo = motivo,
)

internal fun MedidaRegistrada.paraEntity() = MedidaEntity(
    id = id,
    avaliacaoId = avaliacaoId,
    slot = slot,
    vista = vista,
    codigo = codigo,
    componente = componente,
    unidade = unidade,
    valor = valor,
    direcao = direcao,
    valorCm = valorCm,
    classificacao = classificacao,
    regraId = regraId,
    origemPontos = origem,
    aproximada = aproximada,
    motivo = motivo,
)
