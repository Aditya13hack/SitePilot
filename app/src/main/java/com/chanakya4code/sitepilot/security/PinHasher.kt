package com.chanakya4code.sitepilot.security

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

data class HashedPin(
    val saltBase64: String,
    val hashBase64: String
)

/**
 * Local offline PIN hashing using PBKDF2WithHmacSHA256 + random 16-byte salt
 * and constant-time equality verification.
 */
object PinHasher {
    private const val ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val ITERATIONS = 100_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16
    private val PIN_REGEX = Regex("^\\d{4,6}$")
    private val secureRandom = SecureRandom()

    fun isValidPinFormat(pin: String): Boolean = PIN_REGEX.matches(pin)

    fun hashPin(pin: CharArray): HashedPin {
        val raw = String(pin)
        require(isValidPinFormat(raw)) { "PIN must be 4 to 6 digits." }
        val salt = ByteArray(SALT_BYTES).also { secureRandom.nextBytes(it) }
        val derived = derive(pin, salt)
        return HashedPin(
            saltBase64 = Base64.getEncoder().encodeToString(salt),
            hashBase64 = Base64.getEncoder().encodeToString(derived)
        )
    }

    fun verifyPin(pin: CharArray, saltBase64: String?, expectedHashBase64: String?): Boolean {
        if (saltBase64.isNullOrBlank() || expectedHashBase64.isNullOrBlank()) return false
        val salt = runCatching { Base64.getDecoder().decode(saltBase64) }.getOrNull() ?: return false
        val expected = runCatching { Base64.getDecoder().decode(expectedHashBase64) }.getOrNull() ?: return false
        if (salt.size != SALT_BYTES || expected.isEmpty()) return false
        val actual = derive(pin, salt)
        return MessageDigest.isEqual(actual, expected)
    }

    private fun derive(pin: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin, salt, ITERATIONS, KEY_LENGTH_BITS)
        return try {
            SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }
}
