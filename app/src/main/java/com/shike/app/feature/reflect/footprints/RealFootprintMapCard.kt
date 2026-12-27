package com.shike.app.feature.reflect.footprints

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.view.MotionEvent
import android.view.View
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.shike.app.core.database.journal.MomentWithDetails
import com.shike.app.core.database.journal.PlaceVisitEntity
import com.shike.app.core.designsystem.PaperCard
import com.shike.app.core.designsystem.QuietTagPill
import com.shike.app.core.designsystem.Shike
import com.shike.app.core.location.DeviceLocationProvider
import com.shike.app.core.location.GeoCoordinateDatabase
import com.shike.app.core.location.GeoCoordinateTransform
import com.shike.app.core.location.TrackPoint
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.util.MapTileIndex
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class FootprintMapLayer(
    val label: String,
    val usesGcj02: Boolean,
) {
    AMAP_STANDARD("标准", usesGcj02 = true),
    CARTO_PAPER("素笺", usesGcj02 = false),
    AMAP_SATELLITE("卫星", usesGcj02 = true),
}

sealed interface MapFocusTarget {
    data object FitAll : MapFocusTarget
    data class City(val cityName: String) : MapFocusTarget
    data class Point(val lat: Double, val lng: Double, val label: String, val zoom: Double = 15.8) : MapFocusTarget
    data class Track(val trackId: String) : MapFocusTarget
}

private data class MapPinCallout(
    val badge: String,
    val title: String,
    val subtitle: String,
    val coordLabel: String,
    val accent: Color,
)

private val mapPinTimeFormatter = DateTimeFormatter.ofPattern("yyyy年MM月dd日 HH:mm", Locale.CHINA)

@Composable
internal fun RealFootprintMapCard(
    litCities: List<String>,
    placeVisits: List<PlaceVisitEntity>,
    geotaggedMoments: List<MomentWithDetails>,
    highlightedTrackPoints: List<TrackPoint>,
    highlightedTrackLabel: String?,
    selectedCity: String?,
    focusTarget: MapFocusTarget,
    focusNonce: Int,
    onSelectCity: (String?) -> Unit,
    onResetToAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var activeLayer by remember { mutableStateOf(FootprintMapLayer.AMAP_STANDARD) }
    var fullScreenOpen by remember { mutableStateOf(false) }
    var localRefocusNonce by remember { mutableIntStateOf(0) }

    val totalPinnedCount = placeVisits.size + geotaggedMoments.size
    val subtitle = buildString {
        append("已点亮 ${litCities.size} 城")
        if (totalPinnedCount > 0) append(" · $totalPinnedCount 处坐标足迹")
        if (!highlightedTrackLabel.isNullOrBlank()) append(" · $highlightedTrackLabel")
    }

    PaperCard(
        modifier = modifier.fillMaxWidth(),
        containerColor = Shike.colors.surfaceElevated,
        contentPadding = PaddingValues(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "山河足迹图",
                    style = MaterialTheme.typography.titleMedium,
                    color = Shike.colors.textPrimary,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = Shike.colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (selectedCity != null) {
                QuietTagPill(
                    text = "$selectedCity ×",
                    selected = true,
                    accentColor = Shike.colors.accentAmber,
                    onClick = { onSelectCity(null) },
                )
                Spacer(Modifier.width(4.dp))
            }
            IconButton(
                onClick = {
                    onResetToAll()
                    localRefocusNonce++
                },
                modifier = Modifier.size(32.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.CenterFocusStrong,
                    contentDescription = "全景聚焦",
                    tint = Shike.colors.textSecondary,
                    modifier = Modifier.size(18.dp),
                )
            }
            IconButton(
                onClick = { fullScreenOpen = true },
                modifier = Modifier.size(32.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Fullscreen,
                    contentDescription = "全屏地图",
                    tint = Shike.colors.accentSage,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.Layers,
                contentDescription = null,
                tint = Shike.colors.textTertiary,
                modifier = Modifier.size(14.dp),
            )
            FootprintMapLayer.entries.forEach { layer ->
                QuietTagPill(
                    text = layer.label,
                    selected = activeLayer == layer,
                    accentColor = Shike.colors.accentSage,
                    softColor = Shike.colors.surface,
                    onClick = { activeLayer = layer },
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(272.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Shike.colors.surface),
        ) {
            InteractiveOsmMapViewport(
                layer = activeLayer,
                litCities = litCities,
                placeVisits = placeVisits,
                geotaggedMoments = geotaggedMoments,
                highlightedTrackPoints = highlightedTrackPoints,
                selectedCity = selectedCity,
                focusTarget = focusTarget,
                focusNonce = focusNonce + localRefocusNonce,
                disallowParentScroll = true,
                onCityMarkerClick = onSelectCity,
                modifier = Modifier.fillMaxSize(),
            )
        }

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MapLegendDot(color = Shike.colors.accentAmber, label = "城市")
            MapLegendDot(color = Shike.colors.accentSage, label = "打卡 / 轨迹")
            MapLegendDot(color = Shike.colors.accentVault, label = "随记地点")
            Spacer(Modifier.weight(1f))
            Text(
                text = "双指缩放 · 点击标点查看",
                style = MaterialTheme.typography.labelSmall,
                color = Shike.colors.textTertiary,
            )
        }
    }

    if (fullScreenOpen) {
        FullScreenFootprintMapDialog(
            initialLayer = activeLayer,
            onLayerChange = { activeLayer = it },
            litCities = litCities,
            placeVisits = placeVisits,
            geotaggedMoments = geotaggedMoments,
            highlightedTrackPoints = highlightedTrackPoints,
            selectedCity = selectedCity,
            focusTarget = focusTarget,
            focusNonce = focusNonce + localRefocusNonce,
            onSelectCity = onSelectCity,
            onDismiss = { fullScreenOpen = false },
        )
    }
}

@Composable
private fun FullScreenFootprintMapDialog(
    initialLayer: FootprintMapLayer,
    onLayerChange: (FootprintMapLayer) -> Unit,
    litCities: List<String>,
    placeVisits: List<PlaceVisitEntity>,
    geotaggedMoments: List<MomentWithDetails>,
    highlightedTrackPoints: List<TrackPoint>,
    selectedCity: String?,
    focusTarget: MapFocusTarget,
    focusNonce: Int,
    onSelectCity: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var layer by remember(initialLayer) { mutableStateOf(initialLayer) }
    var resetCounter by remember { mutableIntStateOf(0) }
    var currentFocus by remember(focusTarget) { mutableStateOf(focusTarget) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Shike.colors.canvas),
        ) {
            InteractiveOsmMapViewport(
                layer = layer,
                litCities = litCities,
                placeVisits = placeVisits,
                geotaggedMoments = geotaggedMoments,
                highlightedTrackPoints = highlightedTrackPoints,
                selectedCity = selectedCity,
                focusTarget = currentFocus,
                focusNonce = focusNonce + resetCounter,
                disallowParentScroll = false,
                onCityMarkerClick = onSelectCity,
                modifier = Modifier.fillMaxSize(),
            )

            // Floating top toolbar
            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = Shike.colors.surfaceElevated.copy(alpha = 0.94f),
                shadowElevation = 2.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FootprintMapLayer.entries.forEach { candidate ->
                        QuietTagPill(
                            text = candidate.label,
                            selected = layer == candidate,
                            accentColor = Shike.colors.accentSage,
                            softColor = Shike.colors.surface,
                            onClick = {
                                layer = candidate
                                onLayerChange(candidate)
                            },
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    IconButton(
                        onClick = {
                            currentFocus = MapFocusTarget.FitAll
                            resetCounter++
                        },
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CenterFocusStrong,
                            contentDescription = "全景",
                            tint = Shike.colors.textSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FullscreenExit,
                            contentDescription = "退出全屏",
                            tint = Shike.colors.textPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@SuppressLint("ClickableViewAccessibility")
@Composable
private fun InteractiveOsmMapViewport(
    layer: FootprintMapLayer,
    litCities: List<String>,
    placeVisits: List<PlaceVisitEntity>,
    geotaggedMoments: List<MomentWithDetails>,
    highlightedTrackPoints: List<TrackPoint>,
    selectedCity: String?,
    focusTarget: MapFocusTarget,
    focusNonce: Int,
    disallowParentScroll: Boolean,
    onCityMarkerClick: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isDarkTheme = Shike.colors.canvas.luminance() < 0.35f

    val amberColor = Shike.colors.accentAmber
    val sageColor = Shike.colors.accentSage
    val vaultColor = Shike.colors.accentVault
    val dangerColor = Shike.colors.danger
    val canvasColor = Shike.colors.canvas

    var activeCallout by remember { mutableStateOf<MapPinCallout?>(null) }

    val mapView = remember {
        MapView(context).apply {
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            isTilesScaledToDpi = true
            minZoomLevel = 3.0
            maxZoomLevel = 18.0
            controller.setZoom(4.2)
            controller.setCenter(GeoPoint(35.0, 105.0))
            if (disallowParentScroll) {
                setOnTouchListener { v, event ->
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN,
                        MotionEvent.ACTION_POINTER_DOWN,
                        MotionEvent.ACTION_MOVE,
                        -> v.parent?.requestDisallowInterceptTouchEvent(true)

                        MotionEvent.ACTION_UP,
                        MotionEvent.ACTION_CANCEL,
                        -> v.parent?.requestDisallowInterceptTouchEvent(false)
                    }
                    false
                }
            }
        }
    }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        mapView.onResume()
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onPause()
            mapView.onDetach()
        }
    }

    val renderHolder = remember { MapRenderHolder() }

    // Build stable data signature to avoid redundant overlay rebuilds during map pan/zoom
    val dataSignature = remember(
        layer,
        isDarkTheme,
        litCities,
        placeVisits,
        geotaggedMoments,
        highlightedTrackPoints,
        selectedCity,
    ) {
        listOf(
            layer.name,
            isDarkTheme,
            litCities,
            placeVisits.map { Triple(it.id, it.latitude, it.longitude) },
            geotaggedMoments.map { Triple(it.moment.id, it.moment.latitude, it.moment.longitude) },
            highlightedTrackPoints.size,
            highlightedTrackPoints.firstOrNull(),
            highlightedTrackPoints.lastOrNull(),
            selectedCity,
        ).hashCode()
    }

    Box(modifier = modifier) {
        AndroidView(
            factory = { mapView },
            modifier = Modifier.fillMaxSize(),
            update = { view ->
                val tileSourceKey = "${layer.name}_$isDarkTheme"
                if (renderHolder.lastTileSourceKey != tileSourceKey) {
                    renderHolder.lastTileSourceKey = tileSourceKey
                    view.setTileSource(buildTileSource(layer, isDarkTheme))
                    applyDarkTintIfNeeded(view, layer, isDarkTheme)
                }

                val usesGcj02 = layer.usesGcj02
                fun toGeoPoint(lat: Double, lng: Double): GeoPoint {
                    val (dLat, dLng) = GeoCoordinateTransform.toDisplayCoordinate(lat, lng, usesGcj02)
                    return GeoPoint(dLat, dLng)
                }

                if (renderHolder.lastDataSignature != dataSignature) {
                    renderHolder.lastDataSignature = dataSignature
                    view.overlays.clear()

                    val density = context.resources.displayMetrics.density
                    val cityPinNormal = createCircleMarkerDrawable(
                        context = context,
                        fillArgb = amberColor.toArgb(),
                        ringArgb = canvasColor.toArgb(),
                        radiusDp = 6.5f,
                        haloDp = 12f,
                    )
                    val cityPinSelected = createCircleMarkerDrawable(
                        context = context,
                        fillArgb = dangerColor.toArgb(),
                        ringArgb = canvasColor.toArgb(),
                        radiusDp = 8.5f,
                        haloDp = 16f,
                    )
                    val visitPinIcon = createTeardropPinDrawable(
                        context = context,
                        fillArgb = sageColor.toArgb(),
                        innerArgb = canvasColor.toArgb(),
                    )
                    val momentPinIcon = createCircleMarkerDrawable(
                        context = context,
                        fillArgb = vaultColor.toArgb(),
                        ringArgb = canvasColor.toArgb(),
                        radiusDp = 6f,
                        haloDp = 10f,
                    )
                    val trackStartIcon = createCircleMarkerDrawable(
                        context = context,
                        fillArgb = sageColor.toArgb(),
                        ringArgb = canvasColor.toArgb(),
                        radiusDp = 5.5f,
                        haloDp = 10f,
                    )
                    val trackEndIcon = createCircleMarkerDrawable(
                        context = context,
                        fillArgb = amberColor.toArgb(),
                        ringArgb = canvasColor.toArgb(),
                        radiusDp = 6f,
                        haloDp = 11f,
                    )

                    // 1. Highlighted walk track polyline
                    if (highlightedTrackPoints.size >= 2) {
                        val trackGeoPoints = highlightedTrackPoints.map { pt -> toGeoPoint(pt.lat, pt.lng) }
                        val polyline = Polyline(view).apply {
                            setPoints(trackGeoPoints)
                            outlinePaint.color = sageColor.toArgb()
                            outlinePaint.strokeWidth = 4.5f * density
                            outlinePaint.strokeCap = Paint.Cap.ROUND
                            outlinePaint.strokeJoin = Paint.Join.ROUND
                            outlinePaint.isAntiAlias = true
                        }
                        view.overlays.add(polyline)

                        val startPt = highlightedTrackPoints.first()
                        val endPt = highlightedTrackPoints.last()
                        view.overlays.add(
                            Marker(view).apply {
                                position = trackGeoPoints.first()
                                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                                icon = trackStartIcon
                                infoWindow = null
                                setOnMarkerClickListener { _, _ ->
                                    activeCallout = MapPinCallout(
                                        badge = "漫步起点",
                                        title = "轨迹起点",
                                        subtitle = "共采集 ${highlightedTrackPoints.size} 个高精度 GPS 坐标点",
                                        coordLabel = DeviceLocationProvider.formatCoordinates(startPt.lat, startPt.lng),
                                        accent = sageColor,
                                    )
                                    true
                                }
                            },
                        )
                        view.overlays.add(
                            Marker(view).apply {
                                position = trackGeoPoints.last()
                                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                                icon = trackEndIcon
                                infoWindow = null
                                setOnMarkerClickListener { _, _ ->
                                    activeCallout = MapPinCallout(
                                        badge = "漫步终点",
                                        title = "轨迹终点",
                                        subtitle = "共采集 ${highlightedTrackPoints.size} 个高精度 GPS 坐标点",
                                        coordLabel = DeviceLocationProvider.formatCoordinates(endPt.lat, endPt.lng),
                                        accent = amberColor,
                                    )
                                    true
                                }
                            },
                        )
                    }

                    // 2. Lit cities markers (prefer actual recorded GPS center when available)
                    val cityGpsFallback = placeVisits
                        .filter { it.city.isNotBlank() }
                        .groupBy { DeviceLocationProvider.normalizeCityName(it.city) }
                        .mapValues { (_, list) ->
                            list.map { it.latitude }.average() to list.map { it.longitude }.average()
                        }

                    litCities.forEach { city ->
                        val norm = DeviceLocationProvider.normalizeCityName(city)
                        val coord = cityGpsFallback[norm] ?: GeoCoordinateDatabase.lookup(norm) ?: return@forEach
                        val isSelected = selectedCity == city
                        val visitCountInCity = placeVisits.count {
                            DeviceLocationProvider.normalizeCityName(it.city) == norm || it.placeName.contains(norm)
                        }
                        view.overlays.add(
                            Marker(view).apply {
                                position = toGeoPoint(coord.first, coord.second)
                                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                                icon = if (isSelected) cityPinSelected else cityPinNormal
                                infoWindow = null
                                setOnMarkerClickListener { _, _ ->
                                    onCityMarkerClick(if (isSelected) null else city)
                                    activeCallout = MapPinCallout(
                                        badge = "已点亮城市",
                                        title = city,
                                        subtitle = if (visitCountInCity > 0) {
                                            "在此留下 $visitCountInCity 条定位足迹"
                                        } else {
                                            "来自个人档案的人生足迹城市"
                                        },
                                        coordLabel = DeviceLocationProvider.formatCoordinates(coord.first, coord.second),
                                        accent = amberColor,
                                    )
                                    true
                                }
                            },
                        )
                    }

                    // 3. Geotagged journal moments
                    geotaggedMoments.forEach { detail ->
                        val lat = detail.moment.latitude ?: return@forEach
                        val lng = detail.moment.longitude ?: return@forEach
                        val place = detail.moment.placeName?.takeIf { it.isNotBlank() } ?: "随记地点"
                        val snippet = detail.moment.content.take(42).ifBlank { "带坐标的时光记录" }
                        view.overlays.add(
                            Marker(view).apply {
                                position = toGeoPoint(lat, lng)
                                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                                icon = momentPinIcon
                                infoWindow = null
                                setOnMarkerClickListener { _, _ ->
                                    activeCallout = MapPinCallout(
                                        badge = "随记地点 · ${detail.moment.dateKey}",
                                        title = place,
                                        subtitle = snippet,
                                        coordLabel = DeviceLocationProvider.formatCoordinates(lat, lng),
                                        accent = vaultColor,
                                    )
                                    true
                                }
                            },
                        )
                    }

                    // 4. Exact GPS place check-in visits (topmost for easy tapping)
                    placeVisits.forEach { visit ->
                        val timeText = Instant.ofEpochMilli(visit.visitedAt)
                            .atZone(ZoneId.systemDefault())
                            .format(mapPinTimeFormatter)
                        view.overlays.add(
                            Marker(view).apply {
                                position = toGeoPoint(visit.latitude, visit.longitude)
                                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                                icon = visitPinIcon
                                infoWindow = null
                                setOnMarkerClickListener { _, _ ->
                                    activeCallout = MapPinCallout(
                                        badge = "停留足迹",
                                        title = visit.placeName,
                                        subtitle = timeText,
                                        coordLabel = DeviceLocationProvider.formatCoordinates(visit.latitude, visit.longitude),
                                        accent = sageColor,
                                    )
                                    true
                                }
                            },
                        )
                    }

                    view.invalidate()
                }

                // Move camera only when focus target or nonce changes (or on first data load)
                val focusKey = Pair(focusTarget, focusNonce)
                if (renderHolder.lastFocusKey != focusKey || !renderHolder.hasInitialCameraFit) {
                    renderHolder.lastFocusKey = focusKey
                    renderHolder.hasInitialCameraFit = true
                    applyCameraFocus(
                        mapView = view,
                        focusTarget = focusTarget,
                        litCities = litCities,
                        placeVisits = placeVisits,
                        geotaggedMoments = geotaggedMoments,
                        highlightedTrackPoints = highlightedTrackPoints,
                        usesGcj02 = usesGcj02,
                    )
                }
            },
        )

        // Floating Compose callout card on marker tap
        activeCallout?.let { callout ->
            PaperCard(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .let { if (!disallowParentScroll) it.navigationBarsPadding() else it }
                    .padding(10.dp)
                    .fillMaxWidth(),
                containerColor = Shike.colors.surfaceElevated.copy(alpha = 0.96f),
                borderColor = callout.accent.copy(alpha = 0.45f),
                cornerRadius = 12.dp,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Row(verticalAlignment = Alignment.Top) {
                    Icon(
                        imageVector = Icons.Outlined.Place,
                        contentDescription = null,
                        tint = callout.accent,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(16.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = callout.badge,
                            style = MaterialTheme.typography.labelSmall,
                            color = callout.accent,
                        )
                        Text(
                            text = callout.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = Shike.colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = callout.subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = Shike.colors.textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = callout.coordLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = Shike.colors.textTertiary,
                        )
                    }
                    IconButton(
                        onClick = { activeCallout = null },
                        modifier = Modifier.size(24.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "关闭",
                            tint = Shike.colors.textTertiary,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MapLegendDot(
    color: Color,
    label: String,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(RoundedCornerShape(50))
                .background(color),
        )
        Spacer(Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = Shike.colors.textSecondary)
    }
}

private class MapRenderHolder {
    var lastTileSourceKey: String? = null
    var lastDataSignature: Int = 0
    var lastFocusKey: Pair<MapFocusTarget, Int>? = null
    var hasInitialCameraFit: Boolean = false
}

private fun applyCameraFocus(
    mapView: MapView,
    focusTarget: MapFocusTarget,
    litCities: List<String>,
    placeVisits: List<PlaceVisitEntity>,
    geotaggedMoments: List<MomentWithDetails>,
    highlightedTrackPoints: List<TrackPoint>,
    usesGcj02: Boolean,
) {
    fun toGeo(lat: Double, lng: Double): GeoPoint {
        val (dLat, dLng) = GeoCoordinateTransform.toDisplayCoordinate(lat, lng, usesGcj02)
        return GeoPoint(dLat, dLng)
    }

    val pointsToFrame: List<GeoPoint>
    var singlePointZoom = 11.5

    when (focusTarget) {
        is MapFocusTarget.Point -> {
            pointsToFrame = listOf(toGeo(focusTarget.lat, focusTarget.lng))
            singlePointZoom = focusTarget.zoom
        }

        is MapFocusTarget.Track -> {
            pointsToFrame = highlightedTrackPoints.map { toGeo(it.lat, it.lng) }
            singlePointZoom = 15.8
        }

        is MapFocusTarget.City -> {
            val norm = DeviceLocationProvider.normalizeCityName(focusTarget.cityName)
            val cityVisits = placeVisits.filter {
                DeviceLocationProvider.normalizeCityName(it.city) == norm || it.placeName.contains(norm)
            }
            val cityMoments = geotaggedMoments.filter {
                it.moment.placeName.orEmpty().contains(norm)
            }
            val gpsPts = cityVisits.map { toGeo(it.latitude, it.longitude) } +
                cityMoments.mapNotNull { d ->
                    val lat = d.moment.latitude ?: return@mapNotNull null
                    val lng = d.moment.longitude ?: return@mapNotNull null
                    toGeo(lat, lng)
                }
            pointsToFrame = if (gpsPts.isNotEmpty()) {
                singlePointZoom = 14.2
                gpsPts
            } else {
                val center = GeoCoordinateDatabase.lookup(norm)
                if (center != null) listOf(toGeo(center.first, center.second)) else emptyList()
            }
        }

        MapFocusTarget.FitAll -> {
            val allPts = buildList {
                placeVisits.forEach { add(toGeo(it.latitude, it.longitude)) }
                geotaggedMoments.forEach { d ->
                    val lat = d.moment.latitude
                    val lng = d.moment.longitude
                    if (lat != null && lng != null) add(toGeo(lat, lng))
                }
                litCities.forEach { city ->
                    GeoCoordinateDatabase.lookup(city)?.let { add(toGeo(it.first, it.second)) }
                }
                if (isEmpty()) {
                    highlightedTrackPoints.forEach { add(toGeo(it.lat, it.lng)) }
                }
            }
            pointsToFrame = allPts
            singlePointZoom = if (placeVisits.isNotEmpty() || geotaggedMoments.isNotEmpty()) 13.5 else 10.5
        }
    }

    val runFocus: () -> Unit = {
        when {
            pointsToFrame.isEmpty() -> {
                mapView.controller.setZoom(4.2)
                mapView.controller.setCenter(GeoPoint(35.0, 105.0))
            }

            pointsToFrame.size == 1 -> {
                mapView.controller.setZoom(singlePointZoom)
                mapView.controller.animateTo(pointsToFrame.first())
            }

            else -> {
                val minLat = pointsToFrame.minOf { it.latitude }
                val maxLat = pointsToFrame.maxOf { it.latitude }
                val minLng = pointsToFrame.minOf { it.longitude }
                val maxLng = pointsToFrame.maxOf { it.longitude }
                val latSpan = maxLat - minLat
                val lngSpan = maxLng - minLng

                if (latSpan < 0.0008 && lngSpan < 0.0008) {
                    mapView.controller.setZoom(singlePointZoom.coerceAtLeast(15.0))
                    mapView.controller.animateTo(GeoPoint((minLat + maxLat) / 2.0, (minLng + maxLng) / 2.0))
                } else {
                    val latPad = (latSpan * 0.22).coerceAtLeast(0.003)
                    val lngPad = (lngSpan * 0.22).coerceAtLeast(0.003)
                    val box = BoundingBox(
                        (maxLat + latPad).coerceAtMost(85.0),
                        (maxLng + lngPad).coerceAtMost(180.0),
                        (minLat - latPad).coerceAtLeast(-85.0),
                        (minLng - lngPad).coerceAtLeast(-180.0),
                    )
                    runCatching {
                        mapView.zoomToBoundingBox(box, true, 48)
                    }.onFailure {
                        mapView.controller.setZoom(5.0)
                        mapView.controller.setCenter(box.centerWithDateLine)
                    }
                    Unit
                }
            }
        }
    }

    if (mapView.width > 0 && mapView.height > 0) {
        mapView.post(runFocus)
    } else {
        val listener = object : View.OnLayoutChangeListener {
            override fun onLayoutChange(
                v: View,
                left: Int,
                top: Int,
                right: Int,
                bottom: Int,
                oldLeft: Int,
                oldTop: Int,
                oldRight: Int,
                oldBottom: Int,
            ) {
                if (v.width > 0 && v.height > 0) {
                    v.removeOnLayoutChangeListener(this)
                    v.post(runFocus)
                }
            }
        }
        mapView.addOnLayoutChangeListener(listener)
    }
}

private fun buildTileSource(
    layer: FootprintMapLayer,
    isDarkTheme: Boolean,
): OnlineTileSourceBase {
    return when (layer) {
        FootprintMapLayer.AMAP_STANDARD -> object : OnlineTileSourceBase(
            "ShikeAmapStandard",
            3,
            18,
            256,
            ".png",
            arrayOf(
                "https://webrd01.is.autonavi.com",
                "https://webrd02.is.autonavi.com",
                "https://webrd03.is.autonavi.com",
                "https://webrd04.is.autonavi.com",
            ),
        ) {
            override fun getTileURLString(pMapTileIndex: Long): String {
                val z = MapTileIndex.getZoom(pMapTileIndex)
                val x = MapTileIndex.getX(pMapTileIndex)
                val y = MapTileIndex.getY(pMapTileIndex)
                return "$baseUrl/appmaptile?lang=zh_cn&size=1&scale=1&style=8&x=$x&y=$y&z=$z"
            }
        }

        FootprintMapLayer.CARTO_PAPER -> {
            val stylePath = if (isDarkTheme) "dark_all" else "rastertiles/voyager"
            val cacheName = if (isDarkTheme) "ShikeCartoDark" else "ShikeCartoVoyager"
            object : OnlineTileSourceBase(
                cacheName,
                2,
                18,
                256,
                ".png",
                arrayOf(
                    "https://a.basemaps.cartocdn.com",
                    "https://b.basemaps.cartocdn.com",
                    "https://c.basemaps.cartocdn.com",
                    "https://d.basemaps.cartocdn.com",
                ),
            ) {
                override fun getTileURLString(pMapTileIndex: Long): String {
                    val z = MapTileIndex.getZoom(pMapTileIndex)
                    val x = MapTileIndex.getX(pMapTileIndex)
                    val y = MapTileIndex.getY(pMapTileIndex)
                    return "$baseUrl/$stylePath/$z/$x/$y.png"
                }
            }
        }

        FootprintMapLayer.AMAP_SATELLITE -> object : OnlineTileSourceBase(
            "ShikeAmapSatellite",
            3,
            18,
            256,
            ".jpg",
            arrayOf(
                "https://webst01.is.autonavi.com",
                "https://webst02.is.autonavi.com",
                "https://webst03.is.autonavi.com",
                "https://webst04.is.autonavi.com",
            ),
        ) {
            override fun getTileURLString(pMapTileIndex: Long): String {
                val z = MapTileIndex.getZoom(pMapTileIndex)
                val x = MapTileIndex.getX(pMapTileIndex)
                val y = MapTileIndex.getY(pMapTileIndex)
                return "$baseUrl/appmaptile?style=6&x=$x&y=$y&z=$z"
            }
        }
    }
}

private fun applyDarkTintIfNeeded(
    mapView: MapView,
    layer: FootprintMapLayer,
    isDarkTheme: Boolean,
) {
    val tilesOverlay = mapView.overlayManager?.tilesOverlay ?: return
    if (isDarkTheme && layer == FootprintMapLayer.AMAP_STANDARD) {
        val dimMatrix = ColorMatrix(
            floatArrayOf(
                0.82f, 0f, 0f, 0f, -12f,
                0f, 0.80f, 0f, 0f, -12f,
                0f, 0f, 0.76f, 0f, -14f,
                0f, 0f, 0f, 1f, 0f,
            ),
        )
        tilesOverlay.setColorFilter(ColorMatrixColorFilter(dimMatrix))
    } else {
        tilesOverlay.setColorFilter(null)
    }
}

private fun createCircleMarkerDrawable(
    context: Context,
    fillArgb: Int,
    ringArgb: Int,
    radiusDp: Float,
    haloDp: Float,
): Drawable {
    val density = context.resources.displayMetrics.density
    val sizePx = ((haloDp * 2f + 2f) * density).toInt().coerceAtLeast(16)
    val cx = sizePx / 2f
    val cy = sizePx / 2f
    val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)

    val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = fillArgb
        alpha = 64
    }
    canvas.drawCircle(cx, cy, haloDp * density, haloPaint)

    val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ringArgb
    }
    canvas.drawCircle(cx, cy, (radiusDp + 1.8f) * density, ringPaint)

    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = fillArgb
    }
    canvas.drawCircle(cx, cy, radiusDp * density, fillPaint)

    return BitmapDrawable(context.resources, bmp)
}

private fun createTeardropPinDrawable(
    context: Context,
    fillArgb: Int,
    innerArgb: Int,
): Drawable {
    val density = context.resources.displayMetrics.density
    val w = (24f * density).toInt().coerceAtLeast(24)
    val h = (30f * density).toInt().coerceAtLeast(30)
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)

    val cx = w / 2f
    val headCy = 10.5f * density
    val headR = 8.5f * density

    val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.argb(48, 0, 0, 0)
    }
    canvas.drawOval(
        cx - 5f * density,
        h - 4.5f * density,
        cx + 5f * density,
        h - 1f * density,
        shadowPaint,
    )

    val path = android.graphics.Path().apply {
        addCircle(cx, headCy, headR, android.graphics.Path.Direction.CW)
        moveTo(cx - headR * 0.72f, headCy + headR * 0.55f)
        lineTo(cx, h - 2.5f * density)
        lineTo(cx + headR * 0.72f, headCy + headR * 0.55f)
        close()
    }

    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = innerArgb
        style = Paint.Style.STROKE
        strokeWidth = 2.2f * density
        strokeJoin = Paint.Join.ROUND
    }
    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = fillArgb
        style = Paint.Style.FILL
    }
    canvas.drawPath(path, borderPaint)
    canvas.drawPath(path, fillPaint)

    val innerDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = innerArgb
    }
    canvas.drawCircle(cx, headCy, 3.2f * density, innerDotPaint)

    return BitmapDrawable(context.resources, bmp)
}
