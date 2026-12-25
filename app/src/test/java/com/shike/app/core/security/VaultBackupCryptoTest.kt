package com.shike.app.core.security

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultBackupCryptoTest {

    @Test
    fun encryptAndDecryptRoundTripSucceeds() {
        val plaintext = """{"schemaVersion":1,"items":[{"id":"1","title":"居民身份证","note":"私密备忘"}]}"""
            .toByteArray(Charsets.UTF_8)
        val encrypted = VaultBackupCrypto.encrypt(plaintext, "ShikeStrongPass123!")

        assertTrue(encrypted.size > plaintext.size + 32)
        assertEquals("SHKV", String(encrypted.copyOfRange(0, 4), Charsets.US_ASCII))

        val decrypted = VaultBackupCrypto.decrypt(encrypted, "ShikeStrongPass123!")
        assertNotNull(decrypted)
        assertArrayEquals(plaintext, decrypted)
    }

    @Test
    fun producesUniqueCiphertextPerRunDueToRandomSaltAndIv() {
        val plaintext = "same-secret".toByteArray(Charsets.UTF_8)
        val first = VaultBackupCrypto.encrypt(plaintext, "passphrase-01")
        val second = VaultBackupCrypto.encrypt(plaintext, "passphrase-01")

        assertFalse(first.contentEquals(second))
        assertArrayEquals(plaintext, VaultBackupCrypto.decrypt(first, "passphrase-01"))
        assertArrayEquals(plaintext, VaultBackupCrypto.decrypt(second, "passphrase-01"))
    }

    @Test
    fun rejectsWrongPassphraseOrTamperedPayload() {
        val encrypted = VaultBackupCrypto.encrypt("secret-data".toByteArray(Charsets.UTF_8), "correct-pass")

        assertNull(VaultBackupCrypto.decrypt(encrypted, "wrong-pass"))

        // Tamper ciphertext byte
        val tampered = encrypted.copyOf()
        tampered[tampered.lastIndex] = (tampered.last().toInt() xor 0xFF).toByte()
        assertNull(VaultBackupCrypto.decrypt(tampered, "correct-pass"))

        // Corrupt magic header
        val badHeader = encrypted.copyOf()
        badHeader[0] = 'X'.code.toByte()
        assertNull(VaultBackupCrypto.decrypt(badHeader, "correct-pass"))

        // Truncated payload
        assertNull(VaultBackupCrypto.decrypt(ByteArray(16), "correct-pass"))
    }
}
