package com.kartik.studentorganizer.core.security

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Hashes and verifies account passwords so no plaintext password is ever persisted.
 *
 * Storage format: `pbkdf2:<iterations>:<saltHex>:<hashHex>`.
 *
 * Hex is used instead of `java.util.Base64` on purpose: `Base64` is API 26+ and this
 * app supports API 24, while hex needs nothing beyond the JVM. Salt and hash are
 * still just bytes - only the encoding changed.
 *
 * Legacy plaintext values are still verifiable so an account created by an older
 * build can be upgraded in place on its next successful sign-in.
 */
object PasswordHasher {

    private const val HASH_MARKER = "pbkdf2"
    private const val ITERATIONS = 120_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16

    /** True when [stored] is a generated hash (as opposed to a legacy plaintext value). */
    fun isHashed(stored: String): Boolean = stored.startsWith("$HASH_MARKER:")

    /** Creates a randomized, salted PBKDF2-SHA256 hash for the given [password]. */
    fun hash(password: String): String {
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val digest = pbkdf2(password, salt, ITERATIONS)
        return "$HASH_MARKER:$ITERATIONS:${toHex(salt)}:${toHex(digest)}"
    }

    /**
     * Verifies [password] against [stored].
     *
     * Hashed values use a constant-time PBKDF2 comparison. Legacy plaintext values
     * are compared with the same primitive so the branch does not leak more than it
     * already did by existing at all.
     */
    fun verify(password: String, stored: String): Boolean {
        if (!isHashed(stored)) {
            return MessageDigest.isEqual(
                password.toByteArray(Charsets.UTF_8),
                stored.toByteArray(Charsets.UTF_8),
            )
        }

        val parts = stored.split(":")
        if (parts.size != 4) return false

        val iterations = parts[1].toIntOrNull() ?: return false
        if (iterations <= 0) return false

        val salt = fromHex(parts[2]) ?: return false
        val expected = fromHex(parts[3]) ?: return false

        return MessageDigest.isEqual(pbkdf2(password, salt, iterations), expected)
    }

    private fun pbkdf2(password: String, salt: ByteArray, iterations: Int): ByteArray =
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(PBEKeySpec(password.toCharArray(), salt, iterations, KEY_LENGTH_BITS))
            .encoded

    private fun toHex(bytes: ByteArray): String {
        val out = CharArray(bytes.size * 2)
        val digits = "0123456789abcdef"
        bytes.forEachIndexed { index, byte ->
            val value = byte.toInt() and 0xFF
            out[index * 2] = digits[value ushr 4]
            out[index * 2 + 1] = digits[value and 0x0F]
        }
        return String(out)
    }

    private fun fromHex(hex: String): ByteArray? {
        if (hex.isEmpty() || hex.length % 2 != 0) return null
        val out = ByteArray(hex.length / 2)
        for (index in out.indices) {
            val high = hex[index * 2].digitToIntOrNull(16) ?: return null
            val low = hex[index * 2 + 1].digitToIntOrNull(16) ?: return null
            out[index] = ((high shl 4) or low).toByte()
        }
        return out
    }
}
