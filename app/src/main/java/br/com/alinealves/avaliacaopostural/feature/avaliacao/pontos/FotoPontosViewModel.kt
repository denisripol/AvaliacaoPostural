package br.com.alinealves.avaliacaopostural.feature.avaliacao.pontos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.alinealves.avaliacaopostural.domain.geometry.AjustesSimetrografo
import br.com.alinealves.avaliacaopostural.domain.geometry.CalculoSimetrografo
import br.com.alinealves.avaliacaopostural.domain.geometry.Geometria
import br.com.alinealves.avaliacaopostural.domain.geometry.Ponto
import br.com.alinealves.avaliacaopostural.domain.geometry.Simetrografo
import br.com.alinealves.avaliacaopostural.domain.geometry.TamanhoGrade
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto
import br.com.alinealves.avaliacaopostural.domain.usecase.analise.AnaliseFoto
import br.com.alinealves.avaliacaopostural.domain.usecase.analise.ObservarAnaliseFoto
import br.com.alinealves.avaliacaopostural.domain.usecase.analise.SalvarAjustesSimetrografo
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.abs

enum class Camada { GRADE, PRUMO, NIVEIS, PONTOS, ESQUELETO }

sealed interface Ferramenta {
    data object Nenhuma : Ferramenta

    /** Linha que o profissional alinha a uma vertical real da foto. Pontas em pixels da imagem ORIGINAL. */
    data class Inclinacao(val topo: Ponto, val base: Ponto) : Ferramenta {
        val angulo: Double get() = Geometria.anguloDaVertical(topo, base)
    }

    data object Calibracao : Ferramenta
}

enum class AlvoArraste { PRUMO, TOPO, BASE, INCLINACAO_TOPO, INCLINACAO_BASE }

enum class AvisoSimetrografo { INCLINACAO_LIMITADA, NAO_SALVO }

data class FotoPontosUiState(
    val carregando: Boolean = true,
    val analise: AnaliseFoto? = null,
    val simetrografo: Simetrografo? = null,
    val camadas: Set<Camada> = Camada.entries.toSet(),
    val tamanhoGrade: TamanhoGrade = TamanhoGrade.CINCO_CM,
    val ferramenta: Ferramenta = Ferramenta.Nenhuma,
    val arrastando: AlvoArraste? = null,
    /** Ponto destacado na foto (tocado na lista). */
    val selecionado: TipoPonto? = null,
    val aviso: AvisoSimetrografo? = null,
) {
    val naoEncontrada: Boolean get() = !carregando && analise == null
    val editavel: Boolean get() = analise?.editavel == true
    fun visivel(c: Camada) = c in camadas
}

private data class Interacao(
    val camadas: Set<Camada> = Camada.entries.toSet(),
    val tamanhoGrade: TamanhoGrade = TamanhoGrade.CINCO_CM,
    val ferramenta: Ferramenta = Ferramenta.Nenhuma,
    val arrastando: AlvoArraste? = null,
    val selecionado: TipoPonto? = null,
    val aviso: AvisoSimetrografo? = null,
    /** Ajustes em edição. null = usar os gravados na foto. */
    val ajustes: AjustesSimetrografo? = null,
)

/**
 * Análise de uma foto: pontos detectados + simetrógrafo digital (grade, prumo, níveis,
 * calibração por altura e correção de inclinação).
 *
 * Coordenadas recebidas da tela estão em PIXELS DA IMAGEM ORIGINAL (a tela divide pela escala).
 */
@HiltViewModel(assistedFactory = FotoPontosViewModel.Factory::class)
class FotoPontosViewModel @AssistedInject constructor(
    @Assisted("avaliacaoId") private val avaliacaoId: Long,
    @Assisted("slot") private val slot: Int,
    observarAnalise: ObservarAnaliseFoto,
    private val salvarAjustes: SalvarAjustesSimetrografo,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(@Assisted("avaliacaoId") avaliacaoId: Long, @Assisted("slot") slot: Int): FotoPontosViewModel
    }

    private val interacao = MutableStateFlow(Interacao())

    val state: StateFlow<FotoPontosUiState> = combine(observarAnalise(avaliacaoId, slot), interacao) { analise, i ->
        val ajustes = i.ajustes ?: analise?.fotoComPontos?.foto?.ajustes ?: AjustesSimetrografo()
        FotoPontosUiState(
            carregando = false,
            analise = analise,
            simetrografo = analise?.simetrografo(ajustes, i.tamanhoGrade),
            camadas = i.camadas,
            tamanhoGrade = i.tamanhoGrade,
            ferramenta = i.ferramenta,
            arrastando = i.arrastando,
            selecionado = i.selecionado,
            aviso = i.aviso,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FotoPontosUiState())

    // ---------- camadas e visualização ----------

    fun alternar(camada: Camada) = interacao.update {
        it.copy(camadas = if (camada in it.camadas) it.camadas - camada else it.camadas + camada)
    }

    fun definirTamanhoGrade(t: TamanhoGrade) = interacao.update { it.copy(tamanhoGrade = t) }

    /** Toca de novo no mesmo ponto = desmarca. Selecionar um ponto liga a exibição dos pontos. */
    fun selecionar(tipo: TipoPonto) = interacao.update {
        if (it.selecionado == tipo) it.copy(selecionado = null) else it.copy(selecionado = tipo, camadas = it.camadas + Camada.PONTOS)
    }

    fun avisoExibido() = interacao.update { it.copy(aviso = null) }

    // ---------- arraste ----------

    /**
     * Decide o que será arrastado a partir do toque.
     * @param toleranciaPx distância máxima (em pixels da imagem) para "pegar" uma linha.
     * @return true se algo foi pego.
     */
    fun iniciarArraste(toque: Ponto, toleranciaPx: Double): Boolean {
        val s = state.value
        val sim = s.simetrografo ?: return false
        if (!s.editavel) return false
        val corrigido = Geometria.paraCorrigido(toque, sim.centro, sim.rotacaoGraus)

        val candidatos = buildList {
            when (val f = s.ferramenta) {
                is Ferramenta.Inclinacao -> {
                    add(AlvoArraste.INCLINACAO_TOPO to toque.distancia(f.topo))
                    add(AlvoArraste.INCLINACAO_BASE to toque.distancia(f.base))
                }
                Ferramenta.Calibracao -> {
                    sim.topoCabecaY?.let { add(AlvoArraste.TOPO to abs(corrigido.y - it)) }
                    sim.baseY?.let { add(AlvoArraste.BASE to abs(corrigido.y - it)) }
                    if (s.visivel(Camada.PRUMO)) add(AlvoArraste.PRUMO to abs(corrigido.x - sim.prumoX))
                }
                Ferramenta.Nenhuma ->
                    if (s.visivel(Camada.PRUMO)) add(AlvoArraste.PRUMO to abs(corrigido.x - sim.prumoX))
            }
        }
        val fator = if (s.ferramenta is Ferramenta.Inclinacao) 2.0 else 1.0 // alças são alvos menores
        val alvo = candidatos.filter { it.second <= toleranciaPx * fator }.minByOrNull { it.second }?.first
        interacao.update { it.copy(arrastando = alvo) }
        return alvo != null
    }

    fun arrastar(toque: Ponto) {
        val s = state.value
        val sim = s.simetrografo ?: return
        val alvo = interacao.value.arrastando ?: return
        val w = sim.larguraPx.toDouble()
        val h = sim.alturaPx.toDouble()
        val corrigido = Geometria.paraCorrigido(toque, sim.centro, sim.rotacaoGraus)
        val atuais = ajustesAtuais()
        interacao.update { i ->
            when (alvo) {
                AlvoArraste.PRUMO -> i.copy(ajustes = atuais.copy(prumoX = (corrigido.x / w).coerceIn(0.0, 1.0)))
                AlvoArraste.TOPO -> {
                    val limite = (sim.baseY ?: h) / h - DISTANCIA_MINIMA_TOPO_BASE
                    i.copy(ajustes = atuais.copy(topoCabecaY = (corrigido.y / h).coerceIn(0.0, limite.coerceAtLeast(0.0))))
                }
                AlvoArraste.BASE -> {
                    val limite = (sim.topoCabecaY ?: 0.0) / h + DISTANCIA_MINIMA_TOPO_BASE
                    i.copy(ajustes = atuais.copy(baseY = (corrigido.y / h).coerceIn(limite.coerceAtMost(1.0), 1.0)))
                }
                AlvoArraste.INCLINACAO_TOPO, AlvoArraste.INCLINACAO_BASE -> {
                    val f = i.ferramenta as? Ferramenta.Inclinacao ?: return@update i
                    val p = Ponto(toque.x.coerceIn(0.0, w), toque.y.coerceIn(0.0, h))
                    i.copy(ferramenta = if (alvo == AlvoArraste.INCLINACAO_TOPO) f.copy(topo = p) else f.copy(base = p))
                }
            }
        }
    }

    fun finalizarArraste() {
        val alvo = interacao.value.arrastando
        interacao.update { it.copy(arrastando = null) }
        if (alvo == AlvoArraste.PRUMO || alvo == AlvoArraste.TOPO || alvo == AlvoArraste.BASE) persistir(ajustesAtuais())
    }

    // ---------- ferramentas ----------

    fun iniciarInclinacao() {
        val sim = state.value.simetrografo ?: return
        if (!state.value.editavel) return
        // Começa na vertical já corrigida, no centro da imagem.
        val topo = Geometria.doCorrigido(Ponto(sim.centro.x, sim.alturaPx * 0.15), sim.centro, sim.rotacaoGraus)
        val base = Geometria.doCorrigido(Ponto(sim.centro.x, sim.alturaPx * 0.85), sim.centro, sim.rotacaoGraus)
        interacao.update { it.copy(ferramenta = Ferramenta.Inclinacao(topo, base)) }
    }

    fun aplicarInclinacao() {
        val f = interacao.value.ferramenta as? Ferramenta.Inclinacao ?: return
        val limitado = f.angulo.coerceIn(-CalculoSimetrografo.ROTACAO_MAXIMA, CalculoSimetrografo.ROTACAO_MAXIMA)
        val novos = ajustesAtuais().copy(rotacaoGraus = limitado)
        interacao.update {
            it.copy(
                ajustes = novos,
                ferramenta = Ferramenta.Nenhuma,
                aviso = if (limitado != f.angulo) AvisoSimetrografo.INCLINACAO_LIMITADA else it.aviso,
            )
        }
        persistir(novos)
    }

    fun zerarInclinacao() {
        val novos = ajustesAtuais().copy(rotacaoGraus = 0.0)
        interacao.update { it.copy(ajustes = novos, ferramenta = Ferramenta.Nenhuma) }
        persistir(novos)
    }

    fun iniciarCalibracao() {
        if (!state.value.editavel) return
        interacao.update { it.copy(ferramenta = Ferramenta.Calibracao) }
    }

    fun fecharFerramenta() = interacao.update { it.copy(ferramenta = Ferramenta.Nenhuma, arrastando = null) }

    fun restaurarPrumo() = alterarEPersistir { it.copy(prumoX = null) }

    fun restaurarCalibracao() = alterarEPersistir { it.copy(topoCabecaY = null, baseY = null) }

    // ---------- internos ----------

    private fun alterarEPersistir(f: (AjustesSimetrografo) -> AjustesSimetrografo) {
        if (!state.value.editavel) return
        val novos = f(ajustesAtuais())
        interacao.update { it.copy(ajustes = novos) }
        persistir(novos)
    }

    private fun ajustesAtuais(): AjustesSimetrografo =
        interacao.value.ajustes ?: state.value.analise?.fotoComPontos?.foto?.ajustes ?: AjustesSimetrografo()

    private fun persistir(ajustes: AjustesSimetrografo) {
        viewModelScope.launch {
            if (!salvarAjustes(avaliacaoId, slot, ajustes)) {
                interacao.update { it.copy(aviso = AvisoSimetrografo.NAO_SALVO) }
            }
        }
    }

    private companion object {
        /** Topo e base não podem se cruzar: mantêm ao menos 10% da altura da imagem de distância. */
        const val DISTANCIA_MINIMA_TOPO_BASE = 0.1
    }
}
