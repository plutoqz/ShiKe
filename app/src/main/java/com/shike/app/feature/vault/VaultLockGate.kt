package com.shike.app.feature.vault

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.shike.app.core.designsystem.Shike
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun VaultLockGate(
    viewModel: VaultViewModel,
    activity: FragmentActivity?,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val initialized = remember { viewModel.isInitialized() }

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
    val biometricEnabled = remember { viewModel.isBiometricEnabled() }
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
                        val ok = viewModel.unlockWithBiometric()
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
                                    val ok = viewModel.setupAndUnlock(passphrase, enableBiometricToggle)
                                    if (!ok) errorMsg = "创建密匣失败，请重试"
                                }
                            }
                        } else {
                            val ok = viewModel.unlockWithPassphrase(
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
