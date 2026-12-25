package com.shike.app.core.location

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.google.gson.Gson
import com.shike.app.MainActivity
import com.shike.app.R
import com.shike.app.ShikeApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class TrackPoint(
    val lat: Double,
    val lng: Double,
    val ts: Long,
)

data class ActiveWalkState(
    val isRecording: Boolean = false,
    val startedAt: Long = 0L,
    val distanceMeters: Double = 0.0,
    val points: List<TrackPoint> = emptyList(),
    val currentPlace: String = "",
    val city: String = "",
)

object WalkTrackStateHolder {
    private val _state = MutableStateFlow(ActiveWalkState())
    val state: StateFlow<ActiveWalkState> = _state.asStateFlow()

    internal fun update(transform: (ActiveWalkState) -> ActiveWalkState) {
        _state.value = transform(_state.value)
    }

    internal fun reset() {
        _state.value = ActiveWalkState()
    }
}

class WalkTrackService : Service(), LocationListener {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var locationManager: LocationManager
    private lateinit var locationProvider: DeviceLocationProvider
    private val gson = Gson()
    private var lastAcceptedLocation: Location? = null
    private var hasGeocodedStart = false

    override fun onCreate() {
        super.onCreate()
        locationManager = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        locationProvider = DeviceLocationProvider(this)
        ensureNotificationChannel()
    }

    @SuppressLint("MissingPermission")
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                finishAndSaveTrack()
                return START_NOT_STICKY
            }
            ACTION_START, null -> {
                if (!locationProvider.hasLocationPermission()) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                startForeground(NOTIFICATION_ID, buildNotification("正在记录漫步足迹…"))
                WalkTrackStateHolder.update {
                    ActiveWalkState(
                        isRecording = true,
                        startedAt = System.currentTimeMillis(),
                    )
                }
                beginListening()
            }
        }
        return START_STICKY
    }

    @SuppressLint("MissingPermission")
    private fun beginListening() {
        runCatching {
            if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                locationManager.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER,
                    4000L,
                    5f,
                    this,
                    Looper.getMainLooper(),
                )
            }
            if (locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                locationManager.requestLocationUpdates(
                    LocationManager.NETWORK_PROVIDER,
                    8000L,
                    12f,
                    this,
                    Looper.getMainLooper(),
                )
            }
            // Capture an initial point immediately if last known exists
            val initial = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                ?: locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            if (initial != null) {
                onLocationChanged(initial)
            }
        }
    }

    override fun onLocationChanged(location: Location) {
        if (location.hasAccuracy() && location.accuracy > 65f) return

        val prev = lastAcceptedLocation
        val delta = if (prev != null) prev.distanceTo(location).toDouble() else 0.0
        if (prev != null && delta < 5.0) return

        lastAcceptedLocation = location
        val pt = TrackPoint(location.latitude, location.longitude, System.currentTimeMillis())

        WalkTrackStateHolder.update { cur ->
            val updatedDist = cur.distanceMeters + delta
            cur.copy(
                distanceMeters = updatedDist,
                points = cur.points + pt,
            )
        }

        val currentDist = WalkTrackStateHolder.state.value.distanceMeters
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val distLabel = if (currentDist >= 1000) {
            String.format("%.2f 公里", currentDist / 1000.0)
        } else {
            "${currentDist.toInt()} 米"
        }
        nm.notify(NOTIFICATION_ID, buildNotification("漫步记录中 · 已行 $distLabel"))

        if (!hasGeocodedStart) {
            hasGeocodedStart = true
            serviceScope.launch {
                val (city, place) = locationProvider.reverseGeocode(location.latitude, location.longitude)
                WalkTrackStateHolder.update { cur ->
                    cur.copy(city = city, currentPlace = place)
                }
            }
        }
    }

    @Deprecated("Deprecated in Android API")
    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
    override fun onProviderEnabled(provider: String) {}
    override fun onProviderDisabled(provider: String) {}

    private fun finishAndSaveTrack() {
        runCatching { locationManager.removeUpdates(this) }
        val snapshot = WalkTrackStateHolder.state.value
        val endedAt = System.currentTimeMillis()
        WalkTrackStateHolder.reset()

        val app = application as ShikeApplication
        serviceScope.launch {
            if (snapshot.points.isNotEmpty()) {
                val title = if (snapshot.currentPlace.isNotBlank()) {
                    "${snapshot.currentPlace} · 漫步"
                } else {
                    "一段漫步轨迹"
                }
                val json = gson.toJson(snapshot.points)
                app.container.journalRepository.saveTrackSession(
                    title = title,
                    city = snapshot.city,
                    startedAt = snapshot.startedAt.takeIf { it > 0 } ?: endedAt,
                    endedAt = endedAt,
                    distanceMeters = snapshot.distanceMeters,
                    pointCount = snapshot.points.size,
                    pointsJson = json,
                )
            }
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    override fun onDestroy() {
        runCatching { locationManager.removeUpdates(this) }
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "漫步轨迹记录",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "开启漫步探索时用于保持高精度位置记录"
            }
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(content: String) = NotificationCompat.Builder(this, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_launcher_foreground)
        .setContentTitle("拾刻 · 漫步足迹")
        .setContentText(content)
        .setOngoing(true)
        .setSilent(true)
        .setContentIntent(
            PendingIntent.getActivity(
                this,
                0,
                Intent(this, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            ),
        )
        .build()

    companion object {
        private const val CHANNEL_ID = "shike_walk_track"
        private const val NOTIFICATION_ID = 1042
        private const val ACTION_START = "com.shike.app.action.START_WALK"
        private const val ACTION_STOP = "com.shike.app.action.STOP_WALK"

        fun start(context: Context) {
            val intent = Intent(context, WalkTrackService::class.java).apply { action = ACTION_START }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, WalkTrackService::class.java).apply { action = ACTION_STOP }
            context.startService(intent)
        }
    }
}
