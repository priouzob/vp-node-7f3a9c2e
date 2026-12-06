package com.vitalpulse.app.domain.calculator

import java.security.MessageDigest
import java.security.SecureRandom

object PinHasher {
    private const val PREFIX = "sha256"
    private const val SALT_BYTES = 16

    fun isHashed(stored: String?): Boolean =
        stored != null && stored.startsWith("$PREFIX$")

    fun hashPin(rawPin: String): String {
        val clean = rawPin.trim()
        require(clean.length in 4..6 && clean.all(Char::isDigit)) { "PIN invalide" }
        val salt = ByteArray(SALT_BYTES)
        SecureRandom().nextBytes(salt)
        val saltHex = salt.joinToString("") { "%02x".format(it) }
        val digestHex = sha256Hex(saltHex, clean)
        return "$PREFIX$$saltHex$$digestHex"
    }

    fun verifyPin(enteredPin: String, storedValue: String?): Boolean {
        if (storedValue.isNullOrBlank()) return true
        val clean = enteredPin.trim()
        if (!isHashed(storedValue)) {
            return clean == storedValue.trim()
        }
        val parts = storedValue.split('$')
        if (parts.size != 3) return false
        val saltHex = parts[1]
        val expectedHex = parts[2]
        val actualHex = sha256Hex(saltHex, clean)
        return MessageDigest.isEqual(
            expectedHex.toByteArray(Charsets.UTF_8),
            actualHex.toByteArray(Charsets.UTF_8)
        )
    }

    private fun sha256Hex(saltHex: String, pin: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        val bytes = md.digest("$saltHex:$pin".toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
