package com.example.blocker

import com.example.data.db.FocusScheduleEntity
import java.util.Calendar

object ScheduleEvaluator {

    fun isScheduleActiveNow(
        schedule: FocusScheduleEntity,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        if (!schedule.isEnabled) return false
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val dayBit = calendarDayToBit(cal.get(Calendar.DAY_OF_WEEK))
        val prevDayBit = (dayBit + 6) % 7

        val currentMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val startMinutes = schedule.startHour * 60 + schedule.startMinute
        val endMinutes = schedule.endHour * 60 + schedule.endMinute

        return if (startMinutes <= endMinutes) {
            val dayEnabled = (schedule.daysMask and (1 shl dayBit)) != 0
            dayEnabled && currentMinutes in startMinutes until endMinutes
        } else {
            // Overnight window (e.g. 22:00 - 06:00)
            val todayEnabled = (schedule.daysMask and (1 shl dayBit)) != 0
            val yesterdayEnabled = (schedule.daysMask and (1 shl prevDayBit)) != 0
            (todayEnabled && currentMinutes >= startMinutes) ||
                (yesterdayEnabled && currentMinutes < endMinutes)
        }
    }

    fun calendarDayToBit(calendarDayOfWeek: Int): Int {
        return when (calendarDayOfWeek) {
            Calendar.MONDAY -> 0
            Calendar.TUESDAY -> 1
            Calendar.WEDNESDAY -> 2
            Calendar.THURSDAY -> 3
            Calendar.FRIDAY -> 4
            Calendar.SATURDAY -> 5
            Calendar.SUNDAY -> 6
            else -> 0
        }
    }

    fun parseBlockedPackages(csv: String): Set<String> {
        return csv.split(',')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet()
    }
}
