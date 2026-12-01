package br.com.alinealves.avaliacaopostural.domain.geometry

import br.com.alinealves.avaliacaopostural.domain.model.TransformacaoCamada
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class MascaraTest {

    private fun quadrado(x0: Int, y0: Int, lado: Int, w: Int = 100, h: Int = 100): Mascara {
        val m = Mascara(w, h)
        for (y in y0 until y0 + lado) for (x in x0 until x0 + lado) m.definir(x, y, 255)
        return m
    }

    @Test
    fun `valor fora da caixa e zero e definir fora e ignorado`() {
        val m = Mascara(10, 10, x0 = 50, y0 = 60)
        m.definir(55, 65, 255)
        m.definir(5, 5, 255) // fora: ignorado
        assertThat(m.valor(55, 65)).isEqualTo(255)
        assertThat(m.valor(5, 5)).isEqualTo(0)
        assertThat(m.contem(55.7, 65.2)).isTrue()
        assertThat(m.pixelsDentro).isEqualTo(1)
    }

    @Test
    fun `recortar a caixa envolvente preserva coordenadas da imagem`() {
        val r = quadrado(20, 30, 10).recortada()
        assertThat(listOf(r.x0, r.y0, r.largura, r.altura)).containsExactly(20, 30, 10, 10).inOrder()
        assertThat(r.valor(25, 35)).isEqualTo(255)
        assertThat(r.valor(19, 35)).isEqualTo(0)
        assertThat(Mascara(5, 5).recortada().vazia).isTrue()
    }

    @Test
    fun `expandir para a imagem inteira e voltar`() {
        val r = quadrado(20, 30, 10).recortada()
        val cheia = r.naImagem(100, 100)
        assertThat(cheia.largura).isEqualTo(100)
        assertThat(cheia.pixelsDentro).isEqualTo(100)
        assertThat(cheia.recortada().x0).isEqualTo(20)
    }

    @Test
    fun `poligono do laco - retangulo`() {
        val m = Mascara.doPoligono(
            listOf(Ponto(10.0, 10.0), Ponto(30.0, 10.0), Ponto(30.0, 20.0), Ponto(10.0, 20.0)),
            100, 100,
        )
        assertThat(m.pixelsDentro).isEqualTo(20 * 10)
        assertThat(m.x0).isEqualTo(10)
        assertThat(m.y0).isEqualTo(10)
    }

    @Test
    fun `poligono do laco - triangulo tem metade da area`() {
        val m = Mascara.doPoligono(listOf(Ponto(0.0, 0.0), Ponto(100.0, 0.0), Ponto(0.0, 100.0)), 200, 200)
        assertThat(m.pixelsDentro.toDouble()).isWithin(150.0).of(5000.0)
        assertThat(m.contem(10.0, 10.0)).isTrue()
        assertThat(m.contem(90.0, 90.0)).isFalse()
    }

    @Test
    fun `laco fora da imagem e cortado e laco degenerado e vazio`() {
        val m = Mascara.doPoligono(listOf(Ponto(-50.0, -50.0), Ponto(20.0, -50.0), Ponto(20.0, 20.0), Ponto(-50.0, 20.0)), 100, 100)
        assertThat(m.x0).isEqualTo(0)
        assertThat(m.pixelsDentro).isEqualTo(20 * 20)
        assertThat(Mascara.doPoligono(listOf(Ponto(0.0, 0.0), Ponto(1.0, 1.0)), 100, 100).vazia).isTrue()
    }

    @Test
    fun `pincel adiciona fora da caixa e remove dentro`() {
        val base = quadrado(40, 40, 20).recortada()
        val adicionado = Pincel.aplicar(base, listOf(Pincelada(listOf(Ponto(80.0, 50.0)), 5.0, adicionar = true)), 100, 100)
        assertThat(adicionado.contem(80.0, 50.0)).isTrue()
        assertThat(adicionado.largura).isGreaterThan(base.largura)

        val removido = Pincel.aplicar(base, listOf(Pincelada(listOf(Ponto(40.0, 50.0), Ponto(60.0, 50.0)), 3.0, adicionar = false)), 100, 100)
        assertThat(removido.contem(50.0, 50.0)).isFalse()
        assertThat(removido.contem(50.0, 42.0)).isTrue()
        // A base não é alterada.
        assertThat(base.contem(50.0, 50.0)).isTrue()
    }

    @Test
    fun `contorno de um quadrado forma uma linha fechada em volta dele`() {
        val m = quadrado(20, 20, 40).recortada()
        val linhas = Contorno.extrair(m, passo = 4)
        assertThat(linhas).hasSize(1)
        val linha = linhas.single()
        assertThat(linha.first()).isEqualTo(linha.last()) // fechada
        assertThat(linha.minOf { it.x }).isWithin(4.0).of(20.0)
        assertThat(linha.maxOf { it.x }).isWithin(4.0).of(60.0)
        assertThat(linha.minOf { it.y }).isWithin(4.0).of(20.0)
    }

    @Test
    fun `contorno de duas ilhas sao duas linhas`() {
        val m = Mascara(100, 40)
        for (y in 5 until 35) {
            for (x in 5 until 30) m.definir(x, y, 255)
            for (x in 60 until 90) m.definir(x, y, 255)
        }
        assertThat(Contorno.extrair(m, 2)).hasSize(2)
        assertThat(Contorno.extrair(Mascara(0, 0))).isEmpty()
    }

    @Test
    fun `transformacao da peca e sua inversa`() {
        val pivo = Ponto(100.0, 200.0)
        val t = TransformacaoCamada(dx = 30.0, dy = -10.0, rotacaoGraus = 25.0, escala = 1.5, espelhado = true)
        val p = Ponto(130.0, 180.0)
        val ida = TransformacaoPeca.aplicar(p, t, pivo)
        val volta = TransformacaoPeca.inverter(ida, t, pivo)
        assertThat(volta.x).isWithin(1e-9).of(p.x)
        assertThat(volta.y).isWithin(1e-9).of(p.y)
    }

    @Test
    fun `espelhar inverte o lado em relacao ao pivo e mover desloca`() {
        val pivo = Ponto(100.0, 100.0)
        val espelho = TransformacaoPeca.aplicar(Ponto(110.0, 100.0), TransformacaoCamada(espelhado = true), pivo)
        assertThat(espelho).isEqualTo(Ponto(90.0, 100.0))
        val movido = TransformacaoPeca.aplicar(Ponto(110.0, 100.0), TransformacaoCamada(dx = 5.0, dy = 7.0), pivo)
        assertThat(movido).isEqualTo(Ponto(115.0, 107.0))
        // Rotação 90° horária: à direita do pivô vai para baixo.
        val girado = TransformacaoPeca.aplicar(Ponto(110.0, 100.0), TransformacaoCamada(rotacaoGraus = 90.0), pivo)
        assertThat(girado.x).isWithin(1e-9).of(100.0)
        assertThat(girado.y).isWithin(1e-9).of(110.0)
    }
}
