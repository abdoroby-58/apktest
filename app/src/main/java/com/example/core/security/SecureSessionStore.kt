package com.example.core.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Stores opaque server-issued session tokens encrypted with Android Keystore AES-256-GCM.
 * Never stores plaintext passwords or hardware identifiers.
 */
class SecureSessionStore(context: Context) {
    private val sessionPrefs = context.getSharedPreferences(SESSION_PREFS_NAME, Context.MODE_PRIVATE)
    private val devicePrefs = context.getSharedPreferences(DEVICE_PREFS_NAME, Context.MODE_PRIVATE)

    fun saveSessionToken(token: String) {
        val encrypted = encryptOrThrow(token)
        sessionPrefs.edit().putString(KEY_SESSION_TOKEN, encrypted).apply()
    }

    fun getSessionToken(): String? {
        val encoded = sessionPrefs.getString(KEY_SESSION_TOKEN, null) ?: return null
        return try {
            decrypt(encoded)
        } catch (_: Exception) {
            clearSessionToken()
            null
        }
    }

    fun clearSessionToken() {
        sessionPrefs.edit().remove(KEY_SESSION_TOKEN).apply()
    }

    /**
     * Generates a random per-install UUID rather than reading sensitive hardware IDs
     * (no IMEI, serial number, MAC address, or ANDROID_ID fingerprinting).
     */
    fun getOrCreateAppInstallId(): String {
        val existing = devicePrefs.getString(KEY_INSTALL_ID, null)
        if (!existing.isNullOrBlank()) return existing
        val created = UUID.randomUUID().toString()
        devicePrefs.edit().putString(KEY_INSTALL_ID, created).apply()
        return created
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun encryptOrThrow(plaintext: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(1 + iv.size + ciphertext.size)
        combined[0] = iv.size.toByte()
        System.arraycopy(iv, 0, combined, 1, iv.size)
        System.arraycopy(ciphertext, 0, combined, 1 + iv.size, ciphertext.size)
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun decrypt(encoded: String): String {
        val combined = Base64.decode(encoded, Base64.NO_WRAP)
        val ivLength = combined[0].toInt() and 0xFF
        val iv = combined.copyOfRange(1, 1 + ivLength)
        val ciphertext = combined.copyOfRange(1 + ivLength, combined.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
        return String(cipher.doFinal(ciphertext), Charsets.UTF_8)
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "mindtap_session_aes_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val SESSION_PREFS_NAME = "mindtap_secure_session"
        private const val DEVICE_PREFS_NAME = "mindtap_device_identity"
        private const val KEY_SESSION_TOKEN = "encrypted_session_token"
        private const val KEY_INSTALL_ID = "random_install_uuid"
    }
}
