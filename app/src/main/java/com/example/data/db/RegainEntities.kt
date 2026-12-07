package com.example.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "app_limits")
data class AppLimitEntity(
    @PrimaryKey val packageName: String,
    val appName: String,
    val dailyLimitMinutes: Int, // 0 means always blocked
    val mindfulPauseEnabled: Boolean = true,
    val isBlocked: Boolean = false,
    val isFocusBlocked: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "focus_schedules")
data class FocusScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val startHour: Int,
    val startMinute: Int,
    val endHour: Int,
    val endMinute: Int,
    val daysMask: Int, // bit 0 = Mon .. bit 6 = Sun
    val blockedPackagesCsv: String,
    val isEnabled: Boolean = true
)

@Entity(tableName = "focus_sessions")
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val mode: String,
    val tag: String,
    val durationSeconds: Int,
    val completedAt: Long = System.currentTimeMillis(),
    val strictMode: Boolean = false
)

@Entity(tableName = "study_channels")
data class StudyChannelEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val channelName: String,
    val addedAt: Long = System.currentTimeMillis()
)
