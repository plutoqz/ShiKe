package com.shike.app.core.backup

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.reflect.TypeToken
import com.shike.app.core.database.journal.MomentWithDetails
import com.shike.app.core.database.journal.MoodType
import com.shike.app.core.database.journal.PlaceVisitEntity
import com.shike.app.core.database.journal.TrackSessionEntity
import com.shike.app.core.location.TrackPoint

/**
 * Generates an open RFC 7946 GeoJSON FeatureCollection for place visits, geo-tagged moments,
 * and recorded walk trajectories so the user's spatial memories stay portable forever.
 */
object FootprintGeoJsonBuilder {
    private val prettyGson: Gson = GsonBuilder().setPrettyPrinting().create()
    private val trackPointListType = object : TypeToken<List<TrackPoint>>() {}.type

    fun build(
        moments: List<MomentWithDetails>,
        visits: List<PlaceVisitEntity>,
        tracks: List<TrackSessionEntity>,
    ): String {
        val features = mutableListOf<Map<String, Any?>>()

        moments.forEach { detail ->
            val m = detail.moment
            val lat = m.latitude
            val lng = m.longitude
            if (lat != null && lng != null) {
                features += mapOf(
                    "type" to "Feature",
                    "geometry" to mapOf(
                        "type" to "Point",
                        "coordinates" to listOf(lng, lat),
                    ),
                    "properties" to mapOf(
                        "kind" to "moment",
                        "id" to m.id,
                        "dateKey" to m.dateKey,
                        "createdAt" to m.createdAt,
                        "placeName" to m.placeName.orEmpty(),
                        "mood" to MoodType.labelOf(m.mood),
                        "tags" to detail.tags.map { it.name },
                        "contentPreview" to m.content.take(120),
                    ),
                )
            }
        }

        visits.forEach { visit ->
            features += mapOf(
                "type" to "Feature",
                "geometry" to mapOf(
                    "type" to "Point",
                    "coordinates" to listOf(visit.longitude, visit.latitude),
                ),
                "properties" to mapOf(
                    "kind" to "place_visit",
                    "id" to visit.id,
                    "dateKey" to visit.dateKey,
                    "visitedAt" to visit.visitedAt,
                    "city" to visit.city,
                    "placeName" to visit.placeName,
                ),
            )
        }

        tracks.forEach { track ->
            val pts: List<TrackPoint> = runCatching {
                prettyGson.fromJson<List<TrackPoint>>(track.pointsJson, trackPointListType) ?: emptyList()
            }.getOrDefault(emptyList())
            if (pts.size >= 2) {
                features += mapOf(
                    "type" to "Feature",
                    "geometry" to mapOf(
                        "type" to "LineString",
                        "coordinates" to pts.map { listOf(it.lng, it.lat) },
                    ),
                    "properties" to mapOf(
                        "kind" to "walk_track",
                        "id" to track.id,
                        "title" to track.title,
                        "city" to track.city,
                        "startedAt" to track.startedAt,
                        "endedAt" to track.endedAt,
                        "distanceMeters" to track.distanceMeters,
                        "pointCount" to track.pointCount,
                    ),
                )
            }
        }

        val collection = mapOf(
            "type" to "FeatureCollection",
            "features" to features,
        )
        return prettyGson.toJson(collection)
    }
}
