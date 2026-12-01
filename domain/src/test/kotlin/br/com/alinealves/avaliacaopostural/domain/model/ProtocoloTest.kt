package br.com.alinealves.avaliacaopostural.domain.model

import br.com.alinealves.avaliacaopostural.domain.fakes.protocoloExemplo
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ProtocoloTest {

    @Test
    fun `protocolo de exemplo e valido`() {
        assertThat(protocoloExemplo().validar()).isEmpty()
    }

    @Test
    fun `menos de 8 slots`() {
        val p = protocoloExemplo().let { it.copy(slots = it.slots.take(7)) }
        assertThat(p.validar()).isNotEmpty()
    }

    @Test
    fun `ids repetidos ou fora de 1 a 8`() {
        val base = protocoloExemplo()
        val repetido = base.copy(slots = base.slots.map { if (it.id == 8) it.copy(id = 1) else it })
        val foraDaFaixa = base.copy(slots = base.slots.map { if (it.id == 8) it.copy(id = 9) else it })
        assertThat(repetido.validar()).isNotEmpty()
        assertThat(foraDaFaixa.validar()).isNotEmpty()
    }

    @Test
    fun `slot sem nome e versao vazia`() {
        val base = protocoloExemplo()
        val p = base.copy(versao = " ", slots = base.slots.map { if (it.id == 3) it.copy(nome = "") else it })
        assertThat(p.validar()).hasSize(2)
    }

    @Test
    fun `pontos do MediaPipe tem indice e manuais nao`() {
        assertThat(TipoPonto.OMBRO_D_CENTRO_ARTICULAR.indiceMediaPipe).isEqualTo(12)
        assertThat(TipoPonto.QUADRIL_E_CENTRO_ARTICULAR.indiceMediaPipe).isEqualTo(23)
        assertThat(TipoPonto.C7.detectadoPorIa).isFalse()
        assertThat(TipoPonto.EIAS_D.detectadoPorIa).isFalse()
        val indices = TipoPonto.entries.mapNotNull { it.indiceMediaPipe }
        assertThat(indices).containsNoDuplicates()
        assertThat(indices.all { it in 0..32 }).isTrue()
    }

    @Test
    fun `avaliacao aprovada nao e editavel`() {
        val a = br.com.alinealves.avaliacaopostural.domain.fakes.avaliacaoExemplo(status = StatusAvaliacao.APROVADA)
        assertThat(a.editavel).isFalse()
        assertThat(a.copy(status = StatusAvaliacao.EM_REVISAO).editavel).isTrue()
    }
}
