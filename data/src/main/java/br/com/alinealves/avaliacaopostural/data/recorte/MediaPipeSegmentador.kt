package br.com.alinealves.avaliacaopostural.data.recorte

import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import android.util.Log
import br.com.alinealves.avaliacaopostural.data.imagem.CarregadorImagens
import br.com.alinealves.avaliacaopostural.domain.geometry.DivisaoSegmentos
import br.com.alinealves.avaliacaopostural.domain.geometry.Mascara
import br.com.alinealves.avaliacaopostural.domain.geometry.Ponto
import br.com.alinealves.avaliacaopostural.domain.model.FotoAvaliacao
import br.com.alinealves.avaliacaopostural.domain.model.PontoAnatomico
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto
import br.com.alinealves.avaliacaopostural.domain.pose.FalhaDeteccao
import br.com.alinealves.avaliacaopostural.domain.repository.SegmentadorPessoa
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.framework.image.ByteBufferExtractor
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.imagesegmenter.ImageSegmenter
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object ModeloSegmentacao {
    const val ARQUIVO = "models/selfie_segmenter.tflite"
    const val ORIGEM =
        "https://storage.googleapis.com/mediapipe-models/image_segmenter/selfie_segmenter/float16/1/selfie_segmenter.tflite"
    const val SHA256 = "191ac9529ae506ee0beefa6b2c945a172dab9d07d1e802a290a4e4038226658b"
    const val VERSAO = "MediaPipe ImageSegmenter 1.2.3 · selfie_segmenter float16 v1"
}

/**
 * Separa a pessoa do fundo, no aparelho.
 *
 * O selfie_segmenter trabalha em 256×256: aplicado na foto inteira, a pessoa ficaria com poucos
 * pixels. Por isso: (1) recorta só a região da pessoa (a partir dos pontos da pose) e
 * (2) divide essa região em faixas quase quadradas, de cima para baixo, com sobreposição,
 * segmentando cada uma. Assim cada parte do corpo é vista com boa resolução.
 */
@Singleton
class MediaPipeSegmentador @Inject constructor(
    @ApplicationContext private val context: Context,
    private val carregador: CarregadorImagens,
) : SegmentadorPessoa {

    override val versaoModelo: String = ModeloSegmentacao.VERSAO

    private val mutex = Mutex()
    private var segmentador: ImageSegmenter? = null

    override suspend fun segmentar(foto: FotoAvaliacao, pontos: List<PontoAnatomico>): Mascara {
        val bitmap = carregador.carregarExato(foto.caminhoArquivo, max(foto.larguraPx, foto.alturaPx))
            ?: throw FalhaDeteccao("Não foi possível ler a imagem")
        // Coordenadas sempre na resolução da imagem armazenada.
        val k = bitmap.width.toDouble() / foto.larguraPx
        val px = pontos.associate { it.tipo to Ponto(it.x * foto.larguraPx, it.y * foto.alturaPx) }
        val caixa = DivisaoSegmentos.caixaPessoa(px.values, foto.larguraPx, foto.alturaPx)
            ?: intArrayOf(0, 0, foto.larguraPx, foto.alturaPx)
        val (cx, cy, cw, ch) = caixa.toList()

        return mutex.withLock {
            withContext(Dispatchers.Default) {
                val inicio = SystemClock.elapsedRealtime()
                val alfa = ByteArray(cw * ch)
                faixas(ch, cw).forEach { (y, altura) ->
                    val recorte = Bitmap.createBitmap(
                        bitmap,
                        (cx * k).roundToInt(), ((cy + y) * k).roundToInt(),
                        max(1, (cw * k).roundToInt()).coerceAtMost(bitmap.width - (cx * k).roundToInt()),
                        max(1, (altura * k).roundToInt()).coerceAtMost(bitmap.height - ((cy + y) * k).roundToInt()),
                    )
                    val confianca = segmentarFaixa(recorte)
                    // Faixas se sobrepõem: fica o maior valor.
                    copiarMaximo(confianca, recorte.width, recorte.height, alfa, cw, y, altura)
                    if (recorte !== bitmap) recorte.recycle()
                }
                val mascara = Mascara(cw, ch, cx, cy, alfa)
                corrigirPolaridade(mascara, px)
                Log.d("AvaliacaoPose", "Segmentação: ${SystemClock.elapsedRealtime() - inicio} ms")
                mascara
            }
        }
    }

    /** Faixas verticais quase quadradas (lado = largura da caixa), com ~15% de sobreposição. */
    private fun faixas(altura: Int, largura: Int): List<Pair<Int, Int>> {
        val lado = min(altura, max(1, largura))
        if (lado >= altura) return listOf(0 to altura)
        val n = ceil((altura - lado) / (lado * 0.85)).toInt() + 1
        val passo = (altura - lado).toDouble() / (n - 1)
        return (0 until n).map { i -> (i * passo).roundToInt() to lado }
    }

    /** Confiança 0–1 do canal 0, um valor por pixel da faixa. */
    private fun segmentarFaixa(faixa: Bitmap): FloatArray {
        val resultado = try {
            instancia().segment(BitmapImageBuilder(faixa).build())
        } catch (e: Exception) {
            throw FalhaDeteccao("Falha na segmentação: ${e.message}", e)
        }
        val mascaras = resultado.confidenceMasks().orElse(null)
        val mascara = mascaras?.firstOrNull() ?: throw FalhaDeteccao("Segmentação sem resultado")
        val buffer: ByteBuffer = ByteBufferExtractor.extract(mascara).order(ByteOrder.nativeOrder())
        val floats = buffer.asFloatBuffer()
        val mw = mascara.width
        val mh = mascara.height
        // A máscara pode vir em outra resolução: amostra pelo vizinho mais próximo.
        return FloatArray(faixa.width * faixa.height) { i ->
            val x = i % faixa.width
            val y = i / faixa.width
            floats.get(min(mh - 1, y * mh / faixa.height) * mw + min(mw - 1, x * mw / faixa.width))
        }
    }

    private fun copiarMaximo(conf: FloatArray, fw: Int, fh: Int, destino: ByteArray, dw: Int, y0: Int, altura: Int) {
        for (y in 0 until min(altura, fh)) {
            val linhaDestino = (y0 + y) * dw
            if (linhaDestino >= destino.size) break
            for (x in 0 until min(dw, fw)) {
                val v = (conf[y * fw + x].coerceIn(0f, 1f) * 255).roundToInt()
                val i = linhaDestino + x
                if (v > (destino[i].toInt() and 0xFF)) destino[i] = v.toByte()
            }
        }
    }

    /**
     * Confere de que lado está a pessoa: nos pontos do tronco a máscara tem que dizer "pessoa".
     * Se disser "fundo", o canal do modelo é o do fundo e invertemos.
     */
    private fun corrigirPolaridade(m: Mascara, px: Map<TipoPonto, Ponto>) {
        val amostras = listOf(
            TipoPonto.OMBRO_D_CENTRO_ARTICULAR, TipoPonto.OMBRO_E_CENTRO_ARTICULAR,
            TipoPonto.QUADRIL_D_CENTRO_ARTICULAR, TipoPonto.QUADRIL_E_CENTRO_ARTICULAR,
            TipoPonto.JOELHO_D, TipoPonto.JOELHO_E,
        ).mapNotNull { px[it] }.map { m.valor(it.x.toInt(), it.y.toInt()) }
        if (amostras.isNotEmpty() && amostras.average() < 128) {
            for (i in m.alfa.indices) m.alfa[i] = (255 - (m.alfa[i].toInt() and 0xFF)).toByte()
        }
    }

    private fun instancia(): ImageSegmenter = segmentador ?: criar().also { segmentador = it }

    private fun criar(): ImageSegmenter {
        val bytes = context.assets.open(ModeloSegmentacao.ARQUIVO).use { it.readBytes() }
        val buffer = ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder()).apply { put(bytes); rewind() }
        val opcoes = ImageSegmenter.ImageSegmenterOptions.builder()
            .setBaseOptions(BaseOptions.builder().setModelAssetBuffer(buffer).setDelegate(Delegate.CPU).build())
            .setRunningMode(RunningMode.IMAGE)
            .setOutputConfidenceMasks(true)
            .setOutputCategoryMask(false)
            .build()
        return try {
            ImageSegmenter.createFromOptions(context, opcoes)
        } catch (e: Exception) {
            throw FalhaDeteccao("Não foi possível carregar o modelo de segmentação: ${e.message}", e)
        }
    }
}
