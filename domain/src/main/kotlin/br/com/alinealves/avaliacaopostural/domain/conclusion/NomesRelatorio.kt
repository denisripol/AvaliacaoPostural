package br.com.alinealves.avaliacaopostural.domain.conclusion

import br.com.alinealves.avaliacaopostural.domain.model.CodigoMedida
import br.com.alinealves.avaliacaopostural.domain.model.ComponenteMedida
import br.com.alinealves.avaliacaopostural.domain.model.OrigemMedida
import br.com.alinealves.avaliacaopostural.domain.model.Vista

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

    /** Seção 6: deixar claro no relatório o que foi "aproximado por IA" e o que foi "marcado pelo profissional". */
    fun origem(o: OrigemMedida): String = when (o) {
        OrigemMedida.IA -> "pontos aproximados por IA"
        OrigemMedida.PROFISSIONAL -> "pontos marcados pelo profissional"
        OrigemMedida.MISTA -> "pontos aproximados por IA e marcados pelo profissional"
    }
}
