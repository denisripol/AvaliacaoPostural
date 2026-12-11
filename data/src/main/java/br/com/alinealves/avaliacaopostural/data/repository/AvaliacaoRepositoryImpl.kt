package br.com.alinealves.avaliacaopostural.data.repository

import br.com.alinealves.avaliacaopostural.data.local.db.Converters
import br.com.alinealves.avaliacaopostural.data.local.db.dao.AvaliacaoDao
import br.com.alinealves.avaliacaopostural.data.local.db.entity.AvaliacaoEntity
import br.com.alinealves.avaliacaopostural.data.local.db.entity.FotoAvaliacaoEntity
import br.com.alinealves.avaliacaopostural.data.local.db.entity.PontoAnatomicoEntity
import br.com.alinealves.avaliacaopostural.domain.model.Avaliacao
import br.com.alinealves.avaliacaopostural.domain.model.FotoAvaliacao
import br.com.alinealves.avaliacaopostural.domain.model.PontoAnatomico
import br.com.alinealves.avaliacaopostural.domain.model.ResumoAvaliacao
import br.com.alinealves.avaliacaopostural.domain.repository.AvaliacaoRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.time.Instant
import javax.inject.Inject

class AvaliacaoRepositoryImpl @Inject constructor(
    private val dao: AvaliacaoDao,
) : AvaliacaoRepository {

    override fun observarPorAluno(alunoId: Long): Flow<List<ResumoAvaliacao>> =
        dao.observarPorAluno(alunoId).map { lista ->
            lista.map { ResumoAvaliacao(it.avaliacao.paraDominio(), it.totalFotos, it.totalAchados) }
        }

    override fun observarUltimaAvaliacaoPorAluno(): Flow<Map<Long, Instant>> =
        dao.observarUltimaPorAluno().map { l -> l.associate { it.alunoId to it.ultima } }.distinctUntilChanged()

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

    override fun observarFoto(avaliacaoId: Long, slot: Int): Flow<FotoAvaliacao?> =
        dao.observarFoto(avaliacaoId, slot).map { it?.paraDominio() }.distinctUntilChanged()

    override suspend fun salvarFoto(foto: FotoAvaliacao): Long = dao.substituirFoto(foto.paraEntity())

    override suspend fun removerFoto(avaliacaoId: Long, slot: Int) = dao.removerFoto(avaliacaoId, slot)

    override fun observarPontos(fotoId: Long): Flow<List<PontoAnatomico>> =
        dao.observarPontos(fotoId).map { lista -> lista.map { it.paraDominio() } }.distinctUntilChanged()

    override suspend fun salvarAnalise(foto: FotoAvaliacao, pontosIa: List<PontoAnatomico>): Boolean =
        dao.salvarAnalise(
            foto = foto.paraEntity(),
            motivos = conversores.motivosParaTexto(foto.motivosReprovacao),
            analisadaEm = conversores.instantParaLong(foto.analisadaEm),
            pontosIa = pontosIa.map { it.paraEntity() },
        )

    override suspend fun salvarAjustesSimetrografo(foto: FotoAvaliacao): Boolean =
        dao.atualizarSimetrografo(
            fotoId = foto.id,
            caminho = foto.caminhoArquivo,
            rotacao = foto.rotacaoCorrecao,
            prumoX = foto.linhaPrumoX,
            topoY = foto.topoCabecaY,
            baseY = foto.baseY,
        ) > 0

    override suspend fun salvarPonto(ponto: PontoAnatomico): Long {
        val retorno = dao.upsertPonto(ponto.paraEntity())
        // @Upsert retorna -1 quando atualiza uma linha existente.
        return if (ponto.id != 0L) ponto.id else retorno
    }

    override suspend fun removerPonto(pontoId: Long) = dao.removerPonto(pontoId)

    private companion object {
        val conversores = Converters()
    }
}

internal fun PontoAnatomicoEntity.paraDominio() = PontoAnatomico(
    id = id,
    fotoId = fotoId,
    tipo = tipo,
    x = x,
    y = y,
    confianca = confianca,
    origem = origem,
    ordem = ordem,
)

internal fun PontoAnatomico.paraEntity() = PontoAnatomicoEntity(
    id = id,
    fotoId = fotoId,
    tipo = tipo,
    x = x,
    y = y,
    confianca = confianca,
    origem = origem,
    ordem = ordem,
)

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
    aprovadaEm = aprovadaEm,
    versaoApp = versaoApp,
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
    aprovadaEm = aprovadaEm,
    versaoApp = versaoApp,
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
    analisadaEm = analisadaEm,
    modeloPose = modeloPose,
    linhaPrumoX = linhaPrumoX,
    topoCabecaY = topoCabecaY,
    baseY = baseY,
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
    analisadaEm = analisadaEm,
    modeloPose = modeloPose,
    linhaPrumoX = linhaPrumoX,
    topoCabecaY = topoCabecaY,
    baseY = baseY,
)
