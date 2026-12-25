package com.shike.app.feature.vault

import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun VaultScreen(
    viewModel: VaultViewModel,
    onSecretSaved: () -> Unit = {},
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val scope = rememberCoroutineScope()
    val isUnlocked by viewModel.isUnlocked.collectAsState()

    var pendingExportPassphrase by remember { mutableStateOf<String?>(null) }
    var pendingImportUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var showExportPassphraseDialog by remember { mutableStateOf(false) }

    val exportVaultLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { uri ->
        val passphrase = pendingExportPassphrase
        pendingExportPassphrase = null
        if (uri != null && !passphrase.isNullOrBlank()) {
            scope.launch {
                viewModel.exportEncryptedBackup(uri, passphrase)
                    .onSuccess { count ->
                        Toast.makeText(context, "已加密导出 $count 条密匣记录 (.shikevault)", Toast.LENGTH_LONG).show()
                    }
                    .onFailure { err ->
                        Toast.makeText(context, "导出失败：${err.message}", Toast.LENGTH_LONG).show()
                    }
            }
        }
    }

    val importVaultLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            pendingImportUri = uri
        }
    }

    // Block screenshots & hide task switcher preview while inside Vault
    DisposableEffect(activity) {
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            viewModel.lock()
        }
    }

    if (!isUnlocked) {
        VaultLockGate(
            viewModel = viewModel,
            activity = activity,
            onClose = onClose,
            modifier = modifier,
        )
    } else {
        VaultUnlockedContent(
            viewModel = viewModel,
            onSecretSaved = onSecretSaved,
            onRequestExportVault = { showExportPassphraseDialog = true },
            onRequestImportVault = {
                viewModel.markSystemFilePickerLaunching()
                importVaultLauncher.launch(arrayOf("application/octet-stream", "*/*"))
            },
            onLockAndClose = {
                viewModel.lock()
                onClose()
            },
            modifier = modifier,
        )
    }

    if (showExportPassphraseDialog && isUnlocked) {
        VaultExportBackupDialog(
            onDismiss = { showExportPassphraseDialog = false },
            onConfirmPassphrase = { passphrase ->
                showExportPassphraseDialog = false
                pendingExportPassphrase = passphrase
                viewModel.markSystemFilePickerLaunching()
                exportVaultLauncher.launch("Shike_Vault_${LocalDate.now()}.shikevault")
            },
        )
    }

    val importUri = pendingImportUri
    if (importUri != null && isUnlocked) {
        VaultImportBackupDialog(
            onDismiss = { pendingImportUri = null },
            onConfirmPassphrase = { passphrase ->
                scope.launch {
                    viewModel.importEncryptedBackup(importUri, passphrase)
                        .onSuccess { count ->
                            pendingImportUri = null
                            onSecretSaved()
                            Toast.makeText(context, "已解密并恢复 $count 条密匣记录", Toast.LENGTH_LONG).show()
                        }
                        .onFailure { err ->
                            Toast.makeText(context, "恢复失败：${err.message}", Toast.LENGTH_LONG).show()
                        }
                }
            },
        )
    }
}
