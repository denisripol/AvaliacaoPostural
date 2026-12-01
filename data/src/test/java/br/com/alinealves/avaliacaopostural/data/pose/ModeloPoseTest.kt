package br.com.alinealves.avaliacaopostural.data.pose

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.io.File
import java.security.MessageDigest

/**
 * O modelo embarcado precisa ser exatamente o registrado em [ModeloPose]: a versão vai para o laudo.
 * Trocou o arquivo? Atualize VERSAO e SHA256 juntos.
 */
class ModeloPoseTest {

    @Test
    fun `arquivo do modelo confere com a versao registrada`() {
        val arquivo = File("src/main/assets/${ModeloPose.ARQUIVO}")
        assertThat(arquivo.exists()).isTrue()
        val hash = MessageDigest.getInstance("SHA-256").digest(arquivo.readBytes())
            .joinToString("") { "%02x".format(it) }
        assertThat(hash).isEqualTo(ModeloPose.SHA256)
    }
}
