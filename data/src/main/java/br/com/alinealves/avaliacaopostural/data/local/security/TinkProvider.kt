package br.com.alinealves.avaliacaopostural.data.local.security

import android.content.Context
import com.google.crypto.tink.KeyTemplates
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.StreamingAead
import com.google.crypto.tink.integration.android.AndroidKeysetManager
import com.google.crypto.tink.streamingaead.StreamingAeadConfig

/**
 * Cria o [StreamingAead] usado nas fotos.
 *
 * O keyset (as chaves de dados) fica em SharedPreferences, mas cifrado por uma chave mestra
 * que nunca sai do Android Keystore. Backup do app está desativado.
 */
object TinkProvider {
    private const val KEYSET_NOME = "fotos_keyset"
    private const val PREFS_ARQUIVO = "avaliacao_postural_tink"
    private const val MASTER_KEY_URI = "android-keystore://avaliacao_postural_fotos_master"
    private const val TEMPLATE = "AES256_GCM_HKDF_4KB"

    fun streamingAead(context: Context): StreamingAead {
        StreamingAeadConfig.register()
        val keyset = AndroidKeysetManager.Builder()
            .withSharedPref(context, KEYSET_NOME, PREFS_ARQUIVO)
            .withKeyTemplate(KeyTemplates.get(TEMPLATE))
            .withMasterKeyUri(MASTER_KEY_URI)
            .build()
            .keysetHandle
        return keyset.getPrimitive(RegistryConfiguration.get(), StreamingAead::class.java)
    }
}
