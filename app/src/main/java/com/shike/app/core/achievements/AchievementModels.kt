package com.shike.app.core.achievements

import com.shike.app.core.database.journal.AchievementEntity
import com.shike.app.core.database.journal.AchievementMemoryEntity
import com.shike.app.core.database.journal.LifeStageEntity
import com.shike.app.core.database.journal.MomentWithDetails
import com.shike.app.core.database.journal.PlaceVisitEntity
import com.shike.app.core.database.journal.TagEntity
import com.shike.app.core.database.journal.TrackSessionEntity
import com.shike.app.core.database.journal.UserProfileEntity
import java.time.LocalDate
import java.time.ZoneId

enum class AchievementCategory(val label: String) {
    TIERED("进阶"),
    LIFE("经历"),
    GROWTH("成长"),
    MILESTONE("成绩"),
    HISTORY("历史"),
    PHILOSOPHY("哲学"),
    HIDDEN("隐藏"),
}

enum class AchievementRarity(val label: String) {
    COMMON("素印"),
    RARE("琥珀"),
    EPIC("鎏金"),
    HIDDEN("秘藏"),
}

enum class AchievementTriggerMode(val label: String) {
    AUTO("自动感应"),
    TIERED("阶梯积累"),
    ATTESTABLE("人生印证"),
}

data class AchievementTier(
    val level: Int,
    val title: String,
    val gradeLabel: String, // 素印 | 青铜 | 琥珀 | 鎏金 | 传世
    val target: Int,
)

data class AchievementDefinition(
    val code: String,
    val title: String,
    val description: String,
    val poeticQuote: String = "",
    val category: AchievementCategory,
    val triggerMode: AchievementTriggerMode = AchievementTriggerMode.AUTO,
    val hiddenHint: String = "",
    val isHidden: Boolean = false,
    val rarity: AchievementRarity = AchievementRarity.COMMON,
    val target: Int = 1,
    val unit: String = "",
    val iconKey: String = "STAR",
    val tiers: List<AchievementTier> = emptyList(),
    val resonanceKeywords: List<String> = emptyList(),
) {
    val isTiered: Boolean get() = tiers.isNotEmpty()
    val maxTier: Int get() = if (tiers.isEmpty()) 1 else tiers.size
}

data class EvaluatedAchievement(
    val def: AchievementDefinition,
    val current: Int,
    val currentTier: Int,          // 0 if locked, 1..maxTier if unlocked
    val nextTier: AchievementTier?, // null if maxed out or non-tiered unlocked
    val unlocked: Boolean,
    val unlockedAt: Long?,
    val attestationNote: String = "",
    val achievedDate: String? = null,
    val isManualAttested: Boolean = false,
    val memoryCount: Int = 0,
) {
    val displayTitle: String
        get() = if (def.isTiered && currentTier > 0) {
            def.tiers.getOrNull(currentTier - 1)?.title ?: def.title
        } else {
            def.title
        }

    val currentGradeLabel: String
        get() = if (def.isTiered) {
            if (currentTier > 0) def.tiers.getOrNull(currentTier - 1)?.gradeLabel ?: def.rarity.label
            else "未启"
        } else {
            def.rarity.label
        }

    val effectiveTarget: Int
        get() = when {
            def.isTiered -> nextTier?.target ?: def.tiers.last().target
            else -> def.target
        }

    val progressFraction: Float
        get() = when {
            def.isTiered && nextTier == null && unlocked -> 1f
            effectiveTarget <= 0 -> if (unlocked) 1f else 0f
            else -> (current.toFloat() / effectiveTarget.toFloat()).coerceIn(0f, 1f)
        }
}

data class AchievementContext(
    val moments: List<MomentWithDetails>,
    val tags: List<TagEntity>,
    val visits: List<PlaceVisitEntity>,
    val tracks: List<TrackSessionEntity>,
    val profile: UserProfileEntity?,
    val lifeStages: List<LifeStageEntity> = emptyList(),
    val customAchievements: List<AchievementEntity> = emptyList(),
    val memories: List<AchievementMemoryEntity> = emptyList(),
    val hasVaultSecret: Boolean = false,
    val today: LocalDate = LocalDate.now(),
    val zoneId: ZoneId = ZoneId.systemDefault(),
)

data class AchievementUnlockEvent(
    val definition: AchievementDefinition,
    val achievedTier: Int,
    val tierTitle: String,
    val isUpgrade: Boolean,
)
