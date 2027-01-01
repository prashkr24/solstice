package app.solstice.jellyfin.core.database

import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Salted SHA-256 PIN hashing and constant-time verification for local user profile protection.
 */
object PinHasher {
    private const val SALT_BYTES = 16
    private const val ALGORITHM = "SHA-256"

    fun hash(pin: String): String {
        val salt = ByteArray(SALT_BYTES)
        SecureRandom().nextBytes(salt)
        val digest = computeDigest(salt, pin)
        return "${salt.toHex()}:${digest.toHex()}"
    }

    fun verify(pin: String, storedHash: String?): Boolean {
        if (storedHash.isNullOrBlank()) return false
        val parts = storedHash.split(':')
        if (parts.size != 2) return false
        val salt = parts[0].fromHexOrNull() ?: return false
        val expected = parts[1].fromHexOrNull() ?: return false
        val actual = computeDigest(salt, pin)
        return MessageDigest.isEqual(expected, actual)
    }

    private fun computeDigest(salt: ByteArray, pin: String): ByteArray {
        val md = MessageDigest.getInstance(ALGORITHM)
        md.update(salt)
        md.update(pin.toByteArray(Charsets.UTF_8))
        return md.digest()
    }

    private fun ByteArray.toHex(): String =
        joinToString(separator = "") { byte -> "%02x".format(byte) }

    private fun String.fromHexOrNull(): ByteArray? {
        if (length % 2 != 0) return null
        return try {
            ByteArray(length / 2) { index ->
                substring(index * 2, index * 2 + 2).toInt(16).toByte()
            }
        } catch (_: NumberFormatException) {
            null
        }
    }
}
