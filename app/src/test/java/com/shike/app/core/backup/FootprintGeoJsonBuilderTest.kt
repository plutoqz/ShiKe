package com.shike.app.core.backup

import com.google.gson.JsonParser
import com.shike.app.core.database.journal.MomentEntity
import com.shike.app.core.database.journal.MomentWithDetails
import com.shike.app.core.database.journal.MoodType
import com.shike.app.core.database.journal.PlaceVisitEntity
import com.shike.app.core.database.journal.TagEntity
import com.shike.app.core.database.journal.TrackSessionEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class FootprintGeoJsonBuilderTest {

    @Test
    fun buildsValidFeatureCollectionWithMomentsVisitsAndTracks() {
        val geoMoment = MomentWithDetails(
            moment = MomentEntity(
                id = "m1",
                content = "在西湖边吹风，忽然觉得松弛下来",
                mood = MoodType.RELIEVED,
                createdAt = 1_700_000_000_000L,
                updatedAt = 1_700_000_000_000L,
                dateKey = "2026-12-20",
                latitude = 30.25,
                longitude = 120.13,
                placeName = "杭州 · 西湖",
            ),
            media = emptyList(),
            tags = listOf(TagEntity("t1", "散步", 1, 0L)),
        )
        val noGeoMoment = MomentWithDetails(
            moment = MomentEntity(
                id = "m2",
                content = "没有坐标的纯文字",
                createdAt = 1_700_000_000_000L,
                updatedAt = 1_700_000_000_000L,
                dateKey = "2026-12-20",
            ),
            media = emptyList(),
            tags = emptyList(),
        )
        val visit = PlaceVisitEntity(
            id = "v1",
            dateKey = "2026-12-21",
            latitude = 31.23,
            longitude = 121.47,
            city = "上海",
            placeName = "上海 · 外滩",
            visitedAt = 1_700_050_000_000L,
        )
        val validTrack = TrackSessionEntity(
            id = "trk1",
            title = "滨江傍晚漫步",
            city = "杭州",
            startedAt = 1_700_060_000_000L,
            endedAt = 1_700_063_000_000L,
            distanceMeters = 1850.0,
            pointCount = 2,
            pointsJson = """[{"lat":30.20,"lng":120.20,"ts":1},{"lat":30.21,"lng":120.21,"ts":2}]""",
        )
        val shortTrack = TrackSessionEntity(
            id = "trk2",
            title = "单点轨迹",
            city = "杭州",
            startedAt = 1_700_070_000_000L,
            endedAt = 1_700_070_100_000L,
            distanceMeters = 0.0,
            pointCount = 1,
            pointsJson = """[{"lat":30.20,"lng":120.20,"ts":1}]""",
        )

        val geoJson = FootprintGeoJsonBuilder.build(
            moments = listOf(geoMoment, noGeoMoment),
            visits = listOf(visit),
            tracks = listOf(validTrack, shortTrack),
        )

        val root = JsonParser.parseString(geoJson).asJsonObject
        assertEquals("FeatureCollection", root.get("type").asString)
        val features = root.getAsJsonArray("features")
        assertEquals(3, features.size())

        val first = features[0].asJsonObject
        assertEquals("Point", first.getAsJsonObject("geometry").get("type").asString)
        val coords = first.getAsJsonObject("geometry").getAsJsonArray("coordinates")
        assertEquals(120.13, coords[0].asDouble, 1e-6) // GeoJSON uses [lng, lat]
        assertEquals(30.25, coords[1].asDouble, 1e-6)
        assertEquals("moment", first.getAsJsonObject("properties").get("kind").asString)
        assertEquals("释然", first.getAsJsonObject("properties").get("mood").asString)

        val third = features[2].asJsonObject
        assertEquals("LineString", third.getAsJsonObject("geometry").get("type").asString)
        assertEquals("walk_track", third.getAsJsonObject("properties").get("kind").asString)
    }
}
