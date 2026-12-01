package br.com.alinealves.avaliacaopostural.domain.geometry

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Ponto em PIXELS da imagem armazenada (x para a direita, y para BAIXO, como na tela).
 * Ângulos e distâncias precisam ser calculados em pixels: em coordenadas normalizadas (0–1)
 * x e y têm escalas diferentes quando a imagem não é quadrada.
 */
data class Ponto(val x: Double, val y: Double) {
    operator fun plus(o: Ponto) = Ponto(x + o.x, y + o.y)
    operator fun minus(o: Ponto) = Ponto(x - o.x, y - o.y)
    operator fun times(k: Double) = Ponto(x * k, y * k)
    fun distancia(o: Ponto): Double = hypot(x - o.x, y - o.y)
    fun medio(o: Ponto) = Ponto((x + o.x) / 2, (y + o.y) / 2)
}

object Geometria {

    fun grausParaRad(graus: Double) = Math.toRadians(graus)

    /**
     * Gira [p] em torno de [centro] por [graus] no sentido HORÁRIO visual (convenção da tela,
     * y para baixo; igual a `rotate()` do Compose/Canvas).
     */
    fun girar(p: Ponto, centro: Ponto, graus: Double): Ponto {
        if (graus == 0.0) return p
        val r = grausParaRad(graus)
        val c = cos(r)
        val s = sin(r)
        val d = p - centro
        return Ponto(centro.x + d.x * c - d.y * s, centro.y + d.x * s + d.y * c)
    }

    /**
     * Ângulo (graus, horário positivo) entre a vertical da imagem e a linha [topo]→[base]
     * que o profissional marcou como vertical real (ex.: batente de porta).
     * 0 = linha já vertical; positivo = a base da linha está à esquerda do topo.
     */
    fun anguloDaVertical(topo: Ponto, base: Ponto): Double {
        val d = base - topo
        return Math.toDegrees(atan2(-d.x, d.y))
    }

    /**
     * Converte do sistema da imagem para o sistema CORRIGIDO (vertical real = eixo y).
     * Inverso de [doCorrigido].
     */
    fun paraCorrigido(p: Ponto, centro: Ponto, rotacaoGraus: Double): Ponto = girar(p, centro, -rotacaoGraus)

    fun doCorrigido(p: Ponto, centro: Ponto, rotacaoGraus: Double): Ponto = girar(p, centro, rotacaoGraus)
}
