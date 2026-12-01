package br.com.alinealves.avaliacaopostural.domain.usecase.analise

import br.com.alinealves.avaliacaopostural.domain.geometry.AjustesSimetrografo
import br.com.alinealves.avaliacaopostural.domain.geometry.CalculoMedidas
import br.com.alinealves.avaliacaopostural.domain.geometry.CalculoSimetrografo
import br.com.alinealves.avaliacaopostural.domain.model.Medida
import br.com.alinealves.avaliacaopostural.domain.geometry.Simetrografo
import br.com.alinealves.avaliacaopostural.domain.geometry.TamanhoGrade
import br.com.alinealves.avaliacaopostural.domain.repository.AlunoRepository
import br.com.alinealves.avaliacaopostural.domain.repository.AvaliacaoRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import javax.inject.Inject

/** Tudo o que a tela de análise de uma foto precisa. */
data class AnaliseFoto(
    val fotoComPontos: FotoComPontos,
    /** Altura do aluno para calibrar a escala (null = sem calibração). */
    val alturaAlunoCm: Double?,
    val editavel: Boolean,
) {
    fun simetrografo(ajustes: AjustesSimetrografo, tamanho: TamanhoGrade): Simetrografo {
        val f = fotoComPontos
        return CalculoSimetrografo.calcular(
            larguraPx = f.foto.larguraPx,
            alturaPx = f.foto.alturaPx,
            vista = f.slot.vista,
            regra = f.slot.regraLinhaPrumo,
            pontos = f.pontos,
            alturaAlunoCm = alturaAlunoCm,
            ajustes = ajustes,
            tamanhoGrade = tamanho,
        )
    }

    /** Medidas da vista (seção 7) sobre a foto original, no sistema corrigido de [simetrografo]. */
    fun medidas(simetrografo: Simetrografo): List<Medida> = CalculoMedidas.calcular(
        vista = fotoComPontos.slot.vista,
        codigos = fotoComPontos.slot.medidas,
        pontos = fotoComPontos.pontos,
        simetrografo = simetrografo,
    )
}

class ObservarAnaliseFoto @Inject constructor(
    private val observarFotoComPontos: ObservarFotoComPontos,
    private val avaliacoes: AvaliacaoRepository,
    private val alunos: AlunoRepository,
) {
    operator fun invoke(avaliacaoId: Long, slot: Int): Flow<AnaliseFoto?> = combine(
        observarFotoComPontos(avaliacaoId, slot),
        avaliacoes.observar(avaliacaoId),
        flow {
            val alunoId = avaliacoes.buscar(avaliacaoId)?.alunoId
            emit(alunoId?.let { alunos.buscarPorId(it) }?.alturaCm)
        },
    ) { foto, avaliacao, altura ->
        if (foto == null || avaliacao == null) null else AnaliseFoto(foto, altura, avaliacao.editavel)
    }
}

class SalvarAjustesSimetrografo @Inject constructor(
    private val avaliacoes: AvaliacaoRepository,
) {
    /** @return false se a avaliação estiver aprovada ou a foto tiver sido trocada/removida. */
    suspend operator fun invoke(avaliacaoId: Long, slot: Int, ajustes: AjustesSimetrografo): Boolean {
        val avaliacao = avaliacoes.buscar(avaliacaoId) ?: return false
        if (!avaliacao.editavel) return false
        val foto = avaliacoes.buscarFoto(avaliacaoId, slot) ?: return false
        val limitado = ajustes.copy(
            rotacaoGraus = ajustes.rotacaoGraus.coerceIn(-CalculoSimetrografo.ROTACAO_MAXIMA, CalculoSimetrografo.ROTACAO_MAXIMA),
        )
        return avaliacoes.salvarAjustesSimetrografo(foto.comAjustes(limitado))
    }
}
