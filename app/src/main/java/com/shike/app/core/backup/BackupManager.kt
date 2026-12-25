package com.shike.app.core.backup

import android.content.Context
import android.net.Uri
import com.google.gson.GsonBuilder
import com.shike.app.core.database.journal.AchievementEntity
import com.shike.app.core.database.journal.AchievementLinkEntity
import com.shike.app.core.database.journal.AchievementMemoryEntity
import com.shike.app.core.database.journal.EntryType
import com.shike.app.core.database.journal.JournalDao
import com.shike.app.core.database.journal.LifeStageEntity
import com.shike.app.core.database.journal.MediaAttachmentEntity
import com.shike.app.core.database.journal.MomentEntity
import com.shike.app.core.database.journal.MomentReflectionEntity
import com.shike.app.core.database.journal.MomentTagCrossRef
import com.shike.app.core.database.journal.MomentWithDetails
import com.shike.app.core.database.journal.MoodType
import com.shike.app.core.database.journal.PlaceVisitEntity
import com.shike.app.core.database.journal.TagEntity
import com.shike.app.core.database.journal.TrackSessionEntity
import com.shike.app.core.database.journal.UnlockedSystemAchievementEntity
import com.shike.app.core.database.journal.UserProfileEntity
import com.shike.app.core.designsystem.clipSourceDisplayName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class JournalBackupPayload(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val exportedAt: Long,
    val moments: List<MomentEntity>,
    val media: List<MediaAttachmentEntity>,
    val tags: List<TagEntity>,
    val momentTags: List<MomentTagCrossRef>,
    val achievements: List<AchievementEntity>,
    val achievementLinks: List<AchievementLinkEntity>,
    val achievementMemories: List<AchievementMemoryEntity>? = null,
    val momentReflections: List<MomentReflectionEntity>? = null,
    val unlockedSystemAchievements: List<UnlockedSystemAchievementEntity>? = null,
    val userProfile: UserProfileEntity? = null,
    val lifeStages: List<LifeStageEntity>? = null,
    val placeVisits: List<PlaceVisitEntity>? = null,
    val trackSessions: List<TrackSessionEntity>? = null,
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 3
    }
}

data class BackupExportSummary(
    val momentCount: Int,
    val mediaCount: Int,
    val achievementCount: Int,
)

class BackupManager(
    private val context: Context,
    private val journalDao: JournalDao,
) {
    private val gson = GsonBuilder().setPrettyPrinting().create()
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.CHINA)

    suspend fun exportJournalZip(destinationUri: Uri): Result<BackupExportSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val allMoments = journalDao.getAllMomentsSnapshot()
            val allTags = journalDao.getAllTagsSnapshot()
            val allAchievements = journalDao.getAllAchievementsSnapshot()
            val allLinks = journalDao.getAllAchievementLinksSnapshot()
            val allMemories = journalDao.getAllAchievementMemoriesSnapshot()
            val allReflections = journalDao.getAllReflectionsSnapshot()
            val unlockedSystem = journalDao.getUnlockedSystemAchievementsSnapshot()
            val profile = journalDao.getUserProfileSnapshot()
            val stages = journalDao.getLifeStagesSnapshot()
            val visits = journalDao.getPlaceVisitsSnapshot()
            val tracks = journalDao.getTrackSessionsSnapshot()

            val mediaList = allMoments.flatMap { it.media }
            val crossRefs = allMoments.flatMap { detail ->
                detail.tags.map { tag -> MomentTagCrossRef(detail.moment.id, tag.id) }
            }

            val payload = JournalBackupPayload(
                exportedAt = System.currentTimeMillis(),
                moments = allMoments.map { it.moment },
                media = mediaList,
                tags = allTags,
                momentTags = crossRefs,
                achievements = allAchievements,
                achievementLinks = allLinks,
                achievementMemories = allMemories,
                momentReflections = allReflections,
                unlockedSystemAchievements = unlockedSystem,
                userProfile = profile,
                lifeStages = stages,
                placeVisits = visits,
                trackSessions = tracks,
            )

            val outStream = context.contentResolver.openOutputStream(destinationUri)
                ?: error("无法写入所选备份位置")

            ZipOutputStream(outStream).use { zip ->
                // 1. manifest.json
                val manifest = mapOf(
                    "app" to "Shike (拾刻)",
                    "schemaVersion" to JournalBackupPayload.CURRENT_SCHEMA_VERSION,
                    "exportedAt" to payload.exportedAt,
                    "momentCount" to allMoments.size,
                    "mediaCount" to mediaList.size,
                    "visitCount" to visits.size,
                    "trackCount" to tracks.size,
                )
                zip.putNextEntry(ZipEntry("manifest.json"))
                zip.write(gson.toJson(manifest).toByteArray(Charsets.UTF_8))
                zip.closeEntry()

                // 2. data.json (lossless restore)
                zip.putNextEntry(ZipEntry("data.json"))
                zip.write(gson.toJson(payload).toByteArray(Charsets.UTF_8))
                zip.closeEntry()

                // 3. Human-readable Markdown grouped by YYYY/YYYY-MM.md
                val byMonth = allMoments.groupBy { it.moment.dateKey.take(7) }
                for ((monthKey, monthMoments) in byMonth) {
                    val year = monthKey.take(4)
                    val md = buildMonthlyMarkdown(monthKey, monthMoments)
                    zip.putNextEntry(ZipEntry("markdown/$year/$monthKey.md"))
                    zip.write(md.toByteArray(Charsets.UTF_8))
                    zip.closeEntry()
                }

                // 4. Open GeoJSON spatial archive (geo-tagged moments, place visits, walk tracks)
                val geoJson = FootprintGeoJsonBuilder.build(
                    moments = allMoments,
                    visits = visits,
                    tracks = tracks,
                )
                zip.putNextEntry(ZipEntry("footprints.geojson"))
                zip.write(geoJson.toByteArray(Charsets.UTF_8))
                zip.closeEntry()

                // 5. WebP media files
                for (media in mediaList) {
                    val file = File(context.filesDir, media.localWebpPath)
                    if (file.exists()) {
                        zip.putNextEntry(ZipEntry(media.localWebpPath))
                        file.inputStream().use { it.copyTo(zip) }
                        zip.closeEntry()
                    }
                }
            }

            BackupExportSummary(
                momentCount = allMoments.size,
                mediaCount = mediaList.size,
                achievementCount = allAchievements.size,
            )
        }
    }

    suspend fun importJournalZip(sourceUri: Uri): Result<BackupExportSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val inStream = context.contentResolver.openInputStream(sourceUri)
                ?: error("无法读取备份文件")

            var payload: JournalBackupPayload? = null
            var restoredMedia = 0

            ZipInputStream(inStream).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    val name = entry.name
                    if (!entry.isDirectory && !name.contains("..")) {
                        when {
                            name == "data.json" -> {
                                val json = zip.readBytes().toString(Charsets.UTF_8)
                                payload = gson.fromJson(json, JournalBackupPayload::class.java)
                            }
                            name.startsWith("media/") -> {
                                val target = File(context.filesDir, name)
                                target.parentFile?.mkdirs()
                                target.outputStream().use { zip.copyTo(it) }
                                restoredMedia++
                            }
                        }
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }

            val data = payload ?: error("备份包内缺少 data.json")
            data.tags.forEach { journalDao.insertTag(it) }
            data.moments.forEach { journalDao.insertMoment(it) }
            if (data.media.isNotEmpty()) journalDao.insertMedia(data.media)
            data.momentTags.forEach { journalDao.insertMomentTag(it) }
            data.achievements.forEach { journalDao.insertAchievement(it) }
            data.achievementLinks.forEach { journalDao.insertAchievementLink(it) }
            data.achievementMemories.orEmpty().forEach { journalDao.insertAchievementMemory(it) }
            data.momentReflections.orEmpty().forEach { journalDao.insertReflection(it) }
            data.unlockedSystemAchievements.orEmpty().forEach { journalDao.upsertUnlockedSystemAchievement(it) }
            data.userProfile?.let { journalDao.upsertUserProfile(it) }
            data.lifeStages.orEmpty().forEach { journalDao.upsertLifeStage(it) }
            data.placeVisits.orEmpty().forEach { journalDao.insertPlaceVisit(it) }
            data.trackSessions.orEmpty().forEach { journalDao.insertTrackSession(it) }

            BackupExportSummary(
                momentCount = data.moments.size,
                mediaCount = restoredMedia,
                achievementCount = data.achievements.size,
            )
        }
    }

    private fun buildMonthlyMarkdown(monthKey: String, items: List<MomentWithDetails>): String {
        val sb = StringBuilder()
        sb.appendLine("# 拾刻日记 · $monthKey")
        sb.appendLine()
        val byDate = items.sortedBy { it.moment.createdAt }.groupBy { it.moment.dateKey }
        for ((dateKey, dayItems) in byDate) {
            sb.appendLine("## $dateKey")
            sb.appendLine()
            for (detail in dayItems) {
                val m = detail.moment
                val hhmm = Instant.ofEpochMilli(m.createdAt)
                    .atZone(ZoneId.systemDefault())
                    .format(timeFormatter)
                val tagSuffix = if (detail.tags.isNotEmpty()) {
                    " " + detail.tags.joinToString(" ") { "#${it.name}" }
                } else {
                    ""
                }
                val moodSuffix = MoodType.labelOf(m.mood)?.let { " · $it" } ?: ""
                sb.appendLine("### $hhmm$moodSuffix$tagSuffix")
                if (m.content.isNotBlank()) {
                    sb.appendLine(m.content)
                    sb.appendLine()
                }
                if (detail.reflections.isNotEmpty()) {
                    detail.reflections.sortedBy { it.createdAt }.forEach { ref ->
                        sb.appendLine("> ✦ ${ref.dateKey} 追记：${ref.content}")
                    }
                    sb.appendLine()
                }
                if (m.entryType == EntryType.CLIP) {
                    val src = clipSourceDisplayName(m.clipSource)
                    val title = m.clipTitle.orEmpty().ifBlank { m.clipUrl.orEmpty() }
                    if (!m.clipUrl.isNullOrBlank()) {
                        sb.appendLine("> [$src] [$title](${m.clipUrl})")
                    } else if (title.isNotBlank()) {
                        sb.appendLine("> [$src] $title")
                    }
                    sb.appendLine()
                }
                for (media in detail.media.sortedBy { it.sortOrder }) {
                    sb.appendLine("![](../../${media.localWebpPath})")
                }
                if (!m.placeName.isNullOrBlank()) {
                    sb.appendLine("_📍 ${m.placeName}_")
                }
                sb.appendLine()
            }
        }
        return sb.toString()
    }
}
