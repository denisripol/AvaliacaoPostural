package br.com.alinealves.avaliacaopostural.domain.geometry

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class GeometriaTest {

    private val c = Ponto(0.0, 0.0)
    private fun assertPerto(p: Ponto, x: Double, y: Double) {
        assertThat(p.x).isWithin(1e-9).of(x)
        assertThat(p.y).isWithin(1e-9).of(y)
    }

    @Test
    fun `girar 90 graus no sentido horario da tela`() {
        // y para baixo: "para baixo" (6h) girado 90° horário vai para a esquerda (9h).
        assertPerto(Geometria.girar(Ponto(0.0, 1.0), c, 90.0), -1.0, 0.0)
        // "para a direita" (3h) vai para baixo (6h).
        assertPerto(Geometria.girar(Ponto(1.0, 0.0), c, 90.0), 0.0, 1.0)
    }

    @Test
    fun `girar em torno de um centro e ida e volta`() {
        val centro = Ponto(500.0, 1000.0)
        val p = Ponto(700.0, 300.0)
        assertPerto(Geometria.girar(p, centro, 0.0), 700.0, 300.0)
        assertPerto(Geometria.girar(p, centro, 360.0), 700.0, 300.0)
        val ida = Geometria.paraCorrigido(p, centro, 7.5)
        assertPerto(Geometria.doCorrigido(ida, centro, 7.5), 700.0, 300.0)
        // Distância ao centro é preservada.
        assertThat(ida.distancia(centro)).isWithin(1e-9).of(p.distancia(centro))
    }

    @Test
    fun `angulo da vertical real`() {
        assertThat(Geometria.anguloDaVertical(Ponto(100.0, 0.0), Ponto(100.0, 500.0))).isWithin(1e-9).of(0.0)
        // Base à esquerda do topo = positivo (horário).
        assertThat(Geometria.anguloDaVertical(Ponto(100.0, 0.0), Ponto(0.0, 100.0))).isWithin(1e-9).of(45.0)
        assertThat(Geometria.anguloDaVertical(Ponto(0.0, 0.0), Ponto(100.0, 100.0))).isWithin(1e-9).of(-45.0)
    }

    @Test
    fun `corrigir com o angulo medido deixa a linha marcada vertical`() {
        val topo = Ponto(520.0, 100.0)
        val base = Ponto(480.0, 900.0)
        val angulo = Geometria.anguloDaVertical(topo, base)
        val centro = Ponto(500.0, 500.0)
        val t = Geometria.paraCorrigido(topo, centro, angulo)
        val b = Geometria.paraCorrigido(base, centro, angulo)
        assertThat(t.x).isWithin(1e-9).of(b.x)
        assertThat(b.y).isGreaterThan(t.y)
    }

    @Test
    fun `operacoes basicas`() {
        val a = Ponto(1.0, 2.0)
        val b = Ponto(4.0, 6.0)
        assertThat(a.distancia(b)).isWithin(1e-9).of(5.0)
        assertThat(a.medio(b)).isEqualTo(Ponto(2.5, 4.0))
        assertThat(b - a).isEqualTo(Ponto(3.0, 4.0))
        assertThat(a * 2.0).isEqualTo(Ponto(2.0, 4.0))
    }
}
