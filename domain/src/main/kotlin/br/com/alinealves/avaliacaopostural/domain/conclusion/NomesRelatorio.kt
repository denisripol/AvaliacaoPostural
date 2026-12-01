package br.com.alinealves.avaliacaopostural.domain.conclusion

import br.com.alinealves.avaliacaopostural.domain.model.CodigoMedida
import br.com.alinealves.avaliacaopostural.domain.model.ComponenteMedida
import br.com.alinealves.avaliacaopostural.domain.model.Direcao
import br.com.alinealves.avaliacaopostural.domain.model.Lateralidade
import br.com.alinealves.avaliacaopostural.domain.model.MotivoIndisponivel
import br.com.alinealves.avaliacaopostural.domain.model.OrigemMedida
import br.com.alinealves.avaliacaopostural.domain.model.Sexo
import br.com.alinealves.avaliacaopostural.domain.model.Vista
import br.com.alinealves.avaliacaopostural.domain.rules.Classificacao

/**
 * Nomes em português usados no TEXTO da conclusão e no laudo (que são sempre em pt-BR).
 * A interface do app usa strings.xml; aqui ficam só os termos que entram no documento.
 */
object NomesRelatorio {

    fun vista(v: Vista): String = when (v) {
        Vista.ANTERIOR -> "Vista anterior"
        Vista.POSTERIOR -> "Vista posterior"
        Vista.LATERAL_D -> "Vista lateral direita"
        Vista.LATERAL_E -> "Vista lateral esquerda"
        Vista.ADAMS -> "Teste de Adams"
        Vista.OUTRA -> "Foto adicional"
    }

    fun medida(c: CodigoMedida): String = when (c) {
        CodigoMedida.INCLINACAO_CABECA -> "Inclinação da cabeça"
        CodigoMedida.DESNIVEL_OMBROS -> "Desnível de ombros"
        CodigoMedida.DESNIVEL_PELVICO -> "Desnível pélvico"
        CodigoMedida.ALINHAMENTO_JOELHOS -> "Alinhamento dos joelhos"
        CodigoMedida.DESVIO_LATERAL_CORPO -> "Desvio lateral do corpo"
        CodigoMedida.DESNIVEL_ESCAPULAS -> "Desnível das escápulas"
        CodigoMedida.RETROPE -> "Retropé"
        CodigoMedida.ALINHAMENTO_PRUMO -> "Alinhamento com o prumo"
        CodigoMedida.ANTERIORIZACAO_CABECA -> "Ângulo craniovertebral"
        CodigoMedida.ANGULO_JOELHO_LATERAL -> "Joelho no plano sagital"
        CodigoMedida.INCLINACAO_PELVE_LATERAL -> "Inclinação pélvica (EIAS–EIPS)"
        CodigoMedida.GIBOSIDADE -> "Gibosidade"
    }

    fun componente(c: ComponenteMedida): String? = when (c) {
        ComponenteMedida.UNICO -> null
        ComponenteMedida.DIREITO -> "lado direito"
        ComponenteMedida.ESQUERDO -> "lado esquerdo"
        ComponenteMedida.OMBROS -> "ombros"
        ComponenteMedida.PELVE -> "pelve"
        ComponenteMedida.ORELHA -> "orelha"
        ComponenteMedida.OMBRO -> "ombro"
        ComponenteMedida.QUADRIL -> "quadril"
        ComponenteMedida.JOELHO -> "joelho"
        ComponenteMedida.TORNOZELO -> "tornozelo"
    }

    /** O sentido D/E muda de significado conforme a medida (ver [Direcao]). */
    fun direcao(codigo: CodigoMedida, d: Direcao): String = when (d) {
        Direcao.DIREITA -> when (codigo) {
            CodigoMedida.GIBOSIDADE -> "mais alto à direita"
            CodigoMedida.DESVIO_LATERAL_CORPO, CodigoMedida.INCLINACAO_CABECA -> "para a direita"
            else -> "direito mais baixo"
        }
        Direcao.ESQUERDA -> when (codigo) {
            CodigoMedida.GIBOSIDADE -> "mais alto à esquerda"
            CodigoMedida.DESVIO_LATERAL_CORPO, CodigoMedida.INCLINACAO_CABECA -> "para a esquerda"
            else -> "esquerdo mais baixo"
        }
        Direcao.ANTERIOR -> "à frente do prumo"
        Direcao.POSTERIOR -> "atrás do prumo"
        Direcao.VALGO -> "valgo"
        Direcao.VARO -> "varo"
        Direcao.FLEXO -> "flexo"
        Direcao.HIPEREXTENSAO -> "hiperextensão"
        Direcao.ANTEVERSAO -> "anteversão"
        Direcao.RETROVERSAO -> "retroversão"
    }

    fun classificacao(c: Classificacao): String = when (c) {
        Classificacao.NORMAL -> "Normal"
        Classificacao.LEVE -> "Leve"
        Classificacao.MODERADO -> "Moderado"
        Classificacao.ACENTUADO -> "Acentuado"
    }

    fun sexo(s: Sexo): String = when (s) {
        Sexo.MASCULINO -> "Masculino"
        Sexo.FEMININO -> "Feminino"
    }

    fun lateralidade(l: Lateralidade): String = when (l) {
        Lateralidade.DESTRO -> "Destro"
        Lateralidade.CANHOTO -> "Canhoto"
        Lateralidade.AMBIDESTRO -> "Ambidestro"
    }

    fun motivo(m: MotivoIndisponivel): String = when (m) {
        MotivoIndisponivel.PONTOS_FALTANDO -> "pontos não marcados"
        MotivoIndisponivel.SEM_CALIBRACAO -> "sem calibração"
        MotivoIndisponivel.PONTOS_COINCIDENTES -> "pontos sobrepostos"
    }

    /** Seção 6: deixar claro no relatório o que foi "aproximado por IA" e o que foi "marcado pelo profissional". */
    fun origem(o: OrigemMedida): String = when (o) {
        OrigemMedida.IA -> "pontos aproximados por IA"
        OrigemMedida.PROFISSIONAL -> "pontos marcados pelo profissional"
        OrigemMedida.MISTA -> "pontos aproximados por IA e marcados pelo profissional"
    }
}
