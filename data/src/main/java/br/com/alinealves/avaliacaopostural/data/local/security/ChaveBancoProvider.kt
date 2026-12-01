package br.com.alinealves.avaliacaopostural.data.local.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Fornece a senha do banco SQLCipher.
 *
 * A senha é aleatória (32 bytes), gerada na primeira execução, e fica gravada CIFRADA
 * (AES-256-GCM) com uma chave que nunca sai do Android Keystore. O arquivo fica em
 * `noBackupFilesDir` e o backup do app está desativado, então o banco não pode ser
 * aberto fora deste aparelho.
 */
class ChaveBancoProvider(private val context: Context) {

    @Synchronized
    fun obterSenha(): ByteArray {
        val arquivo = File(context.noBackupFilesDir, ARQUIVO_SENHA)
        if (arquivo.exists()) return decifrar(arquivo.readBytes())

        val senha = ByteArray(TAMANHO_SENHA).also { SecureRandom().nextBytes(it) }
        val tmp = File(arquivo.parentFile, "$ARQUIVO_SENHA.tmp")
        tmp.writeBytes(cifrar(senha))
        check(tmp.renameTo(arquivo)) { "Não foi possível gravar a chave do banco" }
        return senha
    }

    private fun cifrar(dados: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMACAO)
        cipher.init(Cipher.ENCRYPT_MODE, chaveMestra())
        val iv = cipher.iv
        return byteArrayOf(iv.size.toByte()) + iv + cipher.doFinal(dados)
    }

    private fun decifrar(conteudo: ByteArray): ByteArray {
        val tamanhoIv = conteudo[0].toInt()
        val iv = conteudo.copyOfRange(1, 1 + tamanhoIv)
        val cifrado = conteudo.copyOfRange(1 + tamanhoIv, conteudo.size)
        val cipher = Cipher.getInstance(TRANSFORMACAO)
        cipher.init(Cipher.DECRYPT_MODE, chaveMestra(), GCMParameterSpec(TAG_BITS, iv))
        return cipher.doFinal(cifrado)
    }

    private fun chaveMestra(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getKey(ALIAS, null) as? SecretKey)?.let { return it }

        val gerador = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        gerador.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return gerador.generateKey()
    }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val ALIAS = "avaliacao_postural_db_master"
        const val ARQUIVO_SENHA = "db_senha.bin"
        const val TRANSFORMACAO = "AES/GCM/NoPadding"
        const val TAG_BITS = 128
        const val TAMANHO_SENHA = 32
    }
}
