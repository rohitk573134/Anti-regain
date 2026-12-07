package com.example.data

import com.example.data.db.AppLimitEntity
import com.example.data.db.FocusScheduleEntity
import com.example.data.db.FocusSessionEntity
import com.example.data.db.RegainDao
import com.example.data.db.StudyChannelEntity
import com.example.data.prefs.PersistedTimerState
import com.example.data.prefs.RegainPreferencesRepository
import com.example.data.prefs.RegainUserPrefs
import kotlinx.coroutines.flow.Flow
import java.util.Calendar

class RegainRepository(
    private val dao: RegainDao,
    private val prefs: RegainPreferencesRepository
) {
    val userPrefs: Flow<RegainUserPrefs> = prefs.userPrefs
    val timerState: Flow<PersistedTimerState> = prefs.timerState
    val appLimits: Flow<List<AppLimitEntity>> = dao.observeAppLimits()
    val schedules: Flow<List<FocusScheduleEntity>> = dao.observeSchedules()
    val recentSessions: Flow<List<FocusSessionEntity>> = dao.observeRecentSessions()
    val studyChannels: Flow<List<StudyChannelEntity>> = dao.observeStudyChannels()

    fun observeTodayFocusSeconds(): Flow<Int> {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return dao.observeFocusSecondsSince(cal.timeInMillis)
    }

    suspend fun getUserPrefsOnce() = prefs.getUserPrefsOnce()
    suspend fun getTimerStateOnce() = prefs.getTimerStateOnce()
    suspend fun getAllAppLimitsOnce() = dao.getAllAppLimitsOnce()
    suspend fun getAppLimit(packageName: String) = dao.getAppLimit(packageName)
    suspend fun getEnabledSchedulesOnce() = dao.getEnabledSchedulesOnce()
    suspend fun getStudyChannelsOnce() = dao.getStudyChannelsOnce()

    suspend fun upsertAppLimit(limit: AppLimitEntity) = dao.upsertAppLimit(limit)
    suspend fun deleteAppLimit(packageName: String) = dao.deleteAppLimit(packageName)
    suspend fun upsertSchedule(schedule: FocusScheduleEntity) = dao.upsertSchedule(schedule)
    suspend fun getScheduleById(id: Long) = dao.getScheduleById(id)
    suspend fun deleteSchedule(id: Long) = dao.deleteSchedule(id)
    suspend fun insertSession(session: FocusSessionEntity) = dao.insertSession(session)
    suspend fun insertStudyChannel(name: String) {
        val trimmed = name.trim()
        if (trimmed.isNotEmpty()) {
            dao.insertStudyChannel(StudyChannelEntity(channelName = trimmed))
        }
    }
    suspend fun deleteStudyChannel(id: Long) = dao.deleteStudyChannel(id)

    suspend fun setOnboardingCompleted(completed: Boolean) = prefs.setOnboardingCompleted(completed)
    suspend fun setDailyGoalMinutes(minutes: Int) = prefs.setDailyGoalMinutes(minutes)
    suspend fun setMindfulPauseSeconds(seconds: Int) = prefs.setMindfulPauseSeconds(seconds)
    suspend fun setMindfulReflectionText(text: String) = prefs.setMindfulReflectionText(text)
    suspend fun setStrictModeLockEnabled(enabled: Boolean) = prefs.setStrictModeLockEnabled(enabled)
    suspend fun setBlockYoutubeShorts(enabled: Boolean) = prefs.setBlockYoutubeShorts(enabled)
    suspend fun setBlockInstagramReels(enabled: Boolean) = prefs.setBlockInstagramReels(enabled)
    suspend fun setBlockSnapchatSpotlight(enabled: Boolean) = prefs.setBlockSnapchatSpotlight(enabled)
    suspend fun setBlockFacebookReels(enabled: Boolean) = prefs.setBlockFacebookReels(enabled)
    suspend fun setYoutubeStudyModeEnabled(enabled: Boolean) = prefs.setYoutubeStudyModeEnabled(enabled)
    suspend fun incrementDistractionsBlocked() = prefs.incrementDistractionsBlocked()
    suspend fun incrementShortsBlocked() = prefs.incrementShortsBlocked()
    suspend fun saveTimerState(state: PersistedTimerState) = prefs.saveTimerState(state)

    suspend fun resetAllLocalData() {
        dao.clearAllAppLimits()
        dao.clearAllSchedules()
        dao.clearAllSessions()
        dao.clearAllStudyChannels()
        prefs.clearAllPreferences()
    }
}
