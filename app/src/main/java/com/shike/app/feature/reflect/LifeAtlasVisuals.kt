package com.shike.app.feature.reflect

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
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

// ============================================================================
// 4. 离线纸感中国版图城市点亮图（100% 本地矢量，零 API Key）
// ============================================================================

@Composable
fun OfflineChinaFootprintMap(
    litCities: List<String>,
    selectedCity: String?,
    onSelectCity: (String?) -> Unit,
) {
    val outlineColor = Shike.colors.hairline
    val landFillColor = Shike.colors.surfaceElevated
    val sage = Shike.colors.accentSage
    val amber = Shike.colors.accentAmber
    val danger = Shike.colors.danger

    val matchedCoords = remember(litCities) {
        litCities.mapNotNull { city ->
            ChinaCityCoordinates.lookup(city)?.let { coord -> city to coord }
        }
    }

    PaperCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = Shike.colors.surfaceElevated,
        contentPadding = PaddingValues(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "山河点亮图（已点亮 ${litCities.size} 城）",
                style = MaterialTheme.typography.titleMedium,
                color = Shike.colors.textPrimary,
                modifier = Modifier.weight(1f),
            )
            if (selectedCity != null) {
                Text(
                    text = "筛选：$selectedCity ×",
                    style = MaterialTheme.typography.labelSmall,
                    color = amber,
                    modifier = Modifier.clickable { onSelectCity(null) },
                )
            }
        }
        Spacer(Modifier.height(8.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(215.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Shike.colors.surface),
        ) {
            val minLon = 73.0
            val maxLon = 135.5
            val minLat = 17.5
            val maxLat = 54.0
            val pad = 16.dp.toPx()
            val w = size.width - pad * 2
            val h = size.height - pad * 2

            fun project(lat: Double, lon: Double): Offset {
                val x = pad + ((lon - minLon) / (maxLon - minLon)).toFloat().coerceIn(0f, 1f) * w
                val y = pad + (1.0 - (lat - minLat) / (maxLat - minLat)).toFloat().coerceIn(0f, 1f) * h
                return Offset(x, y)
            }

            // Subtle latitude / longitude grid
            for (i in 1..4) {
                val gx = size.width * i / 5f
                drawLine(outlineColor.copy(alpha = 0.5f), Offset(gx, 0f), Offset(gx, size.height), strokeWidth = 0.8f)
            }
            for (j in 1..3) {
                val gy = size.height * j / 4f
                drawLine(outlineColor.copy(alpha = 0.5f), Offset(0f, gy), Offset(size.width, gy), strokeWidth = 0.8f)
            }

            // Stylized China mainland silhouette polygon
            val mainlandPath = Path().apply {
                ChinaCityCoordinates.mainlandOutline.forEachIndexed { idx, (lat, lon) ->
                    val pt = project(lat, lon)
                    if (idx == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
                }
                close()
            }
            drawPath(mainlandPath, color = landFillColor, style = Fill)
            drawPath(
                mainlandPath,
                color = outlineColor,
                style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )

            // Taiwan & Hainan islands
            listOf(ChinaCityCoordinates.taiwanOutline, ChinaCityCoordinates.hainanOutline).forEach { poly ->
                val p = Path().apply {
                    poly.forEachIndexed { idx, (lat, lon) ->
                        val pt = project(lat, lon)
                        if (idx == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
                    }
                    close()
                }
                drawPath(p, color = landFillColor, style = Fill)
                drawPath(p, color = outlineColor, style = Stroke(width = 1.1.dp.toPx()))
            }

            // Soft connecting journey arcs between lit cities
            if (matchedCoords.size >= 2) {
                val linePath = Path()
                matchedCoords.forEachIndexed { idx, (_, coord) ->
                    val pt = project(coord.first, coord.second)
                    if (idx == 0) linePath.moveTo(pt.x, pt.y) else linePath.lineTo(pt.x, pt.y)
                }
                drawPath(
                    linePath,
                    color = sage.copy(alpha = 0.25f),
                    style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round),
                )
            }

            // Glowing wax-seal city dots
            matchedCoords.forEach { (city, coord) ->
                val pt = project(coord.first, coord.second)
                val isSelected = selectedCity == city
                val dotColor = if (isSelected) danger else amber
                drawCircle(color = dotColor.copy(alpha = 0.22f), radius = if (isSelected) 12.dp.toPx() else 8.dp.toPx(), center = pt)
                drawCircle(color = dotColor, radius = if (isSelected) 5.dp.toPx() else 3.6.dp.toPx(), center = pt)
            }
        }

        if (litCities.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "点击下方城市印签可聚焦该城足迹 · 共内置 90+ 城离线坐标",
                style = MaterialTheme.typography.labelSmall,
                color = Shike.colors.textTertiary,
            )
        }
    }
}

private object ChinaCityCoordinates {
    // Simplified, recognizable stylized mainland China contour (lat, lon)
    val mainlandOutline: List<Pair<Double, Double>> = listOf(
        53.3 to 121.5, 50.2 to 127.5, 48.2 to 134.8, 45.0 to 133.2, 42.5 to 130.6,
        40.0 to 124.2, 38.9 to 121.6, 40.7 to 121.0, 39.0 to 117.8, 37.5 to 122.2,
        35.5 to 119.6, 33.4 to 120.7, 31.2 to 121.9, 29.5 to 121.9, 26.1 to 119.7,
        23.4 to 116.9, 22.2 to 114.2, 20.3 to 110.2, 21.5 to 108.0, 22.8 to 105.5,
        21.2 to 101.2, 24.5 to 97.8, 28.2 to 97.2, 27.9 to 88.9, 29.5 to 81.2,
        33.5 to 78.8, 36.8 to 75.2, 39.8 to 73.9, 44.5 to 80.2, 47.0 to 83.0,
        49.0 to 87.8, 45.0 to 91.0, 42.5 to 96.2, 41.8 to 103.5, 43.8 to 111.8,
        45.2 to 118.0, 49.5 to 117.5,
    )

    val taiwanOutline: List<Pair<Double, Double>> = listOf(
        25.3 to 121.5, 24.0 to 121.8, 21.9 to 120.8, 22.8 to 120.1, 24.8 to 120.9,
    )

    val hainanOutline: List<Pair<Double, Double>> = listOf(
        20.0 to 110.3, 19.2 to 110.7, 18.2 to 109.5, 19.0 to 108.6, 19.9 to 109.6,
    )

    private val coords: Map<String, Pair<Double, Double>> = mapOf(
        "北京" to (39.90 to 116.40), "上海" to (31.23 to 121.47), "广州" to (23.13 to 113.26),
        "深圳" to (22.54 to 114.06), "天津" to (39.08 to 117.20), "重庆" to (29.56 to 106.55),
        "杭州" to (30.27 to 120.15), "南京" to (32.06 to 118.80), "苏州" to (31.30 to 120.59),
        "成都" to (30.57 to 104.07), "武汉" to (30.59 to 114.31), "西安" to (34.34 to 108.94),
        "长沙" to (28.23 to 112.94), "郑州" to (34.75 to 113.62), "济南" to (36.65 to 117.12),
        "青岛" to (36.07 to 120.38), "厦门" to (24.48 to 118.09), "福州" to (26.07 to 119.30),
        "合肥" to (31.82 to 117.23), "昆明" to (25.04 to 102.71), "大理" to (25.61 to 100.27),
        "丽江" to (26.86 to 100.23), "贵阳" to (26.65 to 106.63), "南宁" to (22.82 to 108.37),
        "桂林" to (25.27 to 110.29), "海口" to (20.04 to 110.20), "三亚" to (18.25 to 109.51),
        "哈尔滨" to (45.80 to 126.53), "长春" to (43.82 to 125.32), "沈阳" to (41.80 to 123.43),
        "大连" to (38.91 to 121.61), "呼和浩特" to (40.84 to 111.75), "太原" to (37.87 to 112.55),
        "石家庄" to (38.04 to 114.51), "兰州" to (36.06 to 103.83), "西宁" to (36.62 to 101.78),
        "银川" to (38.49 to 106.23), "乌鲁木齐" to (43.83 to 87.62), "拉萨" to (29.65 to 91.17),
        "南昌" to (28.68 to 115.86), "宁波" to (29.87 to 121.54), "温州" to (27.99 to 120.70),
        "无锡" to (31.49 to 120.31), "常州" to (31.81 to 119.97), "扬州" to (32.39 to 119.41),
        "徐州" to (34.21 to 117.28), "南通" to (31.98 to 120.89), "佛山" to (23.02 to 113.12),
        "东莞" to (23.02 to 113.75), "珠海" to (22.27 to 113.58), "惠州" to (23.11 to 114.42),
        "中山" to (22.52 to 113.39), "汕头" to (23.35 to 116.68), "泉州" to (24.87 to 118.68),
        "烟台" to (37.46 to 121.45), "威海" to (37.51 to 122.12), "洛阳" to (34.62 to 112.45),
        "开封" to (34.80 to 114.31), "宜昌" to (30.69 to 111.29), "襄阳" to (32.01 to 112.12),
        "张家界" to (29.12 to 110.48), "岳阳" to (29.36 to 113.13), "绵阳" to (31.47 to 104.68),
        "乐山" to (29.55 to 103.77), "稻城" to (29.04 to 100.30), "香格里拉" to (27.83 to 99.71),
        "西双版纳" to (22.01 to 100.80), "景洪" to (22.01 to 100.80), "敦煌" to (40.14 to 94.66),
        "张掖" to (38.93 to 100.45), "喀什" to (39.47 to 75.99), "伊犁" to (43.92 to 81.32),
        "阿勒泰" to (47.85 to 88.14), "林芝" to (29.65 to 94.36), "日喀则" to (29.27 to 88.88),
        "黄山" to (29.71 to 118.34), "芜湖" to (31.35 to 118.43), "绍兴" to (30.00 to 120.58),
        "嘉兴" to (30.75 to 120.76), "湖州" to (30.89 to 120.09), "金华" to (29.08 to 119.65),
        "舟山" to (30.00 to 122.21), "台州" to (28.66 to 121.42), "景德镇" to (29.27 to 117.18),
        "九江" to (29.71 to 115.99), "赣州" to (25.83 to 114.93), "北海" to (21.48 to 109.12),
        "秦皇岛" to (39.94 to 119.60), "保定" to (38.87 to 115.46), "大同" to (40.08 to 113.30),
        "平遥" to (37.20 to 112.18), "延安" to (36.59 to 109.49), "香港" to (22.32 to 114.17),
        "澳门" to (22.20 to 113.55), "台北" to (25.03 to 121.57), "高雄" to (22.63 to 120.30),
        "台中" to (24.15 to 120.67), "花莲" to (23.99 to 121.60),
    )

    fun lookup(cityName: String): Pair<Double, Double>? {
        val clean = cityName.trim().removeSuffix("市").removeSuffix("特别行政区")
        return coords[clean] ?: coords.entries.firstOrNull { clean.contains(it.key) || it.key.contains(clean) }?.value
    }
}
