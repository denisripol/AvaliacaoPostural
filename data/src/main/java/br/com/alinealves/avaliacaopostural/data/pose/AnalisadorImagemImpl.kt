package br.com.alinealves.avaliacaopostural.data.pose

import br.com.alinealves.avaliacaopostural.data.imagem.CarregadorImagens
import br.com.alinealves.avaliacaopostural.domain.model.FotoAvaliacao
import br.com.alinealves.avaliacaopostural.domain.pose.AnalisadorImagem
import br.com.alinealves.avaliacaopostural.domain.pose.FalhaDeteccao
import br.com.alinealves.avaliacaopostural.domain.pose.MetricasImagem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

class AnalisadorImagemImpl @Inject constructor(
    private val carregador: CarregadorImagens,
) : AnalisadorImagem {

    override suspend fun metricas(foto: FotoAvaliacao): MetricasImagem {
        val bitmap = carregador.carregarExato(foto.caminhoArquivo, AnalisadorImagem.LADO_ANALISE)
            ?: throw FalhaDeteccao("Não foi possível ler a imagem")
        return withContext(Dispatchers.Default) {
            val pixels = IntArray(bitmap.width * bitmap.height)
            bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
            MetricasImagemCalc.calcular(pixels, bitmap.width, bitmap.height)
        }
    }
}
