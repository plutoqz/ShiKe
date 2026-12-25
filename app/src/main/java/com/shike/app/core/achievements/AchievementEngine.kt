package com.shike.app.core.achievements

import com.shike.app.core.calendar.SolarTermCalendar
import com.shike.app.core.database.journal.ClipStatus
import com.shike.app.core.database.journal.EntryType
import com.shike.app.core.database.journal.MomentWithDetails
import com.shike.app.core.database.journal.MoodType
import com.shike.app.core.database.journal.PlaceVisitEntity
import com.shike.app.core.database.journal.TrackSessionEntity
import com.shike.app.core.database.journal.UnlockedSystemAchievementEntity
import com.shike.app.core.database.journal.UserProfileEntity
import com.shike.app.core.location.DeviceLocationProvider
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

object AchievementCatalog {

    val all: List<AchievementDefinition> = AchievementCatalogData.all

    private val byCode: Map<String, AchievementDefinition> = all.associateBy { it.code }

    fun findByCode(code: String): AchievementDefinition? = byCode[code]

    fun evaluate(
        ctx: AchievementContext,
        previouslyUnlocked: Map<String, UnlockedSystemAchievementEntity>,
    ): List<EvaluatedAchievement> {
        val totalMoments = ctx.moments.size
        val parsedDatesByMoment = ctx.moments.mapNotNull { detail ->
            runCatching { LocalDate.parse(detail.moment.dateKey) }.getOrNull()?.let { detail to it }
        }
        val distinctDates = parsedDatesByMoment.map { it.second }.distinct().sorted()
        val distinctDays = distinctDates.size

        val totalWords = ctx.moments.sumOf { d ->
            d.moment.content.length + d.reflections.sumOf { it.content.length }
        }
        val totalPhotos = ctx.moments.sumOf { it.media.size }
        val maxPhotosInOne = ctx.moments.maxOfOrNull { it.media.size } ?: 0
        val maxContentLen = ctx.moments.maxOfOrNull { it.moment.content.length } ?: 0
        val clips = ctx.moments.filter { it.moment.entryType == EntryType.CLIP }
        val digestedOrTotalClips = clips.count { it.moment.clipStatus == ClipStatus.DIGESTED }.coerceAtLeast(clips.size)
        val clipPlatforms = clips.mapNotNull { it.moment.clipSource }.distinct().size
        val maxTagFocus = ctx.tags.maxOfOrNull { it.usageCount } ?: 0

        val gpsMomentCount = ctx.moments.count { it.moment.latitude != null && it.moment.longitude != null }
        val totalLocationCaptures = gpsMomentCount + ctx.visits.size + ctx.tracks.size
        val allLitCities = collectAllLitCities(ctx.profile, ctx.visits, ctx.tracks)
        val totalWalkMeters = ctx.tracks.sumOf { it.distanceMeters }.toInt()
        val maxWalkDistance = ctx.tracks.maxOfOrNull { it.distanceMeters.toInt() } ?: 0

        val solarTermsHit = distinctDates.mapNotNull { SolarTermCalendar.exactSolarTermOn(it)?.name }.distinct().size

        val livedDays = ctx.profile?.birthDate?.takeIf { it.length >= 10 }?.let { birthStr ->
            runCatching { ChronoUnit.DAYS.between(LocalDate.parse(birthStr), ctx.today).toInt().coerceAtLeast(0) }.getOrNull()
        } ?: 0

        val photoSeasons = parsedDatesByMoment
            .filter { (detail, _) -> detail.media.isNotEmpty() }
            .map { (_, date) -> SolarTermCalendar.seasonOf(date) }
            .distinct()
            .size

        val hasDawnPhoto = ctx.moments.any { d ->
            if (d.media.isEmpty()) return@any false
            val zdt = Instant.ofEpochMilli(d.moment.createdAt).atZone(ctx.zoneId)
            val mins = zdt.hour * 60 + zdt.minute
            mins in (4 * 60 + 30)..(6 * 60 + 59)
        }

        val normHometown = DeviceLocationProvider.normalizeCityName(ctx.profile?.hometown.orEmpty())
        val normCurrent = DeviceLocationProvider.normalizeCityName(ctx.profile?.currentCity.orEmpty())
        val hasAwayFromHome = normHometown.isNotBlank() && normCurrent.isNotBlank() &&
            normHometown != normCurrent && totalMoments > 0
        val hasHomecoming = normHometown.isNotBlank() && (
            ctx.visits.any { DeviceLocationProvider.normalizeCityName(it.city) == normHometown } ||
                ctx.tracks.any { DeviceLocationProvider.normalizeCityName(it.city) == normHometown } ||
                ctx.moments.any { it.moment.placeName.orEmpty().contains(normHometown) }
            )

        val hasRevisitCity = ctx.visits
            .mapNotNull { v ->
                val city = DeviceLocationProvider.normalizeCityName(v.city)
                val date = runCatching { LocalDate.parse(v.dateKey) }.getOrNull()
                if (city.isNotBlank() && city != normCurrent && date != null) city to date else null
            }
            .groupBy({ it.first }, { it.second })
            .any { (_, dates) ->
                dates.size >= 2 && ChronoUnit.DAYS.between(dates.min(), dates.max()) >= 90
            }

        val gpsPoints = buildList {
            ctx.moments.forEach { d ->
                val lat = d.moment.latitude
                val lng = d.moment.longitude
                if (lat != null && lng != null) add(lat to lng)
            }
            ctx.visits.forEach { add(it.latitude to it.longitude) }
        }
        val maxJourneyKm = computeMaxPairwiseDistanceKm(gpsPoints)

        var hasReflection30d = false
        var hasReflection180d = false
        var hasAnyReflection = false
        for (detail in ctx.moments) {
            if (detail.reflections.isNotEmpty()) {
                hasAnyReflection = true
                val baseDate = runCatching { LocalDate.parse(detail.moment.dateKey) }.getOrNull()
                for (ref in detail.reflections) {
                    val refDate = runCatching { LocalDate.parse(ref.dateKey) }.getOrNull()
                    if (baseDate != null && refDate != null) {
                        val gap = ChronoUnit.DAYS.between(baseDate, refDate)
                        if (gap >= 30) hasReflection30d = true
                        if (gap >= 180) hasReflection180d = true
                    }
                }
            }
        }

        val distinctMoods = ctx.moments.mapNotNull { it.moment.mood?.takeIf { m -> m.isNotBlank() } }.distinct().size
        val chronologicalMoments = ctx.moments.sortedBy { it.moment.createdAt }
        var seenLowMood = false
        var hasAfterStorm = false
        for (detail in chronologicalMoments) {
            when (detail.moment.mood) {
                MoodType.WEARY, MoodType.MELANCHOLY -> {
                    seenLowMood = true
                    if (detail.reflections.isNotEmpty()) hasAfterStorm = true
                }
                MoodType.CALM, MoodType.JOY, MoodType.RELIEVED, MoodType.STEADY -> {
                    if (seenLowMood) hasAfterStorm = true
                }
            }
        }

        val birthdayYearsCount = countBirthdayYears(ctx.profile, parsedDatesByMoment)

        val hasNewYearEve = ctx.moments.any { d ->
            val zdt = Instant.ofEpochMilli(d.moment.createdAt).atZone(ctx.zoneId)
            (zdt.monthValue == 12 && zdt.dayOfMonth == 31 && zdt.hour == 23) ||
                (zdt.monthValue == 1 && zdt.dayOfMonth == 1 && zdt.hour == 0)
        }
        val hasLeapDay = distinctDates.any { it.monthValue == 2 && it.dayOfMonth == 29 }
        val distinctYearsCount = distinctDates.map { it.year }.distinct().size
        val hasMirrorDate = distinctDates
            .groupBy { "%02d-%02d".format(it.monthValue, it.dayOfMonth) }
            .any { (_, dates) -> dates.map { it.year }.distinct().size >= 2 }

        val examinedScore = buildList {
            if (!ctx.profile?.birthDate.isNullOrBlank()) add(1)
            if (!ctx.profile?.motto.isNullOrBlank()) add(1)
            if (ctx.lifeStages.isNotEmpty()) add(1)
        }.size
        val customCount = ctx.customAchievements.size
        val hasTheseus = (ctx.profile?.mottoChangeCount ?: 0) >= 1 || hasAnyReflection
        val maxMomentsInOneDay = ctx.moments.groupBy { it.moment.dateKey }.maxOfOrNull { it.value.size } ?: 0
        val hasSilentPhoto = ctx.moments.any {
            it.moment.entryType == EntryType.THOUGHT && it.moment.content.isBlank() && it.media.isNotEmpty()
        }
        val maxNightDeepLen = ctx.moments
            .filter { d ->
                val hour = Instant.ofEpochMilli(d.moment.createdAt).atZone(ctx.zoneId).hour
                hour >= 22 || hour < 5
            }
            .maxOfOrNull { it.moment.content.length } ?: 0
        val weekdayMoments = parsedDatesByMoment.count { (_, date) -> date.dayOfWeek.value in 1..5 }
        val hasViewedLifeGrid = ctx.profile?.hasViewedLifeGrid == true
        val cogitoCount = ctx.moments.count { d ->
            val hasPhilTag = d.tags.any { t -> t.name in setOf("思考", "哲学", "觉察", "自我", "思辨", "反思") }
            val hasQuestion = (d.moment.content.contains("？") || d.moment.content.contains("?")) &&
                d.moment.content.length >= 25
            hasPhilTag || hasQuestion
        }

        val hasNightOwl = ctx.moments.any { d ->
            val hour = Instant.ofEpochMilli(d.moment.createdAt).atZone(ctx.zoneId).hour
            hour in 1..4
        }
        val hasMidnightZero = ctx.moments.any { d ->
            val zdt = Instant.ofEpochMilli(d.moment.createdAt).atZone(ctx.zoneId)
            zdt.hour == 0 && zdt.minute == 0
        }
        val hasEarlyBird = ctx.moments.any { d ->
            val hour = Instant.ofEpochMilli(d.moment.createdAt).atZone(ctx.zoneId).hour
            hour in 5..6
        }
        val profileBaselineScore = computeProfileBaselineScore(ctx.profile)
        val hasReturnAfterGap = distinctDates.zipWithNext().any { (a, b) -> ChronoUnit.DAYS.between(a, b) >= 14 }
        val distinctWeekdays = distinctDates.map { it.dayOfWeek.value }.distinct().size
        val hasExportedBackup = ctx.profile?.hasExportedBackup == true

        val hasManualAttested = previouslyUnlocked.values.any { it.isManualAttested } || customCount > 0
        val knowThyselfDims = listOf(
            totalMoments > 0,
            totalLocationCaptures > 0 || allLitCities.isNotEmpty(),
            clips.isNotEmpty(),
            ctx.hasVaultSecret,
            hasManualAttested,
            ctx.memories.isNotEmpty() || hasAnyReflection,
        ).count { it }

        val memoryCountByKey = ctx.memories.groupBy { it.achievementKey }.mapValues { it.value.size }
        val hasEraTag = ctx.moments.any { d -> d.tags.any { it.name in setOf("见证历史", "时代", "历史") } }

        return all.map { def ->
            val prev = previouslyUnlocked[def.code]
            val memCount = memoryCountByKey["SYS:${def.code}"] ?: 0

            val rawCurrent = when (def.code) {
                "TIER_MOMENTS" -> totalMoments
                "TIER_DAYS" -> distinctDays
                "TIER_WORDS" -> totalWords
                "TIER_PHOTOS" -> totalPhotos
                "TIER_CITIES" -> allLitCities.size
                "TIER_WALK_DISTANCE" -> totalWalkMeters
                "TIER_SOLAR_TERMS" -> solarTermsHit
                "TIER_LIFE_DAYS" -> livedDays
                "TIER_TAG_FOCUS" -> maxTagFocus
                "TIER_CLIPS_DIGESTED" -> digestedOrTotalClips
                "FIRST_LOCATION" -> totalLocationCaptures
                "CLIP_THREE_PLATFORMS" -> clipPlatforms
                "LIFE_FOUR_SEASONS" -> photoSeasons
                "LIFE_DAWN_PHOTO" -> if (hasDawnPhoto) 1 else 0
                "LIFE_AWAY_FROM_HOME" -> if (hasAwayFromHome) 1 else 0
                "LIFE_HOMECOMING" -> if (hasHomecoming) 1 else 0
                "LIFE_REVISIT_CITY" -> if (hasRevisitCity) 1 else 0
                "LIFE_FAR_JOURNEY" -> maxJourneyKm
                "GROWTH_SHAKE_PAST" -> if (hasReflection30d) 1 else 0
                "GROWTH_YEAR_ECHO" -> if (hasReflection180d) 1 else 0
                "GROWTH_MOOD_PALETTE" -> distinctMoods
                "GROWTH_AFTER_STORM" -> if (hasAfterStorm) 1 else 0
                "GROWTH_BIRTHDAY_SERIES" -> birthdayYearsCount
                "HIST_NEW_YEAR_EVE" -> if (hasNewYearEve) 1 else 0
                "HIST_LEAP_DAY" -> if (hasLeapDay) 1 else 0
                "HIST_YEAR_SPAN" -> distinctYearsCount
                "HIST_MIRROR_DATE" -> if (hasMirrorDate) 1 else 0
                "HIST_ERA_WITNESS" -> if (hasEraTag || prev != null) 1 else 0
                "PHIL_EXAMINED_LIFE" -> examinedScore
                "PHIL_EXISTENCE_ESSENCE" -> customCount
                "PHIL_THESEUS_SHIP" -> if (hasTheseus) 1 else 0
                "PHIL_WORLD_IN_SAND" -> maxMomentsInOneDay
                "PHIL_SILENCE_WEIGHT" -> if (hasSilentPhoto) 1 else 0
                "PHIL_SOLITUDE_RICH" -> maxNightDeepLen
                "PHIL_SISYPHUS" -> weekdayMoments
                "PHIL_FINITUDE" -> if (hasViewedLifeGrid) 1 else 0
                "PHIL_COGITO" -> cogitoCount
                "PHIL_KNOW_THYSELF" -> knowThyselfDims
                "HIDDEN_NIGHT_OWL" -> if (hasNightOwl) 1 else 0
                "HIDDEN_MIDNIGHT_ZERO" -> if (hasMidnightZero) 1 else 0
                "HIDDEN_EARLY_BIRD" -> if (hasEarlyBird) 1 else 0
                "HIDDEN_DEEP_THOUGHT" -> maxContentLen
                "HIDDEN_LONG_ESSAY" -> maxContentLen
                "HIDDEN_PHOTO_TRIO" -> maxPhotosInOne
                "HIDDEN_VAULT_KEEPER" -> if (ctx.hasVaultSecret) 1 else 0
                "HIDDEN_LIFE_BASELINE" -> profileBaselineScore
                "HIDDEN_WALK_1KM" -> maxWalkDistance
                "HIDDEN_RETURN_ANYTIME" -> if (hasReturnAfterGap) 1 else 0
                "HIDDEN_FULL_WEEK" -> distinctWeekdays
                "HIDDEN_DATA_SOVEREIGN" -> if (hasExportedBackup) 1 else 0
                else -> if (prev != null) 1 else 0
            }

            if (def.isTiered) {
                val computedTier = def.tiers.count { rawCurrent >= it.target }
                val effectiveTier = maxOf(computedTier, prev?.tier ?: 0).coerceAtMost(def.maxTier)
                val unlocked = effectiveTier > 0
                val nextTier = def.tiers.firstOrNull { it.level == effectiveTier + 1 }
                EvaluatedAchievement(
                    def = def,
                    current = rawCurrent,
                    currentTier = effectiveTier,
                    nextTier = nextTier,
                    unlocked = unlocked,
                    unlockedAt = prev?.unlockedAt,
                    attestationNote = prev?.attestationNote.orEmpty(),
                    achievedDate = prev?.achievedDate,
                    isManualAttested = prev?.isManualAttested == true,
                    memoryCount = memCount,
                )
            } else {
                val unlocked = prev != null ||
                    (def.triggerMode != AchievementTriggerMode.ATTESTABLE && rawCurrent >= def.target) ||
                    (def.code == "HIST_ERA_WITNESS" && hasEraTag)
                EvaluatedAchievement(
                    def = def,
                    current = if (unlocked) def.target else rawCurrent.coerceAtMost(def.target),
                    currentTier = if (unlocked) 1 else 0,
                    nextTier = null,
                    unlocked = unlocked,
                    unlockedAt = prev?.unlockedAt,
                    attestationNote = prev?.attestationNote.orEmpty(),
                    achievedDate = prev?.achievedDate,
                    isManualAttested = prev?.isManualAttested == true,
                    memoryCount = memCount,
                )
            }
        }
    }

    /**
     * Gentle Context Resonance Detector ("语境轻感应"):
     * Scans a freshly written moment's content & tags against locked attestable achievements,
     * returning up to 2 warm candidates for the user to confirm & seal (never falsely auto-unlocking).
     */
    fun detectResonances(
        content: String,
        tagNames: List<String>,
        evaluated: List<EvaluatedAchievement>,
    ): List<AchievementDefinition> {
        val haystack = (content + " " + tagNames.joinToString(" ")).lowercase()
        if (haystack.isBlank()) return emptyList()
        return evaluated
            .asSequence()
            .filter {
                !it.unlocked &&
                    it.def.triggerMode == AchievementTriggerMode.ATTESTABLE &&
                    it.def.resonanceKeywords.isNotEmpty()
            }
            .filter { item -> item.def.resonanceKeywords.any { kw -> haystack.contains(kw.lowercase()) } }
            .map { it.def }
            .take(2)
            .toList()
    }

    fun collectAllLitCities(
        profile: UserProfileEntity?,
        visits: List<PlaceVisitEntity>,
        tracks: List<TrackSessionEntity>,
    ): List<String> {
        val fromProfile = buildList {
            if (profile != null) {
                if (profile.hometown.isNotBlank()) add(profile.hometown)
                if (profile.currentCity.isNotBlank()) add(profile.currentCity)
                profile.visitedCitiesCsv.split(",", "，", "、", "\n")
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                    .forEach { add(it) }
            }
        }
        val fromGps = visits.map { it.city } + tracks.map { it.city }
        return (fromProfile + fromGps)
            .map { DeviceLocationProvider.normalizeCityName(it) }
            .filter { it.isNotBlank() }
            .distinct()
    }

    private fun computeProfileBaselineScore(profile: UserProfileEntity?): Int {
        if (profile == null) return 0
        var score = 0
        if (!profile.birthDate.isNullOrBlank()) score++
        if (profile.hometown.isNotBlank()) score++
        val cities = profile.visitedCitiesCsv.split(",", "，", "、", "\n")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
        if (cities.size >= 3) score++
        return score
    }

    private fun countBirthdayYears(
        profile: UserProfileEntity?,
        parsedDatesByMoment: List<Pair<MomentWithDetails, LocalDate>>,
    ): Int {
        val birthStr = profile?.birthDate?.takeIf { it.length >= 10 } ?: return 0
        val birthDate = runCatching { LocalDate.parse(birthStr) }.getOrNull() ?: return 0
        return parsedDatesByMoment
            .filter { (_, d) -> d.monthValue == birthDate.monthValue && d.dayOfMonth == birthDate.dayOfMonth }
            .map { (_, d) -> d.year }
            .distinct()
            .size
    }

    private fun computeMaxPairwiseDistanceKm(points: List<Pair<Double, Double>>): Int {
        if (points.size < 2) return 0
        val deduped = points.distinctBy { (lat, lng) -> (lat * 10).toInt() to (lng * 10).toInt() }.take(80)
        var maxKm = 0.0
        for (i in deduped.indices) {
            for (j in i + 1 until deduped.size) {
                val d = haversineKm(deduped[i].first, deduped[i].second, deduped[j].first, deduped[j].second)
                if (d > maxKm) maxKm = d
            }
        }
        return maxKm.toInt()
    }

    private fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2.0) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2.0)
        return 2 * r * atan2(sqrt(a), sqrt(1 - a))
    }
}
