package br.com.alinealves.avaliacaopostural.data.imagem

import br.com.alinealves.avaliacaopostural.data.imagem.GeometriaImagem.EXIF_FLIP_HORIZONTAL
import br.com.alinealves.avaliacaopostural.data.imagem.GeometriaImagem.EXIF_FLIP_VERTICAL
import br.com.alinealves.avaliacaopostural.data.imagem.GeometriaImagem.EXIF_NORMAL
import br.com.alinealves.avaliacaopostural.data.imagem.GeometriaImagem.EXIF_ROTATE_180
import br.com.alinealves.avaliacaopostural.data.imagem.GeometriaImagem.EXIF_ROTATE_270
import br.com.alinealves.avaliacaopostural.data.imagem.GeometriaImagem.EXIF_ROTATE_90
import br.com.alinealves.avaliacaopostural.data.imagem.GeometriaImagem.EXIF_TRANSPOSE
import br.com.alinealves.avaliacaopostural.data.imagem.GeometriaImagem.EXIF_TRANSVERSE
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * Semântica EXIF: a imagem gravada pelo sensor (W x H) precisa da transformação indicada
 * para aparecer em pé. Ex.: celular em retrato costuma gravar 4000x3000 com orientação 6 (ROTATE_90).
 */
class GeometriaImagemTest {

    private val sensor = Dimensoes(4, 3) // paisagem, como sai do sensor
    private val ultimo = 3 to 2          // canto inferior direito do original

    private fun mapa(orientacao: Int, ponto: Pair<Int, Int>) =
        GeometriaImagem.mapearPixel(ponto.first, ponto.second, sensor, GeometriaImagem.transformacao(orientacao))

    @Test
    fun `normal e valores invalidos nao mudam nada`() {
        for (o in listOf(EXIF_NORMAL, 0, 99)) {
            val t = GeometriaImagem.transformacao(o)
            assertThat(t.identidade).isTrue()
            assertThat(GeometriaImagem.dimensoesFinais(sensor, t)).isEqualTo(sensor)
        }
    }

    @Test
    fun `rotate 90 - foto de celular em retrato fica em pe`() {
        val t = GeometriaImagem.transformacao(EXIF_ROTATE_90)
        assertThat(GeometriaImagem.dimensoesFinais(sensor, t)).isEqualTo(Dimensoes(3, 4))
        // Giro horário: o canto superior esquerdo vai para o superior direito.
        assertThat(mapa(EXIF_ROTATE_90, 0 to 0)).isEqualTo(2 to 0)
        assertThat(mapa(EXIF_ROTATE_90, ultimo)).isEqualTo(0 to 3)
    }

    @Test
    fun `rotate 180 e 270`() {
        assertThat(mapa(EXIF_ROTATE_180, 0 to 0)).isEqualTo(3 to 2)
        assertThat(mapa(EXIF_ROTATE_270, 0 to 0)).isEqualTo(0 to 3)
        assertThat(GeometriaImagem.dimensoesFinais(sensor, GeometriaImagem.transformacao(EXIF_ROTATE_270)))
            .isEqualTo(Dimensoes(3, 4))
    }

    @Test
    fun `espelhamentos`() {
        assertThat(mapa(EXIF_FLIP_HORIZONTAL, 0 to 0)).isEqualTo(3 to 0)
        assertThat(mapa(EXIF_FLIP_VERTICAL, 0 to 0)).isEqualTo(0 to 2)
        // Transpose = reflexão na diagonal principal: (x, y) -> (y, x)
        assertThat(mapa(EXIF_TRANSPOSE, 3 to 1)).isEqualTo(1 to 3)
        assertThat(mapa(EXIF_TRANSPOSE, 0 to 0)).isEqualTo(0 to 0)
        // Transverse = reflexão na diagonal secundária
        assertThat(mapa(EXIF_TRANSVERSE, 0 to 0)).isEqualTo(2 to 3)
    }

    @Test
    fun `todo pixel cai dentro da imagem final e sem colisoes`() {
        for (o in 1..8) {
            val t = GeometriaImagem.transformacao(o)
            val fim = GeometriaImagem.dimensoesFinais(sensor, t)
            val destinos = buildSet {
                for (x in 0 until sensor.largura) for (y in 0 until sensor.altura) {
                    val (nx, ny) = GeometriaImagem.mapearPixel(x, y, sensor, t)
                    assertThat(nx).isIn(0 until fim.largura)
                    assertThat(ny).isIn(0 until fim.altura)
                    add(nx to ny)
                }
            }
            assertThat(destinos).hasSize(12)
        }
    }

    @Test
    fun `inSampleSize economiza memoria sem ficar abaixo do alvo`() {
        assertThat(GeometriaImagem.inSampleSize(Dimensoes(4000, 3000), 2560)).isEqualTo(1)
        assertThat(GeometriaImagem.inSampleSize(Dimensoes(8000, 6000), 2560)).isEqualTo(2)
        assertThat(GeometriaImagem.inSampleSize(Dimensoes(12000, 9000), 2560)).isEqualTo(4)
        assertThat(GeometriaImagem.inSampleSize(Dimensoes(1000, 800), 2560)).isEqualTo(1)
    }

    @Test
    fun `limitar preserva proporcao`() {
        assertThat(GeometriaImagem.limitar(Dimensoes(3000, 4000), 2560)).isEqualTo(Dimensoes(1920, 2560))
        assertThat(GeometriaImagem.limitar(Dimensoes(1080, 1920), 2560)).isEqualTo(Dimensoes(1080, 1920))
        assertThat(GeometriaImagem.limitar(Dimensoes(10000, 1), 100)).isEqualTo(Dimensoes(100, 1))
    }
}
