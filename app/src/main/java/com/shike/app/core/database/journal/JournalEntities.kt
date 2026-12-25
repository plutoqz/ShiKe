package com.shike.app.core.database.journal

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Junction
import androidx.room.PrimaryKey
import androidx.room.Relation

object EntryType {
    const val THOUGHT = "THOUGHT"
    const val CLIP = "CLIP"
}

object ClipStatus {
    const val UNREAD = "UNREAD"
    const val DIGESTED = "DIGESTED"
}

object MoodType {
    const val CALM = "CALM"           // 平静
    const val JOY = "JOY"             // 微喜
    const val STEADY = "STEADY"       // 笃定
    const val INSIGHT = "INSIGHT"     // 恍然
    const val WEARY = "WEARY"         // 倦怠
    const val MELANCHOLY = "MELANCHOLY" // 惆怅
    const val RELIEVED = "RELIEVED"   // 释然

    val all: List<Pair<String, String>> = listOf(
        CALM to "平静",
        JOY to "微喜",
        STEADY to "笃定",
        INSIGHT to "恍然",
        RELIEVED to "释然",
        WEARY to "倦怠",
        MELANCHOLY to "惆怅",
    )

    fun labelOf(code: String?): String? = all.firstOrNull { it.first == code }?.second
}

object ThemePreference {
    const val SYSTEM = "SYSTEM"
    const val PAPER_LIGHT = "PAPER_LIGHT"
    const val PARCHMENT = "PARCHMENT"
    const val DARK_INK = "DARK_INK"
}

@Entity(
    tableName = "moments",
    indices = [
        Index(value = ["date_key"]),
        Index(value = ["created_at"]),
        Index(value = ["entry_type"]),
    ],
)
data class MomentEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "entry_type") val entryType: String = EntryType.THOUGHT,
    val content: String = "",
    @ColumnInfo(name = "clip_source") val clipSource: String? = null,
    @ColumnInfo(name = "clip_url") val clipUrl: String? = null,
    @ColumnInfo(name = "clip_title") val clipTitle: String? = null,
    @ColumnInfo(name = "clip_raw_text") val clipRawText: String? = null,
    @ColumnInfo(name = "clip_status", defaultValue = "'UNREAD'") val clipStatus: String = ClipStatus.UNREAD,
    val mood: String? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "date_key") val dateKey: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    @ColumnInfo(name = "place_name") val placeName: String? = null,
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false,
)

/**
 * Append-only reflections ("回响 / 追记") written on a past moment to converse with one's past self.
 */
@Entity(
    tableName = "moment_reflections",
    foreignKeys = [
        ForeignKey(
            entity = MomentEntity::class,
            parentColumns = ["id"],
            childColumns = ["moment_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["moment_id"])],
)
data class MomentReflectionEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "moment_id") val momentId: String,
    val content: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "date_key") val dateKey: String,
)

@Entity(
    tableName = "media_attachments",
    foreignKeys = [
        ForeignKey(
            entity = MomentEntity::class,
            parentColumns = ["id"],
            childColumns = ["moment_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["moment_id"])],
)
data class MediaAttachmentEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "moment_id") val momentId: String,
    @ColumnInfo(name = "local_webp_path") val localWebpPath: String,
    @ColumnInfo(name = "original_uri") val originalUri: String? = null,
    val width: Int = 0,
    val height: Int = 0,
    @ColumnInfo(name = "size_bytes") val sizeBytes: Long = 0L,
    @ColumnInfo(name = "taken_at") val takenAt: Long? = null,
    @ColumnInfo(name = "sort_order") val sortOrder: Int = 0,
    @ColumnInfo(name = "remote_key") val remoteKey: String? = null,
)

@Entity(
    tableName = "tags",
    indices = [Index(value = ["name"], unique = true)],
)
data class TagEntity(
    @PrimaryKey val id: String,
    val name: String,
    @ColumnInfo(name = "usage_count") val usageCount: Int = 0,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

@Entity(
    tableName = "moment_tags",
    primaryKeys = ["moment_id", "tag_id"],
    foreignKeys = [
        ForeignKey(
            entity = MomentEntity::class,
            parentColumns = ["id"],
            childColumns = ["moment_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = TagEntity::class,
            parentColumns = ["id"],
            childColumns = ["tag_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["tag_id"])],
)
data class MomentTagCrossRef(
    @ColumnInfo(name = "moment_id") val momentId: String,
    @ColumnInfo(name = "tag_id") val tagId: String,
)

/**
 * Custom user-defined life achievements (created manually by user).
 * System/hidden Steam-like achievements are evaluated dynamically and stored in [UnlockedSystemAchievementEntity].
 */
@Entity(tableName = "achievements")
data class AchievementEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String = "",
    @ColumnInfo(name = "accent_color") val accentColor: String = "AMBER",
    val status: String = "COMPLETED",
    @ColumnInfo(name = "achieved_at") val achievedAt: Long,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

@Entity(
    tableName = "achievement_links",
    foreignKeys = [
        ForeignKey(
            entity = AchievementEntity::class,
            parentColumns = ["id"],
            childColumns = ["achievement_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["achievement_id"]), Index(value = ["target_id"])],
)
data class AchievementLinkEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "achievement_id") val achievementId: String,
    @ColumnInfo(name = "target_type") val targetType: String = "MOMENT",
    @ColumnInfo(name = "target_id") val targetId: String,
    @ColumnInfo(name = "linked_at") val linkedAt: Long,
)

/**
 * Unified memory anchor links for BOTH built-in/atlas achievements (key = "SYS:<code>")
 * and custom achievements (key = "CUSTOM:<id>").
 */
@Entity(
    tableName = "achievement_memories",
    indices = [
        Index(value = ["achievement_key"]),
        Index(value = ["target_id"]),
    ],
)
data class AchievementMemoryEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "achievement_key") val achievementKey: String,
    @ColumnInfo(name = "target_type") val targetType: String = "MOMENT", // MOMENT | VISIT | TRACK
    @ColumnInfo(name = "target_id") val targetId: String,
    @ColumnInfo(name = "linked_at") val linkedAt: Long,
)

/**
 * Records when each built-in / tiered / hidden / atlas achievement was unlocked or attested.
 */
@Entity(tableName = "unlocked_system_achievements")
data class UnlockedSystemAchievementEntity(
    @PrimaryKey val code: String,
    @ColumnInfo(name = "unlocked_at") val unlockedAt: Long,
    @ColumnInfo(defaultValue = "1") val tier: Int = 1,
    @ColumnInfo(name = "tier_history_json", defaultValue = "'{}'") val tierHistoryJson: String = "{}",
    @ColumnInfo(name = "attestation_note", defaultValue = "''") val attestationNote: String = "",
    @ColumnInfo(name = "achieved_date") val achievedDate: String? = null,
    @ColumnInfo(name = "is_manual_attested", defaultValue = "0") val isManualAttested: Boolean = false,
)

/**
 * Single-row personal profile & baseline past life footprint.
 */
@Entity(tableName = "user_profile")
data class UserProfileEntity(
    @PrimaryKey val id: Int = 1,
    val nickname: String = "",
    val gender: String = "SECRET", // MALE | FEMALE | SECRET | OTHER
    @ColumnInfo(name = "birth_date") val birthDate: String? = null, // yyyy-MM-dd
    val hometown: String = "",
    @ColumnInfo(name = "current_city") val currentCity: String = "",
    val motto: String = "",
    @ColumnInfo(name = "visited_cities_csv") val visitedCitiesCsv: String = "",
    @ColumnInfo(name = "updated_at") val updatedAt: Long = 0L,
    @ColumnInfo(name = "motto_updated_at", defaultValue = "0") val mottoUpdatedAt: Long = 0L,
    @ColumnInfo(name = "motto_change_count", defaultValue = "0") val mottoChangeCount: Int = 0,
    @ColumnInfo(name = "has_viewed_life_grid", defaultValue = "0") val hasViewedLifeGrid: Boolean = false,
    @ColumnInfo(name = "has_exported_backup", defaultValue = "0") val hasExportedBackup: Boolean = false,
    @ColumnInfo(name = "echo_review_count", defaultValue = "0") val echoReviewCount: Int = 0,
    @ColumnInfo(name = "theme_mode", defaultValue = "'SYSTEM'") val themeMode: String = ThemePreference.SYSTEM,
)

/**
 * User's past life stages (e.g., "2018-2022 · 大学 · 南京") for self-reflection baseline.
 */
@Entity(tableName = "life_stages")
data class LifeStageEntity(
    @PrimaryKey val id: String,
    val period: String,
    val title: String,
    val city: String = "",
    val note: String = "",
    @ColumnInfo(name = "sort_order") val sortOrder: Int = 0,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

/**
 * Visited places / check-ins captured from device GPS or diary moments.
 */
@Entity(
    tableName = "place_visits",
    indices = [Index(value = ["date_key"]), Index(value = ["city"])],
)
data class PlaceVisitEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "date_key") val dateKey: String,
    val latitude: Double,
    val longitude: Double,
    val city: String = "",
    @ColumnInfo(name = "place_name") val placeName: String,
    @ColumnInfo(name = "visited_at") val visitedAt: Long,
)

/**
 * High-precision walk / exploration trajectory sessions recorded via GPS.
 */
@Entity(
    tableName = "track_sessions",
    indices = [Index(value = ["started_at"])],
)
data class TrackSessionEntity(
    @PrimaryKey val id: String,
    val title: String,
    val city: String = "",
    @ColumnInfo(name = "started_at") val startedAt: Long,
    @ColumnInfo(name = "ended_at") val endedAt: Long,
    @ColumnInfo(name = "distance_meters") val distanceMeters: Double = 0.0,
    @ColumnInfo(name = "point_count") val pointCount: Int = 0,
    @ColumnInfo(name = "points_json") val pointsJson: String = "[]", // Compact [[lat,lng,ts],...]
)

data class MomentWithDetails(
    @Embedded val moment: MomentEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "moment_id",
    )
    val media: List<MediaAttachmentEntity>,
    @Relation(
        parentColumn = "id",
        entityColumn = "id",
        associateBy = Junction(
            value = MomentTagCrossRef::class,
            parentColumn = "moment_id",
            entityColumn = "tag_id",
        ),
    )
    val tags: List<TagEntity>,
    @Relation(
        parentColumn = "id",
        entityColumn = "moment_id",
    )
    val reflections: List<MomentReflectionEntity> = emptyList(),
)
