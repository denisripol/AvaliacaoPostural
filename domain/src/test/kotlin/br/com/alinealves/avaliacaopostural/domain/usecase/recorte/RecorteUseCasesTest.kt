package br.com.alinealves.avaliacaopostural.domain.usecase.recorte

import br.com.alinealves.avaliacaopostural.domain.fakes.FakeAnalisadorImagem
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeArmazenamentoFotos
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeArmazenamentoRecortes
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeAvaliacaoRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.FakePoseDetector
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeProtocoloRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeRecorteRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeSegmentador
import br.com.alinealves.avaliacaopostural.domain.fakes.RelogioFixo
import br.com.alinealves.avaliacaopostural.domain.fakes.avaliacaoExemplo
import br.com.alinealves.avaliacaopostural.domain.geometry.Mascara
import br.com.alinealves.avaliacaopostural.domain.model.Segmento
import br.com.alinealves.avaliacaopostural.domain.model.StatusAvaliacao
import br.com.alinealves.avaliacaopostural.domain.model.TransformacaoCamada
import br.com.alinealves.avaliacaopostural.domain.usecase.analise.AnalisarFoto
import br.com.alinealves.avaliacaopostural.domain.usecase.foto.ImportarFoto
import br.com.alinealves.avaliacaopostural.domain.usecase.foto.ValidarFotoBasica
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test

class RecorteUseCasesTest {

    private val relogio = RelogioFixo()
    private val avaliacoes = FakeAvaliacaoRepository(listOf(avaliacaoExemplo(id = 1)))
    private val protocolos = FakeProtocoloRepository()
    private val recortes = FakeRecorteRepository()
    private val armazenamento = FakeArmazenamentoRecortes()
    private val segmentador = FakeSegmentador()
    private val obter = ObterSegmentos(avaliacoes, armazenamento, segmentador)
    private val editar = EditarCamadas(avaliacoes, recortes, armazenamento, relogio)

    private suspend fun fotoAnalisada() {
        ImportarFoto(avaliacoes, protocolos, FakeArmazenamentoFotos(), ValidarFotoBasica(), relogio)(1, 1, "content://a")
        AnalisarFoto(avaliacoes, protocolos, FakePoseDetector(), FakeAnalisadorImagem(), ValidarFotoBasica(), relogio)(1, 1)
    }

    private fun quadrado() = Mascara(10, 10, 100, 200, ByteArray(100) { 255.toByte() })

    @Test
    fun `segmentos automaticos e cache da mascara da pessoa`() = runTest {
        fotoAnalisada()
        val r = obter(1, 1) as ObterSegmentos.Resultado.Sucesso
        assertThat(r.segmentos.keys).containsExactlyElementsIn(Segmento.AUTOMATICOS)
        obter(1, 1)
        assertThat(segmentador.chamadas).isEqualTo(1) // segunda vez veio do cache
    }

    @Test
    fun `falha na segmentacao e sem foto`() = runTest {
        assertThat(obter(1, 1)).isEqualTo(ObterSegmentos.Resultado.SemFoto)
        fotoAnalisada()
        segmentador.falha = "modelo"
        assertThat(obter(1, 1)).isEqualTo(ObterSegmentos.Resultado.Falha("modelo"))
    }

    @Test
    fun `criar camada grava mascara recortada e numera recortes livres`() = runTest {
        fotoAnalisada()
        val grande = quadrado().naImagem(1080, 1920)
        val c1 = editar.criar(1, 1, Segmento.LIVRE, grande)!!
        val c2 = editar.criar(1, 1, Segmento.LIVRE, grande)!!
        val braco = editar.criar(1, 1, Segmento.BRACO_D, grande)!!
        assertThat(listOf(c1.mascaraX0, c1.mascaraY0, c1.mascaraLargura, c1.mascaraAltura)).containsExactly(100, 200, 10, 10).inOrder()
        assertThat(c1.numero).isEqualTo(1)
        assertThat(c2.numero).isEqualTo(2)
        assertThat(braco.numero).isEqualTo(0)
        assertThat(braco.ordem).isEqualTo(2)
        assertThat(editar.mascara(c1)!!.pixelsDentro).isEqualTo(100)
        assertThat(c1.pivoX).isEqualTo(105.0)
    }

    @Test
    fun `mascara vazia nao vira camada`() = runTest {
        fotoAnalisada()
        assertThat(editar.criar(1, 1, Segmento.LIVRE, Mascara(10, 10))).isNull()
    }

    @Test
    fun `atualizar limita escala e opacidade e remover apaga o arquivo`() = runTest {
        fotoAnalisada()
        val c = editar.criar(1, 1, Segmento.TRONCO, quadrado())!!
        editar.atualizar(1, c.copy(opacidade = 1.7, transformacao = TransformacaoCamada(escala = 20.0, espelhado = true)))
        val salva = recortes.camadas.value.getValue(c.id)
        assertThat(salva.opacidade).isEqualTo(1.0)
        assertThat(salva.transformacao.escala).isEqualTo(EditarCamadas.ESCALA_MAX)
        assertThat(salva.transformacao.espelhado).isTrue()

        assertThat(editar.remover(1, salva)).isTrue()
        assertThat(recortes.camadas.value).isEmpty()
        assertThat(armazenamento.arquivos.keys.none { it == c.caminhoMascara }).isTrue()
    }

    @Test
    fun `avaliacao aprovada bloqueia recortes e capturas`() = runTest {
        fotoAnalisada()
        val c = editar.criar(1, 1, Segmento.TRONCO, quadrado())!!
        avaliacoes.avaliacoes.value = mapOf(1L to avaliacaoExemplo(id = 1, status = StatusAvaliacao.APROVADA))
        assertThat(editar.criar(1, 1, Segmento.LIVRE, quadrado())).isNull()
        assertThat(editar.atualizar(1, c.copy(opacidade = 0.5))).isFalse()
        assertThat(editar.remover(1, c)).isFalse()
        assertThat(SalvarCaptura(avaliacoes, recortes, armazenamento, relogio)(1, null, byteArrayOf(1), "x")).isNull()
    }

    @Test
    fun `salvar captura com legenda`() = runTest {
        val cap = SalvarCaptura(avaliacoes, recortes, armazenamento, relogio)(1, 7, byteArrayOf(1, 2, 3), "  Ombro D espelhado sobre o E  ")!!
        assertThat(cap.legenda).isEqualTo("Ombro D espelhado sobre o E")
        assertThat(recortes.observarCapturas(1).first()).containsExactly(cap)
        assertThat(armazenamento.capturas[cap.caminho]).isEqualTo(byteArrayOf(1, 2, 3))
    }
}
