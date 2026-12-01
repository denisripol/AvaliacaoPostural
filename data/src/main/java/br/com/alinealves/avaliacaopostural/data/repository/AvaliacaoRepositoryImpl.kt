package br.com.alinealves.avaliacaopostural.data.repository

import br.com.alinealves.avaliacaopostural.data.local.db.dao.AvaliacaoDao
import br.com.alinealves.avaliacaopostural.data.local.db.entity.AvaliacaoEntity
import br.com.alinealves.avaliacaopostural.data.local.db.entity.FotoAvaliacaoEntity
import br.com.alinealves.avaliacaopostural.domain.model.Avaliacao
import br.com.alinealves.avaliacaopostural.domain.model.FotoAvaliacao
import br.com.alinealves.avaliacaopostural.domain.model.ResumoAvaliacao
import br.com.alinealves.avaliacaopostural.domain.repository.AvaliacaoRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class AvaliacaoRepositoryImpl @Inject constructor(
    private val dao: AvaliacaoDao,
) : AvaliacaoRepository {

    override fun observarPorAluno(alunoId: Long): Flow<List<ResumoAvaliacao>> =
        dao.observarPorAluno(alunoId).map { lista ->
            lista.map { ResumoAvaliacao(it.avaliacao.paraDominio(), it.totalFotos) }
        }

    override fun observar(id: Long): Flow<Avaliacao?> =
        dao.observar(id).map { it?.paraDominio() }.distinctUntilChanged()

    override suspend fun buscar(id: Long): Avaliacao? = dao.buscar(id)?.paraDominio()

    override suspend fun criar(avaliacao: Avaliacao): Long = dao.inserir(avaliacao.paraEntity().copy(id = 0))

    override suspend fun excluir(id: Long) = dao.excluir(id)

    override suspend fun idsPorAluno(alunoId: Long): List<Long> = dao.idsPorAluno(alunoId)

    override fun observarFotos(avaliacaoId: Long): Flow<List<FotoAvaliacao>> =
        dao.observarFotos(avaliacaoId).map { lista -> lista.map { it.paraDominio() } }.distinctUntilChanged()

    override suspend fun buscarFoto(avaliacaoId: Long, slot: Int): FotoAvaliacao? =
        dao.buscarFoto(avaliacaoId, slot)?.paraDominio()

    override suspend fun salvarFoto(foto: FotoAvaliacao): Long = dao.substituirFoto(foto.paraEntity())

    override suspend fun removerFoto(avaliacaoId: Long, slot: Int) = dao.removerFoto(avaliacaoId, slot)
}

internal fun AvaliacaoEntity.paraDominio() = Avaliacao(
    id = id,
    alunoId = alunoId,
    data = data,
    status = status,
    protocoloVersao = protocoloVersao,
    regrasVersao = regrasVersao,
    consentimentoEm = consentimentoEm,
    consentimentoVersao = consentimentoVersao,
    profissionalNome = profissionalNome,
    profissionalRegistro = profissionalRegistro,
    conclusaoFinal = conclusaoFinal,
)

internal fun Avaliacao.paraEntity() = AvaliacaoEntity(
    id = id,
    alunoId = alunoId,
    data = data,
    status = status,
    protocoloVersao = protocoloVersao,
    regrasVersao = regrasVersao,
    consentimentoEm = consentimentoEm,
    consentimentoVersao = consentimentoVersao,
    profissionalNome = profissionalNome,
    profissionalRegistro = profissionalRegistro,
    conclusaoFinal = conclusaoFinal,
)

internal fun FotoAvaliacaoEntity.paraDominio() = FotoAvaliacao(
    id = id,
    avaliacaoId = avaliacaoId,
    slot = slot,
    caminhoArquivo = caminhoArquivo,
    larguraPx = larguraPx,
    alturaPx = alturaPx,
    rotacaoCorrecao = rotacaoCorrecao,
    qualidadeOk = qualidadeOk,
    motivosReprovacao = motivosReprovacao,
    importadaEm = importadaEm,
)

internal fun FotoAvaliacao.paraEntity() = FotoAvaliacaoEntity(
    id = id,
    avaliacaoId = avaliacaoId,
    slot = slot,
    caminhoArquivo = caminhoArquivo,
    larguraPx = larguraPx,
    alturaPx = alturaPx,
    rotacaoCorrecao = rotacaoCorrecao,
    qualidadeOk = qualidadeOk,
    motivosReprovacao = motivosReprovacao,
    importadaEm = importadaEm,
)
