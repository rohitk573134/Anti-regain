package com.example

import com.example.blocker.ScheduleEvaluator
import com.example.data.db.FocusScheduleEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class ScheduleEvaluatorTest {

    @Test
    fun daytimeScheduleMatchesInsideWindowOnly() {
        // Monday 10:30
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 7, 10, 30, 0) // Dec 7, 2026 is Monday
        }
        val mondayBit = 1 shl ScheduleEvaluator.calendarDayToBit(Calendar.MONDAY)
        val schedule = FocusScheduleEntity(
            id = 1,
            name = "Morning Study",
            startHour = 9,
            startMinute = 0,
            endHour = 12,
            endMinute = 0,
            daysMask = mondayBit,
            blockedPackagesCsv = "com.instagram.android",
            isEnabled = true
        )
        assertTrue(ScheduleEvaluator.isScheduleActiveNow(schedule, cal.timeInMillis))

        cal.set(Calendar.HOUR_OF_DAY, 13)
        assertFalse(ScheduleEvaluator.isScheduleActiveNow(schedule, cal.timeInMillis))
    }

    @Test
    fun overnightScheduleMatchesAfterStartAndBeforeEnd() {
        val mondayBit = 1 shl ScheduleEvaluator.calendarDayToBit(Calendar.MONDAY)
        val schedule = FocusScheduleEntity(
            id = 2,
            name = "Bedtime",
            startHour = 22,
            startMinute = 0,
            endHour = 6,
            endMinute = 0,
            daysMask = mondayBit,
            blockedPackagesCsv = "com.google.android.youtube",
            isEnabled = true
        )

        // Monday 23:00 -> active
        val monNight = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 7, 23, 0, 0)
        }
        assertTrue(ScheduleEvaluator.isScheduleActiveNow(schedule, monNight.timeInMillis))

        // Tuesday 05:30 -> still active from Monday night
        val tueEarly = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 8, 5, 30, 0)
        }
        assertTrue(ScheduleEvaluator.isScheduleActiveNow(schedule, tueEarly.timeInMillis))

        // Tuesday 07:00 -> inactive
        val tueMorning = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 8, 7, 0, 0)
        }
        assertFalse(ScheduleEvaluator.isScheduleActiveNow(schedule, tueMorning.timeInMillis))
    }

    @Test
    fun parseBlockedPackagesTrimsAndIgnoresEmpty() {
        val parsed = ScheduleEvaluator.parseBlockedPackages(" com.a , , com.b ")
        assertEquals(setOf("com.a", "com.b"), parsed)
    }
}
