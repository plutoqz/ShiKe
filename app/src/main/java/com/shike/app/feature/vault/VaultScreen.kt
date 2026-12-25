package com.shike.app.feature.vault

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import android.view.WindowManager
import android.widget.Toast
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.shike.app.core.database.vault.VaultCategory
import com.shike.app.core.database.vault.VaultField
import com.shike.app.core.database.vault.VaultItemEntity
import com.shike.app.core.designsystem.PaperCard
import com.shike.app.core.designsystem.QuietTagPill
import com.shike.app.core.designsystem.Shike
import com.shike.app.core.repository.VaultRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun VaultScreen(
    vaultRepository: VaultRepository,
    onSecretSaved: () -> Unit = {},
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val isUnlocked by vaultRepository.isUnlocked.collectAsState()

    // Block screenshots & hide task switcher preview while inside Vault
    DisposableEffect(activity) {
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            vaultRepository.lock()
        }
    }

    if (!isUnlocked) {
        VaultLockGate(
            vaultRepository = vaultRepository,
            activity = activity,
            onClose = onClose,
            modifier = modifier,
        )
    } else {
        VaultUnlockedContent(
            vaultRepository = vaultRepository,
            onSecretSaved = onSecretSaved,
            onLockAndClose = {
                vaultRepository.lock()
                onClose()
            },
            modifier = modifier,
        )
    }
}

@Composable
private fun VaultLockGate(
    vaultRepository: VaultRepository,
    activity: FragmentActivity?,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val initialized = remember { vaultRepository.isInitialized() }

    // Prioritize Class 3 BIOMETRIC_STRONG (hardware Fingerprint on most Android phones)
    // and only fall back to BIOMETRIC_WEAK (2D face) if strong biometrics are unavailable.
    val biometricMode = remember(context) {
        val bm = BiometricManager.from(context)
        when {
            bm.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) ==
                BiometricManager.BIOMETRIC_SUCCESS -> BiometricManager.Authenticators.BIOMETRIC_STRONG
            bm.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) ==
                BiometricManager.BIOMETRIC_SUCCESS -> BiometricManager.Authenticators.BIOMETRIC_WEAK
            else -> 0
        }
    }
    val canBiometric = biometricMode != 0
    val biometricEnabled = remember { vaultRepository.isBiometricEnabled() }
    val defaultToBiometric = initialized && biometricEnabled && canBiometric

    var showPasswordForm by remember { mutableStateOf(!defaultToBiometric) }
    var passphrase by remember { mutableStateOf("") }
    var confirmPassphrase by remember { mutableStateOf("") }
    var enableBiometricToggle by remember { mutableStateOf(canBiometric) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    fun triggerBiometricPrompt() {
        if (activity == null || !canBiometric) return
        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    scope.launch {
                        val ok = vaultRepository.unlockWithBiometric()
                        if (!ok) {
                            errorMsg = "指纹密钥已失效，请用主密码解锁并重新开启指纹"
                            showPasswordForm = true
                        }
                    }
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    if (errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON) {
                        showPasswordForm = true
                    }
                }
            },
        )
        val isStrong = biometricMode == BiometricManager.Authenticators.BIOMETRIC_STRONG
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("指纹解锁拾刻 · 密匣")
            .setSubtitle(if (isStrong) "请轻触指纹传感器验证身份" else "请验证本机生物识别")
            .setAllowedAuthenticators(biometricMode)
            .setNegativeButtonText("改用主密码")
            .build()
        prompt.authenticate(info)
    }

    // Automatically prompt fingerprint right upon entering Vault when enabled
    LaunchedEffect(defaultToBiometric) {
        if (defaultToBiometric) {
            delay(150L)
            triggerBiometricPrompt()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Shike.colors.canvas)
            .padding(24.dp),
    ) {
        IconButton(onClick = onClose) {
            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回", tint = Shike.colors.textSecondary)
        }
        Spacer(Modifier.height(36.dp))
        Icon(
            imageVector = Icons.Outlined.Lock,
            contentDescription = null,
            tint = Shike.colors.accentVault,
            modifier = Modifier
                .size(40.dp)
                .align(Alignment.CenterHorizontally),
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = if (initialized) "拾刻 · 密匣" else "初始化本地密匣",
            style = MaterialTheme.typography.headlineMedium,
            color = Shike.colors.textPrimary,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (initialized) {
                "独立 SQLCipher AES-256 加密 · 永不联网"
            } else {
                "设定一个只属于你的主密码，用于加密证件与私密备忘。\n之后每次进入将默认优先使用指纹一键解锁。"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = Shike.colors.textSecondary,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
        Spacer(Modifier.height(32.dp))

        if (defaultToBiometric && !showPasswordForm) {
            // Fingerprint-first clean entry
            Surface(
                modifier = Modifier
                    .size(92.dp)
                    .align(Alignment.CenterHorizontally)
                    .clip(CircleShape)
                    .clickable { triggerBiometricPrompt() },
                shape = CircleShape,
                color = Shike.colors.accentVaultSoft,
                border = BorderStroke(1.dp, Shike.colors.accentVault.copy(alpha = 0.35f)),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Fingerprint,
                    contentDescription = "指纹解锁",
                    tint = Shike.colors.accentVault,
                    modifier = Modifier.padding(22.dp),
                )
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = "轻触指纹验证进入密匣",
                style = MaterialTheme.typography.titleMedium,
                color = Shike.colors.textPrimary,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
            Spacer(Modifier.height(24.dp))
            TextButton(
                onClick = { showPasswordForm = true },
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) {
                Text("改用主密码解锁", color = Shike.colors.textSecondary)
            }
        } else {
            OutlinedTextField(
                value = passphrase,
                onValueChange = {
                    passphrase = it
                    errorMsg = null
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                label = { Text(if (initialized) "主密码" else "设定主密码（至少 6 位）") },
            )

            if (!initialized) {
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = confirmPassphrase,
                    onValueChange = {
                        confirmPassphrase = it
                        errorMsg = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    label = { Text("再次确认主密码") },
                )
            }

            if (canBiometric && (!initialized || !biometricEnabled)) {
                Spacer(Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { enableBiometricToggle = !enableBiometricToggle },
                ) {
                    Checkbox(
                        checked = enableBiometricToggle,
                        onCheckedChange = { enableBiometricToggle = it },
                    )
                    Text(
                        "下次进入默认指纹优先解锁（Keystore 硬件保护）",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Shike.colors.textSecondary,
                    )
                }
            }

            errorMsg?.let { err ->
                Spacer(Modifier.height(8.dp))
                Text(err, style = MaterialTheme.typography.labelMedium, color = Shike.colors.danger)
            }

            Spacer(Modifier.height(20.dp))

            Button(
                onClick = {
                    scope.launch {
                        if (!initialized) {
                            when {
                                passphrase.length < 6 -> errorMsg = "主密码至少需要 6 位字符"
                                passphrase != confirmPassphrase -> errorMsg = "两次输入的主密码不一致"
                                else -> {
                                    val ok = vaultRepository.setupAndUnlock(passphrase, enableBiometricToggle)
                                    if (!ok) errorMsg = "创建密匣失败，请重试"
                                }
                            }
                        } else {
                            val ok = vaultRepository.unlockWithPassphrase(
                                passphrase = passphrase,
                                enableBiometricOnSuccess = canBiometric && enableBiometricToggle,
                            )
                            if (!ok) errorMsg = "主密码不正确"
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Shike.colors.accentVault,
                    contentColor = Shike.colors.canvas,
                ),
            ) {
                Text(if (initialized) "解锁密匣" else "创建并进入密匣")
            }

            if (defaultToBiometric) {
                Spacer(Modifier.height(12.dp))
                TextButton(
                    onClick = {
                        showPasswordForm = false
                        triggerBiometricPrompt()
                    },
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    Icon(Icons.Outlined.Fingerprint, null, tint = Shike.colors.accentVault, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("返回指纹解锁", color = Shike.colors.accentVault)
                }
            }
        }
    }
}

@Composable
private fun VaultUnlockedContent(
    vaultRepository: VaultRepository,
    onSecretSaved: () -> Unit,
    onLockAndClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val items by vaultRepository.observeItems().collectAsState(initial = emptyList())
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var biometricActive by remember { mutableStateOf(vaultRepository.isBiometricEnabled()) }

    val filtered = remember(items, selectedCategory) {
        if (selectedCategory == null) items else items.filter { it.category == selectedCategory }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Shike.colors.canvas),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 12.dp, top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onLockAndClose) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "锁定并返回", tint = Shike.colors.textSecondary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("密匣 · 仅存本地", style = MaterialTheme.typography.titleLarge, color = Shike.colors.textPrimary)
                Text(
                    text = if (biometricActive) "指纹默认优先 · 切后台自动上锁" else "切后台自动上锁 · 禁止截屏",
                    style = MaterialTheme.typography.labelSmall,
                    color = Shike.colors.accentVault,
                )
            }
            if (biometricActive) {
                IconButton(onClick = {
                    vaultRepository.disableBiometricQuickUnlock()
                    biometricActive = false
                    Toast.makeText(context, "已关闭指纹快捷解锁（下次用主密码可重新开启）", Toast.LENGTH_SHORT).show()
                }) {
                    Icon(
                        Icons.Outlined.Fingerprint,
                        contentDescription = "已开启指纹解锁",
                        tint = Shike.colors.accentVault,
                    )
                }
            }
            TextButton(onClick = { showEditor = true }) {
                Icon(Icons.Outlined.Add, null, tint = Shike.colors.accentVault, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("新增", color = Shike.colors.accentVault)
            }
        }
        HorizontalDivider(thickness = 0.75.dp, color = Shike.colors.hairline)

        val categories = listOf(
            null to "全部",
            VaultCategory.ID_DOC to "证件",
            VaultCategory.ACCOUNT to "账号",
            VaultCategory.FINANCE to "金融",
            VaultCategory.NOTE to "私密记",
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(categories) { (code, label) ->
                QuietTagPill(
                    text = label,
                    selected = selectedCategory == code,
                    accentColor = Shike.colors.accentVault,
                    softColor = Shike.colors.accentVaultSoft,
                    onClick = { selectedCategory = code },
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (filtered.isEmpty()) {
                item {
                    PaperCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { showEditor = true },
                    ) {
                        Text(
                            "密匣目前为空。你可以安全存放身份证号、护照、银行卡、重要恢复密钥或极其私密的文字。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Shike.colors.textSecondary,
                        )
                    }
                }
            } else {
                items(filtered, key = { it.id }) { item ->
                    VaultItemCard(
                        item = item,
                        fields = remember(item.fieldsJson) { vaultRepository.parseFields(item.fieldsJson) },
                        onCopy = { value -> copySensitiveToClipboard(context, value) },
                        onDelete = { scope.launch { vaultRepository.deleteItem(item.id) } },
                    )
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    if (showEditor) {
        VaultItemEditorDialog(
            onDismiss = { showEditor = false },
            onSave = { category, title, fields, note ->
                scope.launch {
                    vaultRepository.upsertItem(
                        category = category,
                        title = title,
                        fields = fields,
                        note = note,
                    )
                    showEditor = false
                    onSecretSaved()
                }
            },
        )
    }
}

@Composable
private fun VaultItemCard(
    item: VaultItemEntity,
    fields: List<VaultField>,
    onCopy: (String) -> Unit,
    onDelete: () -> Unit,
) {
    var revealed by remember(item.id) { mutableStateOf(false) }

    PaperCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = Shike.colors.accentVault.copy(alpha = 0.25f),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            QuietTagPill(
                text = VaultCategory.displayName(item.category),
                accentColor = Shike.colors.accentVault,
                softColor = Shike.colors.accentVaultSoft,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium,
                color = Shike.colors.textPrimary,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { revealed = !revealed }, modifier = Modifier.size(30.dp)) {
                Icon(
                    imageVector = if (revealed) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                    contentDescription = if (revealed) "隐藏" else "查看明文",
                    tint = Shike.colors.textSecondary,
                    modifier = Modifier.size(18.dp),
                )
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = "删除",
                    tint = Shike.colors.textTertiary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        fields.forEach { field ->
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(field.label, style = MaterialTheme.typography.labelSmall, color = Shike.colors.textTertiary)
                    val displayValue = if (revealed || !field.isSensitive) {
                        field.value
                    } else {
                        maskSensitive(field.value)
                    }
                    Text(displayValue, style = MaterialTheme.typography.bodyMedium, color = Shike.colors.textPrimary)
                }
                IconButton(onClick = { onCopy(field.value) }, modifier = Modifier.size(30.dp)) {
                    Icon(
                        Icons.Outlined.ContentCopy,
                        contentDescription = "复制",
                        tint = Shike.colors.accentVault,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }

        if (item.note.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = if (revealed) item.note else "••••••••（点击右上角眼睛查看私密备注）",
                style = MaterialTheme.typography.bodyMedium,
                color = Shike.colors.textSecondary,
            )
        }
    }
}

@Composable
private fun VaultItemEditorDialog(
    onDismiss: () -> Unit,
    onSave: (category: String, title: String, fields: List<VaultField>, note: String) -> Unit,
) {
    var category by remember { mutableStateOf(VaultCategory.ID_DOC) }
    var title by remember { mutableStateOf("") }
    val fieldLabel = "号码 / 账号"
    var fieldValue by remember { mutableStateOf("") }
    val secondLabel = "密码 / 有效期"
    var secondValue by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    val cats = listOf(
        VaultCategory.ID_DOC to "证件",
        VaultCategory.ACCOUNT to "账号",
        VaultCategory.FINANCE to "金融",
        VaultCategory.NOTE to "私密记",
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Shike.colors.surfaceElevated,
        title = { Text("存入本地密匣", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    cats.forEach { (code, name) ->
                        QuietTagPill(
                            text = name,
                            selected = category == code,
                            accentColor = Shike.colors.accentVault,
                            softColor = Shike.colors.accentVaultSoft,
                            onClick = { category = code },
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    singleLine = true,
                    label = { Text("标题（如：居民身份证 / 护照）") },
                )
                if (category != VaultCategory.NOTE) {
                    OutlinedTextField(
                        value = fieldValue,
                        onValueChange = { fieldValue = it },
                        singleLine = true,
                        label = { Text(fieldLabel) },
                    )
                    OutlinedTextField(
                        value = secondValue,
                        onValueChange = { secondValue = it },
                        singleLine = true,
                        label = { Text("$secondLabel（可选）") },
                    )
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    maxLines = 4,
                    label = { Text("私密备注 / 正文") },
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = title.isNotBlank(),
                onClick = {
                    val fields = buildList {
                        if (fieldValue.isNotBlank()) add(VaultField(fieldLabel, fieldValue.trim(), true))
                        if (secondValue.isNotBlank()) add(VaultField(secondLabel, secondValue.trim(), true))
                    }
                    onSave(category, title, fields, note)
                },
            ) { Text("加密保存", color = Shike.colors.accentVault) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消", color = Shike.colors.textSecondary) }
        },
    )
}

private fun maskSensitive(value: String): String {
    if (value.length <= 4) return "••••"
    return value.take(2) + " •••• " + value.takeLast(4)
}

private fun copySensitiveToClipboard(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    val clip = ClipData.newPlainText("shike_secret", text).apply {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            description.extras = PersistableBundle().apply {
                putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
            }
        }
    }
    cm.setPrimaryClip(clip)
    Toast.makeText(context, "已复制（已标记敏感内容）", Toast.LENGTH_SHORT).show()
}
