package br.com.alinealves.avaliacaopostural.domain.usecase.profissional

import br.com.alinealves.avaliacaopostural.domain.fakes.FakeProfissionalRepository
import br.com.alinealves.avaliacaopostural.domain.model.Conselho
import br.com.alinealves.avaliacaopostural.domain.model.Profissao
import br.com.alinealves.avaliacaopostural.domain.model.Profissional
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Test

class SalvarProfissionalTest {

    private val completo = ProfissionalInput(
        nome = "  Dra.  Paula  Reis ",
        apelido = " Paula ",
        profissao = Profissao.FISIOTERAPEUTA,
        conselho = Conselho.CREFITO,
        numeroRegistro = " 12345-F ",
        contato = " paula@email.com ",
    )

    @Test
    fun `salva com espacos normalizados`() = runTest {
        val repo = FakeProfissionalRepository()
        val r = SalvarProfissional(repo)(completo)
        assertThat(r).isEqualTo(SalvarProfissional.Resultado.Sucesso)
        val salvo = repo.atual.value!!
        assertThat(salvo).isEqualTo(
            Profissional(
                nome = "Dra. Paula Reis",
                numeroRegistro = "12345-F",
                apelido = "Paula",
                profissao = Profissao.FISIOTERAPEUTA,
                conselho = Conselho.CREFITO,
                contato = "paula@email.com",
            )
        )
        assertThat(salvo.registroCompleto).isEqualTo("CREFITO 12345-F")
    }

    @Test
    fun `campos obrigatorios`() = runTest {
        val repo = FakeProfissionalRepository()
        val r = SalvarProfissional(repo)(ProfissionalInput(contato = "x"))
        assertThat(r).isEqualTo(
            SalvarProfissional.Resultado.Invalido(
                setOf(
                    CampoProfissional.NOME,
                    CampoProfissional.APELIDO,
                    CampoProfissional.PROFISSAO,
                    CampoProfissional.CONSELHO,
                    CampoProfissional.REGISTRO,
                )
            )
        )
        assertThat(repo.atual.value).isNull()
    }

    @Test
    fun `botao so habilita com obrigatorios preenchidos`() {
        assertThat(ValidarProfissional.podeConcluir(completo)).isTrue()
        // Contato é opcional.
        assertThat(ValidarProfissional.podeConcluir(completo.copy(contato = ""))).isTrue()
        assertThat(ValidarProfissional.podeConcluir(completo.copy(nome = " "))).isFalse()
        assertThat(ValidarProfissional.podeConcluir(completo.copy(apelido = ""))).isFalse()
        assertThat(ValidarProfissional.podeConcluir(completo.copy(profissao = null))).isFalse()
        assertThat(ValidarProfissional.podeConcluir(completo.copy(conselho = null))).isFalse()
        assertThat(ValidarProfissional.podeConcluir(completo.copy(numeroRegistro = ""))).isFalse()
    }

    @Test
    fun `outra profissao e outro conselho exigem o texto`() {
        val outra = completo.copy(profissao = Profissao.OUTRA, conselho = Conselho.OUTRO)
        assertThat(ValidarProfissional.faltando(outra))
            .containsExactly(CampoProfissional.PROFISSAO_OUTRA, CampoProfissional.CONSELHO_OUTRO)
        assertThat(ValidarProfissional.podeConcluir(outra.copy(profissaoOutra = "Médico(a)", conselhoOutro = "CRM")))
            .isTrue()
    }

    @Test
    fun `conselho outro vai em maiusculas e textos livres sobrando sao descartados`() = runTest {
        val repo = FakeProfissionalRepository()
        SalvarProfissional(repo)(completo.copy(conselho = Conselho.OUTRO, conselhoOutro = " crm ", profissaoOutra = "lixo"))
        val salvo = repo.atual.value!!
        assertThat(salvo.conselhoOutro).isEqualTo("CRM")
        assertThat(salvo.profissaoOutra).isEmpty()
        assertThat(salvo.registroCompleto).isEqualTo("CRM 12345-F")
    }

    @Test
    fun `perfil antigo sem conselho mantem o registro como estava`() {
        val antigo = Profissional("Paula Reis", "CREF 012345-G/SP")
        assertThat(antigo.registroCompleto).isEqualTo("CREF 012345-G/SP")
        assertThat(antigo.nomeSaudacao).isEqualTo("Paula")
    }

    @Test
    fun `conselho sugerido pela profissao`() {
        assertThat(Conselho.sugeridoPara(Profissao.EDUCADOR_FISICO)).isEqualTo(Conselho.CREF)
        assertThat(Conselho.sugeridoPara(Profissao.FISIOTERAPEUTA)).isEqualTo(Conselho.CREFITO)
        assertThat(Conselho.sugeridoPara(Profissao.OUTRA)).isEqualTo(Conselho.OUTRO)
    }
}
