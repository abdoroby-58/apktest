package com.example.core.security

import java.net.URI

/**
 * Strict URL validator for external links (developer notices, APK download links, API base URL).
 * Blocks non-HTTPS schemes, embedded credentials, malformed URIs, and private/loopback targets.
 */
object UrlValidator {
    private val blockedHosts = setOf("localhost", "127.0.0.1", "0.0.0.0", "::1", "[::1]")

    fun isSafeHttpsUrl(raw: String?): Boolean {
        if (raw.isNullOrBlank()) return false
        val trimmed = raw.trim()
        if (trimmed.length > 2048) return false
        return try {
            val uri = URI(trimmed)
            if (!"https".equals(uri.scheme, ignoreCase = true)) return false
            if (!uri.userInfo.isNullOrEmpty()) return false
            val host = uri.host?.lowercase() ?: return false
            if (host.isBlank() || host in blockedHosts) return false
            if (isPrivateIpv4(host)) return false
            host.contains('.')
        } catch (_: Exception) {
            false
        }
    }

    fun normalizeApiBaseUrl(raw: String?): String? {
        if (!isSafeHttpsUrl(raw)) return null
        val trimmed = raw!!.trim()
        return if (trimmed.endsWith('/')) trimmed else "$trimmed/"
    }

    private fun isPrivateIpv4(host: String): Boolean {
        val parts = host.split('.')
        if (parts.size != 4) return false
        val nums = parts.map { it.toIntOrNull() ?: return false }
        val (a, b) = nums[0] to nums[1]
        return a == 10 ||
            a == 127 ||
            a == 0 ||
            (a == 169 && b == 254) ||
            (a == 172 && b in 16..31) ||
            (a == 192 && b == 168)
    }
}
