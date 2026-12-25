package com.shike.app.core.repository

import android.net.Uri
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.shike.app.core.achievements.AchievementCatalog
import com.shike.app.core.achievements.AchievementContext
import com.shike.app.core.achievements.AchievementDefinition
import com.shike.app.core.achievements.AchievementUnlockEvent
import com.shike.app.core.clip.ClipParser
import com.shike.app.core.database.journal.AchievementEntity
import com.shike.app.core.database.journal.AchievementMemoryEntity
import com.shike.app.core.database.journal.ClipStatus
import com.shike.app.core.database.journal.EntryType
import com.shike.app.core.database.journal.JournalDao
import com.shike.app.core.database.journal.LifeStageEntity
import com.shike.app.core.database.journal.MediaAttachmentEntity
import com.shike.app.core.database.journal.MomentEntity
import com.shike.app.core.database.journal.MomentReflectionEntity
import com.shike.app.core.database.journal.MomentTagCrossRef
import com.shike.app.core.database.journal.MomentWithDetails
import com.shike.app.core.database.journal.PlaceVisitEntity
import com.shike.app.core.database.journal.TagEntity
import com.shike.app.core.database.journal.TrackSessionEntity
import com.shike.app.core.database.journal.UnlockedSystemAchievementEntity
import com.shike.app.core.database.journal.UserProfileEntity
import com.shike.app.core.media.MediaStoreCompressor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

data class ResonancePrompt(
    val momentId: String,
    val definition: AchievementDefinition,
)

class JournalRepository(
    private val dao: JournalDao,
    val compressor: MediaStoreCompressor,
    private val hasVaultSecretProvider: () -> Boolean = { false },
) {
    private val dateKeyFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.US)
    private val gson = Gson()
    private val tierMapType = object : TypeToken<MutableMap<String, Long>>() {}.type

    private val _newlyUnlockedAchievements = MutableSharedFlow<AchievementUnlockEvent>(extraBufferCapacity = 16)
    val newlyUnlockedAchievements: SharedFlow<AchievementUnlockEvent> = _newlyUnlockedAchievements.asSharedFlow()

    private val _resonancePrompts = MutableSharedFlow<ResonancePrompt>(extraBufferCapacity = 4)
    val resonancePrompts: SharedFlow<ResonancePrompt> = _resonancePrompts.asSharedFlow()

    fun observeAllMoments(): Flow<List<MomentWithDetails>> = dao.observeAllMoments()
    fun observeClips(): Flow<List<MomentWithDetails>> = dao.observeClips()
    fun observeAllTags(): Flow<List<TagEntity>> = dao.observeAllTags()
    fun observeAchievements(): Flow<List<AchievementEntity>> = dao.observeAchievements()
    fun observeAchievementMemories(): Flow<List<AchievementMemoryEntity>> = dao.observeAchievementMemories()
    fun observeUnlockedSystemAchievements(): Flow<List<UnlockedSystemAchievementEntity>> =
        dao.observeUnlockedSystemAchievements()
    fun observeUserProfile(): Flow<UserProfileEntity?> = dao.observeUserProfile()
    fun observeLifeStages(): Flow<List<LifeStageEntity>> = dao.observeLifeStages()
    fun observePlaceVisits(): Flow<List<PlaceVisitEntity>> = dao.observePlaceVisits()
    fun observeTrackSessions(): Flow<List<TrackSessionEntity>> = dao.observeTrackSessions()
    fun observeTotalMediaBytes(): Flow<Long> = dao.observeTotalMediaBytes()

    suspend fun createThought(
        content: String,
        imageUris: List<Uri> = emptyList(),
        tagNames: List<String> = emptyList(),
        placeName: String? = null,
        latitude: Double? = null,
        longitude: Double? = null,
        city: String? = null,
        mood: String? = null,
    ): String = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val id = UUID.randomUUID().toString()
        val dateKey = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).format(dateKeyFormatter)

        val entity = MomentEntity(
            id = id,
            entryType = EntryType.THOUGHT,
            content = content.trim(),
            mood = mood,
            createdAt = now,
            updatedAt = now,
            dateKey = dateKey,
            latitude = latitude,
            longitude = longitude,
            placeName = placeName?.trim()?.takeIf { it.isNotBlank() },
        )
        dao.insertMoment(entity)
        attachImages(id, imageUris)
        attachTags(id, tagNames, now)

        if (latitude != null && longitude != null && !placeName.isNullOrBlank()) {
            dao.insertPlaceVisit(
                PlaceVisitEntity(
                    id = UUID.randomUUID().toString(),
                    dateKey = dateKey,
                    latitude = latitude,
                    longitude = longitude,
                    city = city.orEmpty(),
                    placeName = placeName.trim(),
                    visitedAt = now,
                ),
            )
        }

        val evaluated = evaluateAndPersistAchievements()
        val resonances = AchievementCatalog.detectResonances(content, tagNames, evaluated)
        resonances.firstOrNull()?.let { candidate ->
            _resonancePrompts.tryEmit(ResonancePrompt(momentId = id, definition = candidate))
        }
        id
    }

    suspend fun createClip(
        note: String,
        rawSharedText: String,
        subject: String? = null,
        imageUris: List<Uri> = emptyList(),
        tagNames: List<String> = emptyList(),
    ): String = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val id = UUID.randomUUID().toString()
        val dateKey = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).format(dateKeyFormatter)

        val parsed = if (rawSharedText.isNotBlank()) {
            ClipParser.parseText(rawSharedText, subject)
        } else {
            null
        }

        val resolvedTitle = parsed?.let { p ->
            if (p.cleanUrl != null && (p.title.contains(".") && p.title.length < 40)) {
                ClipParser.fetchBestEffortTitle(p.cleanUrl) ?: p.title
            } else {
                p.title
            }
        }

        val source = when {
            parsed != null -> parsed.source
            imageUris.isNotEmpty() -> "IMAGE"
            else -> "WEB"
        }

        val entity = MomentEntity(
            id = id,
            entryType = EntryType.CLIP,
            content = note.trim(),
            clipSource = source,
            clipUrl = parsed?.cleanUrl,
            clipTitle = resolvedTitle ?: if (imageUris.isNotEmpty()) "图片剪藏" else null,
            clipRawText = parsed?.rawText,
            clipStatus = ClipStatus.UNREAD,
            createdAt = now,
            updatedAt = now,
            dateKey = dateKey,
        )
        dao.insertMoment(entity)
        attachImages(id, imageUris)
        attachTags(id, tagNames, now)
        evaluateAndPersistAchievements()
        id
    }

    suspend fun updateMomentContent(
        moment: MomentEntity,
        newContent: String,
        newClipTitle: String? = moment.clipTitle,
        newMood: String? = moment.mood,
    ) = withContext(Dispatchers.IO) {
        dao.updateMoment(
            moment.copy(
                content = newContent.trim(),
                clipTitle = newClipTitle?.trim()?.takeIf { it.isNotBlank() },
                mood = newMood,
                updatedAt = System.currentTimeMillis(),
            ),
        )
        evaluateAndPersistAchievements()
    }

    suspend fun updateClipStatus(momentId: String, status: String) = withContext(Dispatchers.IO) {
        dao.updateClipStatus(momentId, status, System.currentTimeMillis())
        evaluateAndPersistAchievements()
    }

    suspend fun deleteMoment(momentId: String) = withContext(Dispatchers.IO) {
        dao.softDeleteMoment(momentId, System.currentTimeMillis())
    }

    suspend fun restoreMoment(momentId: String) = withContext(Dispatchers.IO) {
        dao.restoreMoment(momentId, System.currentTimeMillis())
        evaluateAndPersistAchievements()
    }

    // Moment reflections (追记 / 回响)
    suspend fun addReflection(momentId: String, content: String) = withContext(Dispatchers.IO) {
        val cleaned = content.trim()
        if (cleaned.isBlank()) return@withContext
        val now = System.currentTimeMillis()
        val dateKey = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).format(dateKeyFormatter)
        dao.insertReflection(
            MomentReflectionEntity(
                id = UUID.randomUUID().toString(),
                momentId = momentId,
                content = cleaned,
                createdAt = now,
                dateKey = dateKey,
            ),
        )
        evaluateAndPersistAchievements()
    }

    suspend fun deleteReflection(id: String) = withContext(Dispatchers.IO) {
        dao.deleteReflection(id)
    }

    // Custom achievements
    suspend fun createAchievement(
        title: String,
        description: String,
        accentColor: String = "AMBER",
        date: LocalDate = LocalDate.now(),
    ) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val achievedMillis = date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        dao.insertAchievement(
            AchievementEntity(
                id = UUID.randomUUID().toString(),
                title = title.trim(),
                description = description.trim(),
                accentColor = accentColor,
                achievedAt = achievedMillis,
                createdAt = now,
            ),
        )
        evaluateAndPersistAchievements()
    }

    suspend fun deleteAchievement(id: String) = withContext(Dispatchers.IO) {
        dao.deleteAchievement(id)
    }

    // Life Atlas manual attestation & memory anchor linking
    suspend fun attestAchievement(
        code: String,
        note: String,
        achievedDate: String? = null,
        linkedMomentId: String? = null,
    ) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val existing = dao.getUnlockedSystemAchievementsSnapshot().firstOrNull { it.code == code }
        val wasUnlocked = existing != null
        val entity = UnlockedSystemAchievementEntity(
            code = code,
            unlockedAt = existing?.unlockedAt ?: now,
            tier = existing?.tier ?: 1,
            tierHistoryJson = existing?.tierHistoryJson ?: gson.toJson(mapOf("1" to now)),
            attestationNote = note.trim(),
            achievedDate = achievedDate?.trim()?.takeIf { it.isNotBlank() }
                ?: existing?.achievedDate
                ?: LocalDate.now().toString(),
            isManualAttested = true,
        )
        dao.upsertUnlockedSystemAchievement(entity)

        if (!linkedMomentId.isNullOrBlank()) {
            linkAchievementMemory(
                achievementKey = "SYS:$code",
                targetType = "MOMENT",
                targetId = linkedMomentId,
            )
        }

        if (!wasUnlocked) {
            AchievementCatalog.findByCode(code)?.let { def ->
                _newlyUnlockedAchievements.tryEmit(
                    AchievementUnlockEvent(
                        definition = def,
                        achievedTier = 1,
                        tierTitle = def.title,
                        isUpgrade = false,
                    ),
                )
            }
        }
        evaluateAndPersistAchievements()
    }

    suspend fun revokeManualAttestation(code: String) = withContext(Dispatchers.IO) {
        dao.revokeManualAttestedAchievement(code)
    }

    suspend fun linkAchievementMemory(
        achievementKey: String,
        targetType: String = "MOMENT",
        targetId: String,
    ) = withContext(Dispatchers.IO) {
        val existing = dao.getAllAchievementMemoriesSnapshot()
            .any { it.achievementKey == achievementKey && it.targetId == targetId }
        if (!existing) {
            dao.insertAchievementMemory(
                AchievementMemoryEntity(
                    id = UUID.randomUUID().toString(),
                    achievementKey = achievementKey,
                    targetType = targetType,
                    targetId = targetId,
                    linkedAt = System.currentTimeMillis(),
                ),
            )
            evaluateAndPersistAchievements()
        }
    }

    suspend fun unlinkAchievementMemory(achievementKey: String, targetId: String) = withContext(Dispatchers.IO) {
        dao.deleteAchievementMemory(achievementKey, targetId)
    }

    // User profile & past life stages
    suspend fun saveUserProfile(profile: UserProfileEntity) = withContext(Dispatchers.IO) {
        val prev = dao.getUserProfileSnapshot()
        val now = System.currentTimeMillis()
        val mottoChanged = prev != null &&
            prev.motto.isNotBlank() &&
            profile.motto.isNotBlank() &&
            prev.motto.trim() != profile.motto.trim()

        val merged = profile.copy(
            mottoUpdatedAt = if (mottoChanged || (prev?.motto.isNullOrBlank() && profile.motto.isNotBlank())) {
                now
            } else {
                prev?.mottoUpdatedAt ?: 0L
            },
            mottoChangeCount = (prev?.mottoChangeCount ?: 0) + if (mottoChanged) 1 else 0,
            hasViewedLifeGrid = prev?.hasViewedLifeGrid == true || profile.hasViewedLifeGrid,
            hasExportedBackup = prev?.hasExportedBackup == true || profile.hasExportedBackup,
            echoReviewCount = maxOf(prev?.echoReviewCount ?: 0, profile.echoReviewCount),
            themeMode = profile.themeMode.ifBlank { prev?.themeMode ?: "SYSTEM" },
        )
        dao.upsertUserProfile(merged)
        evaluateAndPersistAchievements()
    }

    suspend fun markLifeGridViewed() = withContext(Dispatchers.IO) {
        val prev = dao.getUserProfileSnapshot() ?: UserProfileEntity(id = 1)
        if (!prev.hasViewedLifeGrid) {
            dao.upsertUserProfile(prev.copy(hasViewedLifeGrid = true, updatedAt = System.currentTimeMillis()))
            evaluateAndPersistAchievements()
        }
    }

    suspend fun markBackupExported() = withContext(Dispatchers.IO) {
        val prev = dao.getUserProfileSnapshot() ?: UserProfileEntity(id = 1)
        if (!prev.hasExportedBackup) {
            dao.upsertUserProfile(prev.copy(hasExportedBackup = true, updatedAt = System.currentTimeMillis()))
            evaluateAndPersistAchievements()
        }
    }

    suspend fun saveThemePreference(themeMode: String) = withContext(Dispatchers.IO) {
        val prev = dao.getUserProfileSnapshot() ?: UserProfileEntity(id = 1)
        dao.upsertUserProfile(prev.copy(themeMode = themeMode, updatedAt = System.currentTimeMillis()))
    }

    suspend fun addLifeStage(period: String, title: String, city: String, note: String) = withContext(Dispatchers.IO) {
        val existing = dao.getLifeStagesSnapshot()
        dao.upsertLifeStage(
            LifeStageEntity(
                id = UUID.randomUUID().toString(),
                period = period.trim(),
                title = title.trim(),
                city = city.trim(),
                note = note.trim(),
                sortOrder = existing.size,
                createdAt = System.currentTimeMillis(),
            ),
        )
        evaluateAndPersistAchievements()
    }

    suspend fun deleteLifeStage(id: String) = withContext(Dispatchers.IO) {
        dao.deleteLifeStage(id)
    }

    // Location footprints & walk tracks
    suspend fun recordPlaceVisit(latitude: Double, longitude: Double, city: String, placeName: String) =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val dateKey = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).format(dateKeyFormatter)
            dao.insertPlaceVisit(
                PlaceVisitEntity(
                    id = UUID.randomUUID().toString(),
                    dateKey = dateKey,
                    latitude = latitude,
                    longitude = longitude,
                    city = city,
                    placeName = placeName,
                    visitedAt = now,
                ),
            )
            evaluateAndPersistAchievements()
        }

    suspend fun deletePlaceVisit(id: String) = withContext(Dispatchers.IO) {
        dao.deletePlaceVisit(id)
    }

    suspend fun saveTrackSession(
        title: String,
        city: String,
        startedAt: Long,
        endedAt: Long,
        distanceMeters: Double,
        pointCount: Int,
        pointsJson: String,
    ) = withContext(Dispatchers.IO) {
        dao.insertTrackSession(
            TrackSessionEntity(
                id = UUID.randomUUID().toString(),
                title = title,
                city = city,
                startedAt = startedAt,
                endedAt = endedAt,
                distanceMeters = distanceMeters,
                pointCount = pointCount,
                pointsJson = pointsJson,
            ),
        )
        evaluateAndPersistAchievements()
    }

    suspend fun deleteTrackSession(id: String) = withContext(Dispatchers.IO) {
        dao.deleteTrackSession(id)
    }

    suspend fun evaluateAndPersistAchievements() = withContext(Dispatchers.IO) {
        val ctx = AchievementContext(
            moments = dao.getAllMomentsSnapshot(),
            tags = dao.getAllTagsSnapshot(),
            visits = dao.getPlaceVisitsSnapshot(),
            tracks = dao.getTrackSessionsSnapshot(),
            profile = dao.getUserProfileSnapshot(),
            lifeStages = dao.getLifeStagesSnapshot(),
            customAchievements = dao.getAllAchievementsSnapshot(),
            memories = dao.getAllAchievementMemoriesSnapshot(),
            hasVaultSecret = hasVaultSecretProvider(),
        )
        val existingMap = dao.getUnlockedSystemAchievementsSnapshot().associateBy { it.code }
        val evaluated = AchievementCatalog.evaluate(ctx, existingMap)
        val now = System.currentTimeMillis()

        for (item in evaluated) {
            val prev = existingMap[item.def.code]
            if (item.unlocked) {
                val prevTier = prev?.tier ?: 0
                if (prev == null || item.currentTier > prevTier) {
                    val history: MutableMap<String, Long> = runCatching {
                        gson.fromJson<MutableMap<String, Long>>(prev?.tierHistoryJson ?: "{}", tierMapType)
                            ?: mutableMapOf()
                    }.getOrDefault(mutableMapOf())
                    for (t in (prevTier + 1)..item.currentTier) {
                        history.putIfAbsent(t.toString(), now)
                    }
                    dao.upsertUnlockedSystemAchievement(
                        UnlockedSystemAchievementEntity(
                            code = item.def.code,
                            unlockedAt = prev?.unlockedAt ?: now,
                            tier = item.currentTier,
                            tierHistoryJson = gson.toJson(history),
                            attestationNote = prev?.attestationNote.orEmpty(),
                            achievedDate = prev?.achievedDate,
                            isManualAttested = prev?.isManualAttested == true,
                        ),
                    )
                    _newlyUnlockedAchievements.tryEmit(
                        AchievementUnlockEvent(
                            definition = item.def,
                            achievedTier = item.currentTier,
                            tierTitle = item.displayTitle,
                            isUpgrade = prev != null,
                        ),
                    )
                }
            }
        }
        evaluated
    }

    private suspend fun attachImages(momentId: String, imageUris: List<Uri>) {
        if (imageUris.isEmpty()) return
        val attachments = imageUris.mapIndexedNotNull { index, uri ->
            compressor.compressToLocalWebp(uri)?.let { result ->
                MediaAttachmentEntity(
                    id = UUID.randomUUID().toString(),
                    momentId = momentId,
                    localWebpPath = result.relativeWebpPath,
                    originalUri = result.originalUri,
                    width = result.width,
                    height = result.height,
                    sizeBytes = result.sizeBytes,
                    takenAt = result.takenAt,
                    sortOrder = index,
                )
            }
        }
        if (attachments.isNotEmpty()) {
            dao.insertMedia(attachments)
        }
    }

    private suspend fun attachTags(momentId: String, tagNames: List<String>, now: Long) {
        val normalized = tagNames
            .map { it.trim().removePrefix("#") }
            .filter { it.isNotBlank() }
            .distinct()
        for (name in normalized) {
            val existing = dao.findTagByName(name)
            val tagId = if (existing != null) {
                dao.incrementTagUsage(existing.id)
                existing.id
            } else {
                val newId = UUID.randomUUID().toString()
                dao.insertTag(TagEntity(id = newId, name = name, usageCount = 1, createdAt = now))
                newId
            }
            dao.insertMomentTag(MomentTagCrossRef(momentId = momentId, tagId = tagId))
        }
    }
}
