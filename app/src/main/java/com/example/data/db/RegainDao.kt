package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface RegainDao {
    // App Limits
    @Query("SELECT * FROM app_limits ORDER BY appName ASC")
    fun observeAppLimits(): Flow<List<AppLimitEntity>>

    @Query("SELECT * FROM app_limits")
    suspend fun getAllAppLimitsOnce(): List<AppLimitEntity>

    @Query("SELECT * FROM app_limits WHERE packageName = :packageName LIMIT 1")
    suspend fun getAppLimit(packageName: String): AppLimitEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAppLimit(limit: AppLimitEntity)

    @Query("DELETE FROM app_limits WHERE packageName = :packageName")
    suspend fun deleteAppLimit(packageName: String)

    @Query("DELETE FROM app_limits")
    suspend fun clearAllAppLimits()

    // Focus Schedules
    @Query("SELECT * FROM focus_schedules ORDER BY startHour ASC, startMinute ASC")
    fun observeSchedules(): Flow<List<FocusScheduleEntity>>

    @Query("SELECT * FROM focus_schedules WHERE isEnabled = 1")
    suspend fun getEnabledSchedulesOnce(): List<FocusScheduleEntity>

    @Query("SELECT * FROM focus_schedules WHERE id = :id LIMIT 1")
    suspend fun getScheduleById(id: Long): FocusScheduleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSchedule(schedule: FocusScheduleEntity): Long

    @Query("DELETE FROM focus_schedules WHERE id = :id")
    suspend fun deleteSchedule(id: Long)

    @Query("DELETE FROM focus_schedules")
    suspend fun clearAllSchedules()

    // Focus Sessions
    @Query("SELECT * FROM focus_sessions ORDER BY completedAt DESC LIMIT 50")
    fun observeRecentSessions(): Flow<List<FocusSessionEntity>>

    @Query("SELECT COALESCE(SUM(durationSeconds), 0) FROM focus_sessions WHERE completedAt >= :startOfDayMillis")
    fun observeFocusSecondsSince(startOfDayMillis: Long): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: FocusSessionEntity)

    @Query("DELETE FROM focus_sessions")
    suspend fun clearAllSessions()

    // YouTube Study Channels
    @Query("SELECT * FROM study_channels ORDER BY channelName ASC")
    fun observeStudyChannels(): Flow<List<StudyChannelEntity>>

    @Query("SELECT * FROM study_channels")
    suspend fun getStudyChannelsOnce(): List<StudyChannelEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStudyChannel(channel: StudyChannelEntity)

    @Query("DELETE FROM study_channels WHERE id = :id")
    suspend fun deleteStudyChannel(id: Long)

    @Query("DELETE FROM study_channels")
    suspend fun clearAllStudyChannels()
}
