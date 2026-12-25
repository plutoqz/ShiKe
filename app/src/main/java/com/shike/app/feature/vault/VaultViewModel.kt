package com.shike.app.feature.vault

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shike.app.ShikeContainer
import com.shike.app.core.database.vault.VaultField
import com.shike.app.core.database.vault.VaultItemEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

class VaultViewModel(
    private val container: ShikeContainer,
) : ViewModel() {

    private val vaultRepo = container.vaultRepository

    val isUnlocked: StateFlow<Boolean> = vaultRepo.isUnlocked

    private val _selectedCategory = MutableStateFlow<String?>(null)
    val selectedCategory: StateFlow<String?> = _selectedCategory.asStateFlow()

    val allItems: StateFlow<List<VaultItemEntity>> = vaultRepo.itemsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val filteredItems: StateFlow<List<VaultItemEntity>> = combine(
        allItems,
        _selectedCategory,
    ) { items, category ->
        if (category == null) items else items.filter { it.category == category }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun isInitialized(): Boolean = vaultRepo.isInitialized()

    fun isBiometricEnabled(): Boolean = vaultRepo.isBiometricEnabled()

    fun selectCategory(category: String?) {
        _selectedCategory.value = category
    }

    fun markSystemFilePickerLaunching() {
        vaultRepo.markSystemFilePickerLaunching()
    }

    fun lock() {
        vaultRepo.lock()
    }

    fun disableBiometricQuickUnlock() {
        vaultRepo.disableBiometricQuickUnlock()
    }

    suspend fun setupAndUnlock(passphrase: String, enableBiometric: Boolean): Boolean =
        vaultRepo.setupAndUnlock(passphrase, enableBiometric)

    suspend fun unlockWithPassphrase(passphrase: String, enableBiometricOnSuccess: Boolean): Boolean =
        vaultRepo.unlockWithPassphrase(passphrase, enableBiometricOnSuccess)

    suspend fun unlockWithBiometric(): Boolean =
        vaultRepo.unlockWithBiometric()

    fun parseFields(fieldsJson: String): List<VaultField> =
        vaultRepo.parseFields(fieldsJson)

    suspend fun upsertItem(
        id: String? = null,
        category: String,
        title: String,
        fields: List<VaultField>,
        note: String,
    ) {
        vaultRepo.upsertItem(
            id = id,
            category = category,
            title = title,
            fields = fields,
            note = note,
        )
    }

    suspend fun deleteItem(id: String) {
        vaultRepo.deleteItem(id)
    }

    suspend fun exportEncryptedBackup(uri: Uri, passphrase: String): Result<Int> =
        vaultRepo.exportEncryptedVaultBackup(uri, passphrase)

    suspend fun importEncryptedBackup(uri: Uri, passphrase: String): Result<Int> =
        vaultRepo.importEncryptedVaultBackup(uri, passphrase)
}
