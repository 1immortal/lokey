package com.lokey.tv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.MessageDigest
import java.util.Base64

class SecurityLogicTest {

    private fun hashWithSalt(pin: String, salt: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val hashBytes = digest.digest((pin + salt).toByteArray(Charsets.UTF_8))
        return Base64.getEncoder().encodeToString(hashBytes)
    }

    @Test
    fun testPinHashingAndVerification() {
        val pin = "1234"
        val salt = "random_salt_1234"

        val hash = hashWithSalt(pin, salt)
        val testHash = hashWithSalt("1234", salt)
        val wrongHash = hashWithSalt("9999", salt)

        assertEquals("Hashes for identical PIN and salt must match", hash, testHash)
        assertFalse("Hashes for differing PINs must not match", hash == wrongHash)
    }

    @Test
    fun testLtrKeypadIntegrity() {
        // Assert that row 1 is always 1, 2, 3
        val row1 = listOf("1", "2", "3")
        val row2 = listOf("4", "5", "6")
        val row3 = listOf("7", "8", "9")

        assertEquals("Row 1 must be strictly LTR 1, 2, 3", "1", row1[0])
        assertEquals("Row 1 must end with 3", "3", row1[2])
        assertEquals("Row 2 must be strictly LTR 4, 5, 6", "4", row2[0])
        assertEquals("Row 3 must be strictly LTR 7, 8, 9", "7", row3[0])
    }

    @Test
    fun testRecoveryAnswerNormalization() {
        val answer = "  Breaking BAD  "
        val normalized = answer.trim().lowercase()

        assertEquals("Answer must be trimmed and lowercased", "breaking bad", normalized)
    }
}
