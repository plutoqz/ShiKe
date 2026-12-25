package com.shike.app.feature.today

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shike.app.ShikeContainer
import com.shike.app.core.calendar.SolarTermCalendar
import com.shike.app.core.clip.ParsedClip
import com.shike.app.core.database.journal.AchievementEntity
import com.shike.app.core.database.journal.MomentEntity
import com.shike.app.core.database.journal.MomentWithDetails
import com.shike.app.core.database.journal.TagEntity
import com.shike.app.core.database.journal.UserProfileEntity
import com.shike.app.core.location.ResolvedLocation
import com.shike.app.core.repository.ResonancePrompt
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
import java.time.YearMonth
import java.time.temporal.ChronoUnit

data class TodayComposerState(
    val text: String = "",
    val expanded: Boolean = false,
    val selectedImages: List<Uri> = emptyList(),
    val selectedTags: List<String> = emptyList(),
    val customTagInput: String = "",
    val showTagRow: Boolean = false,
    val showMoodRow: Boolean = false,
    val selectedMood: String? = null,
    val resolvedLocation: ResolvedLocation? = null,
    val placeInput: String = "",
    val showPlaceEditor: Boolean = false,
    val isLocating: Boolean = false,
    val isSaving: Boolean = false,
)

data class TodayFeedUiState(
    val today: LocalDate = LocalDate.now(),
    val todayKey: String = LocalDate.now().toString(),
    val lunarLabel: String? = SolarTermCalendar.lunarDateLabel(LocalDate.now()),
    val solarCaption: String = SolarTermCalendar.headerSolarTermCaption(LocalDate.now()),
    val isBirthdayToday: Boolean = false,
    val livedDaysToday: Long? = null,
    val nickname: String = "",
    val todayPlaces: List<String> = emptyList(),
    val recordedDates: Set<String> = emptySet(),
    val selectedDateFilter: String? = null,
    val displayedMoments: List<MomentWithDetails> = emptyList(),
    val groupedByDate: Map<String, List<MomentWithDetails>> = emptyMap(),
    val existingTags: List<TagEntity> = emptyList(),
    val customAchievements: List<AchievementEntity> = emptyList(),
)

class TodayViewModel(
    private val container: ShikeContainer,
) : ViewModel() {

    private val repo = container.journalRepository

    private val _selectedDateFilter = MutableStateFlow<String?>(null)
    val selectedDateFilter: StateFlow<String?> = _selectedDateFilter.asStateFlow()

    private val _calendarMonth = MutableStateFlow(YearMonth.now())
    val calendarMonth: StateFlow<YearMonth> = _calendarMonth.asStateFlow()

    private val _showCalendarDrawer = MutableStateFlow(false)
    val showCalendarDrawer: StateFlow<Boolean> = _showCalendarDrawer.asStateFlow()

    private val _composer = MutableStateFlow(TodayComposerState())
    val composer: StateFlow<TodayComposerState> = _composer.asStateFlow()

    private val _activeResonance = MutableStateFlow<ResonancePrompt?>(null)
    val activeResonance: StateFlow<ResonancePrompt?> = _activeResonance.asStateFlow()

    val feedState: StateFlow<TodayFeedUiState> = combine(
        repo.observeAllMoments(),
        repo.observeAllTags(),
        repo.observeUserProfile(),
        repo.observeAchievements(),
        _selectedDateFilter,
    ) { moments, tags, profile, customAchievements, dateFilter ->
        buildFeedState(moments, tags, profile, customAchievements, dateFilter)
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodayFeedUiState())

    init {
        viewModelScope.launch {
            repo.resonancePrompts.collect { prompt ->
                _activeResonance.value = prompt
            }
        }
    }

    fun resolveMediaFile(relativePath: String): File =
        container.mediaCompressor.resolveLocalFile(relativePath)

    // Calendar & filter controls
    fun toggleCalendarDrawer() {
        _showCalendarDrawer.update { !it }
    }

    fun prevCalendarMonth() {
        _calendarMonth.update { it.minusMonths(1) }
    }

    fun nextCalendarMonth() {
        _calendarMonth.update { it.plusMonths(1) }
    }

    fun selectDateFilter(dateKey: String) {
        _selectedDateFilter.update { if (it == dateKey) null else dateKey }
        _showCalendarDrawer.value = false
    }

    fun clearDateFilter() {
        _selectedDateFilter.value = null
    }

    // Composer draft mutations (preserved across tab switches & config changes)
    fun onTextChange(value: String) {
        _composer.update { st ->
            st.copy(
                text = value,
                expanded = if (!st.expanded && value.isNotEmpty()) true else st.expanded,
            )
        }
    }

    fun addImages(uris: List<Uri>) {
        if (uris.isEmpty()) return
        _composer.update { st ->
            st.copy(
                selectedImages = st.selectedImages + uris,
                expanded = true,
            )
        }
    }

    fun removeImage(uri: Uri) {
        _composer.update { st -> st.copy(selectedImages = st.selectedImages - uri) }
    }

    fun toggleMoodRow() {
        _composer.update { st ->
            val next = !st.showMoodRow
            st.copy(showMoodRow = next, expanded = st.expanded || next)
        }
    }

    fun selectMood(code: String) {
        _composer.update { st ->
            st.copy(selectedMood = if (st.selectedMood == code) null else code)
        }
    }

    fun toggleTagRow() {
        _composer.update { st ->
            val next = !st.showTagRow
            st.copy(showTagRow = next, expanded = st.expanded || next)
        }
    }

    fun toggleTag(name: String) {
        _composer.update { st ->
            val nextTags = if (name in st.selectedTags) st.selectedTags - name else st.selectedTags + name
            st.copy(selectedTags = nextTags)
        }
    }

    fun onCustomTagInputChange(value: String) {
        _composer.update { it.copy(customTagInput = value) }
    }

    fun addCustomTag() {
        _composer.update { st ->
            val cleaned = st.customTagInput.trim().removePrefix("#")
            val nextTags = if (cleaned.isNotBlank() && cleaned !in st.selectedTags) {
                st.selectedTags + cleaned
            } else {
                st.selectedTags
            }
            st.copy(selectedTags = nextTags, customTagInput = "")
        }
    }

    fun onPlaceInputChange(value: String) {
        _composer.update { it.copy(placeInput = value) }
    }

    fun togglePlaceEditor() {
        _composer.update { it.copy(showPlaceEditor = !it.showPlaceEditor) }
    }

    fun openManualPlaceEditor() {
        _composer.update { it.copy(showPlaceEditor = true, expanded = true) }
    }

    fun clearLocation() {
        _composer.update { it.copy(resolvedLocation = null, placeInput = "", showPlaceEditor = false) }
    }

    fun fetchCurrentLocation(onFailureMessage: (String) -> Unit) {
        if (_composer.value.isLocating) return
        _composer.update { it.copy(isLocating = true, expanded = true) }
        viewModelScope.launch {
            val res = container.locationProvider.fetchCurrentLocation()
            res.onSuccess { loc ->
                _composer.update {
                    it.copy(
                        resolvedLocation = loc,
                        placeInput = loc.placeName,
                        showPlaceEditor = false,
                        isLocating = false,
                    )
                }
            }.onFailure { err ->
                _composer.update { it.copy(isLocating = false, showPlaceEditor = true) }
                onFailureMessage(err.message ?: "定位失败，可手动输入地点")
            }
        }
    }

    fun submitThought(onSaved: () -> Unit = {}) {
        val current = _composer.value
        if ((current.text.isBlank() && current.selectedImages.isEmpty()) || current.isSaving) return
        _composer.update { it.copy(isSaving = true) }

        val loc = current.resolvedLocation
        val placeToSave = current.placeInput.takeIf { it.isNotBlank() } ?: loc?.placeName

        viewModelScope.launch {
            try {
                repo.createThought(
                    content = current.text,
                    imageUris = current.selectedImages,
                    tagNames = current.selectedTags,
                    placeName = placeToSave,
                    latitude = loc?.latitude,
                    longitude = loc?.longitude,
                    city = loc?.city,
                    mood = current.selectedMood,
                )
                _composer.value = TodayComposerState()
                onSaved()
            } finally {
                _composer.update { it.copy(isSaving = false) }
            }
        }
    }

    suspend fun acceptClipboardClip(clip: ParsedClip) {
        repo.createClip(note = "", rawSharedText = clip.rawText)
    }

    suspend fun acceptResonance(prompt: ResonancePrompt) {
        val moment = feedState.value.displayedMoments.firstOrNull { it.moment.id == prompt.momentId }
        repo.attestAchievement(
            code = prompt.definition.code,
            note = moment?.moment?.content?.take(80).orEmpty(),
            achievedDate = moment?.moment?.dateKey ?: LocalDate.now().toString(),
            linkedMomentId = prompt.momentId,
        )
        _activeResonance.value = null
    }

    fun dismissResonance() {
        _activeResonance.value = null
    }

    suspend fun updateMoment(entity: MomentEntity, newContent: String) {
        repo.updateMomentContent(entity, newContent)
    }

    suspend fun addReflection(momentId: String, content: String) {
        repo.addReflection(momentId, content)
    }

    suspend fun deleteReflection(reflectionId: String) {
        repo.deleteReflection(reflectionId)
    }

    suspend fun linkMomentToAchievement(achievementKey: String, momentId: String) {
        repo.linkAchievementMemory(achievementKey, "MOMENT", momentId)
    }

    private fun buildFeedState(
        moments: List<MomentWithDetails>,
        tags: List<TagEntity>,
        profile: UserProfileEntity?,
        customAchievements: List<AchievementEntity>,
        dateFilter: String?,
    ): TodayFeedUiState {
        val today = LocalDate.now()
        val todayKey = today.toString()
        val birth = profile?.birthDate?.takeIf { it.length >= 10 }?.let {
            runCatching { LocalDate.parse(it) }.getOrNull()
        }
        val isBirthday = birth != null && birth.monthValue == today.monthValue && birth.dayOfMonth == today.dayOfMonth
        val livedDays = birth?.let { ChronoUnit.DAYS.between(it, today).takeIf { d -> d >= 0 } }
        val todayPlaces = moments
            .filter { it.moment.dateKey == todayKey }
            .mapNotNull { it.moment.placeName?.takeIf { p -> p.isNotBlank() } }
            .distinct()
        val recordedDates = moments.map { it.moment.dateKey }.toSet()
        val displayed = if (dateFilter == null) moments else moments.filter { it.moment.dateKey == dateFilter }
        val grouped = displayed.groupBy { it.moment.dateKey }

        return TodayFeedUiState(
            today = today,
            todayKey = todayKey,
            lunarLabel = SolarTermCalendar.lunarDateLabel(today),
            solarCaption = SolarTermCalendar.headerSolarTermCaption(today),
            isBirthdayToday = isBirthday,
            livedDaysToday = livedDays,
            nickname = profile?.nickname.orEmpty(),
            todayPlaces = todayPlaces,
            recordedDates = recordedDates,
            selectedDateFilter = dateFilter,
            displayedMoments = displayed,
            groupedByDate = grouped,
            existingTags = tags,
            customAchievements = customAchievements,
        )
    }
}
