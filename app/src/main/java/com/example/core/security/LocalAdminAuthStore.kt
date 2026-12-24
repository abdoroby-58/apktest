package com.example.core.security

import android.content.Context
import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Stores a salted PBKDF2-HMAC-SHA256 hash of the device owner's local Admin Panel PIN.
 * - Never ships a hardcoded password or backdoor.
 * - Stored strictly on-device in MODE_PRIVATE SharedPreferences.
 */
class LocalAdminAuthStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isPinConfigured(): Boolean {
        return !prefs.getString(KEY_HASH, null).isNullOrBlank() &&
            !prefs.getString(KEY_SALT, null).isNullOrBlank()
    }

    fun setPin(pin: String): Boolean {
        val trimmed = pin.trim()
        if (trimmed.length < 4 || trimmed.length > 8 || !trimmed.all { it.isDigit() }) {
            return false
        }
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val hash = deriveHash(trimmed, salt)
        prefs.edit()
            .putString(KEY_SALT, Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString(KEY_HASH, Base64.encodeToString(hash, Base64.NO_WRAP))
            .apply()
        return true
    }

    fun verifyPin(pin: String): Boolean {
        val saltB64 = prefs.getString(KEY_SALT, null) ?: return false
        val hashB64 = prefs.getString(KEY_HASH, null) ?: return false
        val salt = try {
            Base64.decode(saltB64, Base64.NO_WRAP)
        } catch (_: Exception) {
            return false
        }
        val expected = try {
            Base64.decode(hashB64, Base64.NO_WRAP)
        } catch (_: Exception) {
            return false
        }
        val candidate = deriveHash(pin.trim(), salt)
        return MessageDigest.isEqual(expected, candidate)
    }

    private fun deriveHash(pin: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, ITERATIONS, KEY_LENGTH_BITS)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    companion object {
        private const val PREFS_NAME = "mindtap_local_admin_auth"
        private const val KEY_SALT = "admin_pin_salt"
        private const val KEY_HASH = "admin_pin_hash"
        private const val ITERATIONS = 10_000
        private const val KEY_LENGTH_BITS = 256
    }
}
