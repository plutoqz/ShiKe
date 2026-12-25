package com.shike.app.core.repository

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import com.google.gson.Gson
import com.google.gson.JsonParser
import com.google.gson.reflect.TypeToken
import com.shike.app.core.database.vault.VaultDatabase
import com.shike.app.core.database.vault.VaultField
import com.shike.app.core.database.vault.VaultItemEntity
import com.shike.app.core.security.VaultSecurityManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.withContext
import java.util.UUID

data class VaultBackupPayload(
    val schemaVersion: Int = 1,
    val exportedAt: Long,
    val items: List<VaultItemEntity>,
)

@OptIn(ExperimentalCoroutinesApi::class)
class VaultRepository(
    private val context: Context,
    val security: VaultSecurityManager,
) {
    private val gson = Gson()
    private val fieldListType = object : TypeToken<List<VaultField>>() {}.type
    private val itemListType = object : TypeToken<List<VaultItemEntity>>() {}.type
    private val metaPrefs = context.getSharedPreferences("shike_vault_stats", Context.MODE_PRIVATE)

    @Volatile
    private var openDb: VaultDatabase? = null

    @Volatile
    private var systemPickerLaunchElapsedMs: Long = 0L

    private val _isUnlocked = MutableStateFlow(false)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    /**
     * Reactive stream of vault items that automatically empties whenever the vault locks
     * and re-subscribes immediately upon unlock.
     */
    val itemsFlow: Flow<List<VaultItemEntity>> = _isUnlocked.flatMapLatest { unlocked ->
        if (unlocked) openDb?.vaultDao()?.observeAll() ?: flowOf(emptyList())
        else flowOf(emptyList())
    }

    fun isInitialized(): Boolean = security.isVaultInitialized()

    fun isBiometricEnabled(): Boolean = security.isBiometricQuickUnlockEnabled()

    fun hasStoredAnySecret(): Boolean = metaPrefs.getBoolean("has_any_secret", false)

    /**
     * Grants a single short grace transition for `onStop()` when the system SAF document picker
     * is launched from inside an unlocked Vault (e.g., exporting/restoring `.shikevault`).
     */
    fun markSystemFilePickerLaunching() {
        systemPickerLaunchElapsedMs = SystemClock.elapsedRealtime()
    }

    fun consumeSystemPickerGrace(): Boolean {
        val launchedAt = systemPickerLaunchElapsedMs
        systemPickerLaunchElapsedMs = 0L
        if (launchedAt <= 0L) return false
        return (SystemClock.elapsedRealtime() - launchedAt) in 0L..10_000L
    }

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
        systemPickerLaunchElapsedMs = 0L
        closeInternal()
    }

    private fun closeInternal() {
        runCatching { openDb?.close() }
        openDb = null
        _isUnlocked.value = false
    }

    fun observeItems(): Flow<List<VaultItemEntity>> = itemsFlow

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
                require(passphrase.length >= 6) { "加密口令至少需要 6 位字符" }
                val dao = openDb?.vaultDao() ?: error("请先解锁密匣")
                val items = dao.getAllSnapshot()
                val payload = VaultBackupPayload(
                    exportedAt = System.currentTimeMillis(),
                    items = items,
                )
                val jsonBytes = gson.toJson(payload).toByteArray(Charsets.UTF_8)
                val encrypted = security.encryptForOfflineBackup(jsonBytes, passphrase)
                val out = context.contentResolver.openOutputStream(destinationUri)
                    ?: error("无法写入密匣备份文件")
                out.use { it.write(encrypted) }
                items.size
            }
        }

    suspend fun importEncryptedVaultBackup(sourceUri: Uri, passphrase: String): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(passphrase.isNotBlank()) { "请输入备份文件口令" }
                val dao = openDb?.vaultDao() ?: error("请先解锁密匣")
                val inStream = context.contentResolver.openInputStream(sourceUri)
                    ?: error("无法读取所选密匣备份文件")
                val cipherBytes = inStream.use { it.readBytes() }
                val plainBytes = security.decryptOfflineBackup(cipherBytes, passphrase)
                    ?: error("口令不正确或备份文件格式无效")
                val jsonText = plainBytes.toString(Charsets.UTF_8)
                val items = parseBackupItems(jsonText)
                items.forEach { dao.upsert(it) }
                if (items.isNotEmpty()) {
                    metaPrefs.edit().putBoolean("has_any_secret", true).apply()
                }
                items.size
            }
        }

    internal fun parseBackupItems(jsonText: String): List<VaultItemEntity> {
        val root = JsonParser.parseString(jsonText)
        return when {
            root.isJsonArray -> gson.fromJson<List<VaultItemEntity>>(root, itemListType) ?: emptyList()
            root.isJsonObject -> gson.fromJson(root, VaultBackupPayload::class.java)?.items ?: emptyList()
            else -> emptyList()
        }
    }
}
