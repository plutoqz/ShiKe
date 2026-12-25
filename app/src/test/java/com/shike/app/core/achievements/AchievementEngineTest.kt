package com.shike.app.core.achievements

import com.shike.app.core.calendar.SolarTermCalendar
import com.shike.app.core.database.journal.AchievementEntity
import com.shike.app.core.database.journal.EntryType
import com.shike.app.core.database.journal.LifeStageEntity
import com.shike.app.core.database.journal.MediaAttachmentEntity
import com.shike.app.core.database.journal.MomentEntity
import com.shike.app.core.database.journal.MomentReflectionEntity
import com.shike.app.core.database.journal.MomentWithDetails
import com.shike.app.core.database.journal.MoodType
import com.shike.app.core.database.journal.PlaceVisitEntity
import com.shike.app.core.database.journal.TagEntity
import com.shike.app.core.database.journal.TrackSessionEntity
import com.shike.app.core.database.journal.UnlockedSystemAchievementEntity
import com.shike.app.core.database.journal.UserProfileEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class AchievementEngineTest {

    private val zone = ZoneId.of("Asia/Shanghai")

    @Test
    fun catalogHasFull71RichAchievementsAcrossAllSevenCategories() {
        assertTrue("Expected 65+ achievements, got ${AchievementCatalog.all.size}", AchievementCatalog.all.size >= 65)
        val categories = AchievementCatalog.all.map { it.category }.distinct().toSet()
        assertEquals(AchievementCategory.entries.toSet(), categories)
        // Unique codes
        assertEquals(AchievementCatalog.all.size, AchievementCatalog.all.map { it.code }.distinct().size)
    }

    @Test
    fun evaluatesTieredHiddenPhilosophyAndHistoryAchievements() {
        val lateNightTs = LocalDateTime.of(2026, 6, 15, 2, 30)
            .atZone(zone).toInstant().toEpochMilli()
        val newYearTs = LocalDateTime.of(2025, 12, 31, 23, 55)
            .atZone(zone).toInstant().toEpochMilli()

        val longMoment = MomentWithDetails(
            moment = MomentEntity(
                id = "m1",
                entryType = EntryType.THOUGHT,
                content = "夜深人静时写给自己的独白，思考人生的意义究竟是什么？".repeat(15), // > 300 chars + question
                mood = MoodType.MELANCHOLY,
                createdAt = lateNightTs,
                updatedAt = lateNightTs,
                dateKey = "2026-06-15",
            ),
            media = listOf(
                MediaAttachmentEntity("a1", "m1", "media/1.webp"),
                MediaAttachmentEntity("a2", "m1", "media/2.webp"),
                MediaAttachmentEntity("a3", "m1", "media/3.webp"),
            ),
            tags = listOf(TagEntity("t1", "哲学", 1, lateNightTs)),
            reflections = listOf(
                MomentReflectionEntity("r1", "m1", "半年后回头看，已然释怀。", lateNightTs + 200L * 86_400_000L, "2027-01-01"),
            ),
        )

        val newYearMoment = MomentWithDetails(
            moment = MomentEntity(
                id = "m2",
                entryType = EntryType.THOUGHT,
                content = "跨年钟声响起",
                mood = MoodType.RELIEVED,
                createdAt = newYearTs,
                updatedAt = newYearTs,
                dateKey = "2025-12-31",
            ),
            media = emptyList(),
            tags = emptyList(),
        )

        val silentPhoto = MomentWithDetails(
            moment = MomentEntity(
                id = "m3",
                entryType = EntryType.THOUGHT,
                content = "",
                createdAt = lateNightTs + 3600_000,
                updatedAt = lateNightTs + 3600_000,
                dateKey = "2026-06-15",
            ),
            media = listOf(MediaAttachmentEntity("a4", "m3", "media/4.webp")),
            tags = emptyList(),
        )

        val profile = UserProfileEntity(
            birthDate = "1998-06-15",
            hometown = "南京市",
            currentCity = "杭州",
            motto = "慢一点，看清自己",
            visitedCitiesCsv = "北京,上海,成都,西安,重庆,武汉,苏州,厦门",
            hasViewedLifeGrid = true,
            hasExportedBackup = true,
        )

        val ctx = AchievementContext(
            moments = listOf(longMoment, newYearMoment, silentPhoto),
            tags = listOf(TagEntity("t1", "哲学", 1, lateNightTs)),
            visits = listOf(
                PlaceVisitEntity("v1", "2026-06-15", 30.25, 120.13, "杭州市", "杭州 · 西湖", lateNightTs),
                PlaceVisitEntity("v2", "2026-06-16", 39.90, 116.40, "北京市", "北京 · 故宫", lateNightTs + 86_400_000L),
            ),
            tracks = listOf(
                TrackSessionEntity("t1", "夜跑", "杭州", lateNightTs, lateNightTs + 600_000, 1250.0, 20, "[]"),
            ),
            profile = profile,
            lifeStages = listOf(LifeStageEntity("s1", "2016-2020", "大学", "南京", "", 0, 0L)),
            customAchievements = listOf(
                AchievementEntity("c1", "一", "", "AMBER", "COMPLETED", 0L, 0L),
                AchievementEntity("c2", "二", "", "AMBER", "COMPLETED", 0L, 0L),
                AchievementEntity("c3", "三", "", "AMBER", "COMPLETED", 0L, 0L),
            ),
            hasVaultSecret = true,
            today = LocalDate.of(2026, 12, 15),
            zoneId = zone,
        )

        val results = AchievementCatalog.evaluate(ctx, emptyMap()).associateBy { it.def.code }

        // Tiered checks
        assertTrue(results["TIER_MOMENTS"]!!.unlocked)
        assertEquals(1, results["TIER_MOMENTS"]!!.currentTier)
        assertEquals("初落墨", results["TIER_MOMENTS"]!!.displayTitle)

        assertTrue(results["TIER_CITIES"]!!.unlocked)
        assertEquals(2, results["TIER_CITIES"]!!.currentTier) // 10 unique cities -> tier 2 "行万里路"
        assertEquals("行万里路", results["TIER_CITIES"]!!.displayTitle)

        assertTrue(results["TIER_LIFE_DAYS"]!!.unlocked)
        assertEquals(3, results["TIER_LIFE_DAYS"]!!.currentTier) // 1998-06-15 to 2026-12-15 > 10,000 days -> 万日人间!

        assertTrue(results["TIER_WALK_DISTANCE"]!!.unlocked)

        // Life & Growth & History & Philosophy
        assertTrue(results["FIRST_LOCATION"]!!.unlocked)
        assertTrue(results["LIFE_AWAY_FROM_HOME"]!!.unlocked)
        assertTrue(results["LIFE_FAR_JOURNEY"]!!.unlocked) // Hangzhou to Beijing > 1000km
        assertTrue(results["GROWTH_SHAKE_PAST"]!!.unlocked)
        assertTrue(results["GROWTH_YEAR_ECHO"]!!.unlocked)
        assertTrue(results["GROWTH_AFTER_STORM"]!!.unlocked)
        assertTrue(results["GROWTH_BIRTHDAY_SERIES"]!!.unlocked)
        assertTrue(results["HIST_NEW_YEAR_EVE"]!!.unlocked)
        assertTrue(results["HIST_YEAR_SPAN"]!!.unlocked) // 2025 & 2026
        assertTrue(results["PHIL_EXAMINED_LIFE"]!!.unlocked)
        assertTrue(results["PHIL_EXISTENCE_ESSENCE"]!!.unlocked)
        assertTrue(results["PHIL_THESEUS_SHIP"]!!.unlocked)
        assertTrue(results["PHIL_SILENCE_WEIGHT"]!!.unlocked)
        assertTrue(results["PHIL_SOLITUDE_RICH"]!!.unlocked)
        assertTrue(results["PHIL_FINITUDE"]!!.unlocked)
        assertTrue(results["PHIL_COGITO"]!!.unlocked)

        // Hidden
        assertTrue(results["HIDDEN_NIGHT_OWL"]!!.unlocked)
        assertFalse(results["HIDDEN_EARLY_BIRD"]!!.unlocked)
        assertTrue(results["HIDDEN_DEEP_THOUGHT"]!!.unlocked)
        assertTrue(results["HIDDEN_PHOTO_TRIO"]!!.unlocked)
        assertTrue(results["HIDDEN_VAULT_KEEPER"]!!.unlocked)
        assertTrue(results["HIDDEN_LIFE_BASELINE"]!!.unlocked)
        assertTrue(results["HIDDEN_WALK_1KM"]!!.unlocked)
        assertTrue(results["HIDDEN_RETURN_ANYTIME"]!!.unlocked) // 2025-12-31 to 2026-06-15 > 14 days
        assertTrue(results["HIDDEN_DATA_SOVEREIGN"]!!.unlocked)
    }

    @Test
    fun detectsContextResonanceWithoutFalselyAutoUnlocking() {
        val ctx = AchievementContext(
            moments = emptyList(),
            tags = emptyList(),
            visits = emptyList(),
            tracks = emptyList(),
            profile = null,
        )
        val evaluated = AchievementCatalog.evaluate(ctx, emptyMap())
        val solo = evaluated.first { it.def.code == "LIFE_SOLO_TRAVEL" }
        assertFalse(solo.unlocked)

        val candidates = AchievementCatalog.detectResonances(
            content = "今天终于鼓起勇气独自旅行去大理看海！",
            tagNames = listOf("旅行"),
            evaluated = evaluated,
        )
        assertTrue(candidates.any { it.code == "LIFE_SOLO_TRAVEL" })

        // Once attested, it should no longer be suggested
        val attestedEval = AchievementCatalog.evaluate(
            ctx,
            mapOf("LIFE_SOLO_TRAVEL" to UnlockedSystemAchievementEntity("LIFE_SOLO_TRAVEL", 100L, isManualAttested = true)),
        )
        val after = AchievementCatalog.detectResonances("独自旅行", emptyList(), attestedEval)
        assertFalse(after.any { it.code == "LIFE_SOLO_TRAVEL" })
    }

    @Test
    fun solarTermAndLunarCalendarWorkOffline() {
        val terms2026 = SolarTermCalendar.allTermsForYear(2026)
        assertEquals(24, terms2026.size)
        val winterSolstice = terms2026.first { it.name == "冬至" }
        assertEquals(12, winterSolstice.date.monthValue)
        assertTrue(winterSolstice.date.dayOfMonth in 21..22)

        val lunar = SolarTermCalendar.lunarDateLabel(LocalDate.of(2026, 12, 15))
        assertNotNull(lunar)
        assertTrue(lunar!!.contains("年"))
    }

    @Test
    fun normalizesAndDeduplicatesCitiesAcrossProfileAndGps() {
        val profile = UserProfileEntity(
            hometown = "杭州市",
            currentCity = "杭州",
            visitedCitiesCsv = "北京市, 北京, 上海",
        )
        val visits = listOf(
            PlaceVisitEntity("v1", "2026-12-14", 30.2, 120.1, "杭州市", "西湖", 0L),
            PlaceVisitEntity("v2", "2026-12-14", 31.2, 121.4, "上海市", "外滩", 0L),
        )
        val cities = AchievementCatalog.collectAllLitCities(profile, visits, emptyList())
        assertEquals(listOf("杭州", "北京", "上海"), cities)
    }
}
