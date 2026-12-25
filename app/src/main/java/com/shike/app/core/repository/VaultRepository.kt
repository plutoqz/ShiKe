package com.shike.app.core.repository

import android.content.Context
import android.net.Uri
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.shike.app.core.database.vault.VaultDatabase
import com.shike.app.core.database.vault.VaultField
import com.shike.app.core.database.vault.VaultItemEntity
import com.shike.app.core.security.VaultSecurityManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.withContext
import java.util.UUID

class VaultRepository(
    private val context: Context,
    val security: VaultSecurityManager,
) {
    private val gson = Gson()
    private val fieldListType = object : TypeToken<List<VaultField>>() {}.type
    private val metaPrefs = context.getSharedPreferences("shike_vault_stats", Context.MODE_PRIVATE)

    @Volatile
    private var openDb: VaultDatabase? = null

    private val _isUnlocked = MutableStateFlow(false)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    fun isInitialized(): Boolean = security.isVaultInitialized()

    fun isBiometricEnabled(): Boolean = security.isBiometricQuickUnlockEnabled()

    fun hasStoredAnySecret(): Boolean = metaPrefs.getBoolean("has_any_secret", false)

    suspend fun setupAndUnlock(passphrase: String, enableBiometric: Boolean): Boolean = withContext(Dispatchers.IO) {
        val dek = security.setupMasterPassphrase(passphrase, enableBiometric)
        openWithDek(dek)
    }

    suspend fun unlockWithPassphrase(passphrase: String, enableBiometricOnSuccess: Boolean = false): Boolean =
        withContext(Dispatchers.IO) {
            val dek = security.verifyMasterPassphrase(passphrase) ?: return@withContext false
            if (enableBiometricOnSuccess) {
                security.storeWrappedKeyForBiometric(dek)
            }
            openWithDek(dek)
        }

    suspend fun unlockWithBiometric(): Boolean = withContext(Dispatchers.IO) {
        val dek = security.unwrapKeyForBiometric() ?: return@withContext false
        openWithDek(dek)
    }

    fun disableBiometricQuickUnlock() {
        security.clearBiometricWrappedKey()
    }

    private fun openWithDek(dek: ByteArray): Boolean {
        return try {
            closeInternal()
            val db = VaultDatabase.open(context, dek)
            db.openHelper.writableDatabase
            openDb = db
            _isUnlocked.value = true
            true
        } catch (_: Exception) {
            closeInternal()
            false
        } finally {
            dek.fill(0)
        }
    }

    fun lock() {
        closeInternal()
    }

    private fun closeInternal() {
        runCatching { openDb?.close() }
        openDb = null
        _isUnlocked.value = false
    }

    fun observeItems(): Flow<List<VaultItemEntity>> = openDb?.vaultDao()?.observeAll() ?: emptyFlow()

    suspend fun upsertItem(
        id: String? = null,
        category: String,
        title: String,
        fields: List<VaultField>,
        note: String,
        isPinned: Boolean = false,
    ) = withContext(Dispatchers.IO) {
        val dao = openDb?.vaultDao() ?: return@withContext
        val now = System.currentTimeMillis()
        dao.upsert(
            VaultItemEntity(
                id = id ?: UUID.randomUUID().toString(),
                category = category,
                title = title.trim(),
                fieldsJson = gson.toJson(fields.filter { it.label.isNotBlank() || it.value.isNotBlank() }),
                note = note.trim(),
                isPinned = isPinned,
                createdAt = now,
                updatedAt = now,
            ),
        )
        metaPrefs.edit().putBoolean("has_any_secret", true).apply()
    }

    suspend fun deleteItem(id: String) = withContext(Dispatchers.IO) {
        openDb?.vaultDao()?.deleteById(id)
    }

    fun parseFields(fieldsJson: String): List<VaultField> = runCatching {
        gson.fromJson<List<VaultField>>(fieldsJson, fieldListType) ?: emptyList()
    }.getOrDefault(emptyList())

    suspend fun exportEncryptedVaultBackup(destinationUri: Uri, passphrase: String): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                val dao = openDb?.vaultDao() ?: error("请先解锁密匣")
                val items = dao.getAllSnapshot()
                val jsonBytes = gson.toJson(items).toByteArray(Charsets.UTF_8)
                val encrypted = security.encryptForOfflineBackup(jsonBytes, passphrase)
                val out = context.contentResolver.openOutputStream(destinationUri)
                    ?: error("无法写入密匣备份文件")
                out.use { it.write(encrypted) }
                items.size
            }
        }
}
