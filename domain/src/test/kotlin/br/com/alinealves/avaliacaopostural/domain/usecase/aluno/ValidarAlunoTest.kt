package br.com.alinealves.avaliacaopostural.domain.usecase.aluno

import br.com.alinealves.avaliacaopostural.domain.model.Lateralidade
import br.com.alinealves.avaliacaopostural.domain.model.Sexo
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.LocalDate

class ValidarAlunoTest {

    private val validar = ValidarAluno()
    private val hoje = LocalDate.of(2026, 12, 1)

    private val valido = AlunoInput(
        nome = "  João   da Silva ",
        dataNascimento = LocalDate.of(1990, 5, 20),
        sexo = Sexo.MASCULINO,
        alturaCm = "172,5",
        pesoKg = "80",
        lateralidade = Lateralidade.DESTRO,
        observacoes = "  dor lombar  ",
    )

    private fun erros(input: AlunoInput): Map<CampoAluno, ErroAluno> =
        (validar(input, hoje) as ResultadoValidacaoAluno.Invalido).erros

    @Test
    fun `entrada valida e normalizada`() {
        val r = validar(valido, hoje)
        assertThat(r).isInstanceOf(ResultadoValidacaoAluno.Valido::class.java)
        val d = (r as ResultadoValidacaoAluno.Valido).dados
        assertThat(d.nome).isEqualTo("João da Silva")
        assertThat(d.alturaCm).isEqualTo(172.5)
        assertThat(d.pesoKg).isEqualTo(80.0)
        assertThat(d.observacoes).isEqualTo("dor lombar")
    }

    @Test
    fun `formulario vazio aponta todos os obrigatorios`() {
        val e = erros(AlunoInput("", null, null, "", "", null, ""))
        assertThat(e).containsExactly(
            CampoAluno.NOME, ErroAluno.OBRIGATORIO,
            CampoAluno.DATA_NASCIMENTO, ErroAluno.OBRIGATORIO,
            CampoAluno.SEXO, ErroAluno.OBRIGATORIO,
            CampoAluno.ALTURA, ErroAluno.OBRIGATORIO,
            CampoAluno.PESO, ErroAluno.OBRIGATORIO,
            CampoAluno.LATERALIDADE, ErroAluno.OBRIGATORIO,
        )
    }

    @Test
    fun `observacoes sao opcionais`() {
        assertThat(validar(valido.copy(observacoes = ""), hoje))
            .isInstanceOf(ResultadoValidacaoAluno.Valido::class.java)
    }

    @Test
    fun `nome curto e longo`() {
        assertThat(erros(valido.copy(nome = "A"))[CampoAluno.NOME]).isEqualTo(ErroAluno.NOME_CURTO)
        assertThat(erros(valido.copy(nome = "A".repeat(121)))[CampoAluno.NOME]).isEqualTo(ErroAluno.NOME_LONGO)
    }

    @Test
    fun `data de nascimento no futuro e rejeitada`() {
        assertThat(erros(valido.copy(dataNascimento = hoje.plusDays(1)))[CampoAluno.DATA_NASCIMENTO])
            .isEqualTo(ErroAluno.DATA_FUTURA)
    }

    @Test
    fun `nascido hoje e aceito`() {
        // Faixa de idade é só sanidade; altura/peso ainda precisam estar na faixa.
        assertThat(validar(valido.copy(dataNascimento = hoje), hoje))
            .isInstanceOf(ResultadoValidacaoAluno.Valido::class.java)
    }

    @Test
    fun `idade acima de 120 anos e rejeitada`() {
        assertThat(erros(valido.copy(dataNascimento = hoje.minusYears(121)))[CampoAluno.DATA_NASCIMENTO])
            .isEqualTo(ErroAluno.IDADE_INVALIDA)
    }

    @Test
    fun `altura com texto ou fora da faixa`() {
        assertThat(erros(valido.copy(alturaCm = "abc"))[CampoAluno.ALTURA]).isEqualTo(ErroAluno.NUMERO_INVALIDO)
        assertThat(erros(valido.copy(alturaCm = "1.72"))[CampoAluno.ALTURA]).isEqualTo(ErroAluno.ALTURA_FORA_DA_FAIXA)
        assertThat(erros(valido.copy(alturaCm = "251"))[CampoAluno.ALTURA]).isEqualTo(ErroAluno.ALTURA_FORA_DA_FAIXA)
    }

    @Test
    fun `peso fora da faixa ou negativo`() {
        assertThat(erros(valido.copy(pesoKg = "5"))[CampoAluno.PESO]).isEqualTo(ErroAluno.PESO_FORA_DA_FAIXA)
        assertThat(erros(valido.copy(pesoKg = "-70"))[CampoAluno.PESO]).isEqualTo(ErroAluno.NUMERO_INVALIDO)
    }

    @Test
    fun `limites das faixas sao inclusivos`() {
        val r = validar(valido.copy(alturaCm = "50", pesoKg = "350"), hoje)
        assertThat(r).isInstanceOf(ResultadoValidacaoAluno.Valido::class.java)
    }

    @Test
    fun `observacoes acima do limite`() {
        assertThat(erros(valido.copy(observacoes = "x".repeat(2001)))[CampoAluno.OBSERVACOES])
            .isEqualTo(ErroAluno.TEXTO_LONGO)
    }

    @Test
    fun `parseDecimal aceita virgula e ponto`() {
        assertThat(ValidarAluno.parseDecimal("72")).isEqualTo(72.0)
        assertThat(ValidarAluno.parseDecimal("72,5")).isEqualTo(72.5)
        assertThat(ValidarAluno.parseDecimal(" 72.25 ")).isEqualTo(72.25)
        assertThat(ValidarAluno.parseDecimal("1.000,5")).isNull()
        assertThat(ValidarAluno.parseDecimal("72,555")).isNull()
        assertThat(ValidarAluno.parseDecimal("")).isNull()
        assertThat(ValidarAluno.parseDecimal("1e3")).isNull()
    }
}
