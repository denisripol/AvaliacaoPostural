package br.com.alinealves.avaliacaopostural.data.pose

import android.content.Context
import android.os.SystemClock
import android.util.Log
import br.com.alinealves.avaliacaopostural.data.imagem.CarregadorImagens
import br.com.alinealves.avaliacaopostural.domain.model.FotoAvaliacao
import br.com.alinealves.avaliacaopostural.domain.pose.DeteccaoPose
import br.com.alinealves.avaliacaopostural.domain.pose.FalhaDeteccao
import br.com.alinealves.avaliacaopostural.domain.pose.LandmarkDetectado
import br.com.alinealves.avaliacaopostural.domain.pose.PessoaDetectada
import br.com.alinealves.avaliacaopostural.domain.pose.PoseDetector
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.inject.Inject
import javax.inject.Singleton

/** Modelo de pose embarcado no APK. Mudou o arquivo? Atualize versão e hash (vão para o laudo). */
object ModeloPose {
    const val ARQUIVO = "models/pose_landmarker_full.task"
    const val ORIGEM =
        "https://storage.googleapis.com/mediapipe-models/pose_landmarker/pose_landmarker_full/float16/1/pose_landmarker_full.task"
    const val SHA256 = "5134a3aad27a58b93da0088d431f366da362b44e3ccfbe3462b3827a839011b1"
    const val VERSAO = "MediaPipe PoseLandmarker 1.2.3 · pose_landmarker_full float16 v1"
}

/**
 * Detecção de pose com MediaPipe, 100% no aparelho (modo IMAGE, CPU).
 *
 * Uma única instância do PoseLandmarker é criada na primeira detecção e reaproveitada
 * (criar custa centenas de ms). Ela não é thread-safe, por isso o [Mutex].
 */
@Singleton
class MediaPipePoseDetector @Inject constructor(
    @ApplicationContext private val context: Context,
    private val carregador: CarregadorImagens,
) : PoseDetector {

    override val versaoModelo: String = ModeloPose.VERSAO

    private val mutex = Mutex()
    private var landmarker: PoseLandmarker? = null

    override suspend fun detectar(foto: FotoAvaliacao): DeteccaoPose {
        val bitmap = carregador.carregarExato(foto.caminhoArquivo, LADO_DETECCAO)
            ?: throw FalhaDeteccao("Não foi possível ler a imagem")
        return mutex.withLock {
            withContext(Dispatchers.Default) {
                val inicio = SystemClock.elapsedRealtime()
                val resultado = try {
                    instancia().detect(BitmapImageBuilder(bitmap).build())
                } catch (e: Exception) {
                    throw FalhaDeteccao("Falha na detecção de pose: ${e.message}", e)
                }
                // Só tempo e contagem (nada do aluno): serve para medir o critério de 8 fotos em < 10 s.
                Log.d(TAG_LOG, "Pose: ${SystemClock.elapsedRealtime() - inicio} ms, ${resultado.landmarks().size} pessoa(s)")
                DeteccaoPose(
                    resultado.landmarks().map { pessoa ->
                        PessoaDetectada(
                            pessoa.mapIndexed { i, l ->
                                LandmarkDetectado(
                                    indice = i,
                                    x = l.x().toDouble(),
                                    y = l.y().toDouble(),
                                    visibilidade = l.visibility().orElse(null)?.toDouble(),
                                    presenca = l.presence().orElse(null)?.toDouble(),
                                )
                            }
                        )
                    }
                )
            }
        }
    }

    private fun instancia(): PoseLandmarker = landmarker ?: criar().also { landmarker = it }

    private fun criar(): PoseLandmarker {
        val opcoes = PoseLandmarker.PoseLandmarkerOptions.builder()
            .setBaseOptions(
                BaseOptions.builder()
                    // Buffer direto: independe de o asset estar comprimido no APK.
                    .setModelAssetBuffer(lerModelo())
                    .setDelegate(Delegate.CPU)
                    .build()
            )
            .setRunningMode(RunningMode.IMAGE)
            .setNumPoses(MAX_PESSOAS)
            .setMinPoseDetectionConfidence(0.5f)
            .setMinPosePresenceConfidence(0.5f)
            .setOutputSegmentationMasks(false)
            .build()
        return try {
            PoseLandmarker.createFromOptions(context, opcoes)
        } catch (e: Exception) {
            throw FalhaDeteccao("Não foi possível carregar o modelo de pose: ${e.message}", e)
        }
    }

    private fun lerModelo(): ByteBuffer {
        val bytes = context.assets.open(ModeloPose.ARQUIVO).use { it.readBytes() }
        return ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder()).apply {
            put(bytes)
            rewind()
        }
    }

    private companion object {
        /** O modelo trabalha internamente em 256 px; 1280 dá folga para a etapa de recorte da pessoa. */
        const val LADO_DETECCAO = 1280

        /** Detecta até 2 para poder avisar "mais de uma pessoa na foto". */
        const val MAX_PESSOAS = 2

        const val TAG_LOG = "AvaliacaoPose"
    }
}
