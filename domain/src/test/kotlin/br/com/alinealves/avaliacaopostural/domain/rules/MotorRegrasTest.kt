package br.com.alinealves.avaliacaopostural.domain.rules

import br.com.alinealves.avaliacaopostural.domain.model.CodigoMedida
import br.com.alinealves.avaliacaopostural.domain.model.ComponenteMedida
import br.com.alinealves.avaliacaopostural.domain.model.Direcao
import br.com.alinealves.avaliacaopostural.domain.model.Medida
import br.com.alinealves.avaliacaopostural.domain.model.MotivoIndisponivel
import br.com.alinealves.avaliacaopostural.domain.model.OrigemPonto
import br.com.alinealves.avaliacaopostural.domain.model.PontoAnatomico
import br.com.alinealves.avaliacaopostural.domain.model.TipoPonto
import br.com.alinealves.avaliacaopostural.domain.model.UnidadeMedida
import br.com.alinealves.avaliacaopostural.domain.model.Vista
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class MotorRegrasTest {

    private fun faixas(leve: Double, moderado: Double, acentuado: Double) = listOf(
        Faixa(Classificacao.NORMAL, null, leve),
        Faixa(Classificacao.LEVE, leve, moderado),
        Faixa(Classificacao.MODERADO, moderado, acentuado),
        Faixa(Classificacao.ACENTUADO, acentuado, null),
    )

    private fun regra(
        id: String,
        medida: CodigoMedida,
        componentes: Set<ComponenteMedida> = emptySet(),
        direcoes: Set<Direcao> = emptySet(),
        faixas: List<Faixa> = faixas(2.0, 4.0, 6.0),
        texto: String = "Observa-se $id ({valor}, {classificacao}).",
        textos: Map<Direcao, String> = emptyMap(),
    ) = Regra(id, medida, componentes, direcoes, faixas, texto, textos, fonte = "teste", revisar = true)

    private val ombros = regra(
        "R_OMBROS", CodigoMedida.DESNIVEL_OMBROS,
        textos = mapOf(Direcao.DIREITA to "Observa-se ombro direito mais baixo ({valor}, {classificacao})."),
    )
    private val cva = regra(
        "R_CVA", CodigoMedida.ANTERIORIZACAO_CABECA,
        faixas = listOf(
            Faixa(Classificacao.ACENTUADO, null, 40.0),
            Faixa(Classificacao.MODERADO, 40.0, 45.0),
            Faixa(Classificacao.LEVE, 45.0, 50.0),
            Faixa(Classificacao.NORMAL, 50.0, null),
        ),
        texto = "Ângulo craniovertebral de {valor} sugere anteriorização da cabeça ({classificacao}).",
    )
    private val prumoOmbro = regra(
        "R_PRUMO_OMBRO", CodigoMedida.ALINHAMENTO_PRUMO, componentes = setOf(ComponenteMedida.OMBRO),
        texto = "Observa-se o ponto {componente} afastado do prumo ({valor}).",
    )
    private val anteversao = regra("R_ANTE", CodigoMedida.INCLINACAO_PELVE_LATERAL, direcoes = setOf(Direcao.ANTEVERSAO), faixas = faixas(12.0, 16.0, 20.0))
    private val retroversao = regra("R_RETRO", CodigoMedida.INCLINACAO_PELVE_LATERAL, direcoes = setOf(Direcao.RETROVERSAO))

    private val padraoSuperior = Padrao(
        id = "P_SUP",
        condicoes = listOf(
            CondicaoPadrao("R_CVA", Classificacao.LEVE),
            CondicaoPadrao("R_PRUMO_OMBRO", Classificacao.LEVE, setOf(Direcao.ANTERIOR)),
        ),
        texto = "Compatível com padrão de síndrome cruzada superior.",
        fonte = "teste",
        revisar = true,
    )

    private val conjunto = ConjuntoRegras(
        versao = "v-teste",
        revisar = true,
        regras = listOf(ombros, cva, prumoOmbro, anteversao, retroversao),
        padroes = listOf(padraoSuperior),
        nomesComponentes = mapOf(ComponenteMedida.OMBRO to "do ombro"),
    )

    private fun ponto(confianca: Double?, origem: OrigemPonto) =
        PontoAnatomico(fotoId = 1, tipo = TipoPonto.OMBRO_D_CENTRO_ARTICULAR, x = 0.5, y = 0.5, confianca = confianca, origem = origem)

    private fun medida(
        codigo: CodigoMedida,
        valor: Double?,
        direcao: Direcao? = null,
        componente: ComponenteMedida = ComponenteMedida.UNICO,
        unidade: UnidadeMedida = UnidadeMedida.GRAUS,
        pontos: List<PontoAnatomico> = listOf(ponto(null, OrigemPonto.MANUAL)),
    ) = Medida(
        codigo = codigo,
        componente = componente,
        unidade = unidade,
        valor = valor,
        direcao = direcao,
        pontos = pontos,
        motivo = if (valor == null) MotivoIndisponivel.PONTOS_FALTANDO else null,
    )

    private fun avaliar(vararg medidas: Medida, vista: Vista = Vista.ANTERIOR) =
        MotorRegras.avaliar(conjunto, listOf(MedidasFoto(1, vista, medidas.toList())))

    @Test
    fun `limites das faixas - minimo incluso e maximo excluso`() {
        fun classe(v: Double) = MotorRegras.classificar(conjunto, 1, Vista.ANTERIOR, medida(CodigoMedida.DESNIVEL_OMBROS, v)).classificacao
        assertThat(classe(0.0)).isEqualTo(Classificacao.NORMAL)
        assertThat(classe(1.9)).isEqualTo(Classificacao.NORMAL)
        assertThat(classe(2.0)).isEqualTo(Classificacao.LEVE)
        assertThat(classe(4.0)).isEqualTo(Classificacao.MODERADO)
        assertThat(classe(6.0)).isEqualTo(Classificacao.ACENTUADO)
        assertThat(classe(90.0)).isEqualTo(Classificacao.ACENTUADO)
    }

    @Test
    fun `faixas em que valor menor e pior`() {
        fun classe(v: Double) = MotorRegras.classificar(conjunto, 3, Vista.LATERAL_D, medida(CodigoMedida.ANTERIORIZACAO_CABECA, v)).classificacao
        assertThat(classe(55.0)).isEqualTo(Classificacao.NORMAL)
        assertThat(classe(47.0)).isEqualTo(Classificacao.LEVE)
        assertThat(classe(42.0)).isEqualTo(Classificacao.MODERADO)
        assertThat(classe(30.0)).isEqualTo(Classificacao.ACENTUADO)
    }

    @Test
    fun `normal nao gera achado e o restante gera com texto da direcao`() {
        val r = avaliar(medida(CodigoMedida.DESNIVEL_OMBROS, 4.5, Direcao.DIREITA))
        val achado = r.achados.single()
        assertThat(achado.classificacao).isEqualTo(Classificacao.MODERADO)
        assertThat(achado.texto).isEqualTo("Observa-se ombro direito mais baixo (4,5°, moderado).")
        assertThat(achado.regra.id).isEqualTo("R_OMBROS")
        assertThat(r.versaoRegras).isEqualTo("v-teste")

        assertThat(avaliar(medida(CodigoMedida.DESNIVEL_OMBROS, 1.0, Direcao.DIREITA)).achados).isEmpty()
    }

    @Test
    fun `sem texto para a direcao usa o texto padrao`() {
        val achado = avaliar(medida(CodigoMedida.DESNIVEL_OMBROS, 2.5, Direcao.ESQUERDA)).achados.single()
        assertThat(achado.texto).isEqualTo("Observa-se R_OMBROS (2,5°, leve).")
    }

    @Test
    fun `medida indisponivel nao e classificada`() {
        val r = avaliar(medida(CodigoMedida.DESNIVEL_OMBROS, null))
        assertThat(r.medidas.single().classificacao).isNull()
        assertThat(r.medidas.single().regra).isNull()
        assertThat(r.achados).isEmpty()
    }

    @Test
    fun `medida sem regra fica sem classificacao`() {
        val r = avaliar(medida(CodigoMedida.GIBOSIDADE, 9.0, Direcao.DIREITA), vista = Vista.ADAMS)
        assertThat(r.medidas.single().classificacao).isNull()
        assertThat(r.achados).isEmpty()
    }

    @Test
    fun `regra escolhida pela direcao`() {
        val ante = MotorRegras.classificar(conjunto, 3, Vista.LATERAL_D, medida(CodigoMedida.INCLINACAO_PELVE_LATERAL, 13.0, Direcao.ANTEVERSAO))
        assertThat(ante.regra?.id).isEqualTo("R_ANTE")
        assertThat(ante.classificacao).isEqualTo(Classificacao.LEVE)

        val retro = MotorRegras.classificar(conjunto, 3, Vista.LATERAL_D, medida(CodigoMedida.INCLINACAO_PELVE_LATERAL, 13.0, Direcao.RETROVERSAO))
        assertThat(retro.regra?.id).isEqualTo("R_RETRO")
        assertThat(retro.classificacao).isEqualTo(Classificacao.ACENTUADO)
    }

    @Test
    fun `regra escolhida pelo componente e nome do componente no texto`() {
        val ombro = medida(CodigoMedida.ALINHAMENTO_PRUMO, 3.0, Direcao.ANTERIOR, ComponenteMedida.OMBRO, UnidadeMedida.CM)
        val orelha = medida(CodigoMedida.ALINHAMENTO_PRUMO, 9.0, Direcao.ANTERIOR, ComponenteMedida.ORELHA, UnidadeMedida.CM)
        val r = avaliar(ombro, orelha, vista = Vista.LATERAL_D)
        assertThat(r.achados.single().texto).isEqualTo("Observa-se o ponto do ombro afastado do prumo (3,0 cm).")
        assertThat(r.medidas.first { it.medida.componente == ComponenteMedida.ORELHA }.regra).isNull()
    }

    @Test
    fun `padrao exige todas as condicoes`() {
        val cabeca = medida(CodigoMedida.ANTERIORIZACAO_CABECA, 46.0)
        val ombroFrente = medida(CodigoMedida.ALINHAMENTO_PRUMO, 3.0, Direcao.ANTERIOR, ComponenteMedida.OMBRO, UnidadeMedida.CM)
        val ombroAtras = ombroFrente.copy(direcao = Direcao.POSTERIOR)

        val comPadrao = avaliar(cabeca, ombroFrente, vista = Vista.LATERAL_D)
        val padrao = comPadrao.padroes.single()
        assertThat(padrao.padrao.id).isEqualTo("P_SUP")
        assertThat(padrao.base.map { it.regra.id }).containsExactly("R_CVA", "R_PRUMO_OMBRO")

        assertThat(avaliar(cabeca, vista = Vista.LATERAL_D).padroes).isEmpty()
        assertThat(avaliar(cabeca, ombroAtras, vista = Vista.LATERAL_D).padroes).isEmpty()
        // Cabeça normal: falta uma condição.
        assertThat(avaliar(cabeca.copy(valor = 55.0), ombroFrente, vista = Vista.LATERAL_D).padroes).isEmpty()
    }

    @Test
    fun `padrao respeita a classificacao minima`() {
        val exigente = conjunto.copy(
            padroes = listOf(padraoSuperior.copy(condicoes = listOf(CondicaoPadrao("R_CVA", Classificacao.MODERADO))))
        )
        val leve = MotorRegras.avaliar(exigente, listOf(MedidasFoto(3, Vista.LATERAL_D, listOf(medida(CodigoMedida.ANTERIORIZACAO_CABECA, 47.0)))))
        val moderado = MotorRegras.avaliar(exigente, listOf(MedidasFoto(3, Vista.LATERAL_D, listOf(medida(CodigoMedida.ANTERIORIZACAO_CABECA, 42.0)))))
        assertThat(leve.padroes).isEmpty()
        assertThat(moderado.padroes).hasSize(1)
    }

    @Test
    fun `padrao combina achados de fotos diferentes`() {
        val r = MotorRegras.avaliar(
            conjunto,
            listOf(
                MedidasFoto(3, Vista.LATERAL_D, listOf(medida(CodigoMedida.ANTERIORIZACAO_CABECA, 46.0))),
                MedidasFoto(4, Vista.LATERAL_E, listOf(medida(CodigoMedida.ALINHAMENTO_PRUMO, 5.0, Direcao.ANTERIOR, ComponenteMedida.OMBRO, UnidadeMedida.CM))),
            ),
        )
        assertThat(r.padroes.single().base.map { it.slot }).containsExactly(3, 4)
    }

    @Test
    fun `ponto de baixa confianca bloqueia o achado e o padrao`() {
        val duvidoso = listOf(ponto(0.3, OrigemPonto.IA))
        val cabeca = medida(CodigoMedida.ANTERIORIZACAO_CABECA, 46.0, pontos = duvidoso)
        val ombro = medida(CodigoMedida.ALINHAMENTO_PRUMO, 3.0, Direcao.ANTERIOR, ComponenteMedida.OMBRO, UnidadeMedida.CM)
        val r = avaliar(cabeca, ombro, vista = Vista.LATERAL_D)
        assertThat(r.achados.first { it.regra.id == "R_CVA" }.bloqueado).isTrue()
        assertThat(r.achados.first { it.regra.id == "R_PRUMO_OMBRO" }.bloqueado).isFalse()
        assertThat(r.padroes.single().bloqueado).isTrue()
        assertThat(r.bloqueados).isEqualTo(1)
    }

    @Test
    fun `chave do achado e estavel`() {
        val a = avaliar(medida(CodigoMedida.DESNIVEL_OMBROS, 4.5, Direcao.DIREITA)).achados.single()
        val b = avaliar(medida(CodigoMedida.DESNIVEL_OMBROS, 7.0, Direcao.ESQUERDA)).achados.single()
        assertThat(a.chave).isEqualTo("R_OMBROS|1|UNICO")
        assertThat(a.chave).isEqualTo(b.chave)
    }

    @Test
    fun `formatacao em portugues`() {
        assertThat(MotorRegras.formatar(3.25, UnidadeMedida.GRAUS)).isEqualTo("3,3°")
        assertThat(MotorRegras.formatar(12.0, UnidadeMedida.CM)).isEqualTo("12,0 cm")
        assertThat(MotorRegras.formatar(null, UnidadeMedida.CM)).isEmpty()
    }

    // ---------- validação do arquivo ----------

    @Test
    fun `conjunto valido nao tem problemas`() {
        assertThat(conjunto.validar()).isEmpty()
    }

    @Test
    fun `faixas sobrepostas sao erro`() {
        val ruim = conjunto.copy(
            regras = listOf(
                ombros.copy(faixas = listOf(Faixa(Classificacao.NORMAL, null, 3.0), Faixa(Classificacao.LEVE, 2.0, null)))
            ),
            padroes = emptyList(),
        )
        assertThat(ruim.validar().single()).contains("se sobrepõem")
    }

    @Test
    fun `faixa invertida e regra sem faixas sao erro`() {
        val ruim = conjunto.copy(
            regras = listOf(
                ombros.copy(faixas = listOf(Faixa(Classificacao.LEVE, 5.0, 2.0))),
                cva.copy(faixas = emptyList()),
            ),
            padroes = emptyList(),
        )
        val problemas = ruim.validar()
        assertThat(problemas).contains("R_OMBROS: faixa LEVE com min >= max")
        assertThat(problemas).contains("R_CVA: sem faixas")
    }

    @Test
    fun `texto com diagnostico e proibido`() {
        val ruim = conjunto.copy(regras = listOf(ombros.copy(texto = "Diagnóstico: escoliose.")), padroes = emptyList())
        assertThat(ruim.validar().single()).contains("diagnóstico")
        val semAcento = conjunto.copy(
            regras = listOf(ombros.copy(textosPorDirecao = mapOf(Direcao.DIREITA to "diagnostico de algo"))),
            padroes = emptyList(),
        )
        assertThat(semAcento.validar()).isNotEmpty()
    }

    @Test
    fun `placeholder desconhecido e erro`() {
        val ruim = conjunto.copy(regras = listOf(ombros.copy(texto = "Valor {valr}.")), padroes = emptyList())
        assertThat(ruim.validar().single()).contains("{valr}")
    }

    @Test
    fun `padrao com regra inexistente e ids repetidos sao erro`() {
        val ruim = conjunto.copy(
            regras = conjunto.regras + ombros,
            padroes = listOf(padraoSuperior.copy(condicoes = listOf(CondicaoPadrao("R_NAO_EXISTE")))),
        )
        val problemas = ruim.validar()
        assertThat(problemas).contains("regra repetida: R_OMBROS")
        assertThat(problemas).contains("P_SUP: regra inexistente R_NAO_EXISTE")
    }
}
