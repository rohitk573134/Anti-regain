package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.regainDataStore: DataStore<Preferences> by preferencesDataStore(name = "regain_prefs")

data class RegainUserPrefs(
    val onboardingCompleted: Boolean = false,
    val dailyGoalMinutes: Int = 180,
    val mindfulPauseSeconds: Int = 5,
    val mindfulReflectionText: String = "Take a deep breath. Do you want to spend your focus here?",
    val strictModeLockEnabled: Boolean = false,
    val blockYoutubeShorts: Boolean = false,
    val blockInstagramReels: Boolean = false,
    val blockSnapchatSpotlight: Boolean = false,
    val blockFacebookReels: Boolean = false,
    val youtubeStudyModeEnabled: Boolean = false,
    val distractionsBlockedCount: Int = 0,
    val shortsBlockedCount: Int = 0
)

data class PersistedTimerState(
    val isActive: Boolean = false,
    val isPaused: Boolean = false,
    val mode: String = "POMODORO",
    val tag: String = "Study",
    val phase: String = "FOCUS",
    val pomodoroRound: Int = 1,
    val totalSeconds: Int = 25 * 60,
    val remainingSeconds: Int = 25 * 60,
    val elapsedSeconds: Int = 0,
    val endEpochMillis: Long = 0L,
    val strictMode: Boolean = false,
    val soundscape: String = "OFF"
)

class RegainPreferencesRepository(private val context: Context) {

    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val DAILY_GOAL_MINUTES = intPreferencesKey("daily_goal_minutes")
        val MINDFUL_PAUSE_SECONDS = intPreferencesKey("mindful_pause_seconds")
        val MINDFUL_REFLECTION_TEXT = stringPreferencesKey("mindful_reflection_text")
        val STRICT_MODE_LOCK = booleanPreferencesKey("strict_mode_lock")
        val BLOCK_YT_SHORTS = booleanPreferencesKey("block_yt_shorts")
        val BLOCK_IG_REELS = booleanPreferencesKey("block_ig_reels")
        val BLOCK_SNAP_SPOTLIGHT = booleanPreferencesKey("block_snap_spotlight")
        val BLOCK_FB_REELS = booleanPreferencesKey("block_fb_reels")
        val YT_STUDY_MODE = booleanPreferencesKey("yt_study_mode")
        val DISTRACTIONS_BLOCKED = intPreferencesKey("distractions_blocked")
        val SHORTS_BLOCKED = intPreferencesKey("shorts_blocked")

        val TIMER_ACTIVE = booleanPreferencesKey("timer_active")
        val TIMER_PAUSED = booleanPreferencesKey("timer_paused")
        val TIMER_MODE = stringPreferencesKey("timer_mode")
        val TIMER_TAG = stringPreferencesKey("timer_tag")
        val TIMER_PHASE = stringPreferencesKey("timer_phase")
        val TIMER_POMODORO_ROUND = intPreferencesKey("timer_pomodoro_round")
        val TIMER_TOTAL_SECONDS = intPreferencesKey("timer_total_seconds")
        val TIMER_REMAINING_SECONDS = intPreferencesKey("timer_remaining_seconds")
        val TIMER_ELAPSED_SECONDS = intPreferencesKey("timer_elapsed_seconds")
        val TIMER_END_EPOCH = longPreferencesKey("timer_end_epoch")
        val TIMER_STRICT_MODE = booleanPreferencesKey("timer_strict_mode")
        val TIMER_SOUNDSCAPE = stringPreferencesKey("timer_soundscape")
    }

    val userPrefs: Flow<RegainUserPrefs> = context.regainDataStore.data.map { prefs ->
        RegainUserPrefs(
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            dailyGoalMinutes = prefs[Keys.DAILY_GOAL_MINUTES] ?: 180,
            mindfulPauseSeconds = prefs[Keys.MINDFUL_PAUSE_SECONDS] ?: 5,
            mindfulReflectionText = prefs[Keys.MINDFUL_REFLECTION_TEXT]
                ?: "Take a deep breath. Do you want to spend your focus here?",
            strictModeLockEnabled = prefs[Keys.STRICT_MODE_LOCK] ?: false,
            blockYoutubeShorts = prefs[Keys.BLOCK_YT_SHORTS] ?: false,
            blockInstagramReels = prefs[Keys.BLOCK_IG_REELS] ?: false,
            blockSnapchatSpotlight = prefs[Keys.BLOCK_SNAP_SPOTLIGHT] ?: false,
            blockFacebookReels = prefs[Keys.BLOCK_FB_REELS] ?: false,
            youtubeStudyModeEnabled = prefs[Keys.YT_STUDY_MODE] ?: false,
            distractionsBlockedCount = prefs[Keys.DISTRACTIONS_BLOCKED] ?: 0,
            shortsBlockedCount = prefs[Keys.SHORTS_BLOCKED] ?: 0
        )
    }

    val timerState: Flow<PersistedTimerState> = context.regainDataStore.data.map { prefs ->
        PersistedTimerState(
            isActive = prefs[Keys.TIMER_ACTIVE] ?: false,
            isPaused = prefs[Keys.TIMER_PAUSED] ?: false,
            mode = prefs[Keys.TIMER_MODE] ?: "POMODORO",
            tag = prefs[Keys.TIMER_TAG] ?: "Study",
            phase = prefs[Keys.TIMER_PHASE] ?: "FOCUS",
            pomodoroRound = prefs[Keys.TIMER_POMODORO_ROUND] ?: 1,
            totalSeconds = prefs[Keys.TIMER_TOTAL_SECONDS] ?: 25 * 60,
            remainingSeconds = prefs[Keys.TIMER_REMAINING_SECONDS] ?: 25 * 60,
            elapsedSeconds = prefs[Keys.TIMER_ELAPSED_SECONDS] ?: 0,
            endEpochMillis = prefs[Keys.TIMER_END_EPOCH] ?: 0L,
            strictMode = prefs[Keys.TIMER_STRICT_MODE] ?: false,
            soundscape = prefs[Keys.TIMER_SOUNDSCAPE] ?: "OFF"
        )
    }

    suspend fun getUserPrefsOnce(): RegainUserPrefs = userPrefs.first()

    suspend fun getTimerStateOnce(): PersistedTimerState = timerState.first()

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.regainDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setDailyGoalMinutes(minutes: Int) {
        context.regainDataStore.edit { it[Keys.DAILY_GOAL_MINUTES] = minutes.coerceIn(15, 720) }
    }

    suspend fun setMindfulPauseSeconds(seconds: Int) {
        context.regainDataStore.edit { it[Keys.MINDFUL_PAUSE_SECONDS] = seconds.coerceIn(3, 30) }
    }

    suspend fun setMindfulReflectionText(text: String) {
        context.regainDataStore.edit { it[Keys.MINDFUL_REFLECTION_TEXT] = text }
    }

    suspend fun setStrictModeLockEnabled(enabled: Boolean) {
        context.regainDataStore.edit { it[Keys.STRICT_MODE_LOCK] = enabled }
    }

    suspend fun setBlockYoutubeShorts(enabled: Boolean) {
        context.regainDataStore.edit { it[Keys.BLOCK_YT_SHORTS] = enabled }
    }

    suspend fun setBlockInstagramReels(enabled: Boolean) {
        context.regainDataStore.edit { it[Keys.BLOCK_IG_REELS] = enabled }
    }

    suspend fun setBlockSnapchatSpotlight(enabled: Boolean) {
        context.regainDataStore.edit { it[Keys.BLOCK_SNAP_SPOTLIGHT] = enabled }
    }

    suspend fun setBlockFacebookReels(enabled: Boolean) {
        context.regainDataStore.edit { it[Keys.BLOCK_FB_REELS] = enabled }
    }

    suspend fun setYoutubeStudyModeEnabled(enabled: Boolean) {
        context.regainDataStore.edit { it[Keys.YT_STUDY_MODE] = enabled }
    }

    suspend fun incrementDistractionsBlocked() {
        context.regainDataStore.edit {
            it[Keys.DISTRACTIONS_BLOCKED] = (it[Keys.DISTRACTIONS_BLOCKED] ?: 0) + 1
        }
    }

    suspend fun incrementShortsBlocked() {
        context.regainDataStore.edit {
            it[Keys.SHORTS_BLOCKED] = (it[Keys.SHORTS_BLOCKED] ?: 0) + 1
            it[Keys.DISTRACTIONS_BLOCKED] = (it[Keys.DISTRACTIONS_BLOCKED] ?: 0) + 1
        }
    }

    suspend fun saveTimerState(state: PersistedTimerState) {
        context.regainDataStore.edit { prefs ->
            prefs[Keys.TIMER_ACTIVE] = state.isActive
            prefs[Keys.TIMER_PAUSED] = state.isPaused
            prefs[Keys.TIMER_MODE] = state.mode
            prefs[Keys.TIMER_TAG] = state.tag
            prefs[Keys.TIMER_PHASE] = state.phase
            prefs[Keys.TIMER_POMODORO_ROUND] = state.pomodoroRound
            prefs[Keys.TIMER_TOTAL_SECONDS] = state.totalSeconds
            prefs[Keys.TIMER_REMAINING_SECONDS] = state.remainingSeconds
            prefs[Keys.TIMER_ELAPSED_SECONDS] = state.elapsedSeconds
            prefs[Keys.TIMER_END_EPOCH] = state.endEpochMillis
            prefs[Keys.TIMER_STRICT_MODE] = state.strictMode
            prefs[Keys.TIMER_SOUNDSCAPE] = state.soundscape
        }
    }

    suspend fun clearAllPreferences() {
        context.regainDataStore.edit { prefs ->
            prefs[Keys.DAILY_GOAL_MINUTES] = 180
            prefs[Keys.MINDFUL_PAUSE_SECONDS] = 5
            prefs[Keys.STRICT_MODE_LOCK] = false
            prefs[Keys.BLOCK_YT_SHORTS] = false
            prefs[Keys.BLOCK_IG_REELS] = false
            prefs[Keys.BLOCK_SNAP_SPOTLIGHT] = false
            prefs[Keys.BLOCK_FB_REELS] = false
            prefs[Keys.YT_STUDY_MODE] = false
            prefs[Keys.DISTRACTIONS_BLOCKED] = 0
            prefs[Keys.SHORTS_BLOCKED] = 0
        }
    }
}
