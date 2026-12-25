package com.shike.app.feature.reflect.achievements

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsWalk
import androidx.compose.material.icons.outlined.Anchor
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Cake
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.Create
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.FlightTakeoff
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.HourglassBottom
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Landscape
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.LocalFlorist
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.QuestionMark
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material.icons.outlined.Train
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shike.app.core.achievements.AchievementRarity
import com.shike.app.core.achievements.AchievementTriggerMode
import com.shike.app.core.achievements.EvaluatedAchievement
import com.shike.app.core.database.journal.AchievementEntity
import com.shike.app.core.designsystem.PaperCard
import com.shike.app.core.designsystem.QuietTagPill
import com.shike.app.core.designsystem.Shike
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val achDateDotFormatter = DateTimeFormatter.ofPattern("yyyy.MM.dd", Locale.CHINA)

@Composable
internal fun SteamAchievementCard(
    item: EvaluatedAchievement,
    onClick: () -> Unit,
) {
    val def = item.def
    val isHiddenLocked = def.isHidden && !item.unlocked

    val accent = achievementAccentColor(item)
    val softAccent = achievementSoftAccentColor(item)

    PaperCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = if (item.unlocked) Shike.colors.surfaceElevated else Shike.colors.surface.copy(alpha = 0.72f),
        borderColor = if (item.unlocked) accent.copy(alpha = 0.42f) else Shike.colors.hairline,
        contentPadding = PaddingValues(14.dp),
        onClick = onClick,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SteamBadgeMedallion(
                icon = achievementIconFor(def.iconKey),
                accent = accent,
                unlocked = item.unlocked,
                isHiddenLocked = isHiddenLocked,
                tierLevel = item.currentTier,
                maxTier = def.maxTier,
                sizeDp = 52,
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (isHiddenLocked) "??? · 隐藏印章" else item.displayTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (item.unlocked) Shike.colors.textPrimary else Shike.colors.textSecondary,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.width(6.dp))
                    QuietTagPill(
                        text = if (def.isTiered && item.unlocked) {
                            "${item.currentGradeLabel} ${item.currentTier}/${def.maxTier}"
                        } else if (def.triggerMode == AchievementTriggerMode.ATTESTABLE && !item.unlocked) {
                            "可印证"
                        } else {
                            item.currentGradeLabel
                        },
                        accentColor = if (item.unlocked) accent else Shike.colors.textTertiary,
                        softColor = if (item.unlocked) softAccent else Shike.colors.hairline.copy(alpha = 0.5f),
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (isHiddenLocked) def.hiddenHint else def.description,
                    style = MaterialTheme.typography.bodyMedium,
                    fontStyle = if (isHiddenLocked) FontStyle.Italic else FontStyle.Normal,
                    color = Shike.colors.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(8.dp))

                when {
                    def.isTiered && item.nextTier != null -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            LinearProgressIndicator(
                                progress = { item.progressFraction },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = accent.copy(alpha = 0.85f),
                                trackColor = Shike.colors.hairline,
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "${item.current}/${item.effectiveTarget}${def.unit} → ${item.nextTier.title}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (item.unlocked) accent else Shike.colors.textTertiary,
                                maxLines = 1,
                            )
                        }
                    }

                    item.unlocked -> {
                        val dateLabel = item.achievedDate ?: item.unlockedAt?.let {
                            Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).format(achDateDotFormatter)
                        } ?: "已达成"
                        val memSuffix = if (item.memoryCount > 0) " · 挂载 ${item.memoryCount} 段记忆" else ""
                        Text(
                            text = "✓ 已落印 · $dateLabel$memSuffix",
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                        )
                    }

                    def.triggerMode == AchievementTriggerMode.ATTESTABLE -> {
                        Text(
                            text = "✦ 点此写下见证或关联日记落印",
                            style = MaterialTheme.typography.labelSmall,
                            color = Shike.colors.accentAmber,
                        )
                    }

                    !isHiddenLocked && def.target > 1 -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            LinearProgressIndicator(
                                progress = { item.progressFraction },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = accent.copy(alpha = 0.75f),
                                trackColor = Shike.colors.hairline,
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "${item.current} / ${def.target}${def.unit}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Shike.colors.textTertiary,
                            )
                        }
                    }

                    else -> {
                        Text(
                            text = if (isHiddenLocked) "继续生活与记录以触发" else "尚未触发 · 点开查看详情",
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
internal fun CustomAchievementBadgeCard(
    achievement: AchievementEntity,
    memoryCount: Int,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    val accent = when (achievement.accentColor) {
        "SAGE" -> Shike.colors.accentSage
        "VAULT" -> Shike.colors.accentVault
        else -> Shike.colors.accentAmber
    }
    val dateStr = remember(achievement.achievedAt) {
        Instant.ofEpochMilli(achievement.achievedAt).atZone(ZoneId.systemDefault()).format(achDateDotFormatter)
    }

    PaperCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = accent.copy(alpha = 0.4f),
        contentPadding = PaddingValues(14.dp),
        onClick = onClick,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SteamBadgeMedallion(
                icon = Icons.Outlined.EmojiEvents,
                accent = accent,
                unlocked = true,
                isHiddenLocked = false,
                sizeDp = 50,
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(achievement.title, style = MaterialTheme.typography.titleMedium, color = Shike.colors.textPrimary)
                if (achievement.description.isNotBlank()) {
                    Spacer(Modifier.height(3.dp))
                    Text(achievement.description, style = MaterialTheme.typography.bodyMedium, color = Shike.colors.textSecondary)
                }
                Spacer(Modifier.height(6.dp))
                val memSuffix = if (memoryCount > 0) " · 挂载 $memoryCount 段记忆" else ""
                Text("专属印记 · $dateStr$memSuffix", style = MaterialTheme.typography.labelSmall, color = accent)
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Outlined.DeleteOutline, "删除", tint = Shike.colors.textTertiary, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
internal fun achievementAccentColor(item: EvaluatedAchievement): Color {
    if (item.def.isTiered && item.unlocked) {
        return when {
            item.currentTier >= 4 -> Shike.colors.danger
            item.currentTier >= 3 -> Shike.colors.accentAmber
            item.currentTier >= 2 -> Color(0xFF9C7850)
            else -> Shike.colors.accentSage
        }
    }
    return when (item.def.rarity) {
        AchievementRarity.COMMON -> Shike.colors.accentSage
        AchievementRarity.RARE -> Shike.colors.accentAmber
        AchievementRarity.EPIC -> Shike.colors.danger
        AchievementRarity.HIDDEN -> Shike.colors.accentVault
    }
}

@Composable
internal fun achievementSoftAccentColor(item: EvaluatedAchievement): Color = when (item.def.rarity) {
    AchievementRarity.COMMON -> Shike.colors.accentSageSoft
    AchievementRarity.RARE -> Shike.colors.accentAmberSoft
    AchievementRarity.EPIC -> Shike.colors.accentAmberSoft
    AchievementRarity.HIDDEN -> Shike.colors.accentVaultSoft
}

/**
 * Dual-ring tactile medallion badge inspired by Steam achievements + warm wax seals.
 * Shows small tier pips along the bottom arc for tiered achievements.
 */
@Composable
fun SteamBadgeMedallion(
    icon: ImageVector,
    accent: Color,
    unlocked: Boolean,
    isHiddenLocked: Boolean,
    tierLevel: Int = 1,
    maxTier: Int = 1,
    sizeDp: Int = 52,
) {
    val hairline = Shike.colors.hairline
    val surface = Shike.colors.surface
    val muted = Shike.colors.textTertiary

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier.size(sizeDp.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val radius = size.minDimension / 2f
                if (unlocked) {
                    drawCircle(color = accent.copy(alpha = 0.14f), radius = radius)
                    drawCircle(
                        color = accent.copy(alpha = 0.68f),
                        radius = radius - 1.5.dp.toPx(),
                        style = Stroke(width = if (tierLevel >= 3) 2.2.dp.toPx() else 1.6.dp.toPx()),
                    )
                    drawCircle(color = accent.copy(alpha = 0.22f), radius = radius - 5.5.dp.toPx())
                    drawCircle(
                        color = accent.copy(alpha = 0.45f),
                        radius = radius - 5.5.dp.toPx(),
                        style = Stroke(width = 0.8.dp.toPx()),
                    )
                } else {
                    drawCircle(color = surface, radius = radius - 1.dp.toPx())
                    drawCircle(
                        color = hairline,
                        radius = radius - 2.dp.toPx(),
                        style = Stroke(
                            width = 1.2.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f),
                        ),
                    )
                }
            }
            Icon(
                imageVector = if (isHiddenLocked) Icons.Outlined.QuestionMark else icon,
                contentDescription = null,
                tint = if (unlocked) accent else muted.copy(alpha = 0.6f),
                modifier = Modifier.size((sizeDp * 0.44f).dp),
            )
        }
        if (maxTier > 1) {
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                for (i in 1..maxTier) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(if (i <= tierLevel) accent else hairline),
                    )
                }
            }
        }
    }
}

fun achievementIconFor(key: String): ImageVector = when (key) {
    "PEN" -> Icons.Outlined.Create
    "BOOK" -> Icons.Outlined.Book
    "CALENDAR" -> Icons.Outlined.CalendarMonth
    "CAMERA" -> Icons.Outlined.PhotoCamera
    "TAG" -> Icons.Outlined.Tag
    "BOOKMARK" -> Icons.Outlined.BookmarkBorder
    "COMPASS" -> Icons.Outlined.Explore
    "PIN" -> Icons.Outlined.Place
    "GLOBE" -> Icons.Outlined.Public
    "MOON" -> Icons.Outlined.NightsStay
    "SUN" -> Icons.Outlined.WbSunny
    "FEATHER" -> Icons.Outlined.AutoAwesome
    "LOCK" -> Icons.Outlined.Lock
    "SPARK" -> Icons.Outlined.AutoAwesome
    "CAKE" -> Icons.Outlined.Cake
    "WALK" -> Icons.AutoMirrored.Outlined.DirectionsWalk
    "LEAF" -> Icons.Outlined.Eco
    "HOURGLASS" -> Icons.Outlined.HourglassBottom
    "FLOWER" -> Icons.Outlined.LocalFlorist
    "TRAIN" -> Icons.Outlined.Train
    "HOME" -> Icons.Outlined.Home
    "FLIGHT" -> Icons.Outlined.FlightTakeoff
    "RESTAURANT" -> Icons.Outlined.Restaurant
    "MOUNTAIN" -> Icons.Outlined.Landscape
    "TICKET" -> Icons.Outlined.ConfirmationNumber
    "HISTORY" -> Icons.Outlined.History
    "PALETTE" -> Icons.Outlined.Palette
    "KEY" -> Icons.Outlined.Key
    "SHIELD" -> Icons.Outlined.Shield
    "ANCHOR" -> Icons.Outlined.Anchor
    "SCHOOL" -> Icons.Outlined.School
    "TROPHY" -> Icons.Outlined.EmojiEvents
    "BUILD" -> Icons.Outlined.Build
    "FITNESS" -> Icons.Outlined.FitnessCenter
    "LIGHTBULB" -> Icons.Outlined.Lightbulb
    "EYE" -> Icons.Outlined.Visibility
    else -> Icons.Outlined.StarOutline
}
