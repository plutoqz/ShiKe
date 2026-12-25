package com.shike.app.feature.today.components

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.HistoryEdu
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.shike.app.core.database.journal.EntryType
import com.shike.app.core.database.journal.MediaAttachmentEntity
import com.shike.app.core.database.journal.MomentWithDetails
import com.shike.app.core.database.journal.MoodType
import com.shike.app.core.designsystem.PaperCard
import com.shike.app.core.designsystem.QuietTagPill
import com.shike.app.core.designsystem.Shike
import com.shike.app.core.designsystem.clipSourceDisplayName
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val timeHmFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.CHINA)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MomentEntryCard(
    detail: MomentWithDetails,
    resolveMediaFile: (String) -> File,
    onImageClick: (MediaAttachmentEntity) -> Unit,
    onOpenUrl: (String) -> Unit,
    onAddReflection: () -> Unit,
    onDeleteReflection: (String) -> Unit,
    onLinkAchievement: () -> Unit,
    onSaveBookmark: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val moment = detail.moment
    val timeText = remember(moment.createdAt) {
        Instant.ofEpochMilli(moment.createdAt)
            .atZone(ZoneId.systemDefault())
            .format(timeHmFormatter)
    }
    val moodLabel = remember(moment.mood) { MoodType.labelOf(moment.mood) }
    var menuExpanded by remember { mutableStateOf(false) }

    PaperCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = timeText,
                style = MaterialTheme.typography.labelSmall,
                color = Shike.colors.textTertiary,
            )
            if (moodLabel != null) {
                Spacer(Modifier.width(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(moodDotColor(moment.mood)),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = moodLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = Shike.colors.textSecondary,
                    )
                }
            }
            if (moment.entryType == EntryType.CLIP) {
                Spacer(Modifier.width(8.dp))
                QuietTagPill(
                    text = "${clipSourceDisplayName(moment.clipSource)} 剪藏",
                    accentColor = Shike.colors.accentAmber,
                    softColor = Shike.colors.accentAmberSoft,
                )
            }
            Spacer(Modifier.weight(1f))
            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.size(28.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MoreHoriz,
                        contentDescription = "更多",
                        tint = Shike.colors.textTertiary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    containerColor = Shike.colors.surfaceElevated,
                ) {
                    DropdownMenuItem(
                        text = { Text("写一句追记（回响）") },
                        leadingIcon = { Icon(Icons.Outlined.HistoryEdu, null, modifier = Modifier.size(18.dp)) },
                        onClick = {
                            menuExpanded = false
                            onAddReflection()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("关联到人生成就") },
                        leadingIcon = { Icon(Icons.Outlined.EmojiEvents, null, modifier = Modifier.size(18.dp)) },
                        onClick = {
                            menuExpanded = false
                            onLinkAchievement()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("存为宣纸书签") },
                        leadingIcon = { Icon(Icons.Outlined.Download, null, modifier = Modifier.size(18.dp)) },
                        onClick = {
                            menuExpanded = false
                            onSaveBookmark()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("编辑") },
                        leadingIcon = { Icon(Icons.Outlined.Edit, null, modifier = Modifier.size(18.dp)) },
                        onClick = {
                            menuExpanded = false
                            onEdit()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("删除", color = Shike.colors.danger) },
                        leadingIcon = {
                            Icon(
                                Icons.Outlined.DeleteOutline,
                                null,
                                tint = Shike.colors.danger,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        },
                    )
                }
            }
        }

        if (moment.content.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = moment.content,
                style = MaterialTheme.typography.bodyLarge,
                color = Shike.colors.textPrimary,
            )
        }

        if (moment.entryType == EntryType.CLIP && (!moment.clipTitle.isNullOrBlank() || !moment.clipUrl.isNullOrBlank())) {
            Spacer(Modifier.height(10.dp))
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .let {
                        val url = moment.clipUrl
                        if (!url.isNullOrBlank()) it.clickable { onOpenUrl(url) } else it
                    },
                color = Shike.colors.surface,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(0.5.dp, Shike.colors.hairline),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Link,
                        contentDescription = null,
                        tint = Shike.colors.accentAmber,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = moment.clipTitle?.ifBlank { moment.clipUrl.orEmpty() } ?: moment.clipUrl.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Shike.colors.textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        moment.clipUrl?.let { url ->
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = runCatching { Uri.parse(url).host ?: url }.getOrDefault(url) + " · 点击回原处",
                                style = MaterialTheme.typography.labelSmall,
                                color = Shike.colors.textTertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        val sortedMedia = remember(detail.media) { detail.media.sortedBy { it.sortOrder } }
        if (sortedMedia.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            if (sortedMedia.size == 1) {
                val single = sortedMedia.first()
                AsyncImage(
                    model = resolveMediaFile(single.localWebpPath),
                    contentDescription = "照片",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 240.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onImageClick(single) },
                )
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(sortedMedia, key = { it.id }) { media ->
                        AsyncImage(
                            model = resolveMediaFile(media.localWebpPath),
                            contentDescription = "照片",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(112.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onImageClick(media) },
                        )
                    }
                }
            }
        }

        val sortedReflections = remember(detail.reflections) { detail.reflections.sortedBy { it.createdAt } }
        if (sortedReflections.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Shike.colors.surface)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                sortedReflections.forEach { ref ->
                    Row(verticalAlignment = Alignment.Top) {
                        Box(
                            modifier = Modifier
                                .padding(top = 4.dp)
                                .width(2.5.dp)
                                .height(26.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(Shike.colors.accentAmber.copy(alpha = 0.7f)),
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "✦ ${ref.dateKey} 回望",
                                style = MaterialTheme.typography.labelSmall,
                                color = Shike.colors.accentAmber,
                            )
                            Text(
                                text = ref.content,
                                style = MaterialTheme.typography.bodyMedium,
                                fontStyle = FontStyle.Normal,
                                color = Shike.colors.textSecondary,
                            )
                        }
                        IconButton(onClick = { onDeleteReflection(ref.id) }, modifier = Modifier.size(22.dp)) {
                            Icon(Icons.Outlined.Close, "删除追记", tint = Shike.colors.textTertiary, modifier = Modifier.size(13.dp))
                        }
                    }
                }
            }
        }

        if (detail.tags.isNotEmpty() || !moment.placeName.isNullOrBlank()) {
            Spacer(Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                detail.tags.forEach { tag ->
                    QuietTagPill(text = "#${tag.name}")
                }
                if (!moment.placeName.isNullOrBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(vertical = 3.dp, horizontal = 2.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LocationOn,
                            contentDescription = null,
                            tint = if (moment.latitude != null) Shike.colors.accentSage else Shike.colors.textTertiary,
                            modifier = Modifier.size(13.dp),
                        )
                        Spacer(Modifier.width(2.dp))
                        Text(
                            text = moment.placeName,
                            style = MaterialTheme.typography.labelSmall,
                            color = Shike.colors.textTertiary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun moodDotColor(mood: String?): Color = when (mood) {
    MoodType.CALM -> Shike.colors.accentSage
    MoodType.JOY -> Shike.colors.accentAmber
    MoodType.STEADY -> Color(0xFF5D7A8A)
    MoodType.INSIGHT -> Color(0xFFC48B3B)
    MoodType.RELIEVED -> Color(0xFF7CA08A)
    MoodType.WEARY -> Shike.colors.textTertiary
    MoodType.MELANCHOLY -> Shike.colors.accentVault
    else -> Shike.colors.accentSage
}
