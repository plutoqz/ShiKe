package com.shike.app.core.location

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Geographic coordinate system conversion utilities.
 *
 * Android GPS and GeoJSON exports use WGS-84. Chinese tile providers such as AMap use GCJ-02.
 * Converting WGS-84 coordinates into GCJ-02 strictly when rendering on GCJ-02 tile layers
 * prevents the ~300-500m street-level offset inside mainland China while keeping international
 * coordinates untouched.
 */
object GeoCoordinateTransform {

    private const val EARTH_AXIS_A = 6378245.0
    private const val ECCENTRICITY_SQ = 0.00669342162296594323

    fun isInChinaMainlandBounds(lat: Double, lng: Double): Boolean {
        if (lng < 72.004 || lng > 137.8347) return false
        if (lat < 0.8293 || lat > 55.8271) return false
        // Exclude Taiwan Island bounding box where GCJ-02 offset is not applied
        if (lat in 21.8..25.4 && lng in 119.9..122.2) return false
        return true
    }

    fun wgs84ToGcj02(lat: Double, lng: Double): Pair<Double, Double> {
        if (!isInChinaMainlandBounds(lat, lng)) return lat to lng
        var dLat = transformLat(lng - 105.0, lat - 35.0)
        var dLng = transformLng(lng - 105.0, lat - 35.0)
        val radLat = lat / 180.0 * PI
        var magic = sin(radLat)
        magic = 1.0 - ECCENTRICITY_SQ * magic * magic
        val sqrtMagic = sqrt(magic)
        dLat = (dLat * 180.0) / ((EARTH_AXIS_A * (1.0 - ECCENTRICITY_SQ)) / (magic * sqrtMagic) * PI)
        dLng = (dLng * 180.0) / (EARTH_AXIS_A / sqrtMagic * cos(radLat) * PI)
        return (lat + dLat) to (lng + dLng)
    }

    fun toDisplayCoordinate(lat: Double, lng: Double, usesGcj02: Boolean): Pair<Double, Double> {
        return if (usesGcj02) wgs84ToGcj02(lat, lng) else lat to lng
    }

    private fun transformLat(x: Double, y: Double): Double {
        var ret = -100.0 + 2.0 * x + 3.0 * y + 0.2 * y * y + 0.1 * x * y + 0.2 * sqrt(abs(x))
        ret += (20.0 * sin(6.0 * x * PI) + 20.0 * sin(2.0 * x * PI)) * 2.0 / 3.0
        ret += (20.0 * sin(y * PI) + 40.0 * sin(y / 3.0 * PI)) * 2.0 / 3.0
        ret += (160.0 * sin(y / 12.0 * PI) + 320.0 * sin(y * PI / 30.0)) * 2.0 / 3.0
        return ret
    }

    private fun transformLng(x: Double, y: Double): Double {
        var ret = 300.0 + x + 2.0 * y + 0.1 * x * x + 0.1 * x * y + 0.1 * sqrt(abs(x))
        ret += (20.0 * sin(6.0 * x * PI) + 20.0 * sin(2.0 * x * PI)) * 2.0 / 3.0
        ret += (20.0 * sin(x * PI) + 40.0 * sin(x / 3.0 * PI)) * 2.0 / 3.0
        ret += (150.0 * sin(x / 12.0 * PI) + 300.0 * sin(x / 30.0 * PI)) * 2.0 / 3.0
        return ret
    }
}
