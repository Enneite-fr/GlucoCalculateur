package com.example.glucocalculateur.photo

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Connexions enregistrées, une par service, pour passer de l'une à l'autre sans ressaisir la clé.
 * Les clés sont chiffrées par le coffre Android et ce fichier est exclu des sauvegardes (voir `res/xml`).
 */
class AiConnectionStore(context: Context) {
    private val prefs = context.getSharedPreferences("connexion_ia", Context.MODE_PRIVATE)
    private val _active = MutableStateFlow(readActive())

    val active: StateFlow<AiConnection?> = _active.asStateFlow()

    /** Connexion enregistrée pour [provider], ou `null` si elle est absente ou illisible. */
    fun find(provider: AiProvider): AiConnection? {
        val model = prefs.getString("${provider.name}_model", null) ?: return null
        val key = decrypt(prefs.getString("${provider.name}_key", null)) ?: return null
        val baseUrl = urlKey(provider)?.let { prefs.getString(it, null) ?: return null } ?: provider.baseUrl
        return AiConnection(provider, baseUrl, key, model)
    }

    fun has(provider: AiProvider): Boolean = prefs.contains("${provider.name}_key")

    fun save(connection: AiConnection) {
        val encryptedKey = encrypt(connection.apiKey)
        prefs.edit {
            putString("${connection.provider.name}_key", encryptedKey)
            putString("${connection.provider.name}_model", connection.model)
            urlKey(connection.provider)?.let { putString(it, connection.baseUrl) }
            putString("active", connection.provider.name)
        }
        _active.value = connection
    }

    fun forget(provider: AiProvider) {
        prefs.edit {
            remove("${provider.name}_key")
            remove("${provider.name}_model")
            urlKey(provider)?.let(::remove)
        }
        if (_active.value?.provider == provider) _active.value = null
    }

    /** Réglage qui contient l'adresse, quand elle dépend de l'utilisateur. */
    private fun urlKey(provider: AiProvider): String? = when {
        provider == AiProvider.CUSTOM -> "custom_url"
        provider.needsProductId -> "${provider.name}_url"
        else -> null
    }

    private fun readActive(): AiConnection? =
        prefs.getString("active", null)?.let { name -> AiProvider.entries.firstOrNull { it.name == name } }?.let(::find)

    private fun encrypt(text: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, secretKey()) }
        val encoder = Base64.getEncoder()
        return encoder.encodeToString(cipher.iv) + ":" + encoder.encodeToString(cipher.doFinal(text.toByteArray()))
    }

    private fun decrypt(stored: String?): String? {
        val (iv, data) = stored?.split(':')?.takeIf { it.size == 2 }?.map { Base64.getDecoder().decode(it) } ?: return null
        return try {
            Cipher.getInstance(TRANSFORMATION)
                .apply { init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, iv)) }
                .doFinal(data)
                .toString(Charsets.UTF_8)
        } catch (e: GeneralSecurityException) {
            // Clé du coffre perdue : l'utilisateur devra ressaisir sa clé API.
            null
        }
    }

    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE).apply {
            init(
                KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .build()
            )
        }.generateKey()
    }

    private companion object {
        const val KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "connexion_ia"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
