package br.com.alinealves.avaliacaopostural.domain.conclusion

import br.com.alinealves.avaliacaopostural.domain.fakes.avaliacaoExemplo
import br.com.alinealves.avaliacaopostural.domain.fakes.regrasExemplo
import br.com.alinealves.avaliacaopostural.domain.model.CodigoMedida
import br.com.alinealves.avaliacaopostural.domain.model.ComponenteMedida
import br.com.alinealves.avaliacaopostural.domain.model.DecisaoAchado
import br.com.alinealves.avaliacaopostural.domain.model.Direcao
import br.com.alinealves.avaliacaopostural.domain.model.Medida
import br.com.alinealves.avaliacaopostural.domain.model.OrigemMedida
import br.com.alinealves.avaliacaopostural.domain.model.OrigemPonto
import br.com.alinealves.avaliacaopostural.domain.model.PontoAnatomico
import br.com.alinealves.avaliacaopostural.domain.model.Profissional
import br.com.alinealves.avaliacaopostural.domain.model.StatusAchado
import br.com.alinealves.avaliacaopostural.domain.model.StatusAvaliacao
import br.com.alinealves.avaliacaopostural.domain.model.TipoAchado
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto
import br.com.alinealves.avaliacaopostural.domain.model.UnidadeMedida
import br.com.alinealves.avaliacaopostural.domain.model.Vista
import br.com.alinealves.avaliacaopostural.domain.rules.Classificacao
import br.com.alinealves.avaliacaopostural.domain.rules.CondicaoPadrao
import br.com.alinealves.avaliacaopostural.domain.rules.MedidasFoto
import br.com.alinealves.avaliacaopostural.domain.rules.MotorRegras
import br.com.alinealves.avaliacaopostural.domain.rules.Padrao
import br.com.alinealves.avaliacaopostural.domain.rules.ResultadoRegras
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Test

class ConclusaoTest {

    private val regras = regrasExemplo().let {
        it.copy(
            padroes = listOf(
                Padrao("P_TESTE", listOf(CondicaoPadrao("R_OMBROS", Classificacao.MODERADO)), "Compatível com padrão de teste.", "teste", true)
            )
        )
    }

    private fun ombros(valor: Double, confianca: Double = 0.9, valorCm: Double? = 1.2) = Medida(
        codigo = CodigoMedida.DESNIVEL_OMBROS,
        unidade = UnidadeMedida.GRAUS,
        valor = valor,
        direcao = Direcao.DIREITA,
        valorCm = valorCm,
        pontos = listOf(
            PontoAnatomico(fotoId = 1, tipo = TipoPonto.OMBRO_D_CENTRO_ARTICULAR, x = 0.4, y = 0.3, confianca = confianca, origem = OrigemPonto.IA)
        ),
    )

    private fun resultado(vararg medidas: Medida): ResultadoRegras =
        MotorRegras.avaliar(regras, listOf(MedidasFoto(1, Vista.ANTERIOR, medidas.toList())))

    private fun decisao(chave: String, status: StatusAchado, sugerido: String?, texto: String? = null, tipo: TipoAchado = TipoAchado.REGRA) =
        DecisaoAchado(avaliacaoId = 1, chave = chave, tipo = tipo, status = status, texto = texto, textoSugerido = sugerido)

    // ---------- itens ----------

    @Test
    fun `itens na ordem achados, padroes, observacoes`() {
        val r = resultado(ombros(4.5))
        val itens = ItemConclusao.montar(
            r,
            listOf(
                decisao("O|b", StatusAchado.ACEITO, null, "Obs 2", TipoAchado.OBSERVACAO).copy(ordem = 2),
                decisao("O|a", StatusAchado.ACEITO, null, "Obs 1", TipoAchado.OBSERVACAO).copy(ordem = 1),
            ),
        )
        assertThat(itens.map { it.tipo }).containsExactly(
            TipoAchado.REGRA, TipoAchado.PADRAO, TipoAchado.OBSERVACAO, TipoAchado.OBSERVACAO,
        ).inOrder()
        assertThat(itens.last().textoFinal).isEqualTo("Obs 2")
        assertThat(itens[1].chave).isEqualTo("P|P_TESTE")
    }

    @Test
    fun `sem decisao o item e sugerido e pendente`() {
        val item = ItemConclusao.montar(resultado(ombros(4.5)), emptyList()).first()
        assertThat(item.status).isEqualTo(StatusAchado.SUGERIDO)
        assertThat(item.pendente).isTrue()
        assertThat(item.entraNaConclusao).isFalse()
    }

    @Test
    fun `editado usa o texto do profissional`() {
        val r = resultado(ombros(4.5))
        val a = r.achados.single()
        val item = ItemConclusao.montar(r, listOf(decisao(a.chave, StatusAchado.EDITADO, a.texto, "Ombro direito mais baixo."))).first()
        assertThat(item.status).isEqualTo(StatusAchado.EDITADO)
        assertThat(item.textoFinal).isEqualTo("Ombro direito mais baixo.")
        assertThat(item.entraNaConclusao).isTrue()
        assertThat(item.pendente).isFalse()
    }

    @Test
    fun `decisao perde validade quando a sugestao muda`() {
        val antes = resultado(ombros(4.5)).achados.single()
        val depois = resultado(ombros(2.5)) // moderado → leve: texto sugerido muda
        val item = ItemConclusao.montar(depois, listOf(decisao(antes.chave, StatusAchado.ACEITO, antes.texto))).first()
        assertThat(item.desatualizado).isTrue()
        assertThat(item.status).isEqualTo(StatusAchado.SUGERIDO)
        assertThat(item.pendente).isTrue()
    }

    @Test
    fun `achado bloqueado nunca entra e fica pendente ate ser removido`() {
        val r = resultado(ombros(4.5, confianca = 0.3))
        val a = r.achados.single()
        val aceito = ItemConclusao.montar(r, listOf(decisao(a.chave, StatusAchado.ACEITO, a.texto))).first()
        assertThat(aceito.bloqueado).isTrue()
        assertThat(aceito.entraNaConclusao).isFalse()
        assertThat(aceito.pendente).isTrue()
        val removido = ItemConclusao.montar(r, listOf(decisao(a.chave, StatusAchado.REMOVIDO, a.texto))).first()
        assertThat(removido.pendente).isFalse()
    }

    @Test
    fun `decisao de achado que sumiu e ignorada`() {
        val itens = ItemConclusao.montar(resultado(ombros(0.5)), listOf(decisao("R_OMBROS|1|UNICO", StatusAchado.ACEITO, "x")))
        assertThat(itens).isEmpty()
    }

    // ---------- template ----------

    private suspend fun redigir(itens: List<ItemConclusao>) = TemplateConclusionWriter().redigir(EntradaConclusao.de(itens))

    @Test
    fun `template cita vista, medida, valor e origem dos pontos`() = runTest {
        val r = resultado(ombros(4.5))
        val a = r.achados.single()
        val p = r.padroes.single()
        val itens = ItemConclusao.montar(
            r,
            listOf(
                decisao(a.chave, StatusAchado.ACEITO, a.texto),
                decisao("P|P_TESTE", StatusAchado.ACEITO, p.texto, tipo = TipoAchado.PADRAO),
                decisao("O|1", StatusAchado.ACEITO, null, "Relata dor lombar ao final do dia", TipoAchado.OBSERVACAO),
            ),
        )
        val texto = redigir(itens)
        assertThat(texto).startsWith(TemplateConclusionWriter.ABERTURA)
        assertThat(texto).contains("Vista anterior (foto 1)")
        assertThat(texto).contains("- Observa-se ombro direito mais baixo (4,5°, moderado). [Desnível de ombros: 4,5° (1,2 cm); pontos aproximados por IA]")
        assertThat(texto).contains("Padrões observados\n- Compatível com padrão de teste.")
        assertThat(texto).contains("Observações do profissional\n- Relata dor lombar ao final do dia.")
        assertThat(texto).doesNotContain(TemplateConclusionWriter.SEM_ACHADOS)
        assertThat(texto).endsWith(TemplateConclusionWriter.FECHAMENTO)
        assertThat(VerificacaoAprovacao.usaTermoProibido(texto)).isFalse()
    }

    @Test
    fun `template so usa itens aceitos ou editados`() = runTest {
        val r = resultado(ombros(4.5))
        val a = r.achados.single()
        val removido = ItemConclusao.montar(r, listOf(decisao(a.chave, StatusAchado.REMOVIDO, a.texto)))
        val texto = redigir(removido)
        assertThat(texto).doesNotContain("ombro direito")
        assertThat(texto).contains(TemplateConclusionWriter.SEM_ACHADOS)
        assertThat(redigir(ItemConclusao.montar(r, emptyList()))).doesNotContain("ombro direito")
    }

    @Test
    fun `referencia com componente, sem cm e com aproximacao`() {
        val ref = TemplateConclusionWriter().referencia(
            AchadoEstruturado(
                slot = 1, vista = Vista.ANTERIOR, regraId = "R", medida = CodigoMedida.ALINHAMENTO_JOELHOS,
                componente = ComponenteMedida.DIREITO, valor = 6.0, unidade = UnidadeMedida.GRAUS, valorCm = null,
                direcao = Direcao.VALGO, classificacao = Classificacao.LEVE, origem = OrigemMedida.PROFISSIONAL,
                aproximada = true, texto = "t",
            )
        )
        assertThat(ref).isEqualTo(
            "[Alinhamento dos joelhos, lado direito: 6,0°; pontos marcados pelo profissional; referência aproximada pelo centro articular]"
        )
    }

    @Test
    fun `entrada estruturada nao carrega dados pessoais`() {
        // Garante por construção: os campos do redator não incluem nome, aluno nem fotos.
        val campos = (AchadoEstruturado::class.java.declaredFields + EntradaConclusao::class.java.declaredFields)
            .map { it.name.lowercase() }
        assertThat(campos.none { "nome" in it || "aluno" in it || "foto" in it || "caminho" in it }).isTrue()
    }

    // ---------- aprovação ----------

    private val profissional = Profissional("Ana Souza", "CREF 1234-G/SP")

    @Test
    fun `sem pendencias pode aprovar`() {
        val r = resultado(ombros(4.5))
        val a = r.achados.single()
        val itens = ItemConclusao.montar(r, listOf(decisao(a.chave, StatusAchado.ACEITO, a.texto), decisao("P|P_TESTE", StatusAchado.REMOVIDO, r.padroes.single().texto, tipo = TipoAchado.PADRAO)))
        assertThat(VerificacaoAprovacao.pendencias(avaliacaoExemplo(id = 1), profissional, 1, itens, "Texto")).isEmpty()
    }

    @Test
    fun `lista todas as pendencias`() {
        val r = resultado(ombros(4.5), ombros(7.0, confianca = 0.2).copy(componente = ComponenteMedida.DIREITO))
        val itens = ItemConclusao.montar(r, emptyList())
        val p = VerificacaoAprovacao.pendencias(avaliacaoExemplo(id = 1), null, 0, itens, " ")
        assertThat(p.map { it.tipo }).containsExactly(
            TipoPendencia.SEM_PROFISSIONAL, TipoPendencia.SEM_FOTOS, TipoPendencia.ITENS_PENDENTES,
            TipoPendencia.ITENS_BLOQUEADOS, TipoPendencia.CONCLUSAO_VAZIA,
        ).inOrder()
        // 1 achado normal pendente + padrão (que depende do bloqueado? não: depende de R_OMBROS ≥ moderado, ambos casam)
        assertThat(p.first { it.tipo == TipoPendencia.ITENS_BLOQUEADOS }.quantidade).isAtLeast(1)
    }

    @Test
    fun `texto com diagnostico impede a aprovacao`() {
        val p = VerificacaoAprovacao.pendencias(avaliacaoExemplo(id = 1), profissional, 1, emptyList(), "Diagnóstico: escoliose")
        assertThat(p.single().tipo).isEqualTo(TipoPendencia.TERMO_PROIBIDO)
    }

    @Test
    fun `avaliacao aprovada nao aprova de novo`() {
        val p = VerificacaoAprovacao.pendencias(avaliacaoExemplo(id = 1, status = StatusAvaliacao.APROVADA), profissional, 1, emptyList(), "x")
        assertThat(p.single().tipo).isEqualTo(TipoPendencia.JA_APROVADA)
    }
}
