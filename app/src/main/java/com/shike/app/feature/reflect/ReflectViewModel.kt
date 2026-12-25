package com.shike.app.feature.reflect

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shike.app.ShikeContainer
import com.shike.app.core.achievements.AchievementCatalog
import com.shike.app.core.database.journal.AchievementEntity
import com.shike.app.core.database.journal.AchievementMemoryEntity
import com.shike.app.core.database.journal.LifeStageEntity
import com.shike.app.core.database.journal.MomentEntity
import com.shike.app.core.database.journal.MomentWithDetails
import com.shike.app.core.database.journal.PlaceVisitEntity
import com.shike.app.core.database.journal.TagEntity
import com.shike.app.core.database.journal.TrackSessionEntity
import com.shike.app.core.database.journal.UserProfileEntity
import com.shike.app.core.location.ActiveWalkState
import com.shike.app.core.location.ResolvedLocation
import com.shike.app.core.location.WalkTrackStateHolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate

data class EchoUiState(
    val label: String = "✦ 往日回响",
    val current: MomentWithDetails? = null,
    val totalCount: Int = 0,
)

data class ReflectDataState(
    val allMoments: List<MomentWithDetails> = emptyList(),
    val tags: List<TagEntity> = emptyList(),
    val customAchievements: List<AchievementEntity> = emptyList(),
    val achievementMemories: List<AchievementMemoryEntity> = emptyList(),
    val lifeStages: List<LifeStageEntity> = emptyList(),
    val placeVisits: List<PlaceVisitEntity> = emptyList(),
    val trackSessions: List<TrackSessionEntity> = emptyList(),
    val userProfile: UserProfileEntity? = null,
    val totalMediaBytes: Long = 0L,
    val allLitCities: List<String> = emptyList(),
)

class ReflectViewModel(
    private val container: ShikeContainer,
) : ViewModel() {

    private val repo = container.journalRepository

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedTagName = MutableStateFlow<String?>(null)
    val selectedTagName: StateFlow<String?> = _selectedTagName.asStateFlow()

    private val _echoSeed = MutableStateFlow(0)

    val activeWalkState: StateFlow<ActiveWalkState> = WalkTrackStateHolder.state

    val dataState: StateFlow<ReflectDataState> = combine(
        combine(
            repo.observeAllMoments(),
            repo.observeAllTags(),
            repo.observeAchievements(),
            repo.observeAchievementMemories(),
            repo.observeLifeStages(),
        ) { moments, tags, custom, memories, stages ->
            ReflectCorePart(moments, tags, custom, memories, stages)
        },
        combine(
            repo.observePlaceVisits(),
            repo.observeTrackSessions(),
            repo.observeUserProfile(),
            repo.observeTotalMediaBytes(),
        ) { visits, tracks, profile, bytes ->
            ReflectAuxPart(visits, tracks, profile, bytes)
        },
    ) { core, aux ->
        ReflectDataState(
            allMoments = core.moments,
            tags = core.tags,
            customAchievements = core.custom,
            achievementMemories = core.memories,
            lifeStages = core.stages,
            placeVisits = aux.visits,
            trackSessions = aux.tracks,
            userProfile = aux.profile,
            totalMediaBytes = aux.bytes,
            allLitCities = AchievementCatalog.collectAllLitCities(aux.profile, aux.visits, aux.tracks),
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReflectDataState())

    /**
     * Off-main-thread filtering for Review search & tag filter.
     */
    val filteredReviewMoments: StateFlow<List<MomentWithDetails>> = combine(
        repo.observeAllMoments(),
        _searchQuery,
        _selectedTagName,
    ) { moments, query, tagName ->
        if (query.isBlank() && tagName == null) {
            emptyList()
        } else {
            moments.filter { detail ->
                val matchesQuery = query.isBlank() ||
                    detail.moment.content.contains(query, ignoreCase = true) ||
                    detail.moment.clipTitle.orEmpty().contains(query, ignoreCase = true) ||
                    detail.moment.placeName.orEmpty().contains(query, ignoreCase = true) ||
                    detail.tags.any { it.name.contains(query, ignoreCase = true) } ||
                    detail.reflections.any { it.content.contains(query, ignoreCase = true) }
                val matchesTag = tagName == null || detail.tags.any { it.name == tagName }
                matchesQuery && matchesTag
            }
        }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val echoState: StateFlow<EchoUiState> = combine(
        repo.observeAllMoments(),
        _echoSeed,
    ) { moments, seed ->
        val today = LocalDate.now()
        val todayKey = today.toString()
        val todayMd = "%02d-%02d".format(today.monthValue, today.dayOfMonth)
        val withText = moments.filter { it.moment.content.isNotBlank() }
        val onThisDayPast = withText.filter { it.moment.dateKey != todayKey && it.moment.dateKey.endsWith(todayMd) }
        val (label, candidates) = when {
            onThisDayPast.isNotEmpty() -> "✦ 往年今日" to onThisDayPast
            else -> {
                val pastDays = withText.filter { it.moment.dateKey != todayKey }
                if (pastDays.isNotEmpty()) "✦ 往日回响" to pastDays.reversed()
                else "✦ 往日回响" to withText
            }
        }
        val current = if (candidates.isEmpty()) null else candidates[seed % candidates.size]
        EchoUiState(label = label, current = current, totalCount = candidates.size)
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), EchoUiState())

    fun resolveMediaFile(relativePath: String): File =
        container.mediaCompressor.resolveLocalFile(relativePath)

    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
    }

    fun toggleTagFilter(tagName: String) {
        _selectedTagName.update { if (it == tagName) null else tagName }
    }

    fun clearSearchAndTag() {
        _searchQuery.value = ""
        _selectedTagName.value = null
    }

    fun cycleEcho() {
        _echoSeed.update { it + 1 }
    }

    fun markLifeGridViewed() {
        viewModelScope.launch { repo.markLifeGridViewed() }
    }

    suspend fun selectTheme(themeMode: String) {
        repo.saveThemePreference(themeMode)
    }

    suspend fun createCustomAchievement(title: String, description: String, accentColor: String) {
        repo.createAchievement(title, description, accentColor)
    }

    suspend fun deleteCustomAchievement(id: String) {
        repo.deleteAchievement(id)
    }

    suspend fun attestAchievement(code: String, note: String, achievedDate: String?, linkedMomentId: String?) {
        repo.attestAchievement(code, note, achievedDate, linkedMomentId)
    }

    suspend fun revokeAttestation(code: String) {
        repo.revokeManualAttestation(code)
    }

    suspend fun linkAchievementMemory(achievementKey: String, momentId: String) {
        repo.linkAchievementMemory(achievementKey, "MOMENT", momentId)
    }

    suspend fun unlinkAchievementMemory(achievementKey: String, momentId: String) {
        repo.unlinkAchievementMemory(achievementKey, momentId)
    }

    suspend fun createManualClip(rawUrlOrText: String, note: String) {
        repo.createClip(note = note, rawSharedText = rawUrlOrText)
    }

    suspend fun updateMoment(moment: MomentEntity, newContent: String, newClipTitle: String?) {
        repo.updateMomentContent(moment, newContent, newClipTitle)
    }

    suspend fun updateClipStatus(momentId: String, status: String) {
        repo.updateClipStatus(momentId, status)
    }

    suspend fun checkInCurrentLocation(): Result<ResolvedLocation> {
        return container.locationProvider.fetchCurrentLocation().onSuccess { loc ->
            repo.recordPlaceVisit(
                latitude = loc.latitude,
                longitude = loc.longitude,
                city = loc.city,
                placeName = loc.placeName,
            )
        }
    }

    suspend fun deletePlaceVisit(id: String) {
        repo.deletePlaceVisit(id)
    }

    suspend fun deleteTrackSession(id: String) {
        repo.deleteTrackSession(id)
    }

    private data class ReflectCorePart(
        val moments: List<MomentWithDetails>,
        val tags: List<TagEntity>,
        val custom: List<AchievementEntity>,
        val memories: List<AchievementMemoryEntity>,
        val stages: List<LifeStageEntity>,
    )

    private data class ReflectAuxPart(
        val visits: List<PlaceVisitEntity>,
        val tracks: List<TrackSessionEntity>,
        val profile: UserProfileEntity?,
        val bytes: Long,
    )
}
