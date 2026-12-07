package com.example.blocker

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.service.RegainAccessibilityService
import com.example.ui.theme.RegainTheme
import kotlinx.coroutines.delay

enum class BlockerReason {
    MINDFUL_PAUSE,
    DAILY_LIMIT_REACHED,
    APP_BLOCKED,
    FOCUS_SESSION,
    SCHEDULE_ACTIVE,
    SHORTS_BLOCKED,
    YOUTUBE_STUDY_MODE
}

class BlockerOverlayActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val targetPackage = intent.getStringExtra(EXTRA_TARGET_PACKAGE).orEmpty()
        val appName = intent.getStringExtra(EXTRA_APP_NAME) ?: "App"
        val reasonName = intent.getStringExtra(EXTRA_REASON) ?: BlockerReason.APP_BLOCKED.name
        val reason = runCatching { BlockerReason.valueOf(reasonName) }.getOrDefault(BlockerReason.APP_BLOCKED)
        val detail = intent.getStringExtra(EXTRA_DETAIL).orEmpty()
        val pauseSeconds = intent.getIntExtra(EXTRA_PAUSE_SECONDS, 5).coerceIn(3, 30)
        val strictMode = intent.getBooleanExtra(EXTRA_STRICT_MODE, false)

        setContent {
            RegainTheme {
                BackHandler {
                    navigateHome()
                }
                BlockerOverlayScreen(
                    appName = appName,
                    reason = reason,
                    detail = detail,
                    pauseSeconds = pauseSeconds,
                    strictMode = strictMode,
                    onGoHome = { navigateHome() },
                    onProceed = {
                        if (targetPackage.isNotEmpty()) {
                            RegainAccessibilityService.grantTemporaryUnlock(targetPackage)
                        }
                        finish()
                    }
                )
            }
        }
    }

    private fun navigateHome() {
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        startActivity(homeIntent)
        finish()
    }

    companion object {
        const val EXTRA_TARGET_PACKAGE = "extra_target_package"
        const val EXTRA_APP_NAME = "extra_app_name"
        const val EXTRA_REASON = "extra_reason"
        const val EXTRA_DETAIL = "extra_detail"
        const val EXTRA_PAUSE_SECONDS = "extra_pause_seconds"
        const val EXTRA_STRICT_MODE = "extra_strict_mode"
    }
}

@Composable
private fun BlockerOverlayScreen(
    appName: String,
    reason: BlockerReason,
    detail: String,
    pauseSeconds: Int,
    strictMode: Boolean,
    onGoHome: () -> Unit,
    onProceed: () -> Unit
) {
    var secondsLeft by remember(reason, pauseSeconds) {
        mutableIntStateOf(if (reason == BlockerReason.MINDFUL_PAUSE) pauseSeconds else 0)
    }

    LaunchedEffect(reason, pauseSeconds) {
        if (reason == BlockerReason.MINDFUL_PAUSE) {
            while (secondsLeft > 0) {
                delay(1000L)
                secondsLeft -= 1
            }
        }
    }

    val progress by animateFloatAsState(
        targetValue = if (pauseSeconds > 0 && reason == BlockerReason.MINDFUL_PAUSE) {
            1f - (secondsLeft.toFloat() / pauseSeconds.toFloat())
        } else 1f,
        animationSpec = tween(durationMillis = 500),
        label = "pause_progress"
    )

    val titleText = when (reason) {
        BlockerReason.MINDFUL_PAUSE -> "Mindful Pause"
        BlockerReason.DAILY_LIMIT_REACHED -> "Daily Limit Reached"
        BlockerReason.APP_BLOCKED -> "$appName is Blocked"
        BlockerReason.FOCUS_SESSION -> "Focus Session Active"
        BlockerReason.SCHEDULE_ACTIVE -> "Schedule Active"
        BlockerReason.SHORTS_BLOCKED -> "$appName Blocked"
        BlockerReason.YOUTUBE_STUDY_MODE -> "Study Mode Active"
    }

    val subtitleText = detail.ifBlank {
        when (reason) {
            BlockerReason.MINDFUL_PAUSE -> "Take a slow breath before opening $appName."
            BlockerReason.DAILY_LIMIT_REACHED -> "You've used your daily budget for $appName. Rest your eyes!"
            BlockerReason.APP_BLOCKED -> "$appName is currently blocked by your Regain rules."
            BlockerReason.FOCUS_SESSION -> "$appName is paused while your Focus Timer is running."
            BlockerReason.SCHEDULE_ACTIVE -> "$appName is locked during your scheduled focus block."
            BlockerReason.SHORTS_BLOCKED -> "Infinite-scroll feeds are blocked by Regain."
            BlockerReason.YOUTUBE_STUDY_MODE -> "Only your whitelisted study channels are enabled."
        }
    }

    Scaffold { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .size(120.dp)
                        .border(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), CircleShape)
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

                Spacer(modifier = Modifier.height(24.dp))

                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (strictMode) {
                        MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f)
                    } else {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                    }
                ) {
                    Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                        Text(
                            text = if (strictMode) "Strict Mode Protected" else appName,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (strictMode) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = titleText,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onBackground
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = subtitleText,
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (reason == BlockerReason.MINDFUL_PAUSE) {
                    Spacer(modifier = Modifier.height(28.dp))
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(96.dp)) {
                        CircularProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxSize(),
                            strokeWidth = 6.dp,
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                        if (secondsLeft > 0) {
                            Text(
                                text = "${secondsLeft}s",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.SelfImprovement,
                                contentDescription = "Breathe complete",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.height(28.dp))
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "Blocked",
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
                        modifier = Modifier.size(36.dp)
                    )
                }

                Spacer(modifier = Modifier.height(36.dp))

                Button(
                    onClick = onGoHome,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("blocker_return_home_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text(
                        text = "Return to Focus",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                if (reason == BlockerReason.MINDFUL_PAUSE && !strictMode) {
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = onProceed,
                        enabled = secondsLeft == 0,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("blocker_proceed_button"),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text(
                            text = if (secondsLeft > 0) "Wait ${secondsLeft}s..." else "Open $appName for 5 min",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }
}
