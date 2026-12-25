package com.shike.app.core.database.journal

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        MomentEntity::class,
        MomentReflectionEntity::class,
        MediaAttachmentEntity::class,
        TagEntity::class,
        MomentTagCrossRef::class,
        AchievementEntity::class,
        AchievementLinkEntity::class,
        AchievementMemoryEntity::class,
        UnlockedSystemAchievementEntity::class,
        UserProfileEntity::class,
        LifeStageEntity::class,
        PlaceVisitEntity::class,
        TrackSessionEntity::class,
    ],
    version = 3,
    exportSchema = false,
)
abstract class JournalDatabase : RoomDatabase() {
    abstract fun journalDao(): JournalDao

    companion object {
        const val DB_NAME = "journal.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS unlocked_system_achievements (
                        code TEXT NOT NULL PRIMARY KEY,
                        unlocked_at INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS user_profile (
                        id INTEGER NOT NULL PRIMARY KEY,
                        nickname TEXT NOT NULL,
                        gender TEXT NOT NULL,
                        birth_date TEXT,
                        hometown TEXT NOT NULL,
                        current_city TEXT NOT NULL,
                        motto TEXT NOT NULL,
                        visited_cities_csv TEXT NOT NULL,
                        updated_at INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS life_stages (
                        id TEXT NOT NULL PRIMARY KEY,
                        period TEXT NOT NULL,
                        title TEXT NOT NULL,
                        city TEXT NOT NULL,
                        note TEXT NOT NULL,
                        sort_order INTEGER NOT NULL,
                        created_at INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS place_visits (
                        id TEXT NOT NULL PRIMARY KEY,
                        date_key TEXT NOT NULL,
                        latitude REAL NOT NULL,
                        longitude REAL NOT NULL,
                        city TEXT NOT NULL,
                        place_name TEXT NOT NULL,
                        visited_at INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_place_visits_date_key ON place_visits(date_key)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_place_visits_city ON place_visits(city)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS track_sessions (
                        id TEXT NOT NULL PRIMARY KEY,
                        title TEXT NOT NULL,
                        city TEXT NOT NULL,
                        started_at INTEGER NOT NULL,
                        ended_at INTEGER NOT NULL,
                        distance_meters REAL NOT NULL,
                        point_count INTEGER NOT NULL,
                        points_json TEXT NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_track_sessions_started_at ON track_sessions(started_at)")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // 1. Moments: mood & clip_status
                db.execSQL("ALTER TABLE moments ADD COLUMN clip_status TEXT NOT NULL DEFAULT 'UNREAD'")
                db.execSQL("ALTER TABLE moments ADD COLUMN mood TEXT")

                // 2. Moment reflections (追记 / 回响)
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS moment_reflections (
                        id TEXT NOT NULL PRIMARY KEY,
                        moment_id TEXT NOT NULL,
                        content TEXT NOT NULL,
                        created_at INTEGER NOT NULL,
                        date_key TEXT NOT NULL,
                        FOREIGN KEY(moment_id) REFERENCES moments(id) ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_moment_reflections_moment_id ON moment_reflections(moment_id)")

                // 3. Unified achievement memories
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS achievement_memories (
                        id TEXT NOT NULL PRIMARY KEY,
                        achievement_key TEXT NOT NULL,
                        target_type TEXT NOT NULL,
                        target_id TEXT NOT NULL,
                        linked_at INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_achievement_memories_achievement_key ON achievement_memories(achievement_key)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_achievement_memories_target_id ON achievement_memories(target_id)")

                // 4. Unlocked system achievements: tiering & manual atlas attestation
                db.execSQL("ALTER TABLE unlocked_system_achievements ADD COLUMN tier INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE unlocked_system_achievements ADD COLUMN tier_history_json TEXT NOT NULL DEFAULT '{}'")
                db.execSQL("ALTER TABLE unlocked_system_achievements ADD COLUMN attestation_note TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE unlocked_system_achievements ADD COLUMN achieved_date TEXT")
                db.execSQL("ALTER TABLE unlocked_system_achievements ADD COLUMN is_manual_attested INTEGER NOT NULL DEFAULT 0")

                // 5. User profile: philosophy milestones & theme preference
                db.execSQL("ALTER TABLE user_profile ADD COLUMN motto_updated_at INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN motto_change_count INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN has_viewed_life_grid INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN has_exported_backup INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN echo_review_count INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE user_profile ADD COLUMN theme_mode TEXT NOT NULL DEFAULT 'SYSTEM'")
            }
        }

        fun build(context: Context): JournalDatabase = Room.databaseBuilder(
            context.applicationContext,
            JournalDatabase::class.java,
            DB_NAME,
        )
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
            .build()
    }
}
