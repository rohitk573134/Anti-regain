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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.db.AppLimitEntity
import com.example.data.system.InstalledAppInfo
import com.example.ui.RegainUiState
import com.example.ui.components.AppIconBadge
import com.example.ui.components.formatMinutesReadable

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppPickerScreen(
    state: RegainUiState,
    initialPackage: String?,
    getAppIcon: (String) -> Drawable?,
    onSaveAppLimit: (AppLimitEntity) -> Unit,
    onBack: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    val limitsByPkg = state.appLimits.associateBy { it.packageName }
    val usageByPkg = state.usageSummary.todayApps.associateBy { it.packageName }

    var editingApp by remember(initialPackage) {
        mutableStateOf(
            initialPackage?.let { pkg ->
                state.installedApps.firstOrNull { it.packageName == pkg }
                    ?: limitsByPkg[pkg]?.let { InstalledAppInfo(pkg, it.appName) }
                    ?: usageByPkg[pkg]?.let { InstalledAppInfo(pkg, it.appName) }
            }
        )
    }

    val filteredApps = remember(state.installedApps, searchQuery) {
        if (searchQuery.isBlank()) state.installedApps
        else state.installedApps.filter { it.appName.contains(searchQuery.trim(), ignoreCase = true) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Select App to Limit") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("app_picker_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxSize()
                    .padding(horizontal = 20.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search installed apps...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                        .testTag("app_picker_search")
                )

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredApps, key = { it.packageName }) { app ->
                        val existing = limitsByPkg[app.packageName]
                        val usedToday = usageByPkg[app.packageName]?.minutes ?: 0
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    1.dp,
                                    if (existing != null) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                    else MaterialTheme.colorScheme.outline,
                                    RoundedCornerShape(16.dp)
                                )
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { editingApp = app }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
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
                                        size = 40.dp
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = app.appName,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (usedToday > 0) {
                                                "Used ${formatMinutesReadable(usedToday)} today"
                                            } else {
                                                "No usage today"
                                            },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (existing != null) {
                                    Text(
                                        text = if (existing.isBlocked || existing.dailyLimitMinutes == 0) {
                                            "Blocked"
                                        } else {
                                            "${existing.dailyLimitMinutes}m"
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingApp?.let { target ->
        val existing = limitsByPkg[target.packageName]
        AppLimitConfigDialog(
            appInfo = target,
            existing = existing,
            onDismiss = {
                editingApp = null
                if (initialPackage != null) onBack()
            },
            onSave = { limit ->
                onSaveAppLimit(limit)
                editingApp = null
                onBack()
            }
        )
    }
}

@Composable
private fun AppLimitConfigDialog(
    appInfo: InstalledAppInfo,
    existing: AppLimitEntity?,
    onDismiss: () -> Unit,
    onSave: (AppLimitEntity) -> Unit
) {
    var alwaysBlock by remember { mutableStateOf(existing?.isBlocked ?: false) }
    var dailyMinutes by remember { mutableIntStateOf(existing?.dailyLimitMinutes?.takeIf { it > 0 } ?: 30) }
    var mindfulPause by remember { mutableStateOf(existing?.mindfulPauseEnabled ?: true) }
    var focusBlock by remember { mutableStateOf(existing?.isFocusBlocked ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(appInfo.appName) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Always Block App")
                    Switch(checked = alwaysBlock, onCheckedChange = { alwaysBlock = it })
                }

                if (!alwaysBlock) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Daily Limit")
                            Text(
                                text = formatMinutesReadable(dailyMinutes),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = dailyMinutes.toFloat(),
                            onValueChange = { dailyMinutes = ((it.toInt() + 2) / 5) * 5 },
                            valueRange = 5f..240f
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Mindful Pause on Open")
                        Switch(checked = mindfulPause, onCheckedChange = { mindfulPause = it })
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Block During Focus Timer")
                    Switch(checked = focusBlock, onCheckedChange = { focusBlock = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        AppLimitEntity(
                            packageName = appInfo.packageName,
                            appName = appInfo.appName,
                            dailyLimitMinutes = if (alwaysBlock) 0 else dailyMinutes,
                            mindfulPauseEnabled = mindfulPause,
                            isBlocked = alwaysBlock,
                            isFocusBlocked = focusBlock
                        )
                    )
                },
                modifier = Modifier.testTag("app_limit_save_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
