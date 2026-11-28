package com.rakibul.hisabflow.util

import java.security.MessageDigest
import java.security.SecureRandom

object SecurityUtils {
    private const val SALT_BYTES = 16

    fun generateSalt(): String {
        val bytes = ByteArray(SALT_BYTES)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    /** SHA-256 hash of salt + PIN, hex-encoded. The PIN itself is never stored. */
    fun hashPin(pin: String, salt: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest((salt + pin).toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun verifyPin(pin: String, salt: String, hash: String): Boolean {
        if (pin.isEmpty() || salt.isEmpty() || hash.isEmpty()) return false
        return hashPin(pin, salt) == hash
    }
}
