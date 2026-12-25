package com.shike.app.feature.vault

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.shike.app.core.database.vault.VaultCategory
import com.shike.app.core.designsystem.PaperCard
import com.shike.app.core.designsystem.QuietTagPill
import com.shike.app.core.designsystem.Shike
import kotlinx.coroutines.launch

@Composable
internal fun VaultUnlockedContent(
    viewModel: VaultViewModel,
    onSecretSaved: () -> Unit,
    onRequestExportVault: () -> Unit,
    onRequestImportVault: () -> Unit,
    onLockAndClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val filtered by viewModel.filteredItems.collectAsState()
    val allItems by viewModel.allItems.collectAsState()
    val selectedCategory by viewModel.selectedCategory.collectAsState()

    var showEditor by remember { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }
    var biometricActive by remember { mutableStateOf(viewModel.isBiometricEnabled()) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Shike.colors.canvas),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 8.dp, top = 12.dp, bottom = 8.dp),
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
            TextButton(onClick = { showEditor = true }) {
                Icon(Icons.Outlined.Add, null, tint = Shike.colors.accentVault, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("新增", color = Shike.colors.accentVault)
            }
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(Icons.Outlined.MoreVert, contentDescription = "密匣备份与安全", tint = Shike.colors.accentVault)
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    containerColor = Shike.colors.surfaceElevated,
                ) {
                    DropdownMenuItem(
                        text = { Text("导出加密密匣 (.shikevault)") },
                        leadingIcon = { Icon(Icons.Outlined.Upload, null, modifier = Modifier.size(18.dp)) },
                        onClick = {
                            menuExpanded = false
                            if (allItems.isEmpty()) {
                                Toast.makeText(context, "密匣内暂无可导出的条目", Toast.LENGTH_SHORT).show()
                            } else {
                                onRequestExportVault()
                            }
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("从 .shikevault 恢复") },
                        leadingIcon = { Icon(Icons.Outlined.Download, null, modifier = Modifier.size(18.dp)) },
                        onClick = {
                            menuExpanded = false
                            onRequestImportVault()
                        },
                    )
                    if (biometricActive) {
                        DropdownMenuItem(
                            text = { Text("关闭指纹快捷解锁") },
                            leadingIcon = { Icon(Icons.Outlined.Fingerprint, null, modifier = Modifier.size(18.dp)) },
                            onClick = {
                                menuExpanded = false
                                viewModel.disableBiometricQuickUnlock()
                                biometricActive = false
                                Toast.makeText(context, "已关闭指纹快捷解锁（下次用主密码可重新开启）", Toast.LENGTH_SHORT).show()
                            },
                        )
                    }
                }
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
                    onClick = { viewModel.selectCategory(code) },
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
                            "密匣目前为空。你可以安全存放身份证号、护照、银行卡、重要恢复密钥或极其私密的文字；也可点右上角菜单导出/恢复加密备份（.shikevault）。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Shike.colors.textSecondary,
                        )
                    }
                }
            } else {
                items(filtered, key = { it.id }) { item ->
                    VaultItemCard(
                        item = item,
                        fields = remember(item.fieldsJson) { viewModel.parseFields(item.fieldsJson) },
                        onCopy = { value -> copySensitiveToClipboard(context, value) },
                        onDelete = { scope.launch { viewModel.deleteItem(item.id) } },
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
                    viewModel.upsertItem(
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
