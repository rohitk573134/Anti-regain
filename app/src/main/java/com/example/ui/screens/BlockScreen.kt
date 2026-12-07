package com.example.ui.screens

import android.graphics.drawable.Drawable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.blocker.ScheduleEvaluator
import com.example.data.db.AppLimitEntity
import com.example.data.db.FocusScheduleEntity
import com.example.data.system.PermissionHelper
import com.example.ui.RegainUiState
import com.example.ui.components.AppIconBadge
import com.example.ui.components.PermissionBanner
import com.example.ui.components.formatMinutesReadable

@Composable
fun BlockScreen(
    state: RegainUiState,
    getAppIcon: (String) -> Drawable?,
    onToggleYoutubeShorts: (Boolean) -> Unit,
    onToggleInstagramReels: (Boolean) -> Unit,
    onToggleSnapchatSpotlight: (Boolean) -> Unit,
    onToggleFacebookReels: (Boolean) -> Unit,
    onOpenYoutubeStudyMode: () -> Unit,
    onOpenAppPicker: () -> Unit,
    onEditAppLimit: (AppLimitEntity) -> Unit,
    onDeleteAppLimit: (String) -> Unit,
    onAddSchedule: () -> Unit,
    onEditSchedule: (Long) -> Unit,
    onToggleSchedule: (FocusScheduleEntity, Boolean) -> Unit,
    onDeleteSchedule: (Long) -> Unit
) {
    val context = LocalContext.current
    val todayMap = state.usageSummary.todayApps.associateBy { it.packageName }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text(
                    text = "App & Feed Blocker",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            if (!state.permissions.accessibilityEnabled) {
                item {
                    PermissionBanner(
                        title = "Accessibility Required for Blocking",
                        description = "Enable Regain Accessibility Service so limits, Shorts, and schedules can block distractions.",
                        actionLabel = "Enable",
                        onActionClick = { PermissionHelper.openAccessibilitySettings(context) },
                        modifier = Modifier.testTag("block_accessibility_banner")
                    )
                }
            }

            // Reels & Shorts Blocker Section
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(22.dp))
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.PlayCircleOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Shorts & Reels Blocker",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Block addictive short-form feeds while keeping search and messages usable.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        FeedToggleRow(
                            title = "YouTube Shorts",
                            checked = state.prefs.blockYoutubeShorts,
                            onCheckedChange = onToggleYoutubeShorts,
                            testTag = "toggle_youtube_shorts"
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        FeedToggleRow(
                            title = "Instagram Reels",
                            checked = state.prefs.blockInstagramReels,
                            onCheckedChange = onToggleInstagramReels,
                            testTag = "toggle_instagram_reels"
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        FeedToggleRow(
                            title = "Snapchat Spotlight",
                            checked = state.prefs.blockSnapchatSpotlight,
                            onCheckedChange = onToggleSnapchatSpotlight,
                            testTag = "toggle_snapchat_spotlight"
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        FeedToggleRow(
                            title = "Facebook Reels",
                            checked = state.prefs.blockFacebookReels,
                            onCheckedChange = onToggleFacebookReels,
                            testTag = "toggle_facebook_reels"
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(onClick = onOpenYoutubeStudyMode)
                                .padding(vertical = 12.dp)
                                .testTag("open_youtube_study_mode_row"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.School,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "YouTube Study Mode",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (state.prefs.youtubeStudyModeEnabled) {
                                            "Active • ${state.studyChannels.size} channels whitelisted"
                                        } else {
                                            "Whitelist educational channels & hide home feed"
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = "Open YouTube Study Mode",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Daily App Limits Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "App Limits (${state.appLimits.size})",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Button(
                        onClick = onOpenAppPicker,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("block_add_app_limit_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add App")
                    }
                }
            }

            if (state.appLimits.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
                    ) {
                        Text(
                            text = "No app limits yet. Tap \"Add App\" to set daily time limits, Mindful Pause, or always-block rules.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(18.dp)
                        )
                    }
                }
            } else {
                items(state.appLimits, key = { it.packageName }) { limit ->
                    val usedMinutes = todayMap[limit.packageName]?.minutes ?: 0
                    val progress = if (limit.dailyLimitMinutes > 0) {
                        (usedMinutes.toFloat() / limit.dailyLimitMinutes.toFloat()).coerceIn(0f, 1f)
                    } else 1f

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onEditAppLimit(limit) }
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    AppIconBadge(
                                        drawable = getAppIcon(limit.packageName),
                                        appName = limit.appName,
                                        size = 42.dp
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = limit.appName,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val desc = buildString {
                                            if (limit.isBlocked || limit.dailyLimitMinutes == 0) {
                                                append("Always Blocked")
                                            } else {
                                                append("${formatMinutesReadable(usedMinutes)} / ${formatMinutesReadable(limit.dailyLimitMinutes)}")
                                            }
                                            if (limit.mindfulPauseEnabled) append(" • Mindful Pause")
                                            if (limit.isFocusBlocked) append(" • Focus Block")
                                        }
                                        Text(
                                            text = desc,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onDeleteAppLimit(limit.packageName) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Remove ${limit.appName} limit",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (!limit.isBlocked && limit.dailyLimitMinutes > 0) {
                                Spacer(modifier = Modifier.height(10.dp))
                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(50)),
                                    color = if (usedMinutes >= limit.dailyLimitMinutes) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Focus Schedules Section
            item {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Schedules (${state.schedules.size})",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    OutlinedButton(
                        onClick = onAddSchedule,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("block_add_schedule_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("New Schedule")
                    }
                }
            }

            if (state.schedules.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
                    ) {
                        Text(
                            text = "Create recurring schedules (e.g., Study Hours or Bedtime) to automatically block distracting apps.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(18.dp)
                        )
                    }
                }
            } else {
                items(state.schedules, key = { it.id }) { schedule ->
                    val pkgCount = ScheduleEvaluator.parseBlockedPackages(schedule.blockedPackagesCsv).size
                    val timeText = "%02d:%02d – %02d:%02d".format(
                        schedule.startHour,
                        schedule.startMinute,
                        schedule.endHour,
                        schedule.endMinute
                    )
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onEditSchedule(schedule.id) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = schedule.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "$timeText • $pkgCount apps",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Switch(
                                    checked = schedule.isEnabled,
                                    onCheckedChange = { onToggleSchedule(schedule, it) }
                                )
                                IconButton(
                                    onClick = { onDeleteSchedule(schedule.id) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete schedule",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FeedToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
