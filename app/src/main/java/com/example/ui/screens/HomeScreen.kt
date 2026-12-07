package com.example.ui.screens

import android.graphics.drawable.Drawable
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.system.PermissionHelper
import com.example.service.FocusTimerService
import com.example.ui.RegainUiState
import com.example.ui.components.AppIconBadge
import com.example.ui.components.PermissionBanner
import com.example.ui.components.formatDurationMillis
import com.example.ui.components.formatMinutesReadable
import com.example.ui.components.formatSecondsReadable

@Composable
fun HomeScreen(
    state: RegainUiState,
    getAppIcon: (String) -> Drawable?,
    onOpenSettings: () -> Unit,
    onNavigateToFocus: () -> Unit,
    onNavigateToBlock: () -> Unit,
    onNavigateToInsights: () -> Unit
) {
    val context = LocalContext.current
    val todayMinutes = (state.usageSummary.todayTotalMillis / 60_000L).toInt()
    val yesterdayMinutes = (state.usageSummary.yesterdayTotalMillis / 60_000L).toInt()
    val goalMinutes = state.prefs.dailyGoalMinutes.coerceAtLeast(15)
    val goalProgress = (todayMinutes.toFloat() / goalMinutes.toFloat()).coerceIn(0f, 1f)
    val deltaMinutes = todayMinutes - yesterdayMinutes

    val activeShortsCount = listOf(
        state.prefs.blockYoutubeShorts,
        state.prefs.blockInstagramReels,
        state.prefs.blockSnapchatSpotlight,
        state.prefs.blockFacebookReels
    ).count { it }

    val enabledSchedulesCount = state.schedules.count { it.isEnabled }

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
            // Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Regain",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Stay present and protect your attention",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface)
                            .testTag("home_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = "Settings",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Permission Banners
            if (!state.permissions.usageAccessGranted) {
                item {
                    PermissionBanner(
                        title = "Enable Usage Access",
                        description = "Needed to show your real daily screen time and enforce app limits.",
                        actionLabel = "Grant",
                        onActionClick = { PermissionHelper.openUsageAccessSettings(context) },
                        modifier = Modifier.testTag("home_usage_permission_banner")
                    )
                }
            }
            if (!state.permissions.accessibilityEnabled) {
                item {
                    PermissionBanner(
                        title = "Enable Regain Blocker Service",
                        description = "Turn on Accessibility to block Shorts, Reels, and limited apps.",
                        actionLabel = "Enable",
                        onActionClick = { PermissionHelper.openAccessibilitySettings(context) },
                        modifier = Modifier.testTag("home_accessibility_permission_banner")
                    )
                }
            }

            // Today's Screen Time Card
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(22.dp))
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Today's Screen Time",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            TextButton(
                                onClick = onNavigateToInsights,
                                modifier = Modifier.testTag("home_view_insights_button")
                            ) {
                                Text("Details", color = MaterialTheme.colorScheme.primary)
                            }
                        }

                        if (state.usageSummary.hasPermission) {
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = formatMinutesReadable(todayMinutes),
                                    style = MaterialTheme.typography.displayMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (yesterdayMinutes > 0) {
                                    val deltaText = if (deltaMinutes <= 0) {
                                        "${formatMinutesReadable(-deltaMinutes)} less than yesterday"
                                    } else {
                                        "+${formatMinutesReadable(deltaMinutes)} vs yesterday"
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = if (deltaMinutes <= 0) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.tertiaryContainer
                                        },
                                        modifier = Modifier.padding(bottom = 4.dp)
                                    ) {
                                        Text(
                                            text = deltaText,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (deltaMinutes <= 0) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.tertiary
                                            },
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            LinearProgressIndicator(
                                progress = { goalProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = if (todayMinutes > goalMinutes) {
                                    MaterialTheme.colorScheme.tertiary
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            Text(
                                text = "Daily goal: ${formatMinutesReadable(goalMinutes)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            if (state.usageSummary.todayApps.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    text = "Most used today",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    state.usageSummary.todayApps.take(3).forEach { app ->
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
                                                    drawable = getAppIcon(app.packageName),
                                                    appName = app.appName,
                                                    size = 34.dp
                                                )
                                                Spacer(modifier = Modifier.width(10.dp))
                                                Text(
                                                    text = app.appName,
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Text(
                                                text = formatDurationMillis(app.totalForegroundMillis),
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Grant Usage Access above to track today's real screen time and top apps.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Rega Buddy & Focus Session Card
            item {
                val timer = state.timerState
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.dp,
                            if (timer.isActive) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f)
                            else MaterialTheme.colorScheme.outline,
                            RoundedCornerShape(22.dp)
                        )
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.size(56.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_rega_mascot),
                                    contentDescription = "Rega mascot",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(CircleShape)
                                )
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (timer.isActive) {
                                        "Focus Session Running • ${timer.tag}"
                                    } else {
                                        "Rega Focus Companion"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = if (timer.isActive) {
                                        val timeStr = if (timer.mode == "STOPWATCH") {
                                            FocusTimerService.formatTime(timer.elapsedSeconds)
                                        } else {
                                            FocusTimerService.formatTime(timer.remainingSeconds)
                                        }
                                        "Remaining: $timeStr"
                                    } else if (state.todayFocusSeconds > 0) {
                                        "Focused ${formatSecondsReadable(state.todayFocusSeconds)} today"
                                    } else {
                                        "Start a Pomodoro or deep focus block with ambient audio."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Button(
                            onClick = onNavigateToFocus,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("home_start_focus_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (timer.isActive) {
                                    MaterialTheme.colorScheme.tertiary
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Icon(
                                imageVector = if (timer.isActive) Icons.Rounded.Timer else Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (timer.isActive) "Open Active Focus Timer" else "Start Focus Session",
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // Protection Summary Grid
            item {
                Text(
                    text = "Active Protection",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ProtectionStatCard(
                        icon = Icons.Rounded.Block,
                        title = "Shorts & Reels",
                        value = if (activeShortsCount > 0) "$activeShortsCount active" else "Off",
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_shorts_card"),
                        onClick = onNavigateToBlock
                    )
                    ProtectionStatCard(
                        icon = Icons.Rounded.Shield,
                        title = "App Limits",
                        value = "${state.appLimits.size} apps",
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_limits_card"),
                        onClick = onNavigateToBlock
                    )
                    ProtectionStatCard(
                        icon = Icons.Rounded.Schedule,
                        title = "Schedules",
                        value = "$enabledSchedulesCount active",
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_schedules_card"),
                        onClick = onNavigateToBlock
                    )
                }
            }
        }
    }
}

@Composable
private fun ProtectionStatCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
