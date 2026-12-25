package com.shike.app.feature.shareclip

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.shike.app.ShikeApplication
import com.shike.app.core.clip.ClipParser
import com.shike.app.core.clip.ParsedClip
import com.shike.app.core.designsystem.QuietTagPill
import com.shike.app.core.designsystem.Shike
import com.shike.app.core.designsystem.ShikeTheme
import com.shike.app.core.designsystem.clipSourceDisplayName
import kotlinx.coroutines.launch

/**
 * Transparent half-sheet Activity triggered from Android Share Sheet
 * (Douyin, Xiaohongshu, Zhihu, Bilibili, WeChat, Browser, Screenshots).
 */
class ShareClipActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val sharedText = intent?.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
        val sharedSubject = intent?.getStringExtra(Intent.EXTRA_SUBJECT)
        val sharedImages = extractImageUris(intent)

        if (sharedText.isBlank() && sharedImages.isEmpty()) {
            finish()
            return
        }

        val parsed = if (sharedText.isNotBlank()) {
            ClipParser.parseText(sharedText, sharedSubject)
        } else {
            null
        }
        val repo = (application as ShikeApplication).container.journalRepository

        setContent {
            ShikeTheme {
                ShareClipSheetContent(
                    parsedClip = parsed,
                    sharedImages = sharedImages,
                    onCancel = { finish() },
                    onSave = { note, tags ->
                        repo.createClip(
                            note = note,
                            rawSharedText = sharedText,
                            subject = sharedSubject,
                            imageUris = sharedImages,
                            tagNames = tags,
                        )
                        Toast.makeText(this@ShareClipActivity, "已收进此刻", Toast.LENGTH_SHORT).show()
                        finish()
                    },
                )
            }
        }
    }

    private fun extractImageUris(intent: Intent?): List<Uri> {
        if (intent == null) return emptyList()
        return when (intent.action) {
            Intent.ACTION_SEND -> {
                val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
                listOfNotNull(uri)
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val list = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM)
                }
                list.orEmpty()
            }
            else -> emptyList()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShareClipSheetContent(
    parsedClip: ParsedClip?,
    sharedImages: List<Uri>,
    onCancel: () -> Unit,
    onSave: suspend (note: String, tags: List<String>) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var note by remember { mutableStateOf("") }
    val selectedTags = remember { mutableStateListOf<String>() }
    var saving by remember { mutableStateOf(false) }

    val quickTags = listOf("灵感", "阅读", "思考", "收藏")

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.25f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onCancel,
            ),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
            shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
            color = Shike.colors.canvas,
            border = BorderStroke(0.75.dp, Shike.colors.hairline),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
            ) {
                // Drag handle
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(36.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Shike.colors.hairline),
                )
                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "收进此刻",
                        style = MaterialTheme.typography.titleLarge,
                        color = Shike.colors.textPrimary,
                    )
                    Spacer(Modifier.weight(1f))
                    val sourceLabel = when {
                        parsedClip != null -> clipSourceDisplayName(parsedClip.source)
                        sharedImages.isNotEmpty() -> "截屏 / 图片"
                        else -> "剪藏"
                    }
                    QuietTagPill(
                        text = sourceLabel,
                        accentColor = Shike.colors.accentAmber,
                        softColor = Shike.colors.accentAmberSoft,
                    )
                }

                Spacer(Modifier.height(12.dp))

                // Cleaned preview card
                if (parsedClip != null) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = Shike.colors.surface,
                        border = BorderStroke(0.5.dp, Shike.colors.hairline),
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = parsedClip.title,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Shike.colors.textPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            parsedClip.cleanUrl?.let { url ->
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = url,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Shike.colors.textTertiary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }

                if (sharedImages.isNotEmpty()) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(bottom = 10.dp),
                    ) {
                        items(sharedImages) { uri ->
                            AsyncImage(
                                model = uri,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(RoundedCornerShape(10.dp)),
                            )
                        }
                    }
                }

                // Reflection prompt
                BasicTextField(
                    value = note,
                    onValueChange = { note = it },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = Shike.colors.textPrimary),
                    cursorBrush = SolidColor(Shike.colors.accentSage),
                    maxLines = 4,
                    decorationBox = { inner ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Shike.colors.surfaceElevated)
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                        ) {
                            if (note.isEmpty()) {
                                Text(
                                    text = "写一句此刻为什么想存它？（可选）",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Shike.colors.textTertiary,
                                )
                            }
                            inner()
                        }
                    },
                )

                Spacer(Modifier.height(10.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    quickTags.forEach { tag ->
                        QuietTagPill(
                            text = "#$tag",
                            selected = tag in selectedTags,
                            onClick = {
                                if (tag in selectedTags) selectedTags.remove(tag) else selectedTags.add(tag)
                            },
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onCancel, enabled = !saving) {
                        Text("取消", color = Shike.colors.textSecondary)
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (saving) return@Button
                            saving = true
                            scope.launch {
                                onSave(note, selectedTags.toList())
                            }
                        },
                        enabled = !saving,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Shike.colors.accentSage,
                            contentColor = Shike.colors.canvas,
                        ),
                        shape = RoundedCornerShape(20.dp),
                    ) {
                        Text(if (saving) "收存中…" else "收下")
                    }
                }
            }
        }
    }
}
