package com.shike.app.feature.reflect.footprints

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.shike.app.core.database.journal.PlaceVisitEntity
import com.shike.app.core.database.journal.TrackSessionEntity
import com.shike.app.core.designsystem.PaperCard
import com.shike.app.core.designsystem.QuietTagPill
import com.shike.app.core.designsystem.Shike
import com.shike.app.core.location.ActiveWalkState
import com.shike.app.core.location.DeviceLocationProvider
import com.shike.app.core.location.ResolvedLocation
import com.shike.app.core.location.TrackPoint
import com.shike.app.feature.reflect.OfflineChinaFootprintMap
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dateTimeShortFormatter = DateTimeFormatter.ofPattern("MM月dd日 HH:mm", Locale.CHINA)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FootprintsSubTab(
    allLitCities: List<String>,
    placeVisits: List<PlaceVisitEntity>,
    trackSessions: List<TrackSessionEntity>,
    activeWalkState: ActiveWalkState,
    onCheckInCurrentLocation: suspend () -> Result<ResolvedLocation>,
    onStartWalkTrack: () -> Unit,
    onStopWalkTrack: () -> Unit,
    onDeletePlaceVisit: suspend (String) -> Unit,
    onDeleteTrackSession: suspend (String) -> Unit,
    onOpenProfile: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val gson = remember { Gson() }
    val pointListType = remember { object : TypeToken<List<TrackPoint>>() {}.type }

    var isCheckingIn by remember { mutableStateOf(false) }
    var pendingAction by remember { mutableStateOf<String?>(null) }
    var selectedTrackId by remember(trackSessions) { mutableStateOf(trackSessions.firstOrNull()?.id) }
    var selectedCity by remember { mutableStateOf<String?>(null) }

    val filteredVisits = remember(placeVisits, selectedCity) {
        if (selectedCity == null) placeVisits
        else placeVisits.filter {
            DeviceLocationProvider.normalizeCityName(it.city) == selectedCity ||
                it.placeName.contains(selectedCity.orEmpty())
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        val hasLoc = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (!hasLoc) {
            Toast.makeText(context, "需要定位权限才能记录真实足迹", Toast.LENGTH_SHORT).show()
            pendingAction = null
            return@rememberLauncherForActivityResult
        }
        when (pendingAction) {
            "CHECK_IN" -> {
                isCheckingIn = true
                scope.launch {
                    val res = onCheckInCurrentLocation()
                    res.onSuccess { loc ->
                        Toast.makeText(context, "已记下足迹：${loc.placeName}", Toast.LENGTH_SHORT).show()
                    }.onFailure { err ->
                        Toast.makeText(context, err.message ?: "定位失败", Toast.LENGTH_SHORT).show()
                    }
                    isCheckingIn = false
                }
            }
            "WALK" -> onStartWalkTrack()
        }
        pendingAction = null
    }

    fun requestLocationPermsAndRun(action: String) {
        pendingAction = action
        val perms = buildList {
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
            if (action == "WALK" && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        permLauncher.launch(perms.toTypedArray())
    }

    val selectedTrack = remember(trackSessions, selectedTrackId) {
        trackSessions.firstOrNull { it.id == selectedTrackId } ?: trackSessions.firstOrNull()
    }
    val canvasPoints: List<TrackPoint> = remember(activeWalkState, selectedTrack) {
        when {
            activeWalkState.isRecording && activeWalkState.points.isNotEmpty() -> activeWalkState.points
            selectedTrack != null -> runCatching {
                gson.fromJson<List<TrackPoint>>(selectedTrack.pointsJson, pointListType) ?: emptyList()
            }.getOrDefault(emptyList())
            else -> emptyList()
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "walk_ctrl") {
            PaperCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = if (activeWalkState.isRecording) Shike.colors.accentSageSoft else Shike.colors.surfaceElevated,
                borderColor = if (activeWalkState.isRecording) Shike.colors.accentSage.copy(alpha = 0.45f) else Shike.colors.hairline,
            ) {
                if (activeWalkState.isRecording) {
                    val distText = formatDistance(activeWalkState.distanceMeters)
                    Text("● 正在记录漫步轨迹", style = MaterialTheme.typography.labelMedium, color = Shike.colors.accentSage)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "已行 $distText · 采集 ${activeWalkState.points.size} 个坐标点",
                        style = MaterialTheme.typography.titleMedium,
                        color = Shike.colors.textPrimary,
                    )
                    if (activeWalkState.currentPlace.isNotBlank()) {
                        Text(activeWalkState.currentPlace, style = MaterialTheme.typography.labelSmall, color = Shike.colors.textSecondary)
                    }
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = onStopWalkTrack,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Shike.colors.danger,
                            contentColor = Shike.colors.canvas,
                        ),
                        shape = RoundedCornerShape(20.dp),
                    ) {
                        Icon(Icons.Outlined.Stop, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("结束并保存轨迹")
                    }
                } else {
                    Text("行动轨迹与足迹", style = MaterialTheme.typography.titleMedium, color = Shike.colors.textPrimary)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "散步或出行时开启「漫步轨迹」，或随时一键定位记下此刻身处之处。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Shike.colors.textSecondary,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { requestLocationPermsAndRun("WALK") },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Shike.colors.accentSage,
                                contentColor = Shike.colors.canvas,
                            ),
                            shape = RoundedCornerShape(20.dp),
                        ) {
                            Icon(Icons.Outlined.PlayArrow, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("开启漫步轨迹")
                        }
                        OutlinedButton(
                            onClick = { if (!isCheckingIn) requestLocationPermsAndRun("CHECK_IN") },
                            shape = RoundedCornerShape(20.dp),
                        ) {
                            if (isCheckingIn) {
                                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 1.6.dp)
                            } else {
                                Icon(Icons.Outlined.MyLocation, null, modifier = Modifier.size(16.dp), tint = Shike.colors.accentSage)
                            }
                            Spacer(Modifier.width(6.dp))
                            Text(if (isCheckingIn) "定位中…" else "此刻打卡", color = Shike.colors.accentSage)
                        }
                    }
                }
            }
        }

        item(key = "china_map") {
            OfflineChinaFootprintMap(
                litCities = allLitCities,
                selectedCity = selectedCity,
                onSelectCity = { selectedCity = it },
            )
        }

        item(key = "cities") {
            PaperCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "已点亮城市（${allLitCities.size}）",
                        style = MaterialTheme.typography.titleMedium,
                        color = Shike.colors.textPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onOpenProfile, contentPadding = PaddingValues(horizontal = 6.dp)) {
                        Text("补录过往", style = MaterialTheme.typography.labelMedium, color = Shike.colors.accentSage)
                    }
                }
                if (allLitCities.isEmpty()) {
                    Text(
                        "定位打卡或在「关于我」中补录你过去走过的城市，点亮山河版图。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Shike.colors.textSecondary,
                    )
                } else {
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        allLitCities.forEach { city ->
                            QuietTagPill(
                                text = city,
                                selected = selectedCity == city,
                                accentColor = Shike.colors.accentAmber,
                                softColor = Shike.colors.accentAmberSoft,
                                onClick = { selectedCity = if (selectedCity == city) null else city },
                            )
                        }
                    }
                }
            }
        }

        if (canvasPoints.isNotEmpty() || filteredVisits.isNotEmpty()) {
            item(key = "paper_map") {
                PaperTrajectoryCanvas(
                    trackPoints = canvasPoints,
                    visits = filteredVisits,
                    caption = when {
                        activeWalkState.isRecording -> "实时漫步路线预览"
                        selectedTrack != null -> "${selectedTrack.title} · ${formatDistance(selectedTrack.distanceMeters)}"
                        else -> "已记录 ${filteredVisits.size} 处停留足迹"
                    },
                )
            }
        }

        if (trackSessions.isNotEmpty()) {
            item(key = "tracks_hdr") {
                Text("漫步轨迹（${trackSessions.size}）", style = MaterialTheme.typography.labelMedium, color = Shike.colors.textSecondary)
            }
            items(trackSessions, key = { "trk_${it.id}" }) { track ->
                val timeStr = remember(track.startedAt) {
                    Instant.ofEpochMilli(track.startedAt).atZone(ZoneId.systemDefault()).format(dateTimeShortFormatter)
                }
                val isSelected = selectedTrack?.id == track.id
                PaperCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = if (isSelected) Shike.colors.accentSage.copy(alpha = 0.6f) else Shike.colors.hairline,
                    onClick = { selectedTrackId = track.id },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(track.title, style = MaterialTheme.typography.titleMedium, color = Shike.colors.textPrimary)
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = "$timeStr · ${formatDistance(track.distanceMeters)} · ${track.pointCount} 个坐标点",
                                style = MaterialTheme.typography.labelSmall,
                                color = Shike.colors.textSecondary,
                            )
                        }
                        IconButton(onClick = { scope.launch { onDeleteTrackSession(track.id) } }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Outlined.DeleteOutline, "删除", tint = Shike.colors.textTertiary, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        if (filteredVisits.isNotEmpty()) {
            item(key = "visits_hdr") {
                Text(
                    text = if (selectedCity != null) "$selectedCity · 停留足迹（${filteredVisits.size}）" else "停留足迹（${filteredVisits.size}）",
                    style = MaterialTheme.typography.labelMedium,
                    color = Shike.colors.textSecondary,
                )
            }
            items(filteredVisits.take(20), key = { "visit_${it.id}" }) { visit ->
                val timeStr = remember(visit.visitedAt) {
                    Instant.ofEpochMilli(visit.visitedAt).atZone(ZoneId.systemDefault()).format(dateTimeShortFormatter)
                }
                PaperCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Place, null, tint = Shike.colors.accentSage, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(visit.placeName, style = MaterialTheme.typography.bodyMedium, color = Shike.colors.textPrimary)
                            Text(timeStr, style = MaterialTheme.typography.labelSmall, color = Shike.colors.textTertiary)
                        }
                        IconButton(onClick = { scope.launch { onDeletePlaceVisit(visit.id) } }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Outlined.DeleteOutline, "删除", tint = Shike.colors.textTertiary, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun PaperTrajectoryCanvas(
    trackPoints: List<TrackPoint>,
    visits: List<PlaceVisitEntity>,
    caption: String,
) {
    val gridColor = Shike.colors.hairline
    val routeColor = Shike.colors.accentSage
    val pinColor = Shike.colors.accentAmber

    PaperCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = Shike.colors.surfaceElevated,
        contentPadding = PaddingValues(14.dp),
    ) {
        Text(caption, style = MaterialTheme.typography.labelMedium, color = Shike.colors.textSecondary)
        Spacer(Modifier.height(10.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Shike.colors.surface),
        ) {
            val cols = 6
            val rows = 4
            for (i in 1 until cols) {
                val x = size.width * i / cols
                drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
            }
            for (j in 1 until rows) {
                val y = size.height * j / rows
                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
            }

            val allCoords = if (trackPoints.isNotEmpty()) {
                trackPoints.map { it.lat to it.lng }
            } else {
                visits.map { it.latitude to it.longitude }
            }
            if (allCoords.isEmpty()) return@Canvas

            val minLat = allCoords.minOf { it.first }
            val maxLat = allCoords.maxOf { it.first }
            val minLng = allCoords.minOf { it.second }
            val maxLng = allCoords.maxOf { it.second }
            val latSpan = (maxLat - minLat).coerceAtLeast(0.0005)
            val lngSpan = (maxLng - minLng).coerceAtLeast(0.0005)
            val pad = 24.dp.toPx()
            val drawW = (size.width - pad * 2).coerceAtLeast(1f)
            val drawH = (size.height - pad * 2).coerceAtLeast(1f)

            fun toOffset(lat: Double, lng: Double): Offset {
                val nx = ((lng - minLng) / lngSpan).toFloat().coerceIn(0f, 1f)
                val ny = (1.0 - (lat - minLat) / latSpan).toFloat().coerceIn(0f, 1f)
                return Offset(pad + nx * drawW, pad + ny * drawH)
            }

            if (trackPoints.size >= 2) {
                val path = Path()
                trackPoints.forEachIndexed { idx, pt ->
                    val o = toOffset(pt.lat, pt.lng)
                    if (idx == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y)
                }
                drawPath(
                    path = path,
                    color = routeColor,
                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
                val startO = toOffset(trackPoints.first().lat, trackPoints.first().lng)
                val endO = toOffset(trackPoints.last().lat, trackPoints.last().lng)
                drawCircle(color = routeColor.copy(alpha = 0.25f), radius = 10.dp.toPx(), center = startO)
                drawCircle(color = routeColor, radius = 4.5.dp.toPx(), center = startO)
                drawCircle(color = pinColor.copy(alpha = 0.25f), radius = 11.dp.toPx(), center = endO)
                drawCircle(color = pinColor, radius = 5.dp.toPx(), center = endO)
            } else {
                allCoords.forEach { (lat, lng) ->
                    val o = toOffset(lat, lng)
                    drawCircle(color = pinColor.copy(alpha = 0.22f), radius = 10.dp.toPx(), center = o)
                    drawCircle(color = pinColor, radius = 4.5.dp.toPx(), center = o)
                }
            }
        }
    }
}

private fun formatDistance(meters: Double): String = if (meters >= 1000) {
    String.format(Locale.US, "%.2f 公里", meters / 1000.0)
} else {
    "${meters.toInt()} 米"
}
