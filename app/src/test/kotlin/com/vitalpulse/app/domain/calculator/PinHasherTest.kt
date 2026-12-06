package com.vitalpulse.app.domain.calculator

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PinHasherTest {

    @Test
    fun `hashPin produces unique salted sha256 strings and verifies accurately`() {
        val hash1 = PinHasher.hashPin("4829")
        val hash2 = PinHasher.hashPin("4829")

        assertTrue(PinHasher.isHashed(hash1))
        assertNotEquals(hash1, hash2)
        assertTrue(PinHasher.verifyPin("4829", hash1))
        assertTrue(PinHasher.verifyPin("4829", hash2))
        assertFalse(PinHasher.verifyPin("1234", hash1))
    }

    @Test
    fun `verifyPin keeps compatibility with legacy plaintext codes`() {
        assertFalse(PinHasher.isHashed("2468"))
        assertTrue(PinHasher.verifyPin("2468", "2468"))
        assertFalse(PinHasher.verifyPin("9999", "2468"))
    }
}
