package com.shike.app.core.security

import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Pure JVM AES-256-GCM + PBKDF2-HMAC-SHA256 offline backup crypto for `.shikevault` files.
 * Format: [4B magic "SHKV"][16B salt][12B iv][ciphertext + 16B GCM tag]
 */
object VaultBackupCrypto {
    private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
    private const val PBKDF2_ITERATIONS = 120_000
    private val BACKUP_MAGIC = byteArrayOf(
        'S'.code.toByte(),
        'H'.code.toByte(),
        'K'.code.toByte(),
        'V'.code.toByte(),
    )
    private val secureRandom = SecureRandom()

    fun deriveKey(passphrase: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, PBKDF2_ITERATIONS, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return factory.generateSecret(spec).encoded
    }

    fun encrypt(plainBytes: ByteArray, passphrase: String): ByteArray {
        val salt = ByteArray(16).also { secureRandom.nextBytes(it) }
        val iv = ByteArray(12).also { secureRandom.nextBytes(it) }
        val keyBytes = deriveKey(passphrase, salt)
        return try {
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(128, iv))
            val ciphertext = cipher.doFinal(plainBytes)
            BACKUP_MAGIC + salt + iv + ciphertext
        } finally {
            keyBytes.fill(0)
        }
    }

    fun decrypt(payload: ByteArray, passphrase: String): ByteArray? {
        if (payload.size <= 32) return null
        if (!payload.copyOfRange(0, 4).contentEquals(BACKUP_MAGIC)) return null
        val salt = payload.copyOfRange(4, 20)
        val iv = payload.copyOfRange(20, 32)
        val ciphertext = payload.copyOfRange(32, payload.size)
        val keyBytes = deriveKey(passphrase, salt)
        return try {
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(128, iv))
            cipher.doFinal(ciphertext)
        } catch (_: Exception) {
            null
        } finally {
            keyBytes.fill(0)
        }
    }
}
