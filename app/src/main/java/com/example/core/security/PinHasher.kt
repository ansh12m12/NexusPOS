package com.example.core.security

import android.util.Base64
import com.example.core.diagnostics.AppErrorLogger
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Salted PBKDF2-HMAC-SHA256 PIN hasher for local employee counter authentication.
 * Uses constant-time byte comparison to prevent timing side-channels.
 */
object PinHasher {
    private const val ITERATIONS = 12_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16
    private const val ALGORITHM = "PBKDF2WithHmacSHA256"

    private val random = SecureRandom()

    fun generateSaltBase64(): String {
        val salt = ByteArray(SALT_BYTES)
        random.nextBytes(salt)
        return Base64.encodeToString(salt, Base64.NO_WRAP)
    }

    fun hashPin(pin: String, saltBase64: String): String {
        require(pin.length in 4..6 && pin.all { it.isDigit() }) {
            "PIN must be 4 to 6 digits"
        }
        val salt = Base64.decode(saltBase64, Base64.NO_WRAP)
        require(salt.isNotEmpty()) { "Salt cannot be empty" }
        val spec = PBEKeySpec(pin.toCharArray(), salt, ITERATIONS, KEY_LENGTH_BITS)
        val hash = try {
            val factory = SecretKeyFactory.getInstance(ALGORITHM)
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
        return Base64.encodeToString(hash, Base64.NO_WRAP)
    }

    fun verifyPin(pin: String, saltBase64: String, expectedHashBase64: String): Boolean {
        if (pin.length !in 4..6 || !pin.all { it.isDigit() }) return false
        return try {
            val computed = Base64.decode(hashPin(pin, saltBase64), Base64.NO_WRAP)
            val expected = Base64.decode(expectedHashBase64, Base64.NO_WRAP)
            MessageDigest.isEqual(computed, expected)
        } catch (e: Exception) {
            AppErrorLogger.logWarning("SECURITY", "Failed to verify PIN hash format", "PinHasher", e)
            false
        }
    }
}
