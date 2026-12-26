package com.example.data.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.example.data.model.ProviderId
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * On-device encrypted vault backed by the Android Keystore (AES-256-GCM).
 * User-supplied provider API keys stay strictly on this device and are never
 * written to Firestore, logs, or source code.
 */
class SecureKeyVault(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    fun saveApiKey(provider: ProviderId, apiKey: String) {
        val trimmed = apiKey.trim()
        if (trimmed.isEmpty()) {
            removeApiKey(provider)
            return
        }
        val encrypted = encrypt(trimmed)
        prefs.edit().putString(keySlot(provider), encrypted).apply()
    }

    fun getApiKey(provider: ProviderId): String {
        val stored = prefs.getString(keySlot(provider), null) ?: return ""
        return runCatching { decrypt(stored) }.getOrDefault("")
    }

    fun hasApiKey(provider: ProviderId): Boolean = getApiKey(provider).isNotBlank()

    fun removeApiKey(provider: ProviderId) {
        prefs.edit().remove(keySlot(provider)).apply()
    }

    fun maskedKey(provider: ProviderId): String {
        val raw = getApiKey(provider)
        if (raw.isBlank()) return ""
        return if (raw.length <= 8) {
            "••••••••"
        } else {
            "${raw.take(4)}••••••${raw.takeLast(4)}"
        }
    }

    fun saveOllamaBaseUrl(url: String) {
        val cleaned = url.trim().trimEnd('/')
        if (cleaned.isEmpty()) {
            prefs.edit().remove(KEY_OLLAMA_URL).apply()
        } else {
            prefs.edit().putString(KEY_OLLAMA_URL, cleaned).apply()
        }
    }

    fun getOllamaBaseUrl(): String {
        return prefs.getString(KEY_OLLAMA_URL, DEFAULT_OLLAMA_URL).orEmpty()
    }

    fun configuredProviders(): Set<ProviderId> = buildSet {
        if (hasApiKey(ProviderId.KILO)) add(ProviderId.KILO)
        if (hasApiKey(ProviderId.OPENROUTER)) add(ProviderId.OPENROUTER)
        if (hasApiKey(ProviderId.HUGGING_FACE)) add(ProviderId.HUGGING_FACE)
        if (getOllamaBaseUrl().isNotBlank()) add(ProviderId.OLLAMA)
    }

    private fun keySlot(provider: ProviderId): String = "enc_key_${provider.name}"

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing
        val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGen.init(spec)
        return keyGen.generateKey()
    }

    private fun encrypt(plaintext: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))
        val combined = ByteArray(1 + iv.size + ciphertext.size)
        combined[0] = iv.size.toByte()
        System.arraycopy(iv, 0, combined, 1, iv.size)
        System.arraycopy(ciphertext, 0, combined, 1 + iv.size, ciphertext.size)
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun decrypt(encoded: String): String {
        val combined = Base64.decode(encoded, Base64.NO_WRAP)
        val ivLen = combined[0].toInt() and 0xFF
        val iv = combined.copyOfRange(1, 1 + ivLen)
        val ciphertext = combined.copyOfRange(1 + ivLen, combined.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
        val plainBytes = cipher.doFinal(ciphertext)
        return String(plainBytes, StandardCharsets.UTF_8)
    }

    companion object {
        private const val PREFS_NAME = "openforge_key_vault"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "openforge_vault_aes_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val KEY_OLLAMA_URL = "ollama_base_url"
        const val DEFAULT_OLLAMA_URL = "http://10.0.2.2:11434"
    }
}
