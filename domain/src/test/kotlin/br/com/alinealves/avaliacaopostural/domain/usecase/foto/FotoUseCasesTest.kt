package br.com.alinealves.avaliacaopostural.domain.usecase.foto

import br.com.alinealves.avaliacaopostural.domain.fakes.FakeArmazenamentoFotos
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeAvaliacaoRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.FakeProtocoloRepository
import br.com.alinealves.avaliacaopostural.domain.fakes.RelogioFixo
import br.com.alinealves.avaliacaopostural.domain.fakes.avaliacaoExemplo
import br.com.alinealves.avaliacaopostural.domain.model.MotivoReprovacao
import br.com.alinealves.avaliacaopostural.domain.model.StatusAvaliacao
import br.com.alinealves.avaliacaopostural.domain.model.Vista
import br.com.alinealves.avaliacaopostural.domain.repository.FalhaImportacaoFoto
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Test

class FotoUseCasesTest {

    private val relogio = RelogioFixo()
    private val avaliacoes = FakeAvaliacaoRepository(
        listOf(
            avaliacaoExemplo(id = 1),
            avaliacaoExemplo(id = 2, status = StatusAvaliacao.APROVADA),
        )
    )
    private val armazenamento = FakeArmazenamentoFotos()
    private val importar = ImportarFoto(avaliacoes, FakeProtocoloRepository(), armazenamento, ValidarFotoBasica(), relogio)

    // ---------- ValidarFotoBasica ----------

    private val validar = ValidarFotoBasica()

    @Test
    fun `retrato com boa resolucao passa`() {
        assertThat(validar(1080, 1920, Vista.ANTERIOR)).isEmpty()
        assertThat(validar(500, 1000, Vista.LATERAL_D)).isEmpty() // limites inclusivos
    }

    @Test
    fun `resolucao baixa`() {
        assertThat(validar(480, 640, Vista.ANTERIOR)).containsExactly(MotivoReprovacao.RESOLUCAO_BAIXA)
        assertThat(validar(499, 1200, Vista.ANTERIOR)).containsExactly(MotivoReprovacao.RESOLUCAO_BAIXA)
    }

    @Test
    fun `paisagem so e problema nas vistas em pe`() {
        assertThat(validar(1920, 1080, Vista.POSTERIOR)).containsExactly(MotivoReprovacao.ORIENTACAO_PAISAGEM)
        assertThat(validar(1920, 1080, Vista.ADAMS)).isEmpty()
        assertThat(validar(1920, 1080, Vista.OUTRA)).isEmpty()
    }

    @Test
    fun `paisagem e baixa resolucao juntas`() {
        assertThat(validar(800, 600, Vista.ANTERIOR))
            .containsExactly(MotivoReprovacao.RESOLUCAO_BAIXA, MotivoReprovacao.ORIENTACAO_PAISAGEM)
    }

    // ---------- ImportarFoto ----------

    @Test
    fun `importa foto e registra qualidade basica`() = runTest {
        armazenamento.largura = 1920
        armazenamento.altura = 1080
        val r = importar(1, 1, "content://a") as ImportarFoto.Resultado.Sucesso
        assertThat(r.foto.qualidadeOk).isFalse()
        assertThat(r.foto.motivosReprovacao).containsExactly(MotivoReprovacao.ORIENTACAO_PAISAGEM)
        assertThat(r.foto.importadaEm).isEqualTo(relogio.agora())
        assertThat(avaliacoes.buscarFoto(1, 1)).isNotNull()
    }

    @Test
    fun `trocar foto apaga o arquivo anterior`() = runTest {
        val primeira = (importar(1, 2, "content://a") as ImportarFoto.Resultado.Sucesso).foto
        val segunda = (importar(1, 2, "content://b") as ImportarFoto.Resultado.Sucesso).foto
        assertThat(armazenamento.arquivos).containsExactly(segunda.caminhoArquivo)
        assertThat(armazenamento.arquivos).doesNotContain(primeira.caminhoArquivo)
        assertThat(avaliacoes.buscarFoto(1, 2)!!.caminhoArquivo).isEqualTo(segunda.caminhoArquivo)
    }

    @Test
    fun `avaliacao aprovada nao aceita fotos`() = runTest {
        assertThat(importar(2, 1, "content://a")).isEqualTo(ImportarFoto.Resultado.AvaliacaoNaoEditavel)
        assertThat(importar(99, 1, "content://a")).isEqualTo(ImportarFoto.Resultado.AvaliacaoNaoEditavel)
        assertThat(armazenamento.arquivos).isEmpty()
    }

    @Test
    fun `slot fora do protocolo`() = runTest {
        assertThat(importar(1, 9, "content://a")).isEqualTo(ImportarFoto.Resultado.SlotInvalido)
    }

    @Test
    fun `falha de leitura e reportada`() = runTest {
        armazenamento.falha = FalhaImportacaoFoto.Motivo.FORMATO_NAO_SUPORTADO
        assertThat(importar(1, 1, "content://a"))
            .isEqualTo(ImportarFoto.Resultado.Falha(FalhaImportacaoFoto.Motivo.FORMATO_NAO_SUPORTADO))
        assertThat(avaliacoes.fotos.value).isEmpty()
    }

    @Test
    fun `erro no banco nao deixa arquivo orfao`() = runTest {
        avaliacoes.falharAoSalvarFoto = true
        val erro = runCatching { importar(1, 1, "content://a") }.exceptionOrNull()
        assertThat(erro).isInstanceOf(IllegalStateException::class.java)
        assertThat(armazenamento.arquivos).isEmpty()
    }

    // ---------- RemoverFoto ----------

    @Test
    fun `remover foto apaga registro e arquivo`() = runTest {
        importar(1, 4, "content://a")
        assertThat(RemoverFoto(avaliacoes, armazenamento)(1, 4)).isTrue()
        assertThat(avaliacoes.buscarFoto(1, 4)).isNull()
        assertThat(armazenamento.arquivos).isEmpty()
    }

    @Test
    fun `remover foto de avaliacao aprovada e bloqueado`() = runTest {
        assertThat(RemoverFoto(avaliacoes, armazenamento)(2, 1)).isFalse()
    }

    // ---------- DistribuirFotos ----------

    @Test
    fun `distribui varias fotos nos slots vazios em ordem`() {
        val r = DistribuirFotos.emSlotsVazios(listOf("a", "b", "c"), listOf(5, 2, 8, 7))
        assertThat(r).containsExactly(2 to "a", 5 to "b", 7 to "c").inOrder()
    }

    @Test
    fun `fotos excedentes sao ignoradas`() {
        assertThat(DistribuirFotos.emSlotsVazios(listOf("a", "b"), listOf(3))).containsExactly(3 to "a")
        assertThat(DistribuirFotos.maximoSelecao(emptyList())).isEqualTo(0)
        assertThat(DistribuirFotos.maximoSelecao(listOf(1, 2, 3))).isEqualTo(3)
    }
}
