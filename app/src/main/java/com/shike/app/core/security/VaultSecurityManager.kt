package com.shike.app.core.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

class VaultSecurityManager(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val secureRandom = SecureRandom()

    fun isVaultInitialized(): Boolean = prefs.contains(KEY_VERIFY_HASH) && prefs.contains(KEY_SALT)

    fun isBiometricQuickUnlockEnabled(): Boolean =
        prefs.getBoolean(KEY_BIOMETRIC_ENABLED, false) && prefs.contains(KEY_WRAPPED_DEK)

    /**
     * Initializes the vault with a user master passphrase and derives a 32-byte database key.
     */
    fun setupMasterPassphrase(passphrase: String, enableBiometric: Boolean): ByteArray {
        val salt = ByteArray(16).also { secureRandom.nextBytes(it) }
        val dek = deriveKey(passphrase, salt)
        val verifyHash = sha256(dek)

        prefs.edit()
            .putString(KEY_SALT, Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString(KEY_VERIFY_HASH, Base64.encodeToString(verifyHash, Base64.NO_WRAP))
            .apply()

        if (enableBiometric) {
            storeWrappedKeyForBiometric(dek)
        } else {
            clearBiometricWrappedKey()
        }
        return dek
    }

    /**
     * Verifies the master passphrase and returns the 32-byte database key, or null if incorrect.
     */
    fun verifyMasterPassphrase(passphrase: String): ByteArray? {
        val saltB64 = prefs.getString(KEY_SALT, null) ?: return null
        val expectedHashB64 = prefs.getString(KEY_VERIFY_HASH, null) ?: return null
        val salt = Base64.decode(saltB64, Base64.NO_WRAP)
        val expectedHash = Base64.decode(expectedHashB64, Base64.NO_WRAP)

        val candidateDek = deriveKey(passphrase, salt)
        val candidateHash = sha256(candidateDek)
        return if (MessageDigest.isEqual(candidateHash, expectedHash)) {
            candidateDek
        } else {
            candidateDek.fill(0)
            null
        }
    }

    fun unwrapKeyForBiometric(): ByteArray? {
        val wrappedB64 = prefs.getString(KEY_WRAPPED_DEK, null) ?: return null
        val ivB64 = prefs.getString(KEY_WRAPPED_IV, null) ?: return null
        return runCatching {
            val secretKey = getOrCreateKeystoreKey()
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(128, Base64.decode(ivB64, Base64.NO_WRAP)))
            cipher.doFinal(Base64.decode(wrappedB64, Base64.NO_WRAP))
        }.getOrNull()
    }

    fun storeWrappedKeyForBiometric(dek: ByteArray) {
        runCatching {
            val secretKey = getOrCreateKeystoreKey()
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, secretKey)
            val encrypted = cipher.doFinal(dek)
            prefs.edit()
                .putString(KEY_WRAPPED_DEK, Base64.encodeToString(encrypted, Base64.NO_WRAP))
                .putString(KEY_WRAPPED_IV, Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
                .putBoolean(KEY_BIOMETRIC_ENABLED, true)
                .apply()
        }
    }

    fun clearBiometricWrappedKey() {
        prefs.edit()
            .remove(KEY_WRAPPED_DEK)
            .remove(KEY_WRAPPED_IV)
            .putBoolean(KEY_BIOMETRIC_ENABLED, false)
            .apply()
    }

    /**
     * Encrypts arbitrary bytes using a password-derived AES-256-GCM key for offline `.shikevault` export.
     * Format: [4B magic "SHKV"][16B salt][12B iv][ciphertext+tag]
     */
    fun encryptForOfflineBackup(plainBytes: ByteArray, passphrase: String): ByteArray {
        val salt = ByteArray(16).also { secureRandom.nextBytes(it) }
        val iv = ByteArray(12).also { secureRandom.nextBytes(it) }
        val keyBytes = deriveKey(passphrase, salt)
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(128, iv))
        val ciphertext = cipher.doFinal(plainBytes)
        keyBytes.fill(0)
        return BACKUP_MAGIC + salt + iv + ciphertext
    }

    fun decryptOfflineBackup(payload: ByteArray, passphrase: String): ByteArray? {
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

    private fun deriveKey(passphrase: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, PBKDF2_ITERATIONS, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return factory.generateSecret(spec).encoded
    }

    private fun sha256(bytes: ByteArray): ByteArray =
        MessageDigest.getInstance("SHA-256").digest(bytes)

    private fun getOrCreateKeystoreKey(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = ks.getKey(KEYSTORE_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEYSTORE_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    companion object {
        private const val PREFS_NAME = "shike_vault_meta"
        private const val KEY_SALT = "vault_salt"
        private const val KEY_VERIFY_HASH = "vault_verify_hash"
        private const val KEY_WRAPPED_DEK = "vault_wrapped_dek"
        private const val KEY_WRAPPED_IV = "vault_wrapped_iv"
        private const val KEY_BIOMETRIC_ENABLED = "vault_biometric_enabled"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEYSTORE_ALIAS = "shike_vault_keystore_wrap_key"
        private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
        private const val PBKDF2_ITERATIONS = 120_000
        private val BACKUP_MAGIC = byteArrayOf('S'.code.toByte(), 'H'.code.toByte(), 'K'.code.toByte(), 'V'.code.toByte())
    }
}
