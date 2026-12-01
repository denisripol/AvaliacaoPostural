package br.com.alinealves.avaliacaopostural.data.recorte

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.io.File
import java.security.MessageDigest

class ModeloSegmentacaoTest {
    @Test
    fun `arquivo do modelo de segmentacao confere com a versao registrada`() {
        val arquivo = File("src/main/assets/${ModeloSegmentacao.ARQUIVO}")
        assertThat(arquivo.exists()).isTrue()
        val hash = MessageDigest.getInstance("SHA-256").digest(arquivo.readBytes()).joinToString("") { "%02x".format(it) }
        assertThat(hash).isEqualTo(ModeloSegmentacao.SHA256)
    }
}
