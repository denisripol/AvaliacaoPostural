package br.com.alinealves.avaliacaopostural.feature.avaliacao.pontos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.alinealves.avaliacaopostural.domain.geometry.AjustesSimetrografo
import br.com.alinealves.avaliacaopostural.domain.geometry.CalculoSimetrografo
import br.com.alinealves.avaliacaopostural.domain.geometry.Geometria
import br.com.alinealves.avaliacaopostural.domain.geometry.GuiaMarcacao
import br.com.alinealves.avaliacaopostural.domain.geometry.Ponto
import br.com.alinealves.avaliacaopostural.domain.geometry.Simetrografo
import br.com.alinealves.avaliacaopostural.domain.geometry.TamanhoGrade
import br.com.alinealves.avaliacaopostural.domain.model.PontoAnatomico
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto
import br.com.alinealves.avaliacaopostural.domain.repository.RegrasRepository
import br.com.alinealves.avaliacaopostural.domain.rules.ConjuntoRegras
import br.com.alinealves.avaliacaopostural.domain.rules.MedidaClassificada
import br.com.alinealves.avaliacaopostural.domain.rules.MotorRegras
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import br.com.alinealves.avaliacaopostural.domain.usecase.analise.AnaliseFoto
import br.com.alinealves.avaliacaopostural.domain.usecase.analise.EditarPontos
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

    /** Marcação manual guiada: o próximo toque na foto marca este ponto. */
    data class MarcarPonto(val tipo: TipoPonto) : Ferramenta
}

sealed interface AlvoArraste {
    data object Prumo : AlvoArraste
    data object Topo : AlvoArraste
    data object Base : AlvoArraste
    data object InclinacaoTopo : AlvoArraste
    data object InclinacaoBase : AlvoArraste
    data class PontoFoto(val pontoId: Long) : AlvoArraste
}

enum class AvisoSimetrografo { INCLINACAO_LIMITADA, NAO_SALVO }

data class FotoPontosUiState(
    val carregando: Boolean = true,
    /** Análise com a edição em andamento já aplicada (recálculo ao vivo). */
    val analise: AnaliseFoto? = null,
    val simetrografo: Simetrografo? = null,
    val camadas: Set<Camada> = Camada.entries.toSet(),
    val tamanhoGrade: TamanhoGrade = TamanhoGrade.CINCO_CM,
    val ferramenta: Ferramenta = Ferramenta.Nenhuma,
    val arrastando: AlvoArraste? = null,
    /** Ponto destacado na foto. */
    val selecionado: TipoPonto? = null,
    /** Na marcação manual: onde o ponto costuma ficar (normalizado). Só uma sugestão visual. */
    val guia: Ponto? = null,
    val aviso: AvisoSimetrografo? = null,
    /** Medidas da vista, recalculadas a cada movimento de ponto/linha, já classificadas pelas regras. */
    val medidas: List<MedidaClassificada> = emptyList(),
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
    val movido: Boolean = false,
    val selecionado: TipoPonto? = null,
    val aviso: AvisoSimetrografo? = null,
    /** Ajustes do simetrógrafo em edição. null = usar os gravados na foto. */
    val ajustes: AjustesSimetrografo? = null,
    /**
     * Ponto sendo arrastado (ou recém-solto, até o banco confirmar a nova posição).
     * Substitui o ponto de mesmo id: tudo é recalculado ao vivo enquanto o dedo se move.
     */
    val pontoEmEdicao: PontoAnatomico? = null,
)

/**
 * Revisão de uma foto: pontos (arrastar, marcar, confirmar) + simetrógrafo digital.
 * Coordenadas recebidas da tela estão em PIXELS DA IMAGEM ORIGINAL (a tela já desfez zoom e escala).
 */
@HiltViewModel(assistedFactory = FotoPontosViewModel.Factory::class)
class FotoPontosViewModel @AssistedInject constructor(
    @Assisted("avaliacaoId") private val avaliacaoId: Long,
    @Assisted("slot") private val slot: Int,
    observarAnalise: ObservarAnaliseFoto,
    private val salvarAjustes: SalvarAjustesSimetrografo,
    private val editarPontos: EditarPontos,
    regras: RegrasRepository,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(@Assisted("avaliacaoId") avaliacaoId: Long, @Assisted("slot") slot: Int): FotoPontosViewModel
    }

    private val interacao = MutableStateFlow(Interacao())

    /** Regras de classificação; null se o arquivo não puder ser lido (medidas aparecem sem classificação). */
    private val conjuntoRegras = flow<ConjuntoRegras?> { emit(regras.carregar()) }.catch { emit(null) }

    val state: StateFlow<FotoPontosUiState> = combine(observarAnalise(avaliacaoId, slot), interacao, conjuntoRegras) { gravada, i, conjunto ->
        val analise = gravada?.let { aplicarEdicao(it, i) }
        val ajustes = i.ajustes ?: analise?.fotoComPontos?.foto?.ajustes ?: AjustesSimetrografo()
        val guia = (i.ferramenta as? Ferramenta.MarcarPonto)?.let { f ->
            analise?.fotoComPontos?.let { d ->
                GuiaMarcacao.estimar(f.tipo, d.slot.vista, d.pontos, d.foto.larguraPx, d.foto.alturaPx)
            }
        }
        val simetrografo = analise?.simetrografo(ajustes, i.tamanhoGrade)
        FotoPontosUiState(
            carregando = false,
            analise = analise,
            medidas = if (analise != null && simetrografo != null) classificar(analise, simetrografo, conjunto) else emptyList(),
            simetrografo = simetrografo,
            camadas = i.camadas,
            tamanhoGrade = i.tamanhoGrade,
            ferramenta = i.ferramenta,
            arrastando = i.arrastando,
            selecionado = i.selecionado,
            guia = guia,
            aviso = i.aviso,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FotoPontosUiState())

    private fun classificar(analise: AnaliseFoto, sim: Simetrografo, conjunto: ConjuntoRegras?): List<MedidaClassificada> {
        val slotProtocolo = analise.fotoComPontos.slot
        return analise.medidas(sim).map { m ->
            if (conjunto == null) MedidaClassificada(slotProtocolo.id, slotProtocolo.vista, m, null, null)
            else MotorRegras.classificar(conjunto, slotProtocolo.id, slotProtocolo.vista, m)
        }
    }

    /** Aplica o ponto em edição; descarta a edição quando o banco já tem a mesma posição. */
    private fun aplicarEdicao(a: AnaliseFoto, i: Interacao): AnaliseFoto {
        val editado = i.pontoEmEdicao ?: return a
        val pontos = a.fotoComPontos.pontos
        val gravado = pontos.firstOrNull { it.id == editado.id }
        if (gravado == null || (gravado.x == editado.x && gravado.y == editado.y && i.arrastando == null)) return a
        return a.copy(fotoComPontos = a.fotoComPontos.copy(pontos = pontos.map { if (it.id == editado.id) editado else it }))
    }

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

    // ---------- toque e arraste ----------

    /**
     * Toque simples (sem arrastar). Na marcação manual, marca o ponto; senão seleciona o ponto mais
     * próximo (ou limpa a seleção).
     */
    fun tocar(toque: Ponto, toleranciaPx: Double) {
        val s = state.value
        val dados = s.analise?.fotoComPontos ?: return
        val f = s.ferramenta
        if (f is Ferramenta.MarcarPonto) {
            if (!s.editavel) return
            val x = toque.x / dados.foto.larguraPx
            val y = toque.y / dados.foto.alturaPx
            viewModelScope.launch {
                val marcado = editarPontos.marcar(avaliacaoId, slot, f.tipo, x, y, dados.pontos)
                if (marcado == null) {
                    interacao.update { it.copy(aviso = AvisoSimetrografo.NAO_SALVO) }
                } else if (!f.tipo.multiplo) {
                    avancarMarcacao(depoisDe = f.tipo)
                }
            }
            return
        }
        val perto = pontoMaisProximo(toque, toleranciaPx)
        interacao.update { it.copy(selecionado = perto?.tipo) }
    }

    /**
     * Decide o que será arrastado a partir do toque (chamado no instante em que o dedo encosta).
     * Pontos têm prioridade sobre linhas. @return true se algo foi pego.
     */
    fun iniciarArraste(toque: Ponto, toleranciaPx: Double): Boolean {
        val s = state.value
        val sim = s.simetrografo ?: return false
        if (!s.editavel) return false
        val corrigido = Geometria.paraCorrigido(toque, sim.centro, sim.rotacaoGraus)

        val alvo: AlvoArraste? = when (val f = s.ferramenta) {
            is Ferramenta.Inclinacao -> listOf(
                AlvoArraste.InclinacaoTopo to toque.distancia(f.topo),
                AlvoArraste.InclinacaoBase to toque.distancia(f.base),
            ).filter { it.second <= toleranciaPx * 2 }.minByOrNull { it.second }?.first // alças são alvos menores
            Ferramenta.Calibracao -> linhaMaisProxima(sim, corrigido, toleranciaPx, comCalibracao = true)
            Ferramenta.Nenhuma, is Ferramenta.MarcarPonto ->
                pontoMaisProximo(toque, toleranciaPx)?.let { AlvoArraste.PontoFoto(it.id) }
                    ?: linhaMaisProxima(sim, corrigido, toleranciaPx, comCalibracao = false)
        }
        val ponto = (alvo as? AlvoArraste.PontoFoto)?.let { a -> s.analise?.fotoComPontos?.pontos?.firstOrNull { it.id == a.pontoId } }
        interacao.update {
            it.copy(
                arrastando = alvo,
                movido = false,
                pontoEmEdicao = ponto ?: it.pontoEmEdicao,
                selecionado = ponto?.tipo ?: it.selecionado,
            )
        }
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
            val novo = when (alvo) {
                AlvoArraste.Prumo -> i.copy(ajustes = atuais.copy(prumoX = (corrigido.x / w).coerceIn(0.0, 1.0)))
                AlvoArraste.Topo -> {
                    val limite = ((sim.baseY ?: h) / h - DISTANCIA_MINIMA_TOPO_BASE).coerceAtLeast(0.0)
                    i.copy(ajustes = atuais.copy(topoCabecaY = (corrigido.y / h).coerceIn(0.0, limite)))
                }
                AlvoArraste.Base -> {
                    val limite = ((sim.topoCabecaY ?: 0.0) / h + DISTANCIA_MINIMA_TOPO_BASE).coerceAtMost(1.0)
                    i.copy(ajustes = atuais.copy(baseY = (corrigido.y / h).coerceIn(limite, 1.0)))
                }
                AlvoArraste.InclinacaoTopo, AlvoArraste.InclinacaoBase -> {
                    val f = i.ferramenta as? Ferramenta.Inclinacao ?: return@update i
                    val p = Ponto(toque.x.coerceIn(0.0, w), toque.y.coerceIn(0.0, h))
                    i.copy(ferramenta = if (alvo == AlvoArraste.InclinacaoTopo) f.copy(topo = p) else f.copy(base = p))
                }
                is AlvoArraste.PontoFoto -> {
                    val p = i.pontoEmEdicao ?: return@update i
                    i.copy(pontoEmEdicao = p.copy(x = (toque.x / w).coerceIn(0.0, 1.0), y = (toque.y / h).coerceIn(0.0, 1.0)))
                }
            }
            novo.copy(movido = true)
        }
    }

    fun finalizarArraste() {
        val i = interacao.value
        val alvo = i.arrastando
        interacao.update { it.copy(arrastando = null) }
        if (!i.movido) return // só encostou: não altera nada (nem a origem do ponto)
        when (alvo) {
            AlvoArraste.Prumo, AlvoArraste.Topo, AlvoArraste.Base -> persistir(ajustesAtuais())
            is AlvoArraste.PontoFoto -> i.pontoEmEdicao?.let { p ->
                viewModelScope.launch {
                    val salvo = editarPontos.mover(avaliacaoId, p, p.x, p.y)
                    interacao.update {
                        if (salvo == null) it.copy(pontoEmEdicao = null, aviso = AvisoSimetrografo.NAO_SALVO)
                        else it.copy(pontoEmEdicao = salvo)
                    }
                }
            }
            else -> Unit
        }
    }

    // ---------- revisão de pontos ----------

    fun iniciarMarcacao(tipo: TipoPonto) {
        if (!state.value.editavel) return
        interacao.update { it.copy(ferramenta = Ferramenta.MarcarPonto(tipo), selecionado = tipo, camadas = it.camadas + Camada.PONTOS) }
    }

    /** Pula para o próximo ponto pendente da vista (ou encerra a marcação). */
    fun proximoPonto() {
        val atual = (interacao.value.ferramenta as? Ferramenta.MarcarPonto)?.tipo ?: return
        avancarMarcacao(depoisDe = atual)
    }

    private fun avancarMarcacao(depoisDe: TipoPonto) {
        val itens = state.value.analise?.fotoComPontos?.itensRevisao.orEmpty()
        val indice = itens.indexOfFirst { it.tipo == depoisDe }
        val proximo = (itens.drop(indice + 1) + itens.take(indice + 1))
            .firstOrNull { !it.marcado && it.tipo != depoisDe && !it.tipo.multiplo }
        interacao.update {
            if (proximo == null) it.copy(ferramenta = Ferramenta.Nenhuma)
            else it.copy(ferramenta = Ferramenta.MarcarPonto(proximo.tipo), selecionado = proximo.tipo)
        }
    }

    fun confirmar(ponto: PontoAnatomico) {
        viewModelScope.launch {
            if (editarPontos.confirmar(avaliacaoId, ponto) == null) {
                interacao.update { it.copy(aviso = AvisoSimetrografo.NAO_SALVO) }
            }
        }
    }

    fun remover(ponto: PontoAnatomico) {
        viewModelScope.launch { editarPontos.remover(avaliacaoId, ponto) }
    }

    // ---------- ferramentas do simetrógrafo ----------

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

    private fun pontoMaisProximo(toque: Ponto, toleranciaPx: Double): PontoAnatomico? {
        val s = state.value
        if (!s.visivel(Camada.PONTOS)) return null
        val dados = s.analise?.fotoComPontos ?: return null
        val w = dados.foto.larguraPx
        val h = dados.foto.alturaPx
        return dados.pontosEfetivos
            .map { it to Ponto(it.x * w, it.y * h).distancia(toque) }
            .filter { it.second <= toleranciaPx }
            .minByOrNull { it.second }
            ?.first
    }

    private fun linhaMaisProxima(sim: Simetrografo, corrigido: Ponto, tol: Double, comCalibracao: Boolean): AlvoArraste? {
        val s = state.value
        return buildList {
            if (comCalibracao) {
                sim.topoCabecaY?.let { add(AlvoArraste.Topo to abs(corrigido.y - it)) }
                sim.baseY?.let { add(AlvoArraste.Base to abs(corrigido.y - it)) }
            }
            if (s.visivel(Camada.PRUMO)) add(AlvoArraste.Prumo to abs(corrigido.x - sim.prumoX))
        }.filter { it.second <= tol }.minByOrNull { it.second }?.first
    }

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
