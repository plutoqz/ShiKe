package com.shike.app.feature.today.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shike.app.core.calendar.SolarTermCalendar
import com.shike.app.core.clip.ParsedClip
import com.shike.app.core.designsystem.PaperCard
import com.shike.app.core.designsystem.QuietTagPill
import com.shike.app.core.designsystem.Shike
import com.shike.app.core.designsystem.clipSourceDisplayName
import com.shike.app.core.repository.ResonancePrompt
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

@Composable
internal fun TodayHeader(
    today: LocalDate,
    lunarLabel: String?,
    solarCaption: String,
    todayPlaces: List<String>,
    isBirthdayToday: Boolean,
    livedDays: Long?,
    nickname: String,
    calendarOpen: Boolean,
    selectedDateFilter: String?,
    onToggleCalendar: () -> Unit,
    onClearDateFilter: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenVault: () -> Unit,
) {
    val isMilestoneDay = livedDays != null && livedDays in setOf(5000L, 8000L, 10000L, 12000L, 15000L, 20000L)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onToggleCalendar)
                    .padding(vertical = 2.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = formatChineseDate(today),
                        style = MaterialTheme.typography.headlineMedium,
                        color = Shike.colors.textPrimary,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = formatChineseWeekday(today.dayOfWeek),
                        style = MaterialTheme.typography.labelMedium,
                        color = Shike.colors.textSecondary,
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Outlined.CalendarMonth,
                        contentDescription = "展开月历",
                        tint = if (calendarOpen || selectedDateFilter != null) Shike.colors.accentSage else Shike.colors.textTertiary,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Spacer(Modifier.height(2.dp))
                val subtitle = when {
                    isBirthdayToday -> "🎂 生日快乐${nickname.takeIf { it.isNotBlank() }?.let { "，$it" } ?: ""} · 愿此刻温柔"
                    isMilestoneDay -> "✦ 来到人间的第 $livedDays 天 · 值得落笔纪念"
                    todayPlaces.isNotEmpty() -> "${lunarLabel?.let { "$it · " } ?: ""}${todayPlaces.joinToString(" · ")}"
                    else -> "${lunarLabel?.let { "$it · " } ?: ""}$solarCaption"
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isBirthdayToday || isMilestoneDay) Shike.colors.accentAmber else Shike.colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onOpenSearch) {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = "搜索",
                    tint = Shike.colors.textSecondary,
                )
            }
            IconButton(onClick = onOpenVault) {
                Icon(
                    imageVector = Icons.Outlined.Key,
                    contentDescription = "密匣",
                    tint = Shike.colors.accentVault,
                )
            }
        }
        if (selectedDateFilter != null) {
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                QuietTagPill(
                    text = "正翻阅 $selectedDateFilter · 返回全部 ×",
                    selected = true,
                    accentColor = Shike.colors.accentSage,
                    onClick = onClearDateFilter,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        HorizontalDivider(thickness = 0.75.dp, color = Shike.colors.hairline)
    }
}

@Composable
internal fun MonthCalendarDrawer(
    month: YearMonth,
    recordedDates: Set<String>,
    selectedDateKey: String?,
    today: LocalDate,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectDate: (String) -> Unit,
) {
    val firstDay = month.atDay(1)
    val leadingBlanks = (firstDay.dayOfWeek.value - 1).coerceIn(0, 6)
    val totalDays = month.lengthOfMonth()
    val cells = buildList<LocalDate?> {
        repeat(leadingBlanks) { add(null) }
        for (d in 1..totalDays) add(month.atDay(d))
    }

    PaperCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp),
        containerColor = Shike.colors.surfaceElevated,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onPrevMonth, modifier = Modifier.size(30.dp)) {
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, "上月", tint = Shike.colors.textSecondary)
            }
            Text(
                text = "${month.year}年 ${month.monthValue}月",
                style = MaterialTheme.typography.titleMedium,
                color = Shike.colors.textPrimary,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onNextMonth, modifier = Modifier.size(30.dp)) {
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, "下月", tint = Shike.colors.textSecondary)
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            listOf("一", "二", "三", "四", "五", "六", "日").forEach { w ->
                Text(
                    text = w,
                    style = MaterialTheme.typography.labelSmall,
                    color = Shike.colors.textTertiary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        val rows = cells.chunked(7)
        rows.forEach { week ->
            Row(modifier = Modifier.fillMaxWidth()) {
                for (i in 0 until 7) {
                    val date = week.getOrNull(i)
                    if (date == null) {
                        Spacer(Modifier.weight(1f).height(34.dp))
                    } else {
                        val key = date.toString()
                        val hasEntry = key in recordedDates
                        val isSelected = selectedDateKey == key
                        val isToday = date == today
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .height(34.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    when {
                                        isSelected -> Shike.colors.accentSage
                                        isToday -> Shike.colors.accentAmberSoft
                                        else -> Color.Transparent
                                    },
                                )
                                .clickable { onSelectDate(key) },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(
                                text = "${date.dayOfMonth}",
                                style = MaterialTheme.typography.labelMedium,
                                color = when {
                                    isSelected -> Shike.colors.canvas
                                    isToday -> Shike.colors.accentAmber
                                    hasEntry -> Shike.colors.textPrimary
                                    else -> Shike.colors.textTertiary
                                },
                            )
                            if (hasEntry) {
                                Box(
                                    modifier = Modifier
                                        .size(4.dp)
                                        .clip(CircleShape)
                                        .background(if (isSelected) Shike.colors.canvas else Shike.colors.accentSage),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ResonanceSuggestionBanner(
    prompt: ResonancePrompt,
    onAccept: () -> Unit,
    onDismiss: () -> Unit,
) {
    PaperCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp),
        containerColor = Shike.colors.accentAmberSoft,
        borderColor = Shike.colors.accentAmber.copy(alpha = 0.4f),
        cornerRadius = 12.dp,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        onClick = onAccept,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Outlined.AutoAwesome,
                contentDescription = null,
                tint = Shike.colors.accentAmber,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "✦ 语境感应 · 「${prompt.definition.title}」",
                    style = MaterialTheme.typography.labelMedium,
                    color = Shike.colors.accentAmber,
                )
                Text(
                    text = "这段记录似触及这枚人生印章，点此落印并关联此页",
                    style = MaterialTheme.typography.labelSmall,
                    color = Shike.colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "忽略",
                    tint = Shike.colors.textSecondary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
internal fun ClipboardSuggestionBanner(
    clip: ParsedClip,
    onAccept: () -> Unit,
    onDismiss: () -> Unit,
) {
    PaperCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp),
        containerColor = Shike.colors.accentSageSoft,
        borderColor = Shike.colors.accentSage.copy(alpha = 0.25f),
        cornerRadius = 12.dp,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        onClick = onAccept,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Outlined.Link,
                contentDescription = null,
                tint = Shike.colors.accentSage,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "检测到${clipSourceDisplayName(clip.source)}链接，点此收进此刻",
                    style = MaterialTheme.typography.labelMedium,
                    color = Shike.colors.accentSage,
                )
                Text(
                    text = clip.title,
                    style = MaterialTheme.typography.labelSmall,
                    color = Shike.colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "忽略",
                    tint = Shike.colors.textSecondary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
internal fun PastDateDivider(dateKey: String) {
    val label = remember(dateKey) {
        runCatching {
            val d = LocalDate.parse(dateKey)
            val yesterday = LocalDate.now().minusDays(1)
            val term = SolarTermCalendar.exactSolarTermOn(d)?.let { " · ${it.name}" } ?: ""
            when (d) {
                yesterday -> "昨日 · ${formatChineseDate(d)}$term"
                else -> "${d.year}年${formatChineseDate(d)} · ${formatChineseWeekday(d.dayOfWeek)}$term"
            }
        }.getOrDefault(dateKey)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = Shike.colors.textSecondary,
        )
        Spacer(Modifier.width(10.dp))
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            thickness = 0.75.dp,
            color = Shike.colors.hairline,
        )
    }
}

@Composable
internal fun EmptyTodayPage(
    filteredDate: String?,
    onClearFilter: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 72.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = if (filteredDate != null) "$filteredDate 未曾落墨" else "今日尚是一页素纸",
            style = MaterialTheme.typography.titleLarge,
            color = Shike.colors.textSecondary,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = if (filteredDate != null) {
                "那一天悄然流过，没有留下字句。"
            } else {
                "写下一两句此刻的念头，定位当下足迹，\n或者从其他应用把触动你的内容分享到这里。"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = Shike.colors.textTertiary,
            textAlign = TextAlign.Center,
        )
        if (filteredDate != null) {
            Spacer(Modifier.height(12.dp))
            TextButton(onClick = onClearFilter) {
                Text("回到全部时光流", color = Shike.colors.accentSage)
            }
        }
    }
}

fun formatChineseDate(date: LocalDate): String = "${date.monthValue}月${date.dayOfMonth}日"

fun formatChineseWeekday(dayOfWeek: DayOfWeek): String = when (dayOfWeek) {
    DayOfWeek.MONDAY -> "星期一"
    DayOfWeek.TUESDAY -> "星期二"
    DayOfWeek.WEDNESDAY -> "星期三"
    DayOfWeek.THURSDAY -> "星期四"
    DayOfWeek.FRIDAY -> "星期五"
    DayOfWeek.SATURDAY -> "星期六"
    DayOfWeek.SUNDAY -> "星期日"
}
