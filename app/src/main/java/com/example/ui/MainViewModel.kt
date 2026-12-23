package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.EyeDApp
import com.example.data.db.SessionEntity
import com.example.data.prefs.ThemeMode
import com.example.data.prefs.UserPreferences
import com.example.data.repository.DaySummary
import com.example.data.repository.HistoryRange
import com.example.data.repository.HistorySummary
import com.example.data.repository.SessionRepository
import com.example.data.repository.StreakSummary
import com.example.tracking.DebugSnapshot
import com.example.tracking.DebugTelemetryStore
import com.example.tracking.LiveTrackingState
import com.example.tracking.TrackedApp
import com.example.tracking.TrackingStateStore
import com.example.util.PermissionStatus
import com.example.util.PermissionUtils
import com.example.widget.EyeDWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

data class HistoryUiState(
    val range: HistoryRange = HistoryRange.WEEK,
    val anchorDate: LocalDate = LocalDate.now(),
    val selectedBarId: String? = null,
    val selectedAppFilter: TrackedApp? = null,
    val summary: HistorySummary = SessionRepository.buildHistorySummary(
        emptyList(),
        HistoryRange.WEEK,
        LocalDate.now()
    ),
    val filteredSessions: List<SessionEntity> = emptyList()
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as EyeDApp
    private val sessionRepo = app.container.sessionRepository
    private val prefsRepo = app.container.preferencesRepository

    val preferences: StateFlow<UserPreferences> = prefsRepo.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserPreferences())

    private val _prefsLoaded = MutableStateFlow(false)
    val prefsLoaded: StateFlow<Boolean> = _prefsLoaded.asStateFlow()

    val liveTrackingState: StateFlow<LiveTrackingState> = TrackingStateStore.liveState
    val debugSnapshot: StateFlow<DebugSnapshot> = DebugTelemetryStore.snapshot

    private val _permissionStatus = MutableStateFlow(PermissionUtils.checkStatus(application))
    val permissionStatus: StateFlow<PermissionStatus> = _permissionStatus.asStateFlow()

    private val _historyRange = MutableStateFlow(HistoryRange.WEEK)
    private val _historyAnchor = MutableStateFlow(LocalDate.now())
    private val _selectedBarId = MutableStateFlow<String?>(null)
    private val _selectedAppFilter = MutableStateFlow<TrackedApp?>(null)

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _todayDateKey = MutableStateFlow(SessionRepository.todayDateKey())

    private val mergedSessions = combine(
        sessionRepo.allSessions,
        liveTrackingState
    ) { savedSessions, liveState ->
        if (liveState.pendingSegments.isEmpty()) {
            savedSessions
        } else {
            val existingKeys = savedSessions.mapTo(HashSet(savedSessions.size)) {
                "${it.app}|${it.startTimeMillis}|${it.dateKey}"
            }
            val synthetic = liveState.pendingSegments.mapIndexedNotNull { idx, seg ->
                val dedupKey = "${seg.app.name}|${seg.startTimeMillis}|${seg.dateKey}"
                if (dedupKey in existingKeys) {
                    null
                } else {
                    SessionEntity(
                        id = -(idx + 1L),
                        app = seg.app.name,
                        startTimeMillis = seg.startTimeMillis,
                        endTimeMillis = seg.endTimeMillis,
                        durationMillis = seg.durationMillis,
                        videoCount = seg.videoCount,
                        dateKey = seg.dateKey,
                        hourOfDay = seg.hourOfDay,
                        timezoneId = seg.timezoneId
                    )
                }
            }
            if (synthetic.isEmpty()) savedSessions else synthetic + savedSessions
        }
    }

    val todaySummary: StateFlow<DaySummary> = combine(
        mergedSessions,
        _todayDateKey
    ) { allSessions, dateKey ->
        val todays = allSessions.filter { it.dateKey == dateKey }
        SessionRepository.summarizeDay(dateKey, todays)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        SessionRepository.summarizeDay(SessionRepository.todayDateKey(), emptyList())
    )

    val averageDailyMillis: StateFlow<Long?> = combine(
        mergedSessions,
        _todayDateKey
    ) { allSessions, todayKey ->
        val pastDays = allSessions
            .filter { it.dateKey != todayKey }
            .groupBy { it.dateKey }
            .values
        if (pastDays.isEmpty()) null else pastDays.map { day -> day.sumOf { it.durationMillis } }.average().toLong()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val streakSummary: StateFlow<StreakSummary> = combine(
        mergedSessions,
        preferences,
        _todayDateKey
    ) { allSessions, prefs, dateKey ->
        val today = runCatching { LocalDate.parse(dateKey) }.getOrDefault(LocalDate.now())
        SessionRepository.computeStreakSummary(allSessions, prefs.dailyLimitMinutes, today)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        SessionRepository.computeStreakSummary(emptyList(), 45)
    )

    val historyUiState: StateFlow<HistoryUiState> = combine(
        mergedSessions,
        _historyRange,
        _historyAnchor,
        _selectedBarId,
        _selectedAppFilter
    ) { allSessions, range, anchor, selectedBar, appFilter ->
        val summary = SessionRepository.buildHistorySummary(allSessions, range, anchor, appFilter)
        val filtered = SessionRepository.filterSessionsByBar(summary.sessions, range, selectedBar, anchor)
        HistoryUiState(
            range = range,
            anchorDate = anchor,
            selectedBarId = selectedBar,
            selectedAppFilter = appFilter,
            summary = summary,
            filteredSessions = filtered
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        HistoryUiState()
    )

    init {
        viewModelScope.launch {
            prefsRepo.getSnapshot()
            _prefsLoaded.value = true
        }
        refreshPermissions()
    }

    fun refreshPermissions() {
        // Immediately finalize & persist any active/paused Reels/Shorts session the instant EyeD opens.
        TrackingStateStore.requestImmediateFlush("Opened EyeD")
        val status = PermissionUtils.checkStatus(app)
        _permissionStatus.value = status
        _todayDateKey.value = SessionRepository.todayDateKey()
        TrackingStateStore.update {
            it.copy(isServiceEnabledInSettings = status.accessibilityEnabled)
        }
        DebugTelemetryStore.update(
            DebugTelemetryStore.snapshot.value.copy(
                serviceEnabled = status.accessibilityEnabled,
                serviceConnected = TrackingStateStore.liveState.value.isServiceConnected
            )
        )
    }

    fun selectHistoryRange(range: HistoryRange) {
        _historyRange.value = range
        _selectedBarId.value = null
    }

    fun shiftHistoryPeriod(direction: Int) {
        val current = _historyAnchor.value
        val next = when (_historyRange.value) {
            HistoryRange.DAY -> current.plusDays(direction.toLong())
            HistoryRange.WEEK -> current.plusWeeks(direction.toLong())
            HistoryRange.MONTH -> current.plusMonths(direction.toLong())
        }
        if (!next.isAfter(LocalDate.now())) {
            _historyAnchor.value = next
            _selectedBarId.value = null
        }
    }

    fun canShiftHistoryForward(): Boolean {
        val current = _historyAnchor.value
        val today = LocalDate.now()
        return when (_historyRange.value) {
            HistoryRange.DAY -> current.isBefore(today)
            HistoryRange.WEEK -> current.plusWeeks(1).let { !it.isAfter(today.plusDays(6)) && current.isBefore(today.minusDays(today.dayOfWeek.value.toLong() - 1)) }
            HistoryRange.MONTH -> current.year < today.year || (current.year == today.year && current.monthValue < today.monthValue)
        }
    }

    fun toggleHistoryBarSelection(barId: String) {
        _selectedBarId.value = if (_selectedBarId.value == barId) null else barId
    }

    fun selectHistoryAppFilter(appFilter: TrackedApp?) {
        _selectedAppFilter.value = appFilter
        _selectedBarId.value = null
    }

    fun setDailyLimitMinutes(minutes: Int) {
        viewModelScope.launch {
            prefsRepo.setDailyLimitMinutes(minutes)
            EyeDWidgetProvider.requestRefresh(app)
        }
    }

    fun setContinuousReminderEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setContinuousReminderEnabled(enabled) }
    }

    fun setContinuousReminderMinutes(minutes: Int) {
        viewModelScope.launch { prefsRepo.setContinuousReminderMinutes(minutes) }
    }

    fun setEscalatingNudgesEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setEscalatingNudgesEnabled(enabled) }
    }

    fun setTrackReelsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setTrackReelsEnabled(enabled)
            if (!enabled) {
                TrackingStateStore.requestImmediateFlush("Reels tracking turned off")
            }
            _toastMessage.value = if (enabled) "Reels tracking resumed" else "Reels tracking paused"
        }
    }

    fun setTrackShortsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setTrackShortsEnabled(enabled)
            if (!enabled) {
                TrackingStateStore.requestImmediateFlush("Shorts tracking turned off")
            }
            _toastMessage.value = if (enabled) "Shorts tracking resumed" else "Shorts tracking paused"
        }
    }

    fun snoozeNudges(minutes: Int) {
        viewModelScope.launch {
            prefsRepo.snoozeNudgesUntil(System.currentTimeMillis() + minutes * 60_000L)
            _toastMessage.value = "Nudges snoozed for ${minutes}m"
        }
    }

    fun muteNudgesToday() {
        viewModelScope.launch {
            prefsRepo.muteNudgesForDate(SessionRepository.todayDateKey())
            _toastMessage.value = "Nudges muted for today"
        }
    }

    fun resumeNudges() {
        viewModelScope.launch {
            prefsRepo.resumeNudges()
            _toastMessage.value = "Nudges active again"
        }
    }

    fun pauseTrackingForUpi() {
        viewModelScope.launch {
            prefsRepo.recordServiceHeartbeat(System.currentTimeMillis(), enabled = false)
            val disabled = TrackingStateStore.requestDisableService("Paused for UPI / banking apps")
            if (disabled) {
                val updated = PermissionUtils.checkStatus(app).copy(accessibilityEnabled = false)
                _permissionStatus.value = updated
                _toastMessage.value = "EyeD paused so UPI apps work normally"
            } else {
                PermissionUtils.openAccessibilitySettings(app)
                _toastMessage.value = "Turn off EyeD Scroll Tracker in Accessibility"
            }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { prefsRepo.setThemeMode(mode) }
    }

    fun setAccessibilityConsent(accepted: Boolean) {
        viewModelScope.launch { prefsRepo.setAccessibilityConsent(accepted) }
    }

    fun completeOnboarding() {
        viewModelScope.launch { prefsRepo.setOnboardingCompleted(true) }
    }

    fun reopenOnboarding() {
        viewModelScope.launch { prefsRepo.setOnboardingCompleted(false) }
    }

    fun exportCsvToUri(uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val csv = sessionRepo.buildCsvExport()
                    app.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(csv.toByteArray(Charsets.UTF_8))
                        stream.flush()
                    } ?: error("Unable to open destination file")
                }
            }
            _toastMessage.value = if (result.isSuccess) {
                "CSV exported cleanly to your device"
            } else {
                "Could not export CSV: ${result.exceptionOrNull()?.localizedMessage ?: "Unknown error"}"
            }
        }
    }

    fun deleteAllData() {
        viewModelScope.launch {
            sessionRepo.deleteAllData()
            prefsRepo.resetNotificationDates()
            EyeDWidgetProvider.requestRefresh(app)
            _toastMessage.value = "All local scrolling data deleted"
        }
    }

    fun clearDebugSnapshot() {
        DebugTelemetryStore.clear()
    }

    fun consumeToast() {
        _toastMessage.value = null
    }
}
