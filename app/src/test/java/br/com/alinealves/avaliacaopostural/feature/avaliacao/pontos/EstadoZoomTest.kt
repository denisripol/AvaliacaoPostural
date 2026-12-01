package br.com.alinealves.avaliacaopostural.feature.avaliacao.pontos

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class EstadoZoomTest {

    private val w = 400f
    private val h = 800f

    @Test
    fun `sem zoom a tela e o conteudo coincidem`() {
        assertThat(EstadoZoom().paraConteudo(123f, 456f)).isEqualTo(123f to 456f)
    }

    @Test
    fun `pinca mantem o ponto sob os dedos`() {
        val z = EstadoZoom().aplicar(cx = 100f, cy = 200f, px = 0f, py = 0f, fator = 2f, w, h)
        assertThat(z.zoom).isEqualTo(2f)
        val (qx, qy) = z.paraConteudo(100f, 200f)
        assertThat(qx).isWithin(1e-4f).of(100f)
        assertThat(qy).isWithin(1e-4f).of(200f)
    }

    @Test
    fun `zoom limitado entre 1 e 6`() {
        assertThat(EstadoZoom().aplicar(0f, 0f, 0f, 0f, 0.2f, w, h).zoom).isEqualTo(1f)
        assertThat(EstadoZoom(zoom = 5f).aplicar(0f, 0f, 0f, 0f, 3f, w, h).zoom).isEqualTo(6f)
    }

    @Test
    fun `nao deixa sobrar fundo ao arrastar`() {
        val z = EstadoZoom(zoom = 2f).aplicar(0f, 0f, px = 5000f, py = -5000f, fator = 1f, w, h)
        assertThat(z.dx).isEqualTo(0f)
        assertThat(z.dy).isEqualTo(h * (1 - 2f))
        // Sem zoom, não há deslocamento possível.
        assertThat(EstadoZoom().aplicar(0f, 0f, 300f, 300f, 1f, w, h)).isEqualTo(EstadoZoom())
    }

    @Test
    fun `zoom pelo botao centraliza no meio`() {
        val z = EstadoZoom().comZoom(2f, w, h)
        val (qx, qy) = z.paraConteudo(w / 2, h / 2)
        assertThat(qx).isWithin(1e-4f).of(w / 2)
        assertThat(qy).isWithin(1e-4f).of(h / 2)
    }

    @Test
    fun `toque convertido para pixels da imagem considera o zoom`() {
        // Área de 400 px de largura mostrando imagem de 1000 px (k = 0,4). Zoom 2 no canto.
        val z = EstadoZoom(zoom = 2f, dx = 0f, dy = 0f)
        val p = toqueParaImagem(80f, 160f, z, larguraConteudo = 400f, larguraImagemPx = 1000)
        assertThat(p.x).isWithin(1e-6).of(100.0) // 80/2 = 40 px de conteúdo / 0,4
        assertThat(p.y).isWithin(1e-6).of(200.0)
    }
}
