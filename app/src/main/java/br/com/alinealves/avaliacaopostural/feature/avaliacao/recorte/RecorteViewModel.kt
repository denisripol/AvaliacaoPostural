package br.com.alinealves.avaliacaopostural.feature.avaliacao.recorte

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.alinealves.avaliacaopostural.domain.geometry.AjustesSimetrografo
import br.com.alinealves.avaliacaopostural.domain.geometry.Contorno
import br.com.alinealves.avaliacaopostural.domain.geometry.Mascara
import br.com.alinealves.avaliacaopostural.domain.geometry.Pincel
import br.com.alinealves.avaliacaopostural.domain.geometry.Pincelada
import br.com.alinealves.avaliacaopostural.domain.geometry.Ponto
import br.com.alinealves.avaliacaopostural.domain.geometry.Simetrografo
import br.com.alinealves.avaliacaopostural.domain.geometry.TamanhoGrade
import br.com.alinealves.avaliacaopostural.domain.geometry.TransformacaoPeca
import br.com.alinealves.avaliacaopostural.domain.model.CamadaRecorte
import br.com.alinealves.avaliacaopostural.domain.model.PontoAnatomico
import br.com.alinealves.avaliacaopostural.domain.model.Segmento
import br.com.alinealves.avaliacaopostural.domain.model.TransformacaoCamada
import br.com.alinealves.avaliacaopostural.domain.usecase.analise.AnaliseFoto
import br.com.alinealves.avaliacaopostural.domain.usecase.analise.ObservarAnaliseFoto
import br.com.alinealves.avaliacaopostural.domain.usecase.recorte.EditarCamadas
import br.com.alinealves.avaliacaopostural.domain.usecase.recorte.ObservarCamadas
import br.com.alinealves.avaliacaopostural.domain.usecase.recorte.ObterSegmentos
import br.com.alinealves.avaliacaopostural.domain.usecase.recorte.SalvarCaptura
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max

/** Camada pronta para exibir: dados + máscara carregada + contorno fantasma + pontos que ela carrega. */
data class CamadaUi(
    val camada: CamadaRecorte,
    val mascara: Mascara,
    /** Contorno do lugar de onde a peça saiu (pixels da imagem). */
    val contorno: List<List<Ponto>>,
    /** Pontos anatômicos dentro da peça: se movem com ela. */
    val pontos: List<PontoAnatomico>,
)

sealed interface ModoRecorte {
    data object Normal : ModoRecorte

    /** Desenhando o laço (pixels da imagem). */
    data class Laco(val pontos: List<Ponto> = emptyList()) : ModoRecorte

    /** Ajuste do recorte com o pincel antes de confirmar. */
    data class Ajuste(
        val segmento: Segmento,
        val base: Mascara,
        val pinceladas: List<Pincelada> = emptyList(),
        val tracoAtual: Pincelada? = null,
        val adicionar: Boolean = true,
        val raio: Double = 30.0,
    ) : ModoRecorte
}

enum class MensagemRecorte { FALHA_SEGMENTACAO, RECORTE_VAZIO, NAO_SALVO, CAPTURA_SALVA }

data class RecorteUiState(
    val carregando: Boolean = true,
    val analise: AnaliseFoto? = null,
    val simetrografo: Simetrografo? = null,
    val camadas: List<CamadaUi> = emptyList(),
    val selecionada: Long? = null,
    val modo: ModoRecorte = ModoRecorte.Normal,
    val segmentando: Boolean = false,
    /** Segmentos do recorte automático (null = ainda não calculados). */
    val segmentos: Map<Segmento, Mascara>? = null,
    val mensagem: MensagemRecorte? = null,
) {
    val editavel: Boolean get() = analise?.editavel == true
    val naoEncontrada: Boolean get() = !carregando && analise == null
    val camadaSelecionada: CamadaUi? get() = camadas.firstOrNull { it.camada.id == selecionada }
}

private data class Interacao(
    val selecionada: Long? = null,
    val modo: ModoRecorte = ModoRecorte.Normal,
    val segmentando: Boolean = false,
    val segmentos: Map<Segmento, Mascara>? = null,
    val mensagem: MensagemRecorte? = null,
    /** Transformação ao vivo da camada sendo movida (persistida ao soltar). */
    val edicao: Pair<Long, CamadaRecorte>? = null,
)

/**
 * Recorte de segmentos corporais (seção 5A). Análise visual: nada aqui altera pontos nem medidas.
 * Coordenadas recebidas da tela em PIXELS DA IMAGEM ORIGINAL.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel(assistedFactory = RecorteViewModel.Factory::class)
class RecorteViewModel @AssistedInject constructor(
    @Assisted("avaliacaoId") private val avaliacaoId: Long,
    @Assisted("slot") private val slot: Int,
    observarAnalise: ObservarAnaliseFoto,
    private val observarCamadas: ObservarCamadas,
    private val obterSegmentos: ObterSegmentos,
    private val editarCamadas: EditarCamadas,
    private val salvarCapturaUc: SalvarCaptura,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(@Assisted("avaliacaoId") avaliacaoId: Long, @Assisted("slot") slot: Int): RecorteViewModel
    }

    private val interacao = MutableStateFlow(Interacao())

    /** Máscara e contorno por camada (carregar e contornar custa; faz uma vez por camada). */
    private val mascaras = MutableStateFlow<Map<Long, Pair<Mascara, List<List<Ponto>>>>>(emptyMap())

    private val analise = observarAnalise(avaliacaoId, slot)

    private val camadasGravadas = analise
        .map { it?.fotoComPontos?.foto?.id }
        .distinctUntilChanged()
        .flatMapLatest { fotoId -> if (fotoId == null) flowOf(emptyList()) else observarCamadas(fotoId) }

    val state: StateFlow<RecorteUiState> = combine(analise, camadasGravadas, mascaras, interacao) { a, camadas, masc, i ->
        carregarMascarasQueFaltam(camadas, masc.keys)
        val pontos = a?.fotoComPontos?.pontosEfetivos.orEmpty()
        val foto = a?.fotoComPontos?.foto
        RecorteUiState(
            carregando = false,
            analise = a,
            simetrografo = a?.simetrografo(foto?.ajustes ?: AjustesSimetrografo(), TamanhoGrade.CINCO_CM),
            camadas = camadas.mapNotNull { c ->
                val (m, contorno) = masc[c.id] ?: return@mapNotNull null
                val atual = i.edicao?.takeIf { it.first == c.id }?.second ?: c
                CamadaUi(
                    camada = atual,
                    mascara = m,
                    contorno = contorno,
                    pontos = if (foto == null) emptyList() else pontos.filter { p -> m.contem(p.x * foto.larguraPx, p.y * foto.alturaPx) },
                )
            },
            selecionada = i.selecionada,
            modo = i.modo,
            segmentando = i.segmentando,
            segmentos = i.segmentos,
            mensagem = i.mensagem,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RecorteUiState())

    private val carregando = mutableSetOf<Long>()

    private fun carregarMascarasQueFaltam(camadas: List<CamadaRecorte>, prontas: Set<Long>) {
        camadas.filter { it.id !in prontas && carregando.add(it.id) }.forEach { c ->
            viewModelScope.launch {
                val m = editarCamadas.mascara(c) ?: return@launch
                val contorno = withContext(Dispatchers.Default) {
                    Contorno.extrair(m, passo = max(2, max(m.largura, m.altura) / 150))
                }
                mascaras.update { it + (c.id to (m to contorno)) }
            }
        }
    }

    fun mensagemExibida() = interacao.update { it.copy(mensagem = null) }

    // ---------- seleção e gestos ----------

    fun selecionar(id: Long?) = interacao.update { it.copy(selecionada = if (it.selecionada == id) null else id) }

    /** Camada visível mais acima que contém o ponto (já desfazendo a posição da peça). */
    private fun camadaEm(p: Ponto): CamadaUi? = state.value.camadas
        .filter { it.camada.visivel }
        .sortedByDescending { it.camada.ordem }
        .firstOrNull { c ->
            val local = TransformacaoPeca.inverter(p, c.camada.transformacao, Ponto(c.camada.pivoX, c.camada.pivoY))
            c.mascara.contem(local.x, local.y)
        }

    fun tocar(p: Ponto) {
        if (interacao.value.modo != ModoRecorte.Normal) return
        interacao.update { it.copy(selecionada = camadaEm(p)?.camada?.id) }
    }

    private var inicioArraste: Ponto? = null

    /** @return true se o gesto foi aceito (ex.: começou sobre uma camada). */
    fun iniciarGesto(p: Ponto): Boolean {
        val s = state.value
        if (!s.editavel) return false
        return when (val m = s.modo) {
            ModoRecorte.Normal -> {
                val alvo = camadaEm(p) ?: return false
                inicioArraste = p
                interacao.update { it.copy(selecionada = alvo.camada.id, edicao = alvo.camada.id to alvo.camada) }
                true
            }
            is ModoRecorte.Laco -> {
                interacao.update { it.copy(modo = ModoRecorte.Laco(listOf(p))) }
                true
            }
            is ModoRecorte.Ajuste -> {
                interacao.update { it.copy(modo = m.copy(tracoAtual = Pincelada(listOf(p), m.raio, m.adicionar))) }
                true
            }
        }
    }

    fun moverGesto(p: Ponto) {
        when (val m = interacao.value.modo) {
            ModoRecorte.Normal -> {
                val inicio = inicioArraste ?: return
                val (id, base) = interacao.value.edicao ?: return
                val t = base.transformacao
                interacao.update {
                    it.copy(edicao = id to base.copy(transformacao = t.copy(dx = t.dx + p.x - inicio.x, dy = t.dy + p.y - inicio.y)))
                }
                // Acumula a partir do último ponto.
                inicioArraste = p
            }
            is ModoRecorte.Laco -> {
                val ultimo = m.pontos.lastOrNull()
                if (ultimo == null || ultimo.distancia(p) >= PASSO_LACO_PX) {
                    interacao.update { it.copy(modo = m.copy(pontos = m.pontos + p)) }
                }
            }
            is ModoRecorte.Ajuste -> {
                val traco = m.tracoAtual ?: return
                interacao.update { it.copy(modo = m.copy(tracoAtual = traco.copy(pontos = traco.pontos + p))) }
            }
        }
    }

    /** Dois dedos: gira, amplia e move a camada selecionada. [pan] em pixels da imagem. */
    fun transformar(pan: Ponto, fatorEscala: Double, rotacaoGraus: Double) {
        val s = state.value
        if (!s.editavel || s.modo != ModoRecorte.Normal) return
        val selecionada = interacao.value.selecionada ?: return
        val atual = interacao.value.edicao?.takeIf { it.first == selecionada }?.second
            ?: s.camadas.firstOrNull { it.camada.id == selecionada }?.camada
            ?: return
        val t = atual.transformacao
        val nova = t.copy(
            dx = t.dx + pan.x,
            dy = t.dy + pan.y,
            escala = (t.escala * fatorEscala).coerceIn(EditarCamadas.ESCALA_MIN, EditarCamadas.ESCALA_MAX),
            rotacaoGraus = normalizarAngulo(t.rotacaoGraus + rotacaoGraus),
        )
        interacao.update { it.copy(edicao = atual.id to atual.copy(transformacao = nova)) }
    }

    fun finalizarGesto() {
        inicioArraste = null
        when (val m = interacao.value.modo) {
            ModoRecorte.Normal -> interacao.value.edicao?.second?.let { persistir(it) }
            is ModoRecorte.Laco -> {
                val foto = state.value.analise?.fotoComPontos?.foto ?: return
                val mascara = Mascara.doPoligono(m.pontos, foto.larguraPx, foto.alturaPx)
                interacao.update {
                    if (mascara.vazia) it.copy(modo = ModoRecorte.Laco(), mensagem = MensagemRecorte.RECORTE_VAZIO)
                    else it.copy(modo = ModoRecorte.Ajuste(Segmento.LIVRE, mascara))
                }
            }
            is ModoRecorte.Ajuste -> {
                val traco = m.tracoAtual ?: return
                interacao.update { it.copy(modo = m.copy(pinceladas = m.pinceladas + traco, tracoAtual = null)) }
            }
        }
    }

    // ---------- criar recortes ----------

    fun iniciarLaco() {
        if (state.value.editavel) interacao.update { it.copy(modo = ModoRecorte.Laco(), selecionada = null) }
    }

    /** Calcula (uma vez) os 9 segmentos do recorte automático. */
    fun carregarSegmentos() {
        if (interacao.value.segmentos != null || interacao.value.segmentando || !state.value.editavel) return
        interacao.update { it.copy(segmentando = true) }
        viewModelScope.launch {
            when (val r = obterSegmentos(avaliacaoId, slot)) {
                is ObterSegmentos.Resultado.Sucesso -> interacao.update { it.copy(segmentando = false, segmentos = r.segmentos) }
                else -> interacao.update { it.copy(segmentando = false, mensagem = MensagemRecorte.FALHA_SEGMENTACAO) }
            }
        }
    }

    fun escolherSegmento(segmento: Segmento) {
        val m = interacao.value.segmentos?.get(segmento) ?: return
        interacao.update { it.copy(modo = ModoRecorte.Ajuste(segmento, m), selecionada = null) }
    }

    fun pincelAdicionar(adicionar: Boolean) = atualizarAjuste { it.copy(adicionar = adicionar) }

    fun raioPincel(raio: Double) = atualizarAjuste { it.copy(raio = raio.coerceIn(RAIO_MIN, RAIO_MAX)) }

    fun desfazerPincelada() = atualizarAjuste { it.copy(pinceladas = it.pinceladas.dropLast(1)) }

    fun cancelar() = interacao.update { it.copy(modo = ModoRecorte.Normal) }

    fun confirmarAjuste() {
        val m = interacao.value.modo as? ModoRecorte.Ajuste ?: return
        val foto = state.value.analise?.fotoComPontos?.foto ?: return
        viewModelScope.launch {
            val final = withContext(Dispatchers.Default) { Pincel.aplicar(m.base, m.pinceladas, foto.larguraPx, foto.alturaPx) }
            val criada = editarCamadas.criar(avaliacaoId, slot, m.segmento, final)
            interacao.update {
                if (criada == null) it.copy(mensagem = if (final.vazia) MensagemRecorte.RECORTE_VAZIO else MensagemRecorte.NAO_SALVO)
                else it.copy(modo = ModoRecorte.Normal, selecionada = criada.id)
            }
        }
    }

    private fun atualizarAjuste(f: (ModoRecorte.Ajuste) -> ModoRecorte.Ajuste) = interacao.update { i ->
        (i.modo as? ModoRecorte.Ajuste)?.let { i.copy(modo = f(it)) } ?: i
    }

    // ---------- propriedades da camada ----------

    fun alternarVisibilidade(id: Long) = alterar(id) { it.copy(visivel = !it.visivel) }

    fun espelhar(id: Long) = alterar(id) { it.copy(transformacao = it.transformacao.copy(espelhado = !it.transformacao.espelhado)) }

    fun voltarAoOriginal(id: Long) = alterar(id) { it.copy(transformacao = TransformacaoCamada(espelhado = false)) }

    /** Transparência 0 (opaca) a 1 (invisível). Ao vivo; grave com [finalizarTransparencia]. */
    fun definirTransparencia(id: Long, transparencia: Double) {
        val c = state.value.camadas.firstOrNull { it.camada.id == id }?.camada ?: return
        interacao.update { it.copy(edicao = id to c.copy(opacidade = (1 - transparencia).coerceIn(0.0, 1.0))) }
    }

    fun finalizarTransparencia() = interacao.value.edicao?.second?.let { persistir(it) }

    fun remover(id: Long) {
        val c = state.value.camadas.firstOrNull { it.camada.id == id }?.camada ?: return
        viewModelScope.launch {
            if (editarCamadas.remover(avaliacaoId, c)) {
                interacao.update { it.copy(selecionada = if (it.selecionada == id) null else it.selecionada) }
                mascaras.update { it - id }
            }
        }
    }

    private fun alterar(id: Long, f: (CamadaRecorte) -> CamadaRecorte) {
        val c = state.value.camadas.firstOrNull { it.camada.id == id }?.camada ?: return
        val nova = f(c)
        interacao.update { it.copy(edicao = id to nova) }
        persistir(nova)
    }

    private fun persistir(c: CamadaRecorte) {
        viewModelScope.launch {
            if (!editarCamadas.atualizar(avaliacaoId, c)) {
                interacao.update { it.copy(edicao = null, mensagem = MensagemRecorte.NAO_SALVO) }
            }
        }
    }

    // ---------- captura ----------

    fun salvarCaptura(jpeg: ByteArray, legenda: String) {
        val fotoId = state.value.analise?.fotoComPontos?.foto?.id
        viewModelScope.launch {
            val ok = salvarCapturaUc(avaliacaoId, fotoId, jpeg, legenda) != null
            interacao.update { it.copy(mensagem = if (ok) MensagemRecorte.CAPTURA_SALVA else MensagemRecorte.NAO_SALVO) }
        }
    }

    private companion object {
        const val PASSO_LACO_PX = 4.0
        const val RAIO_MIN = 5.0
        const val RAIO_MAX = 120.0

        fun normalizarAngulo(a: Double): Double {
            var r = a % 360.0
            if (r > 180) r -= 360
            if (r <= -180) r += 360
            return r
        }
    }
}
