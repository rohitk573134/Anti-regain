package com.example.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.example.RegainApplication
import com.example.blocker.BlockerOverlayActivity
import com.example.blocker.BlockerReason
import com.example.blocker.ScheduleEvaluator
import com.example.data.db.AppLimitEntity
import com.example.data.db.FocusScheduleEntity
import com.example.data.db.StudyChannelEntity
import com.example.data.prefs.PersistedTimerState
import com.example.data.prefs.RegainUserPrefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

class RegainAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile private var prefs = RegainUserPrefs()
    @Volatile private var timerState = PersistedTimerState()
    @Volatile private var appLimits: Map<String, AppLimitEntity> = emptyMap()
    @Volatile private var schedules: List<FocusScheduleEntity> = emptyList()
    @Volatile private var studyChannels: List<StudyChannelEntity> = emptyList()

    private val lastBlockLaunchTimes = ConcurrentHashMap<String, Long>()

    override fun onServiceConnected() {
        super.onServiceConnected()
        val app = application as RegainApplication
        val repo = app.regainRepository

        serviceScope.launch {
            repo.userPrefs.collectLatest { prefs = it }
        }
        serviceScope.launch {
            repo.timerState.collectLatest { timerState = it }
        }
        serviceScope.launch {
            repo.appLimits.collectLatest { list ->
                appLimits = list.associateBy { it.packageName }
            }
        }
        serviceScope.launch {
            repo.schedules.collectLatest { schedules = it }
        }
        serviceScope.launch {
            repo.studyChannels.collectLatest { studyChannels = it }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName || pkg == "com.android.systemui" || pkg.contains("inputmethod")) return

        val now = System.currentTimeMillis()

        // 1. Check Shorts / Reels / Spotlight blocking inside supported social apps
        if (checkShortFormFeedBlocked(pkg, now)) return

        // 2. Check YouTube Study Mode
        if (pkg == PKG_YOUTUBE && prefs.youtubeStudyModeEnabled) {
            if (checkYoutubeStudyModeBlocked(now)) return
        }

        // Only evaluate full-app blocking on window state changes or when unlocked window expired
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return

        val app = application as RegainApplication
        val limit = appLimits[pkg]

        // 3. Active Focus Session block
        val activeTimer = timerState
        if (activeTimer.isActive && !activeTimer.isPaused && activeTimer.phase == "FOCUS") {
            if (limit != null && limit.isFocusBlocked) {
                launchBlocker(
                    packageName = pkg,
                    appName = limit.appName,
                    reason = BlockerReason.FOCUS_SESSION,
                    strictMode = activeTimer.strictMode || prefs.strictModeLockEnabled,
                    isShorts = false,
                    now = now
                )
                return
            }
        }

        // 4. Active Schedule block
        val activeSchedule = schedules.firstOrNull { schedule ->
            ScheduleEvaluator.isScheduleActiveNow(schedule, now) &&
                pkg in ScheduleEvaluator.parseBlockedPackages(schedule.blockedPackagesCsv)
        }
        if (activeSchedule != null) {
            val appName = limit?.appName ?: app.installedAppsRepository.getAppLabel(pkg)
            launchBlocker(
                packageName = pkg,
                appName = appName,
                reason = BlockerReason.SCHEDULE_ACTIVE,
                detail = activeSchedule.name,
                strictMode = prefs.strictModeLockEnabled,
                isShorts = false,
                now = now
            )
            return
        }

        // 5. Daily Limit / Always Blocked / Mindful Pause
        if (limit != null) {
            if (limit.isBlocked || limit.dailyLimitMinutes == 0) {
                launchBlocker(
                    packageName = pkg,
                    appName = limit.appName,
                    reason = BlockerReason.APP_BLOCKED,
                    strictMode = prefs.strictModeLockEnabled,
                    isShorts = false,
                    now = now
                )
                return
            }

            val usedMillis = app.usageStatsRepository.getTodayAppUsageMillis(pkg)
            val limitMillis = limit.dailyLimitMinutes * 60_000L
            if (usedMillis >= limitMillis) {
                launchBlocker(
                    packageName = pkg,
                    appName = limit.appName,
                    reason = BlockerReason.DAILY_LIMIT_REACHED,
                    detail = "${limit.dailyLimitMinutes} min daily limit reached",
                    strictMode = true,
                    isShorts = false,
                    now = now
                )
                return
            }

            if (limit.mindfulPauseEnabled && !isTemporarilyUnlocked(pkg, now)) {
                launchBlocker(
                    packageName = pkg,
                    appName = limit.appName,
                    reason = BlockerReason.MINDFUL_PAUSE,
                    detail = prefs.mindfulReflectionText,
                    pauseSeconds = prefs.mindfulPauseSeconds,
                    strictMode = prefs.strictModeLockEnabled,
                    isShorts = false,
                    now = now
                )
            }
        }
    }

    private fun checkShortFormFeedBlocked(pkg: String, now: Long): Boolean {
        val root = rootInActiveWindow ?: return false
        return when {
            pkg == PKG_YOUTUBE && prefs.blockYoutubeShorts -> {
                if (hasAnyViewIdOrSelectedTab(
                        root,
                        viewIdFragments = listOf("reel_recycler", "reel_player_page_container", "shorts_player"),
                        selectedTabText = "Shorts"
                    )
                ) {
                    performGlobalAction(GLOBAL_ACTION_BACK)
                    launchBlocker(
                        packageName = pkg,
                        appName = "YouTube Shorts",
                        reason = BlockerReason.SHORTS_BLOCKED,
                        detail = "YouTube Shorts is blocked to keep your focus intact.",
                        strictMode = true,
                        isShorts = true,
                        now = now
                    )
                    true
                } else false
            }
            pkg == PKG_INSTAGRAM && prefs.blockInstagramReels -> {
                if (hasAnyViewIdOrSelectedTab(
                        root,
                        viewIdFragments = listOf("clips_viewer", "clips_video_container", "reel_viewer"),
                        selectedTabText = "Reels"
                    )
                ) {
                    performGlobalAction(GLOBAL_ACTION_BACK)
                    launchBlocker(
                        packageName = pkg,
                        appName = "Instagram Reels",
                        reason = BlockerReason.SHORTS_BLOCKED,
                        detail = "Instagram Reels is blocked. Messaging & DMs remain accessible.",
                        strictMode = true,
                        isShorts = true,
                        now = now
                    )
                    true
                } else false
            }
            pkg == PKG_SNAPCHAT && prefs.blockSnapchatSpotlight -> {
                if (hasAnyViewIdOrSelectedTab(
                        root,
                        viewIdFragments = listOf("spotlight"),
                        selectedTabText = "Spotlight"
                    )
                ) {
                    performGlobalAction(GLOBAL_ACTION_BACK)
                    launchBlocker(
                        packageName = pkg,
                        appName = "Snapchat Spotlight",
                        reason = BlockerReason.SHORTS_BLOCKED,
                        detail = "Snapchat Spotlight is blocked.",
                        strictMode = true,
                        isShorts = true,
                        now = now
                    )
                    true
                } else false
            }
            pkg == PKG_FACEBOOK && prefs.blockFacebookReels -> {
                if (hasAnyViewIdOrSelectedTab(
                        root,
                        viewIdFragments = listOf("fb_shorts", "reels_viewer"),
                        selectedTabText = "Reels"
                    )
                ) {
                    performGlobalAction(GLOBAL_ACTION_BACK)
                    launchBlocker(
                        packageName = pkg,
                        appName = "Facebook Reels",
                        reason = BlockerReason.SHORTS_BLOCKED,
                        detail = "Facebook Reels is blocked.",
                        strictMode = true,
                        isShorts = true,
                        now = now
                    )
                    true
                } else false
            }
            else -> false
        }
    }

    private fun checkYoutubeStudyModeBlocked(now: Long): Boolean {
        val root = rootInActiveWindow ?: return false
        val channels = studyChannels
        // Always block Shorts in Study Mode
        if (hasAnyViewIdOrSelectedTab(root, listOf("reel_recycler", "shorts_player"), "Shorts")) {
            performGlobalAction(GLOBAL_ACTION_BACK)
            launchBlocker(
                packageName = PKG_YOUTUBE,
                appName = "YouTube Study Mode",
                reason = BlockerReason.YOUTUBE_STUDY_MODE,
                detail = "Shorts are blocked in YouTube Study Mode.",
                strictMode = true,
                isShorts = true,
                now = now
            )
            return true
        }
        // If user is on the YouTube Home feed (Home tab selected) without searching/watching a whitelisted channel
        if (channels.isNotEmpty() && isTabSelected(root, "Home")) {
            launchBlocker(
                packageName = PKG_YOUTUBE,
                appName = "YouTube Study Mode",
                reason = BlockerReason.YOUTUBE_STUDY_MODE,
                detail = "Home feed hidden in Study Mode. Search for your whitelisted study channels directly.",
                strictMode = true,
                isShorts = false,
                now = now
            )
            return true
        }
        return false
    }

    private fun hasAnyViewIdOrSelectedTab(
        root: AccessibilityNodeInfo,
        viewIdFragments: List<String>,
        selectedTabText: String
    ): Boolean {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var inspected = 0
        while (queue.isNotEmpty() && inspected < 180) {
            val node = queue.removeFirst()
            inspected++
            val viewId = node.viewIdResourceName?.lowercase()
            if (viewId != null && viewIdFragments.any { viewId.contains(it) }) {
                return true
            }
            val desc = node.contentDescription?.toString()
            val text = node.text?.toString()
            if (node.isSelected &&
                (desc.equals(selectedTabText, ignoreCase = true) || text.equals(selectedTabText, ignoreCase = true))
            ) {
                return true
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }
        return false
    }

    private fun isTabSelected(root: AccessibilityNodeInfo, tabName: String): Boolean {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var inspected = 0
        while (queue.isNotEmpty() && inspected < 120) {
            val node = queue.removeFirst()
            inspected++
            if (node.isSelected) {
                val desc = node.contentDescription?.toString()
                val text = node.text?.toString()
                if (desc.equals(tabName, ignoreCase = true) || text.equals(tabName, ignoreCase = true)) {
                    return true
                }
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }
        return false
    }

    private fun launchBlocker(
        packageName: String,
        appName: String,
        reason: BlockerReason,
        detail: String = "",
        pauseSeconds: Int = 5,
        strictMode: Boolean,
        isShorts: Boolean,
        now: Long
    ) {
        val last = lastBlockLaunchTimes[packageName] ?: 0L
        if (now - last < 2200L) return
        lastBlockLaunchTimes[packageName] = now

        val repo = (application as RegainApplication).regainRepository
        serviceScope.launch {
            if (isShorts) {
                repo.incrementShortsBlocked()
            } else {
                repo.incrementDistractionsBlocked()
            }
        }

        val intent = Intent(this, BlockerOverlayActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
            putExtra(BlockerOverlayActivity.EXTRA_TARGET_PACKAGE, packageName)
            putExtra(BlockerOverlayActivity.EXTRA_APP_NAME, appName)
            putExtra(BlockerOverlayActivity.EXTRA_REASON, reason.name)
            putExtra(BlockerOverlayActivity.EXTRA_DETAIL, detail)
            putExtra(BlockerOverlayActivity.EXTRA_PAUSE_SECONDS, pauseSeconds)
            putExtra(BlockerOverlayActivity.EXTRA_STRICT_MODE, strictMode)
        }
        startActivity(intent)
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val PKG_YOUTUBE = "com.google.android.youtube"
        private const val PKG_INSTAGRAM = "com.instagram.android"
        private const val PKG_SNAPCHAT = "com.snapchat.android"
        private const val PKG_FACEBOOK = "com.facebook.katana"

        private val temporaryUnlocks = ConcurrentHashMap<String, Long>()

        fun grantTemporaryUnlock(packageName: String, durationMillis: Long = 5 * 60_000L) {
            temporaryUnlocks[packageName] = System.currentTimeMillis() + durationMillis
        }

        fun isTemporarilyUnlocked(packageName: String, now: Long = System.currentTimeMillis()): Boolean {
            val until = temporaryUnlocks[packageName] ?: return false
            if (now < until) return true
            temporaryUnlocks.remove(packageName)
            return false
        }
    }
}
