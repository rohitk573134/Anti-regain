package com.example.ui

import android.app.Application
import android.graphics.drawable.Drawable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.RegainApplication
import com.example.data.db.AppLimitEntity
import com.example.data.db.FocusScheduleEntity
import com.example.data.db.FocusSessionEntity
import com.example.data.db.StudyChannelEntity
import com.example.data.prefs.PersistedTimerState
import com.example.data.prefs.RegainUserPrefs
import com.example.data.system.InstalledAppInfo
import com.example.data.system.PermissionHelper
import com.example.data.system.PermissionStatus
import com.example.data.system.UsageSummary
import com.example.service.FocusTimerService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class RegainUiState(
    val prefs: RegainUserPrefs = RegainUserPrefs(),
    val timerState: PersistedTimerState = PersistedTimerState(),
    val appLimits: List<AppLimitEntity> = emptyList(),
    val schedules: List<FocusScheduleEntity> = emptyList(),
    val recentSessions: List<FocusSessionEntity> = emptyList(),
    val studyChannels: List<StudyChannelEntity> = emptyList(),
    val todayFocusSeconds: Int = 0,
    val permissions: PermissionStatus = PermissionStatus(false, false, false),
    val usageSummary: UsageSummary = UsageSummary(
        hasPermission = false,
        todayTotalMillis = 0L,
        yesterdayTotalMillis = 0L,
        todayApps = emptyList(),
        sevenDayTotalMillis = 0L,
        sevenDayApps = emptyList(),
        sevenDayTrend = emptyList()
    ),
    val installedApps: List<InstalledAppInfo> = emptyList(),
    val isLoadingUsage: Boolean = false
)

class RegainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as RegainApplication
    private val repository = app.regainRepository
    private val usageStatsRepo = app.usageStatsRepository
    private val installedAppsRepo = app.installedAppsRepository

    private val permissionsFlow = MutableStateFlow(PermissionHelper.getStatus(app))
    private val usageSummaryFlow = MutableStateFlow(
        UsageSummary(
            hasPermission = false,
            todayTotalMillis = 0L,
            yesterdayTotalMillis = 0L,
            todayApps = emptyList(),
            sevenDayTotalMillis = 0L,
            sevenDayApps = emptyList(),
            sevenDayTrend = emptyList()
        )
    )
    private val installedAppsFlow = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    private val isLoadingUsageFlow = MutableStateFlow(false)

    private val roomFlows = combine(
        repository.appLimits,
        repository.schedules,
        repository.recentSessions,
        repository.studyChannels,
        repository.observeTodayFocusSeconds()
    ) { limits, schedules, sessions, channels, focusSecs ->
        RoomBundle(limits, schedules, sessions, channels, focusSecs)
    }

    private val systemFlows = combine(
        permissionsFlow,
        usageSummaryFlow,
        installedAppsFlow,
        isLoadingUsageFlow
    ) { perms, usage, apps, loading ->
        SystemBundle(perms, usage, apps, loading)
    }

    val uiState: StateFlow<RegainUiState> = combine(
        repository.userPrefs,
        repository.timerState,
        roomFlows,
        systemFlows
    ) { prefs, timer, room, sys ->
        RegainUiState(
            prefs = prefs,
            timerState = timer,
            appLimits = room.limits,
            schedules = room.schedules,
            recentSessions = room.sessions,
            studyChannels = room.channels,
            todayFocusSeconds = room.todayFocusSeconds,
            permissions = sys.permissions,
            usageSummary = sys.usageSummary,
            installedApps = sys.installedApps,
            isLoadingUsage = sys.isLoadingUsage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = RegainUiState(
            permissions = PermissionHelper.getStatus(app)
        )
    )

    init {
        refreshSystemState()
        restoreTimerIfNeeded()
    }

    fun refreshSystemState() {
        permissionsFlow.value = PermissionHelper.getStatus(app)
        viewModelScope.launch {
            isLoadingUsageFlow.value = true
            usageSummaryFlow.value = usageStatsRepo.loadUsageSummary()
            isLoadingUsageFlow.value = false
        }
        viewModelScope.launch {
            if (installedAppsFlow.value.isEmpty()) {
                installedAppsFlow.value = installedAppsRepo.getLaunchableApps()
            }
        }
    }

    private fun restoreTimerIfNeeded() {
        viewModelScope.launch {
            val timer = repository.getTimerStateOnce()
            if (timer.isActive) {
                FocusTimerService.sendAction(app, FocusTimerService.ACTION_RESTORE)
            }
        }
    }

    fun getAppIcon(packageName: String): Drawable? = installedAppsRepo.getAppIcon(packageName)

    fun completeOnboarding() {
        viewModelScope.launch { repository.setOnboardingCompleted(true) }
    }

    // Focus Timer Actions
    fun startTimer(
        mode: String,
        tag: String,
        totalSeconds: Int,
        strictMode: Boolean,
        soundscape: String
    ) {
        FocusTimerService.startTimer(app, mode, tag, totalSeconds, strictMode, soundscape)
    }

    fun pauseTimer() = FocusTimerService.sendAction(app, FocusTimerService.ACTION_PAUSE)
    fun resumeTimer() = FocusTimerService.sendAction(app, FocusTimerService.ACTION_RESUME)
    fun stopTimer() = FocusTimerService.sendAction(app, FocusTimerService.ACTION_STOP)
    fun changeSoundscape(soundscape: String) {
        if (uiState.value.timerState.isActive) {
            FocusTimerService.sendAction(app, FocusTimerService.ACTION_CHANGE_SOUNDSCAPE, soundscape)
        } else {
            viewModelScope.launch {
                val cur = repository.getTimerStateOnce()
                repository.saveTimerState(cur.copy(soundscape = soundscape))
            }
        }
    }

    // Blocker & Shorts Actions
    fun setBlockYoutubeShorts(enabled: Boolean) =
        viewModelScope.launch { repository.setBlockYoutubeShorts(enabled) }

    fun setBlockInstagramReels(enabled: Boolean) =
        viewModelScope.launch { repository.setBlockInstagramReels(enabled) }

    fun setBlockSnapchatSpotlight(enabled: Boolean) =
        viewModelScope.launch { repository.setBlockSnapchatSpotlight(enabled) }

    fun setBlockFacebookReels(enabled: Boolean) =
        viewModelScope.launch { repository.setBlockFacebookReels(enabled) }

    fun setYoutubeStudyMode(enabled: Boolean) =
        viewModelScope.launch { repository.setYoutubeStudyModeEnabled(enabled) }

    fun addStudyChannel(name: String) =
        viewModelScope.launch { repository.insertStudyChannel(name) }

    fun removeStudyChannel(id: Long) =
        viewModelScope.launch { repository.deleteStudyChannel(id) }

    // App Limits Actions
    fun saveAppLimit(limit: AppLimitEntity) =
        viewModelScope.launch { repository.upsertAppLimit(limit) }

    fun deleteAppLimit(packageName: String) =
        viewModelScope.launch { repository.deleteAppLimit(packageName) }

    // Schedules Actions
    fun saveSchedule(schedule: FocusScheduleEntity) =
        viewModelScope.launch { repository.upsertSchedule(schedule) }

    fun toggleSchedule(schedule: FocusScheduleEntity, enabled: Boolean) =
        viewModelScope.launch { repository.upsertSchedule(schedule.copy(isEnabled = enabled)) }

    fun deleteSchedule(id: Long) =
        viewModelScope.launch { repository.deleteSchedule(id) }

    // Settings Actions
    fun setDailyGoalMinutes(minutes: Int) =
        viewModelScope.launch { repository.setDailyGoalMinutes(minutes) }

    fun setMindfulPauseSeconds(seconds: Int) =
        viewModelScope.launch { repository.setMindfulPauseSeconds(seconds) }

    fun setMindfulReflectionText(text: String) =
        viewModelScope.launch { repository.setMindfulReflectionText(text) }

    fun setStrictModeLockEnabled(enabled: Boolean) =
        viewModelScope.launch { repository.setStrictModeLockEnabled(enabled) }

    fun resetAllLocalData() =
        viewModelScope.launch { repository.resetAllLocalData() }

    private data class RoomBundle(
        val limits: List<AppLimitEntity>,
        val schedules: List<FocusScheduleEntity>,
        val sessions: List<FocusSessionEntity>,
        val channels: List<StudyChannelEntity>,
        val todayFocusSeconds: Int
    )

    private data class SystemBundle(
        val permissions: PermissionStatus,
        val usageSummary: UsageSummary,
        val installedApps: List<InstalledAppInfo>,
        val isLoadingUsage: Boolean
    )
}
