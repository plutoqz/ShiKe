package com.shike.app.core.database.vault

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

object VaultCategory {
    const val ID_DOC = "ID_DOC"
    const val ACCOUNT = "ACCOUNT"
    const val FINANCE = "FINANCE"
    const val NOTE = "NOTE"

    fun displayName(category: String): String = when (category) {
        ID_DOC -> "证件"
        ACCOUNT -> "账号"
        FINANCE -> "金融"
        NOTE -> "私密记"
        else -> "其他"
    }
}

data class VaultField(
    val label: String,
    val value: String,
    val isSensitive: Boolean = true,
)

@Entity(tableName = "vault_items")
data class VaultItemEntity(
    @PrimaryKey val id: String,
    val category: String = VaultCategory.ID_DOC,
    val title: String,
    @ColumnInfo(name = "fields_json") val fieldsJson: String = "[]",
    val note: String = "",
    @ColumnInfo(name = "is_pinned") val isPinned: Boolean = false,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Dao
interface VaultDao {
    @Query("SELECT * FROM vault_items ORDER BY is_pinned DESC, updated_at DESC")
    fun observeAll(): Flow<List<VaultItemEntity>>

    @Query("SELECT * FROM vault_items ORDER BY is_pinned DESC, updated_at DESC")
    suspend fun getAllSnapshot(): List<VaultItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: VaultItemEntity)

    @Query("DELETE FROM vault_items WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Database(
    entities = [VaultItemEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class VaultDatabase : RoomDatabase() {
    abstract fun vaultDao(): VaultDao

    companion object {
        const val DB_NAME = "vault.db"

        @Volatile
        private var sqlCipherLoaded = false

        fun ensureNativeLibraryLoaded() {
            if (!sqlCipherLoaded) {
                synchronized(this) {
                    if (!sqlCipherLoaded) {
                        System.loadLibrary("sqlcipher")
                        sqlCipherLoaded = true
                    }
                }
            }
        }

        fun open(context: Context, passphraseBytes: ByteArray): VaultDatabase {
            ensureNativeLibraryLoaded()
            val factory = SupportOpenHelperFactory(passphraseBytes)
            return Room.databaseBuilder(
                context.applicationContext,
                VaultDatabase::class.java,
                DB_NAME,
            ).openHelperFactory(factory).build()
        }
    }
}
