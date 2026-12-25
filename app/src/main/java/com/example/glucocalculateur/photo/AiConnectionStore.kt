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
class AiConnectionStore(context: Context, name: String = "connexion_ia") {
    private val prefs = context.getSharedPreferences(name, Context.MODE_PRIVATE)
    private val _active = MutableStateFlow(readActive())
    private val _consents = MutableStateFlow(prefs.getStringSet("consents", null).orEmpty().toSet())

    val active: StateFlow<AiConnection?> = _active.asStateFlow()

    /** Services auxquels l'utilisateur a accepté d'envoyer ses photos (voir [hasConsent]). */
    val consents: StateFlow<Set<String>> = _consents.asStateFlow()

    /** Connexion enregistrée pour [provider], ou `null` si elle est absente, illisible ou désactivée. */
    fun find(provider: AiProvider): AiConnection? {
        if (!provider.enabled) return null
        val model = prefs.getString("${provider.name}_model", null) ?: return null
        val key = decrypt(prefs.getString("${provider.name}_key", null)) ?: return null
        // L'adresse d'un service connu vient toujours de sa fiche : la clé ne peut pas partir ailleurs.
        val baseUrl = when {
            provider == AiProvider.CUSTOM -> prefs.getString("custom_url", null)
            provider.needsProductId -> provider.urlFor(productId(provider))
            else -> provider.baseUrl
        } ?: return null
        return AiConnection(provider, baseUrl, key, model)
    }

    fun productId(provider: AiProvider): String = prefs.getString("${provider.name}_product_id", null).orEmpty()

    fun saveProductId(provider: AiProvider, id: String) = prefs.edit { putString("${provider.name}_product_id", id.trim()) }

    fun save(connection: AiConnection) {
        val encryptedKey = encrypt(connection.apiKey)
        prefs.edit {
            putString("${connection.provider.name}_key", encryptedKey)
            putString("${connection.provider.name}_model", connection.model)
            if (connection.provider == AiProvider.CUSTOM) putString("custom_url", connection.baseUrl)
            putString("active", connection.provider.name)
        }
        _active.value = connection
    }

    /** Efface la clé, les réglages et l'accord donné pour [provider]. */
    fun forget(provider: AiProvider) {
        val remaining = _consents.value.filterNot { it.substringBefore('|') == provider.name }.toSet()
        prefs.edit {
            remove("${provider.name}_key")
            remove("${provider.name}_model")
            remove("${provider.name}_product_id")
            if (provider == AiProvider.CUSTOM) remove("custom_url")
            putStringSet("consents", remaining)
        }
        _consents.value = remaining
        if (_active.value?.provider == provider) _active.value = null
    }

    /** Efface tout ce qui concerne l'IA. */
    fun clear() {
        prefs.edit { clear() }
        _consents.value = emptySet()
        _active.value = null
    }

    fun hasConsent(connection: AiConnection): Boolean = consentKey(connection) in _consents.value

    fun giveConsent(connection: AiConnection) {
        val consents = _consents.value + consentKey(connection)
        prefs.edit { putStringSet("consents", consents) }
        _consents.value = consents
    }

    /** Étape en cours de l'assistant, pour reprendre au même endroit après avoir quitté l'application. */
    var progress: SetupProgress?
        get() = AiProvider.entries.firstOrNull { it.enabled && it.name == prefs.getString("setup_provider", null) }
            ?.let { SetupProgress(it, prefs.getInt("setup_step", 0)) }
        set(value) = prefs.edit {
            if (value == null) {
                remove("setup_provider")
                remove("setup_step")
            } else {
                putString("setup_provider", value.provider.name)
                putInt("setup_step", value.step)
            }
        }

    /** Pour une adresse personnelle, l'accord ne vaut que pour cette adresse. */
    private fun consentKey(connection: AiConnection): String =
        if (connection.provider == AiProvider.CUSTOM) "CUSTOM|${connection.baseUrl}" else connection.provider.name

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

data class SetupProgress(val provider: AiProvider, val step: Int)
