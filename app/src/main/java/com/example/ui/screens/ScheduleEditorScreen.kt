package com.example.ui.screens

import android.app.TimePickerDialog
import android.graphics.drawable.Drawable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.blocker.ScheduleEvaluator
import com.example.data.db.FocusScheduleEntity
import com.example.ui.RegainUiState
import com.example.ui.components.AppIconBadge

private val DAY_LABELS = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ScheduleEditorScreen(
    state: RegainUiState,
    scheduleId: Long,
    getAppIcon: (String) -> Drawable?,
    onSaveSchedule: (FocusScheduleEntity) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val existing = remember(scheduleId, state.schedules) {
        state.schedules.firstOrNull { it.id == scheduleId }
    }

    var name by remember(existing) { mutableStateOf(existing?.name ?: "Study Hours") }
    var startHour by remember(existing) { mutableIntStateOf(existing?.startHour ?: 9) }
    var startMinute by remember(existing) { mutableIntStateOf(existing?.startMinute ?: 0) }
    var endHour by remember(existing) { mutableIntStateOf(existing?.endHour ?: 12) }
    var endMinute by remember(existing) { mutableIntStateOf(existing?.endMinute ?: 0) }
    var daysMask by remember(existing) { mutableIntStateOf(existing?.daysMask ?: 0b0011111) }
    var selectedPackages by remember(existing) {
        mutableStateOf(
            existing?.let { ScheduleEvaluator.parseBlockedPackages(it.blockedPackagesCsv) } ?: emptySet()
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (existing == null) "New Schedule" else "Edit Schedule") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("schedule_back_button")) {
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
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Schedule Name") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("schedule_name_input")
                    )
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                TimePickerDialog(context, { _, h, m ->
                                    startHour = h
                                    startMinute = m
                                }, startHour, startMinute, true).show()
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Start: %02d:%02d".format(startHour, startMinute))
                        }
                        OutlinedButton(
                            onClick = {
                                TimePickerDialog(context, { _, h, m ->
                                    endHour = h
                                    endMinute = m
                                }, endHour, endMinute, true).show()
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("End: %02d:%02d".format(endHour, endMinute))
                        }
                    }
                }

                item {
                    Text("Repeat Days", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DAY_LABELS.forEachIndexed { idx, label ->
                            val selected = (daysMask and (1 shl idx)) != 0
                            FilterChip(
                                selected = selected,
                                onClick = { daysMask = daysMask xor (1 shl idx) },
                                label = { Text(label) }
                            )
                        }
                    }
                }

                item {
                    Text(
                        text = "Apps to Block (${selectedPackages.size})",
                        style = MaterialTheme.typography.titleMedium
                    )
                }

                items(state.installedApps, key = { it.packageName }) { app ->
                    val checked = app.packageName in selectedPackages
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                selectedPackages = if (checked) {
                                    selectedPackages - app.packageName
                                } else {
                                    selectedPackages + app.packageName
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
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
                                    size = 36.dp
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = app.appName,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { isChecked ->
                                    selectedPackages = if (isChecked) {
                                        selectedPackages + app.packageName
                                    } else {
                                        selectedPackages - app.packageName
                                    }
                                }
                            )
                        }
                    }
                }

                item {
                    Button(
                        onClick = {
                            onSaveSchedule(
                                FocusScheduleEntity(
                                    id = existing?.id ?: 0L,
                                    name = name.ifBlank { "Focus Schedule" },
                                    startHour = startHour,
                                    startMinute = startMinute,
                                    endHour = endHour,
                                    endMinute = endMinute,
                                    daysMask = if (daysMask == 0) 0b1111111 else daysMask,
                                    blockedPackagesCsv = selectedPackages.joinToString(","),
                                    isEnabled = existing?.isEnabled ?: true
                                )
                            )
                            onBack()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("schedule_save_button"),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text("Save Schedule", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
