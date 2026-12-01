package br.com.alinealves.avaliacaopostural.domain.geometry

import kotlin.math.ceil
import kotlin.math.max

/**
 * Contorno de uma máscara (marching squares), para o "contorno fantasma" tracejado que fica no
 * lugar de onde a peça saiu. Amostra a máscara a cada [passo] pixels (contorno leve, suficiente
 * para desenho) e encadeia os segmentos em polilinhas, para que o tracejado seja contínuo.
 */
object Contorno {

    /** @return polilinhas em pixels da imagem; fechadas quando o primeiro ponto se repete no fim. */
    fun extrair(m: Mascara, passo: Int = 4): List<List<Ponto>> {
        if (m.largura == 0 || m.altura == 0) return emptyList()
        val p = max(1, passo)
        val nx = ceil(m.largura / p.toDouble()).toInt()
        val ny = ceil(m.altura / p.toDouble()).toInt()
        // Grade com borda vazia em volta: índices 0 e n+1 são "fora", então todo contorno fecha.
        val gw = nx + 2
        val gh = ny + 2
        val dentro = BooleanArray(gw * gh)
        for (j in 1..ny) for (i in 1..nx) {
            dentro[j * gw + i] = m.contem(m.x0 + (i - 1) * p + p / 2.0, m.y0 + (j - 1) * p + p / 2.0)
        }
        fun d(i: Int, j: Int) = dentro[j * gw + i]

        // Pontos nos meios das arestas, em coordenadas dobradas (inteiras): topo=(2i+1,2j) etc.
        val vizinhos = HashMap<Long, MutableList<Long>>()
        fun chave(a: Int, b: Int) = (a.toLong() shl 32) or (b.toLong() and 0xffffffffL)
        fun ligar(a: Long, b: Long) {
            vizinhos.getOrPut(a) { ArrayList(2) } += b
            vizinhos.getOrPut(b) { ArrayList(2) } += a
        }
        for (j in 0 until gh - 1) for (i in 0 until gw - 1) {
            val caso = (if (d(i, j)) 8 else 0) or (if (d(i + 1, j)) 4 else 0) or
                (if (d(i + 1, j + 1)) 2 else 0) or (if (d(i, j + 1)) 1 else 0)
            val topo = chave(2 * i + 1, 2 * j)
            val dir = chave(2 * i + 2, 2 * j + 1)
            val baixo = chave(2 * i + 1, 2 * j + 2)
            val esq = chave(2 * i, 2 * j + 1)
            when (caso) {
                1, 14 -> ligar(esq, baixo)
                2, 13 -> ligar(baixo, dir)
                3, 12 -> ligar(esq, dir)
                4, 11 -> ligar(topo, dir)
                6, 9 -> ligar(topo, baixo)
                7, 8 -> ligar(esq, topo)
                5 -> { ligar(esq, topo); ligar(baixo, dir) }
                10 -> { ligar(topo, dir); ligar(esq, baixo) }
            }
        }

        fun paraImagem(k: Long): Ponto {
            val a = (k shr 32).toInt()
            val b = k.toInt()
            return Ponto(m.x0 + (a / 2.0 - 1) * p + p / 2.0, m.y0 + (b / 2.0 - 1) * p + p / 2.0)
        }

        // Encadeia: percorre arestas ainda não usadas.
        val usadas = HashSet<Pair<Long, Long>>()
        fun usar(a: Long, b: Long) = usadas.add(if (a < b) a to b else b to a)
        val linhas = mutableListOf<List<Ponto>>()
        for ((inicio, lista) in vizinhos) {
            for (prox in lista) {
                if (!usar(inicio, prox)) continue
                val caminho = mutableListOf(inicio, prox)
                var anterior = inicio
                var atual = prox
                while (true) {
                    val seguinte = vizinhos[atual]?.firstOrNull { it != anterior && usar(atual, it) } ?: break
                    caminho += seguinte
                    anterior = atual
                    atual = seguinte
                    if (atual == inicio) break
                }
                linhas += caminho.map(::paraImagem)
            }
        }
        return linhas
    }
}
