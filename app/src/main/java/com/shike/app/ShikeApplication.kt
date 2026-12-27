package com.shike.app

import android.app.Application
import com.shike.app.core.backup.BackupManager
import com.shike.app.core.database.journal.JournalDatabase
import com.shike.app.core.location.DeviceLocationProvider
import com.shike.app.core.media.MediaStoreCompressor
import com.shike.app.core.repository.JournalRepository
import com.shike.app.core.repository.VaultRepository
import com.shike.app.core.security.VaultSecurityManager
import com.shike.app.core.update.AppUpdateManager

class ShikeContainer(application: Application) {
    val journalDatabase: JournalDatabase = JournalDatabase.build(application)
    val mediaCompressor: MediaStoreCompressor = MediaStoreCompressor(application)
    val locationProvider: DeviceLocationProvider = DeviceLocationProvider(application)
    val vaultSecurity: VaultSecurityManager = VaultSecurityManager(application)
    val vaultRepository: VaultRepository = VaultRepository(
        context = application,
        security = vaultSecurity,
    )
    val journalRepository: JournalRepository = JournalRepository(
        dao = journalDatabase.journalDao(),
        compressor = mediaCompressor,
        hasVaultSecretProvider = { vaultRepository.hasStoredAnySecret() },
    )
    val backupManager: BackupManager = BackupManager(
        context = application,
        journalDao = journalDatabase.journalDao(),
    )
    val appUpdateManager: AppUpdateManager = AppUpdateManager(application)
}

class ShikeApplication : Application() {
    lateinit var container: ShikeContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = ShikeContainer(this)
    }
}
