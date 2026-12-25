package com.shike.app.core.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.abs

data class ResolvedLocation(
    val latitude: Double,
    val longitude: Double,
    val city: String,
    val placeName: String,
    val accuracyMeters: Float,
)

class DeviceLocationProvider(private val context: Context) {

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    @SuppressLint("MissingPermission")
    suspend fun fetchCurrentLocation(): Result<ResolvedLocation> = withContext(Dispatchers.IO) {
        if (!hasLocationPermission()) {
            return@withContext Result.failure(SecurityException("未授予定位权限"))
        }

        val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val bestFresh = getFreshFix(lm)
        val location = bestFresh ?: getBestLastKnownLocation(lm)
            ?: return@withContext Result.failure(IllegalStateException("暂时无法获取定位信号，请确认系统定位开关已开启"))

        val (city, placeName) = reverseGeocode(location.latitude, location.longitude)
        Result.success(
            ResolvedLocation(
                latitude = location.latitude,
                longitude = location.longitude,
                city = city,
                placeName = placeName,
                accuracyMeters = location.accuracy,
            ),
        )
    }

    @SuppressLint("MissingPermission")
    private suspend fun getFreshFix(lm: LocationManager): Location? {
        val candidates = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && lm.isProviderEnabled(LocationManager.FUSED_PROVIDER)) {
                add(LocationManager.FUSED_PROVIDER)
            }
            if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                add(LocationManager.NETWORK_PROVIDER)
            }
            if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                add(LocationManager.GPS_PROVIDER)
            }
        }
        if (candidates.isEmpty()) return null

        for (provider in candidates) {
            val fix = withTimeoutOrNull(4500L) {
                requestSingleFix(lm, provider)
            }
            if (fix != null) return fix
        }
        return null
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestSingleFix(lm: LocationManager, provider: String): Location? =
        suspendCancellableCoroutine { cont ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val signal = CancellationSignal()
                cont.invokeOnCancellation { signal.cancel() }
                runCatching {
                    lm.getCurrentLocation(
                        provider,
                        signal,
                        ContextCompat.getMainExecutor(context),
                    ) { loc ->
                        if (cont.isActive) cont.resume(loc)
                    }
                }.onFailure {
                    if (cont.isActive) cont.resume(null)
                }
            } else {
                val listener = object : LocationListener {
                    override fun onLocationChanged(location: Location) {
                        lm.removeUpdates(this)
                        if (cont.isActive) cont.resume(location)
                    }

                    @Deprecated("Deprecated in Android API")
                    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
                    override fun onProviderEnabled(provider: String) {}
                    override fun onProviderDisabled(provider: String) {}
                }
                cont.invokeOnCancellation { runCatching { lm.removeUpdates(listener) } }
                runCatching {
                    lm.requestLocationUpdates(provider, 0L, 0f, listener, Looper.getMainLooper())
                }.onFailure {
                    if (cont.isActive) cont.resume(null)
                }
            }
        }

    @SuppressLint("MissingPermission")
    private fun getBestLastKnownLocation(lm: LocationManager): Location? {
        val providers = lm.getProviders(true)
        var best: Location? = null
        for (p in providers) {
            val loc = runCatching { lm.getLastKnownLocation(p) }.getOrNull() ?: continue
            if (best == null || loc.time > best.time) {
                best = loc
            }
        }
        return best
    }

    suspend fun reverseGeocode(lat: Double, lng: Double): Pair<String, String> = withContext(Dispatchers.IO) {
        val fallbackPlace = formatCoordinates(lat, lng)
        if (!Geocoder.isPresent()) return@withContext "" to fallbackPlace

        val address = runCatching {
            val geocoder = Geocoder(context, Locale.CHINA)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                withTimeoutOrNull(3000L) {
                    suspendCancellableCoroutine<Address?> { cont ->
                        geocoder.getFromLocation(lat, lng, 1) { list ->
                            if (cont.isActive) cont.resume(list.firstOrNull())
                        }
                    }
                }
            } else {
                @Suppress("DEPRECATION")
                geocoder.getFromLocation(lat, lng, 1)?.firstOrNull()
            }
        }.getOrNull() ?: return@withContext "" to fallbackPlace

        val rawCity = (address.locality ?: address.subAdminArea ?: address.adminArea).orEmpty()
        val cleanCity = normalizeCityName(rawCity)
        val subLocality = address.subLocality.orEmpty()
        val detail = (address.featureName?.takeIf { !it.matches(Regex("^\\d+$")) } ?: address.thoroughfare).orEmpty()

        val parts = listOf(cleanCity, subLocality, detail)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()

        val label = when {
            parts.size >= 2 -> "${parts[0]} · ${parts.drop(1).joinToString(" ")}"
            parts.size == 1 -> parts[0]
            else -> fallbackPlace
        }
        cleanCity to label
    }

    companion object {
        fun normalizeCityName(raw: String): String = raw
            .trim()
            .removeSuffix("市")
            .removeSuffix("特别行政区")
            .removeSuffix("自治州")

        fun formatCoordinates(lat: Double, lng: Double): String {
            val ns = if (lat >= 0) "N" else "S"
            val ew = if (lng >= 0) "E" else "W"
            return String.format(Locale.US, "%.4f°%s, %.4f°%s", abs(lat), ns, abs(lng), ew)
        }
    }
}
