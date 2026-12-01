package br.com.alinealves.avaliacaopostural.data.local.security

import com.google.common.truth.Truth.assertThat
import com.google.crypto.tink.streamingaead.PredefinedStreamingAeadParameters
import com.google.crypto.tink.KeysetHandle
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.StreamingAead
import com.google.crypto.tink.streamingaead.StreamingAeadConfig
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import kotlin.random.Random

class CriptografiaArquivosTest {

    @get:Rule
    val pasta = TemporaryFolder()

    private lateinit var cripto: CriptografiaArquivos

    @Before
    fun setUp() {
        StreamingAeadConfig.register()
        val handle = KeysetHandle.newBuilder()
            .addEntry(
                KeysetHandle.generateEntryFromParameters(PredefinedStreamingAeadParameters.AES256_GCM_HKDF_4KB)
                    .withRandomId()
                    .makePrimary(),
            )
            .build()
        cripto = CriptografiaArquivos(handle.getPrimitive(RegistryConfiguration.get(), StreamingAead::class.java))
    }

    private val dados = Random(42).nextBytes(50_000) // maior que um bloco de 4 KB

    @Test
    fun `ida e volta`() {
        val arq = File(pasta.root, "fotos/1/slot1.enc")
        cripto.gravar(arq, dados, "fotos/1/slot1.enc")
        assertThat(cripto.ler(arq, "fotos/1/slot1.enc")).isEqualTo(dados)
    }

    @Test
    fun `arquivo gravado nao contem os bytes originais`() {
        val arq = File(pasta.root, "a.enc")
        val texto = "JFIF-cabecalho-de-jpeg".repeat(100).toByteArray()
        cripto.gravar(arq, texto, "a")
        val gravado = arq.readBytes()
        assertThat(String(gravado, Charsets.ISO_8859_1)).doesNotContain("JFIF-cabecalho")
        assertThat(pasta.root.listFiles()!!.map { it.name }).containsExactly("a.enc") // sem .tmp
    }

    @Test
    fun `contexto diferente falha - nao da para trocar arquivos de lugar`() {
        val arq = File(pasta.root, "x.enc")
        cripto.gravar(arq, dados, "fotos/1/slot1.enc")
        assertThrows(IOException::class.java) { cripto.ler(arq, "fotos/1/slot2.enc") }
    }

    @Test
    fun `arquivo adulterado falha`() {
        val arq = File(pasta.root, "x.enc")
        cripto.gravar(arq, dados, "c")
        val bytes = arq.readBytes()
        bytes[bytes.size / 2] = (bytes[bytes.size / 2].toInt() xor 0x01).toByte()
        arq.writeBytes(bytes)
        assertThrows(IOException::class.java) { cripto.ler(arq, "c") }
    }

    @Test
    fun `regravar substitui o conteudo`() {
        val arq = File(pasta.root, "x.enc")
        cripto.gravar(arq, byteArrayOf(1, 2, 3), "c")
        cripto.gravar(arq, byteArrayOf(9), "c")
        assertThat(cripto.ler(arq, "c")).isEqualTo(byteArrayOf(9))
    }
}
