package com.shike.app.feature.vault

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.shike.app.core.database.vault.VaultCategory
import com.shike.app.core.database.vault.VaultField
import com.shike.app.core.database.vault.VaultItemEntity
import com.shike.app.core.designsystem.PaperCard
import com.shike.app.core.designsystem.QuietTagPill
import com.shike.app.core.designsystem.Shike

@Composable
internal fun VaultItemCard(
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
internal fun VaultItemEditorDialog(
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

@Composable
internal fun VaultExportBackupDialog(
    onDismiss: () -> Unit,
    onConfirmPassphrase: (String) -> Unit,
) {
    var passphrase by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Shike.colors.surfaceElevated,
        title = { Text("导出加密密匣 (.shikevault)", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "备份包将使用 AES-256-GCM 独立加密。请设定或输入你牢记的备份口令（建议与主密码一致），换机恢复时需凭此口令解密。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Shike.colors.textSecondary,
                )
                OutlinedTextField(
                    value = passphrase,
                    onValueChange = {
                        passphrase = it
                        errorMsg = null
                    },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    label = { Text("加密口令（至少 6 位）") },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = confirm,
                    onValueChange = {
                        confirm = it
                        errorMsg = null
                    },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    label = { Text("再次确认口令") },
                    modifier = Modifier.fillMaxWidth(),
                )
                errorMsg?.let { err ->
                    Text(err, style = MaterialTheme.typography.labelMedium, color = Shike.colors.danger)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    when {
                        passphrase.length < 6 -> errorMsg = "口令至少需要 6 位字符"
                        passphrase != confirm -> errorMsg = "两次输入的口令不一致"
                        else -> onConfirmPassphrase(passphrase)
                    }
                },
            ) { Text("选择保存位置", color = Shike.colors.accentVault) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消", color = Shike.colors.textSecondary) }
        },
    )
}

@Composable
internal fun VaultImportBackupDialog(
    onDismiss: () -> Unit,
    onConfirmPassphrase: (String) -> Unit,
) {
    var passphrase by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Shike.colors.surfaceElevated,
        title = { Text("解密并恢复密匣", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "请输入该 .shikevault 备份文件导出时使用的加密口令，解密后的条目将合并写入当前本地密匣。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Shike.colors.textSecondary,
                )
                OutlinedTextField(
                    value = passphrase,
                    onValueChange = { passphrase = it },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    label = { Text("备份加密口令") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = passphrase.isNotBlank(),
                onClick = { onConfirmPassphrase(passphrase) },
            ) { Text("开始恢复", color = Shike.colors.accentVault) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消", color = Shike.colors.textSecondary) }
        },
    )
}

internal fun maskSensitive(value: String): String {
    if (value.length <= 4) return "••••"
    return value.take(2) + " •••• " + value.takeLast(4)
}

internal fun copySensitiveToClipboard(context: Context, text: String) {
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
