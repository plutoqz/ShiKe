package com.shike.app.core.database.journal

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface JournalDao {

    @Transaction
    @Query("SELECT * FROM moments WHERE is_deleted = 0 ORDER BY created_at DESC")
    fun observeAllMoments(): Flow<List<MomentWithDetails>>

    @Transaction
    @Query("SELECT * FROM moments WHERE is_deleted = 0 AND entry_type = 'CLIP' ORDER BY created_at DESC")
    fun observeClips(): Flow<List<MomentWithDetails>>

    @Transaction
    @Query(
        """
        SELECT DISTINCT m.* FROM moments m
        LEFT JOIN moment_tags mt ON m.id = mt.moment_id
        LEFT JOIN tags t ON mt.tag_id = t.id
        WHERE m.is_deleted = 0 AND (
            m.content LIKE '%' || :query || '%' OR
            m.clip_title LIKE '%' || :query || '%' OR
            m.place_name LIKE '%' || :query || '%' OR
            t.name LIKE '%' || :query || '%'
        )
        ORDER BY m.created_at DESC
        """,
    )
    fun searchMoments(query: String): Flow<List<MomentWithDetails>>

    @Transaction
    @Query(
        """
        SELECT m.* FROM moments m
        INNER JOIN moment_tags mt ON m.id = mt.moment_id
        WHERE m.is_deleted = 0 AND mt.tag_id = :tagId
        ORDER BY m.created_at DESC
        """,
    )
    fun observeMomentsByTag(tagId: String): Flow<List<MomentWithDetails>>

    @Query("SELECT * FROM tags ORDER BY usage_count DESC, name ASC")
    fun observeAllTags(): Flow<List<TagEntity>>

    @Query("SELECT * FROM tags WHERE name = :name LIMIT 1")
    suspend fun findTagByName(name: String): TagEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMoment(moment: MomentEntity)

    @Update
    suspend fun updateMoment(moment: MomentEntity)

    @Query("UPDATE moments SET is_deleted = 1, updated_at = :updatedAt WHERE id = :momentId")
    suspend fun softDeleteMoment(momentId: String, updatedAt: Long)

    @Query("UPDATE moments SET is_deleted = 0, updated_at = :updatedAt WHERE id = :momentId")
    suspend fun restoreMoment(momentId: String, updatedAt: Long)

    @Query("UPDATE moments SET clip_status = :status, updated_at = :updatedAt WHERE id = :momentId")
    suspend fun updateClipStatus(momentId: String, status: String, updatedAt: Long)

    // Moment reflections (追记 / 回响)
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReflection(reflection: MomentReflectionEntity)

    @Query("DELETE FROM moment_reflections WHERE id = :id")
    suspend fun deleteReflection(id: String)

    @Query("SELECT * FROM moment_reflections ORDER BY created_at ASC")
    suspend fun getAllReflectionsSnapshot(): List<MomentReflectionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMedia(media: List<MediaAttachmentEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTag(tag: TagEntity)

    @Query("UPDATE tags SET usage_count = usage_count + 1 WHERE id = :tagId")
    suspend fun incrementTagUsage(tagId: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMomentTag(ref: MomentTagCrossRef)

    @Query("DELETE FROM moment_tags WHERE moment_id = :momentId")
    suspend fun clearMomentTags(momentId: String)

    // Custom achievements
    @Query("SELECT * FROM achievements ORDER BY achieved_at DESC")
    fun observeAchievements(): Flow<List<AchievementEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAchievement(achievement: AchievementEntity)

    @Query("DELETE FROM achievements WHERE id = :id")
    suspend fun deleteAchievement(id: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAchievementLink(link: AchievementLinkEntity)

    // Unified achievement memory anchors (for both system/atlas & custom achievements)
    @Query("SELECT * FROM achievement_memories ORDER BY linked_at DESC")
    fun observeAchievementMemories(): Flow<List<AchievementMemoryEntity>>

    @Query("SELECT * FROM achievement_memories ORDER BY linked_at DESC")
    suspend fun getAllAchievementMemoriesSnapshot(): List<AchievementMemoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAchievementMemory(memory: AchievementMemoryEntity)

    @Query("DELETE FROM achievement_memories WHERE achievement_key = :achievementKey AND target_id = :targetId")
    suspend fun deleteAchievementMemory(achievementKey: String, targetId: String)

    // Unlocked built-in / hidden / tiered / atlas achievements
    @Query("SELECT * FROM unlocked_system_achievements ORDER BY unlocked_at DESC")
    fun observeUnlockedSystemAchievements(): Flow<List<UnlockedSystemAchievementEntity>>

    @Query("SELECT * FROM unlocked_system_achievements")
    suspend fun getUnlockedSystemAchievementsSnapshot(): List<UnlockedSystemAchievementEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertUnlockedSystemAchievement(entity: UnlockedSystemAchievementEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUnlockedSystemAchievement(entity: UnlockedSystemAchievementEntity)

    @Query("DELETE FROM unlocked_system_achievements WHERE code = :code AND is_manual_attested = 1")
    suspend fun revokeManualAttestedAchievement(code: String)

    // User profile & past life stages
    @Query("SELECT * FROM user_profile WHERE id = 1 LIMIT 1")
    fun observeUserProfile(): Flow<UserProfileEntity?>

    @Query("SELECT * FROM user_profile WHERE id = 1 LIMIT 1")
    suspend fun getUserProfileSnapshot(): UserProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUserProfile(profile: UserProfileEntity)

    @Query("SELECT * FROM life_stages ORDER BY sort_order ASC, created_at ASC")
    fun observeLifeStages(): Flow<List<LifeStageEntity>>

    @Query("SELECT * FROM life_stages ORDER BY sort_order ASC, created_at ASC")
    suspend fun getLifeStagesSnapshot(): List<LifeStageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLifeStage(stage: LifeStageEntity)

    @Query("DELETE FROM life_stages WHERE id = :id")
    suspend fun deleteLifeStage(id: String)

    // Place visits & walk tracks
    @Query("SELECT * FROM place_visits ORDER BY visited_at DESC")
    fun observePlaceVisits(): Flow<List<PlaceVisitEntity>>

    @Query("SELECT * FROM place_visits ORDER BY visited_at DESC")
    suspend fun getPlaceVisitsSnapshot(): List<PlaceVisitEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaceVisit(visit: PlaceVisitEntity)

    @Query("DELETE FROM place_visits WHERE id = :id")
    suspend fun deletePlaceVisit(id: String)

    @Query("SELECT * FROM track_sessions ORDER BY started_at DESC")
    fun observeTrackSessions(): Flow<List<TrackSessionEntity>>

    @Query("SELECT * FROM track_sessions ORDER BY started_at DESC")
    suspend fun getTrackSessionsSnapshot(): List<TrackSessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrackSession(session: TrackSessionEntity)

    @Query("DELETE FROM track_sessions WHERE id = :id")
    suspend fun deleteTrackSession(id: String)

    // Snapshots for backup
    @Transaction
    @Query("SELECT * FROM moments WHERE is_deleted = 0 ORDER BY created_at DESC")
    suspend fun getAllMomentsSnapshot(): List<MomentWithDetails>

    @Query("SELECT * FROM tags ORDER BY name ASC")
    suspend fun getAllTagsSnapshot(): List<TagEntity>

    @Query("SELECT * FROM achievements ORDER BY achieved_at DESC")
    suspend fun getAllAchievementsSnapshot(): List<AchievementEntity>

    @Query("SELECT * FROM achievement_links")
    suspend fun getAllAchievementLinksSnapshot(): List<AchievementLinkEntity>

    @Query("SELECT COALESCE(SUM(size_bytes), 0) FROM media_attachments")
    fun observeTotalMediaBytes(): Flow<Long>
}
