package com.shike.app.feature.reflect

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.HourglassBottom
import androidx.compose.material.icons.outlined.Timeline
import androidx.compose.material3.Icon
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shike.app.core.achievements.EvaluatedAchievement
import com.shike.app.core.database.journal.AchievementEntity
import com.shike.app.core.database.journal.LifeStageEntity
import com.shike.app.core.database.journal.MomentWithDetails
import com.shike.app.core.database.journal.MoodType
import com.shike.app.core.database.journal.UserProfileEntity
import com.shike.app.core.designsystem.PaperCard
import com.shike.app.core.designsystem.QuietTagPill
import com.shike.app.core.designsystem.Shike
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

// ============================================================================
// 1. 岁月格子（Life in Months / 90-Year Dot Matrix）
// ============================================================================

@Composable
fun LifeInYearsGridCard(
    userProfile: UserProfileEntity?,
    onViewedLifeGrid: () -> Unit,
    onOpenProfile: () -> Unit,
) {
    val birthDate = remember(userProfile?.birthDate) {
        userProfile?.birthDate?.takeIf { it.length >= 10 }?.let {
            runCatching { LocalDate.parse(it) }.getOrNull()
        }
    }
    var expanded by remember { mutableStateOf(false) }

    val today = remember { LocalDate.now() }
    val livedDays = remember(birthDate, today) {
        birthDate?.let { ChronoUnit.DAYS.between(it, today).coerceAtLeast(0) }
    }
    val livedMonths = remember(birthDate, today) {
        birthDate?.let { ChronoUnit.MONTHS.between(it, today).toInt().coerceAtLeast(0) } ?: 0
    }
    val totalMonths = 90 * 12 // 90 years = 1080 months (30 cols x 36 rows)
    val nextMilestoneDay = remember(livedDays) {
        if (livedDays == null) null
        else listOf(5000L, 8000L, 10000L, 12000L, 15000L, 20000L, 25000L, 30000L)
            .firstOrNull { it > livedDays }
    }

    val sage = Shike.colors.accentSage
    val amber = Shike.colors.accentAmber
    val hairline = Shike.colors.hairline

    PaperCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = Shike.colors.surfaceElevated,
        onClick = {
            if (birthDate == null) {
                onOpenProfile()
            } else {
                expanded = !expanded
                if (expanded) onViewedLifeGrid()
            }
        },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.HourglassBottom, null, tint = amber, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("岁月刻度 · 人生格子", style = MaterialTheme.typography.titleMedium, color = Shike.colors.textPrimary)
                Text(
                    text = if (livedDays != null) {
                        val nextHint = nextMilestoneDay?.let { " · 距第 ${it} 天还有 ${it - livedDays} 天" } ?: ""
                        "已走过 $livedDays 天$nextHint"
                    } else {
                        "在「关于我」填上出生日期，展开属于你的人生点阵"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = Shike.colors.textSecondary,
                )
            }
            if (birthDate != null) {
                Icon(
                    imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = null,
                    tint = Shike.colors.textTertiary,
                )
            }
        }

        AnimatedVisibility(visible = expanded && birthDate != null) {
            Column(modifier = Modifier.padding(top = 12.dp)) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(176.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Shike.colors.surface)
                        .padding(10.dp),
                ) {
                    // 36 cols x 30 rows = 1080 months (90 years; each row = 3 years)
                    val cols = 36
                    val rows = 30
                    val stepX = size.width / cols
                    val stepY = size.height / rows
                    val radius = minOf(stepX, stepY) * 0.30f

                    for (idx in 0 until totalMonths) {
                        val r = idx / cols
                        val c = idx % cols
                        val cx = stepX * (c + 0.5f)
                        val cy = stepY * (r + 0.5f)
                        val color = when {
                            idx < livedMonths -> sage.copy(alpha = 0.80f)
                            idx == livedMonths -> amber
                            else -> hairline.copy(alpha = 0.85f)
                        }
                        drawCircle(
                            color = color,
                            radius = if (idx == livedMonths) radius * 1.45f else radius,
                            center = Offset(cx, cy),
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "每粒墨点 = 人生的一个月（共 90 年）",
                        style = MaterialTheme.typography.labelSmall,
                        color = Shike.colors.textTertiary,
                    )
                    Text(
                        text = "已度过 ${livedMonths} / $totalMonths 月",
                        style = MaterialTheme.typography.labelSmall,
                        color = sage,
                    )
                }
            }
        }
    }
}

// ============================================================================
// 2. 人生编年史（把人生阶段 + 重要印章串成手卷）
// ============================================================================

@Composable
fun LifeChronicleCard(
    lifeStages: List<LifeStageEntity>,
    evaluatedAchievements: List<EvaluatedAchievement>,
    customAchievements: List<AchievementEntity>,
    onOpenProfile: () -> Unit,
) {
    val milestoneSeals = remember(evaluatedAchievements) {
        evaluatedAchievements.filter { it.unlocked && (it.isManualAttested || it.def.isTiered && it.currentTier >= 2) }.take(6)
    }
    var expanded by remember { mutableStateOf(false) }

    PaperCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = {
            if (lifeStages.isEmpty() && milestoneSeals.isEmpty() && customAchievements.isEmpty()) {
                onOpenProfile()
            } else {
                expanded = !expanded
            }
        },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Timeline, null, tint = Shike.colors.accentSage, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("人生编年史", style = MaterialTheme.typography.titleMedium, color = Shike.colors.textPrimary)
                Text(
                    text = if (lifeStages.isEmpty() && milestoneSeals.isEmpty() && customAchievements.isEmpty()) {
                        "记录过往人生阶段或落印里程碑后，这里会串联成你的时间手卷"
                    } else {
                        "${lifeStages.size} 段人生章节 · ${milestoneSeals.size + customAchievements.size} 枚重要印记"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = Shike.colors.textSecondary,
                )
            }
            if (lifeStages.isNotEmpty() || milestoneSeals.isNotEmpty() || customAchievements.isNotEmpty()) {
                Icon(
                    imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = null,
                    tint = Shike.colors.textTertiary,
                )
            }
        }

        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier.padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                lifeStages.forEach { stage ->
                    ChronicleRow(
                        dotColor = Shike.colors.accentSage,
                        dateLabel = stage.period + (stage.city.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""),
                        title = stage.title,
                        subtitle = stage.note,
                    )
                }
                milestoneSeals.forEach { seal ->
                    ChronicleRow(
                        dotColor = Shike.colors.accentAmber,
                        dateLabel = seal.achievedDate ?: seal.def.category.label,
                        title = "✦ 印章「${seal.displayTitle}」",
                        subtitle = seal.attestationNote.ifBlank { seal.def.description },
                    )
                }
                customAchievements.take(5).forEach { custom ->
                    ChronicleRow(
                        dotColor = Shike.colors.accentVault,
                        dateLabel = "专属里程碑",
                        title = "✦ ${custom.title}",
                        subtitle = custom.description,
                    )
                }
            }
        }
    }
}

@Composable
private fun ChronicleRow(
    dotColor: Color,
    dateLabel: String,
    title: String,
    subtitle: String,
) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(top = 4.dp)) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
            Box(
                modifier = Modifier
                    .width(1.5.dp)
                    .height(28.dp)
                    .background(Shike.colors.hairline),
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(dateLabel, style = MaterialTheme.typography.labelSmall, color = dotColor)
            Text(title, style = MaterialTheme.typography.bodyMedium, color = Shike.colors.textPrimary)
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = Shike.colors.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

// ============================================================================
// 3. 月度静默手札（纯本地生成的月度小结）
// ============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MonthlyQuietDigestCard(
    allMoments: List<MomentWithDetails>,
) {
    val activeMonth = remember(allMoments) {
        val thisMonth = YearMonth.now().toString() // yyyy-MM
        if (allMoments.any { it.moment.dateKey.startsWith(thisMonth) }) {
            thisMonth
        } else {
            allMoments.firstOrNull()?.moment?.dateKey?.take(7) ?: thisMonth
        }
    }
    val monthMoments = remember(allMoments, activeMonth) {
        allMoments.filter { it.moment.dateKey.startsWith(activeMonth) }
    }
    if (monthMoments.isEmpty()) return

    val totalWords = remember(monthMoments) { monthMoments.sumOf { it.moment.content.length } }
    val photoCount = remember(monthMoments) { monthMoments.sumOf { it.media.size } }
    val distinctDays = remember(monthMoments) { monthMoments.map { it.moment.dateKey }.distinct().size }
    val topTags = remember(monthMoments) {
        monthMoments.flatMap { it.tags }
            .groupingBy { it.name }
            .eachCount()
            .entries.sortedByDescending { it.value }
            .take(4)
            .map { it.key }
    }
    val moodCounts = remember(monthMoments) {
        monthMoments.mapNotNull { MoodType.labelOf(it.moment.mood) }
            .groupingBy { it }
            .eachCount()
            .entries.sortedByDescending { it.value }
            .take(3)
    }
    val highlightMoment = remember(monthMoments) {
        monthMoments.filter { it.moment.content.length >= 12 }.maxByOrNull { it.moment.content.length }
    }

    PaperCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = Shike.colors.surface,
        borderColor = Shike.colors.accentSage.copy(alpha = 0.25f),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.AutoStories, null, tint = Shike.colors.accentSage, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = "静默手札 · ${activeMonth.replace("-", "年")}月",
                style = MaterialTheme.typography.titleMedium,
                color = Shike.colors.textPrimary,
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = "落笔 $distinctDays 天 · ${monthMoments.size} 段切片 · $totalWords 字" +
                if (photoCount > 0) " · $photoCount 张光影" else "",
            style = MaterialTheme.typography.labelMedium,
            color = Shike.colors.textSecondary,
        )

        if (moodCounts.isNotEmpty() || topTags.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                moodCounts.forEach { (label, count) ->
                    QuietTagPill(
                        text = "$label ×$count",
                        accentColor = Shike.colors.accentAmber,
                        softColor = Shike.colors.accentAmberSoft,
                    )
                }
                topTags.forEach { tag ->
                    QuietTagPill(text = "#$tag")
                }
            }
        }

        if (highlightMoment != null) {
            Spacer(Modifier.height(10.dp))
            Surface(
                color = Shike.colors.surfaceElevated,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(0.5.dp, Shike.colors.hairline),
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text("本月最深的一段独白", style = MaterialTheme.typography.labelSmall, color = Shike.colors.textTertiary)
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "「${highlightMoment.moment.content}」",
                        style = MaterialTheme.typography.bodyMedium,
                        fontStyle = FontStyle.Italic,
                        color = Shike.colors.textPrimary,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

