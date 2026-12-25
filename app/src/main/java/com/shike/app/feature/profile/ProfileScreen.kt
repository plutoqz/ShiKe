package com.shike.app.feature.profile

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Cake
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.shike.app.core.database.journal.LifeStageEntity
import com.shike.app.core.database.journal.UserProfileEntity
import com.shike.app.core.designsystem.PaperCard
import com.shike.app.core.designsystem.QuietTagPill
import com.shike.app.core.designsystem.Shike
import com.shike.app.core.location.DeviceLocationProvider
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.Period
import java.time.temporal.ChronoUnit

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    profile: UserProfileEntity?,
    lifeStages: List<LifeStageEntity>,
    gpsCities: List<String>,
    onSaveProfile: suspend (UserProfileEntity) -> Unit,
    onAddLifeStage: suspend (period: String, title: String, city: String, note: String) -> Unit,
    onDeleteLifeStage: suspend (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var nickname by remember(profile) { mutableStateOf(profile?.nickname.orEmpty()) }
    var gender by remember(profile) { mutableStateOf(profile?.gender ?: "SECRET") }
    var birthDate by remember(profile) { mutableStateOf(profile?.birthDate.orEmpty()) }
    var hometown by remember(profile) { mutableStateOf(profile?.hometown.orEmpty()) }
    var currentCity by remember(profile) { mutableStateOf(profile?.currentCity.orEmpty()) }
    var motto by remember(profile) { mutableStateOf(profile?.motto.orEmpty()) }
    var newCityInput by remember { mutableStateOf("") }
    var showAddStageDialog by remember { mutableStateOf(false) }

    val visitedCities = remember(profile) {
        mutableStateListOf<String>().apply {
            profile?.visitedCitiesCsv
                ?.split(",", "，", "、", "\n")
                ?.map { DeviceLocationProvider.normalizeCityName(it) }
                ?.filter { it.isNotBlank() }
                ?.distinct()
                ?.let { addAll(it) }
        }
    }

    val parsedBirth = remember(birthDate) {
        runCatching { LocalDate.parse(birthDate.trim()) }.getOrNull()
    }
    val today = remember { LocalDate.now() }
    val ageYears = remember(parsedBirth, today) {
        parsedBirth?.let { Period.between(it, today).years.takeIf { y -> y in 0..130 } }
    }
    val livedDays = remember(parsedBirth, today) {
        parsedBirth?.let { ChronoUnit.DAYS.between(it, today).takeIf { d -> d >= 0 } }
    }

    val presetCities = listOf("北京", "上海", "广州", "深圳", "杭州", "成都", "南京", "武汉", "西安", "重庆", "苏州", "厦门", "青岛", "大理")

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Shike.colors.canvas),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 16.dp, top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回", tint = Shike.colors.textSecondary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("关于我", style = MaterialTheme.typography.titleLarge, color = Shike.colors.textPrimary)
                Text("个人档案与过往人生轨迹", style = MaterialTheme.typography.labelSmall, color = Shike.colors.textSecondary)
            }
            Button(
                onClick = {
                    val trimmedBirth = birthDate.trim().takeIf { it.isNotBlank() }
                    if (trimmedBirth != null && runCatching { LocalDate.parse(trimmedBirth) }.isFailure) {
                        Toast.makeText(context, "生日格式请填 yyyy-MM-dd，例如 1998-06-15", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    scope.launch {
                        onSaveProfile(
                            UserProfileEntity(
                                id = 1,
                                nickname = nickname.trim(),
                                gender = gender,
                                birthDate = trimmedBirth,
                                hometown = DeviceLocationProvider.normalizeCityName(hometown),
                                currentCity = DeviceLocationProvider.normalizeCityName(currentCity),
                                motto = motto.trim(),
                                visitedCitiesCsv = visitedCities.distinct().joinToString(","),
                                updatedAt = System.currentTimeMillis(),
                                themeMode = profile?.themeMode ?: "SYSTEM",
                            ),
                        )
                        Toast.makeText(context, "个人档案已保存", Toast.LENGTH_SHORT).show()
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = Shike.colors.accentSage,
                    contentColor = Shike.colors.canvas,
                ),
                shape = RoundedCornerShape(20.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            ) {
                Text("保存")
            }
        }
        HorizontalDivider(thickness = 0.75.dp, color = Shike.colors.hairline)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Life baseline warm card
            item(key = "life_summary") {
                PaperCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = Shike.colors.accentAmberSoft,
                    borderColor = Shike.colors.accentAmber.copy(alpha = 0.25f),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Cake, null, tint = Shike.colors.accentAmber, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = nickname.ifBlank { "旅人" } + (ageYears?.let { " · $it 岁" } ?: ""),
                            style = MaterialTheme.typography.titleMedium,
                            color = Shike.colors.textPrimary,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    val allCitiesCount = (visitedCities + gpsCities + listOf(hometown, currentCity))
                        .map { DeviceLocationProvider.normalizeCityName(it) }
                        .filter { it.isNotBlank() }
                        .distinct().size
                    val subtitle = buildString {
                        if (livedDays != null) append("已来到这个世界 $livedDays 天 · ")
                        append("人生累计点亮 $allCitiesCount 座城市")
                    }
                    Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Shike.colors.textSecondary)
                    if (motto.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text("「$motto」", style = MaterialTheme.typography.labelMedium, color = Shike.colors.accentAmber)
                    }
                }
            }

            // Basic profile fields
            item(key = "basic_info") {
                PaperCard(modifier = Modifier.fillMaxWidth()) {
                    Text("基础信息", style = MaterialTheme.typography.titleMedium, color = Shike.colors.textPrimary)
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = nickname,
                        onValueChange = { nickname = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("称呼 / 昵称") },
                    )
                    Spacer(Modifier.height(10.dp))
                    Text("性别", style = MaterialTheme.typography.labelMedium, color = Shike.colors.textSecondary)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("MALE" to "男", "FEMALE" to "女", "SECRET" to "保密", "OTHER" to "其他").forEach { (code, label) ->
                            QuietTagPill(
                                text = label,
                                selected = gender == code,
                                onClick = { gender = code },
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = birthDate,
                        onValueChange = { birthDate = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("出生日期（yyyy-MM-dd，用于计算年龄与生日成就）") },
                        placeholder = { Text("例如 1998-06-15") },
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = hometown,
                            onValueChange = { hometown = it },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            label = { Text("家乡") },
                            placeholder = { Text("如 南京") },
                        )
                        OutlinedTextField(
                            value = currentCity,
                            onValueChange = { currentCity = it },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            label = { Text("常居城市") },
                            placeholder = { Text("如 杭州") },
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = motto,
                        onValueChange = { motto = it },
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 2,
                        label = { Text("写给当下自己的一句话") },
                        placeholder = { Text("慢一点，看清自己走过的路") },
                    )
                }
            }

            // Past visited cities
            item(key = "visited_cities") {
                PaperCard(modifier = Modifier.fillMaxWidth()) {
                    Text("已走过的城市（过往人生足迹）", style = MaterialTheme.typography.titleMedium, color = Shike.colors.textPrimary)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "补录安装拾刻之前你已经去过的城市，会与定位足迹合并计算，参与「行万里路」「时光旅人」等成就。",
                        style = MaterialTheme.typography.labelSmall,
                        color = Shike.colors.textSecondary,
                    )
                    Spacer(Modifier.height(10.dp))

                    if (visitedCities.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            visitedCities.forEach { city ->
                                QuietTagPill(
                                    text = "$city ×",
                                    selected = true,
                                    accentColor = Shike.colors.accentSage,
                                    onClick = { visitedCities.remove(city) },
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = newCityInput,
                            onValueChange = { newCityInput = it },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            placeholder = { Text("输入城市名，如 大理") },
                        )
                        Spacer(Modifier.width(8.dp))
                        TextButton(onClick = {
                            val normalized = DeviceLocationProvider.normalizeCityName(newCityInput)
                            if (normalized.isNotBlank() && normalized !in visitedCities) {
                                visitedCities.add(normalized)
                            }
                            newCityInput = ""
                        }) {
                            Text("添加", color = Shike.colors.accentSage)
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Text("快捷点选", style = MaterialTheme.typography.labelSmall, color = Shike.colors.textTertiary)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        presetCities.filter { it !in visitedCities }.forEach { city ->
                            QuietTagPill(
                                text = "+ $city",
                                onClick = { visitedCities.add(city) },
                            )
                        }
                    }
                }
            }

            // Past life stages timeline
            item(key = "stages_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("过往人生阶段", style = MaterialTheme.typography.titleLarge, color = Shike.colors.textPrimary)
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { showAddStageDialog = true }) {
                        Icon(Icons.Outlined.Add, null, modifier = Modifier.size(16.dp), tint = Shike.colors.accentAmber)
                        Spacer(Modifier.width(4.dp))
                        Text("添一段", color = Shike.colors.accentAmber)
                    }
                }
            }

            if (lifeStages.isEmpty()) {
                item(key = "stages_empty") {
                    PaperCard(modifier = Modifier.fillMaxWidth(), onClick = { showAddStageDialog = true }) {
                        Text(
                            "例如「2018-2022 · 大学时光 · 南京」「2023-至今 · 独自生活 · 杭州」，把过去的重要章节轻轻串成线。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Shike.colors.textSecondary,
                        )
                    }
                }
            } else {
                items(lifeStages, key = { it.id }) { stage ->
                    PaperCard(modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stage.period + (stage.city.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Shike.colors.accentAmber,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(stage.title, style = MaterialTheme.typography.titleMedium, color = Shike.colors.textPrimary)
                                if (stage.note.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(stage.note, style = MaterialTheme.typography.bodyMedium, color = Shike.colors.textSecondary)
                                }
                            }
                            IconButton(onClick = { scope.launch { onDeleteLifeStage(stage.id) } }) {
                                Icon(
                                    Icons.Outlined.DeleteOutline,
                                    contentDescription = "删除",
                                    tint = Shike.colors.textTertiary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    if (showAddStageDialog) {
        var period by remember { mutableStateOf("") }
        var title by remember { mutableStateOf("") }
        var city by remember { mutableStateOf("") }
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddStageDialog = false },
            containerColor = Shike.colors.surfaceElevated,
            title = { Text("添加过往人生阶段", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = period,
                        onValueChange = { period = it },
                        singleLine = true,
                        label = { Text("时间段") },
                        placeholder = { Text("如 2019 - 2023") },
                    )
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        singleLine = true,
                        label = { Text("阶段标题") },
                        placeholder = { Text("如 大学四年 / 第一份工作") },
                    )
                    OutlinedTextField(
                        value = city,
                        onValueChange = { city = it },
                        singleLine = true,
                        label = { Text("所在城市（可选）") },
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        maxLines = 3,
                        label = { Text("几句回忆（可选）") },
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = period.isNotBlank() && title.isNotBlank(),
                    onClick = {
                        scope.launch {
                            onAddLifeStage(period, title, city, note)
                            showAddStageDialog = false
                        }
                    },
                ) { Text("记下", color = Shike.colors.accentAmber) }
            },
            dismissButton = {
                TextButton(onClick = { showAddStageDialog = false }) {
                    Text("取消", color = Shike.colors.textSecondary)
                }
            },
        )
    }
}
