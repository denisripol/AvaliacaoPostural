package br.com.alinealves.avaliacaopostural.data.repository

import br.com.alinealves.avaliacaopostural.data.local.db.dao.RecorteDao
import br.com.alinealves.avaliacaopostural.data.local.db.entity.CamadaRecorteEntity
import br.com.alinealves.avaliacaopostural.data.local.db.entity.CapturaAnaliseEntity
import br.com.alinealves.avaliacaopostural.domain.model.CamadaRecorte
import br.com.alinealves.avaliacaopostural.domain.model.CapturaAnalise
import br.com.alinealves.avaliacaopostural.domain.model.TransformacaoCamada
import br.com.alinealves.avaliacaopostural.domain.repository.RecorteRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class RecorteRepositoryImpl @Inject constructor(
    private val dao: RecorteDao,
) : RecorteRepository {

    override fun observarCamadas(fotoId: Long): Flow<List<CamadaRecorte>> =
        dao.observarCamadas(fotoId).map { l -> l.map { it.paraDominio() } }.distinctUntilChanged()

    override suspend fun salvarCamada(camada: CamadaRecorte): Long {
        val retorno = dao.upsertCamada(camada.paraEntity())
        return if (camada.id != 0L) camada.id else retorno
    }

    override suspend fun removerCamada(id: Long) = dao.removerCamada(id)

    override fun observarCapturas(avaliacaoId: Long): Flow<List<CapturaAnalise>> =
        dao.observarCapturas(avaliacaoId).map { l -> l.map { it.paraDominio() } }

    override suspend fun salvarCaptura(captura: CapturaAnalise): Long = dao.inserirCaptura(
        CapturaAnaliseEntity(
            avaliacaoId = captura.avaliacaoId,
            fotoId = captura.fotoId,
            caminho = captura.caminho,
            legenda = captura.legenda,
            criadaEm = captura.criadaEm,
        )
    )
}

internal fun CamadaRecorteEntity.paraDominio() = CamadaRecorte(
    id = id,
    fotoId = fotoId,
    segmento = segmento,
    numero = numero,
    caminhoMascara = caminhoMascara,
    mascaraX0 = mascaraX0,
    mascaraY0 = mascaraY0,
    mascaraLargura = mascaraLargura,
    mascaraAltura = mascaraAltura,
    transformacao = TransformacaoCamada(dx, dy, rotacaoGraus, escala, espelhado),
    opacidade = opacidade,
    visivel = visivel,
    ordem = ordem,
    criadaEm = criadaEm,
)

internal fun CamadaRecorte.paraEntity() = CamadaRecorteEntity(
    id = id,
    fotoId = fotoId,
    segmento = segmento,
    numero = numero,
    caminhoMascara = caminhoMascara,
    mascaraX0 = mascaraX0,
    mascaraY0 = mascaraY0,
    mascaraLargura = mascaraLargura,
    mascaraAltura = mascaraAltura,
    dx = transformacao.dx,
    dy = transformacao.dy,
    rotacaoGraus = transformacao.rotacaoGraus,
    escala = transformacao.escala,
    espelhado = transformacao.espelhado,
    opacidade = opacidade,
    visivel = visivel,
    ordem = ordem,
    criadaEm = criadaEm,
)

internal fun CapturaAnaliseEntity.paraDominio() = CapturaAnalise(id, avaliacaoId, fotoId, caminho, legenda, criadaEm)
