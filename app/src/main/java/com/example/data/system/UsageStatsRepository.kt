package com.example.data.system

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.Locale

data class AppUsageEntry(
    val packageName: String,
    val appName: String,
    val totalForegroundMillis: Long
) {
    val minutes: Int get() = (totalForegroundMillis / 60_000L).toInt()
}

data class DailyUsagePoint(
    val dayLabel: String,
    val dateEpochStart: Long,
    val totalMillis: Long
) {
    val minutes: Int get() = (totalMillis / 60_000L).toInt()
}

data class UsageSummary(
    val hasPermission: Boolean,
    val todayTotalMillis: Long,
    val yesterdayTotalMillis: Long,
    val todayApps: List<AppUsageEntry>,
    val sevenDayTotalMillis: Long,
    val sevenDayApps: List<AppUsageEntry>,
    val sevenDayTrend: List<DailyUsagePoint>
)

class UsageStatsRepository(
    private val context: Context,
    private val installedAppsRepository: InstalledAppsRepository
) {
    private val usageStatsManager: UsageStatsManager?
        get() = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager

    private fun getDefaultLauncherPackages(): Set<String> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val list = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }
        return list.mapNotNull { it.activityInfo?.packageName }.toSet()
    }

    suspend fun loadUsageSummary(): UsageSummary = withContext(Dispatchers.IO) {
        if (!PermissionHelper.hasUsageStatsPermission(context)) {
            return@withContext UsageSummary(
                hasPermission = false,
                todayTotalMillis = 0L,
                yesterdayTotalMillis = 0L,
                todayApps = emptyList(),
                sevenDayTotalMillis = 0L,
                sevenDayApps = emptyList(),
                sevenDayTrend = buildEmptySevenDays()
            )
        }

        val now = System.currentTimeMillis()
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val todayStart = cal.timeInMillis

        val excluded = getDefaultLauncherPackages() + setOf(
            context.packageName,
            "com.android.systemui",
            "com.android.settings"
        )

        val todayMap = queryForegroundDurationByApp(todayStart, now, excluded)
        val yesterdayStart = todayStart - DAY_MILLIS
        val yesterdayMap = queryForegroundDurationByApp(yesterdayStart, todayStart, excluded)

        val sevenDaysAgoStart = todayStart - 6 * DAY_MILLIS
        val sevenDayMap = HashMap<String, Long>()
        val trend = ArrayList<DailyUsagePoint>(7)

        for (offset in 6 downTo 0) {
            val dayStart = todayStart - offset * DAY_MILLIS
            val dayEnd = if (offset == 0) now else dayStart + DAY_MILLIS
            val dayMap = if (offset == 0) todayMap else if (offset == 1) yesterdayMap else {
                queryForegroundDurationByApp(dayStart, dayEnd, excluded)
            }
            var dayTotal = 0L
            dayMap.forEach { (pkg, ms) ->
                dayTotal += ms
                sevenDayMap[pkg] = (sevenDayMap[pkg] ?: 0L) + ms
            }
            val dayCal = Calendar.getInstance().apply { timeInMillis = dayStart }
            val label = dayCal.getDisplayName(Calendar.DAY_OF_WEEK, Calendar.SHORT, Locale.getDefault())
                ?: ""
            trend.add(DailyUsagePoint(dayLabel = label, dateEpochStart = dayStart, totalMillis = dayTotal))
        }

        val todayApps = todayMap.entries
            .filter { it.value >= 10_000L }
            .map { (pkg, ms) ->
                AppUsageEntry(pkg, installedAppsRepository.getAppLabel(pkg), ms)
            }
            .sortedByDescending { it.totalForegroundMillis }

        val sevenDayApps = sevenDayMap.entries
            .filter { it.value >= 10_000L }
            .map { (pkg, ms) ->
                AppUsageEntry(pkg, installedAppsRepository.getAppLabel(pkg), ms)
            }
            .sortedByDescending { it.totalForegroundMillis }

        UsageSummary(
            hasPermission = true,
            todayTotalMillis = todayMap.values.sum(),
            yesterdayTotalMillis = yesterdayMap.values.sum(),
            todayApps = todayApps,
            sevenDayTotalMillis = sevenDayMap.values.sum(),
            sevenDayApps = sevenDayApps,
            sevenDayTrend = trend
        )
    }

    fun getTodayAppUsageMillis(packageName: String): Long {
        if (!PermissionHelper.hasUsageStatsPermission(context)) return 0L
        val now = System.currentTimeMillis()
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val map = queryForegroundDurationByApp(cal.timeInMillis, now, emptySet())
        return map[packageName] ?: 0L
    }

    private fun queryForegroundDurationByApp(
        startMillis: Long,
        endMillis: Long,
        excludedPackages: Set<String>
    ): Map<String, Long> {
        val usm = usageStatsManager ?: return emptyMap()
        if (endMillis <= startMillis) return emptyMap()

        val events = runCatching { usm.queryEvents(startMillis, endMillis) }.getOrNull()
            ?: return emptyMap()

        val activeStarts = HashMap<String, Long>()
        val totals = HashMap<String, Long>()
        val event = UsageEvents.Event()

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val pkg = event.packageName ?: continue
            if (pkg in excludedPackages) continue

            val key = "$pkg:${event.className ?: ""}"
            when (event.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> {
                    activeStarts[key] = event.timeStamp
                }
                UsageEvents.Event.ACTIVITY_PAUSED,
                UsageEvents.Event.ACTIVITY_STOPPED -> {
                    val start = activeStarts.remove(key)
                    if (start != null && event.timeStamp > start) {
                        val delta = event.timeStamp - start
                        if (delta < 12 * 3600_000L) {
                            totals[pkg] = (totals[pkg] ?: 0L) + delta
                        }
                    }
                }
            }
        }

        // Attribute currently open foreground session up to endMillis
        val nowCapped = minOf(endMillis, System.currentTimeMillis())
        for ((key, start) in activeStarts) {
            val pkg = key.substringBefore(':')
            if (nowCapped > start) {
                val delta = nowCapped - start
                if (delta < 4 * 3600_000L) {
                    totals[pkg] = (totals[pkg] ?: 0L) + delta
                }
            }
        }
        return totals
    }

    private fun buildEmptySevenDays(): List<DailyUsagePoint> {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val todayStart = cal.timeInMillis
        return (6 downTo 0).map { offset ->
            val dayStart = todayStart - offset * DAY_MILLIS
            val dayCal = Calendar.getInstance().apply { timeInMillis = dayStart }
            val label = dayCal.getDisplayName(Calendar.DAY_OF_WEEK, Calendar.SHORT, Locale.getDefault())
                ?: ""
            DailyUsagePoint(dayLabel = label, dateEpochStart = dayStart, totalMillis = 0L)
        }
    }

    companion object {
        private const val DAY_MILLIS = 24L * 60L * 60L * 1000L
    }
}
