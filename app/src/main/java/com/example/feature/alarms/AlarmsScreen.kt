package com.example.feature.alarms

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.audio.ProceduralSoundEngine
import com.example.core.i18n.LocalStrings
import com.example.core.time.DateTimeUtils
import com.example.data.local.entity.AlarmEntity
import com.example.system.AlarmScheduler
import com.example.system.NotificationHelper
import com.example.ui.MamoUiState
import com.example.ui.components.EmptyLuxuryState
import com.example.ui.components.GlassCard
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.theme.LocalMamoColors
import org.json.JSONArray

@Composable
fun AlarmsScreen(
    state: MamoUiState.Ready,
    onSaveAlarm: (AlarmEntity) -> Unit,
    onToggleAlarm: (AlarmEntity) -> Unit,
    onDeleteAlarm: (AlarmEntity) -> Unit
) {
    val context = LocalContext.current
    val strings = LocalStrings.current
    val mamo = LocalMamoColors.current

    var hasNotificationPerm by remember { mutableStateOf(NotificationHelper.hasNotificationPermission(context)) }
    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted -> hasNotificationPerm = granted }
    )

    val canExact = AlarmScheduler.canScheduleExact(context)
    var editingAlarm by remember { mutableStateOf<AlarmEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(strings.moduleAlarms, style = MaterialTheme.typography.headlineMedium, color = mamo.textPrimary)
            }

            if (!hasNotificationPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                item {
                    GlassCard(cornerRadius = 18.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = strings.notificationPermWarning,
                                style = MaterialTheme.typography.bodyMedium,
                                color = mamo.warning,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }) {
                                Text(strings.grantNotificationPerm)
                            }
                        }
                    }
                }
            }

            if (!canExact && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                item {
                    GlassCard(cornerRadius = 18.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = strings.exactAlarmPermWarning,
                                style = MaterialTheme.typography.bodyMedium,
                                color = mamo.goldAccent,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = {
                                val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                    data = Uri.parse("package:${context.packageName}")
                                }
                                context.startActivity(intent)
                            }) {
                                Text(strings.grantExactAlarm)
                            }
                        }
                    }
                }
            }

            if (state.alarms.isEmpty()) {
                item {
                    EmptyLuxuryState(
                        icon = Icons.Default.Alarm,
                        title = strings.moduleAlarms,
                        subtitle = strings.addAlarm
                    )
                }
            } else {
                items(state.alarms, key = { it.id }) { alarm ->
                    val historyEntries = remember(alarm.historyLogJson) {
                        try {
                            val arr = JSONArray(alarm.historyLogJson)
                            (0 until arr.length()).map { arr.getString(it) }.takeLast(3).reversed()
                        } catch (_: Exception) {
                            emptyList()
                        }
                    }
                    GlassCard(
                        cornerRadius = 20.dp,
                        elevated = alarm.isEnabled,
                        onClick = {
                            editingAlarm = alarm
                            showEditor = true
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = DateTimeUtils.formatAlarmTime(alarm.hour, alarm.minute, strings.isArabic),
                                    style = MaterialTheme.typography.displayMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (alarm.isEnabled) mamo.goldBright else mamo.textSecondary
                                )
                                Text(alarm.label, style = MaterialTheme.typography.titleMedium, color = mamo.textPrimary)
                                Text(
                                    text = formatRepeatDays(alarm.repeatDaysMask, strings.isArabic) + " • ${alarm.toneKey}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = mamo.textSecondary
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Switch(
                                    checked = alarm.isEnabled,
                                    onCheckedChange = { onToggleAlarm(alarm) }
                                )
                                IconButton(onClick = { onDeleteAlarm(alarm) }) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = strings.delete, tint = mamo.textSecondary)
                                }
                            }
                        }
                        if (historyEntries.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "${strings.alarmLogTitle}: ${historyEntries.joinToString(" | ")}",
                                style = MaterialTheme.typography.labelMedium,
                                color = mamo.goldAccent
                            )
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                editingAlarm = null
                showEditor = true
            },
            containerColor = mamo.goldBright,
            contentColor = com.example.ui.theme.DarkNavy,
            shape = CircleShape,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("add_alarm_fab")
        ) {
            Icon(Icons.Default.Add, contentDescription = strings.addAlarm)
        }
    }

    if (showEditor) {
        AlarmEditorDialog(
            initial = editingAlarm,
            onDismiss = { showEditor = false },
            onSave = { alarm ->
                onSaveAlarm(alarm)
                showEditor = false
            }
        )
    }
}

@Composable
private fun AlarmEditorDialog(
    initial: AlarmEntity?,
    onDismiss: () -> Unit,
    onSave: (AlarmEntity) -> Unit
) {
    val context = LocalContext.current
    val strings = LocalStrings.current
    val mamo = LocalMamoColors.current

    var label by remember { mutableStateOf(initial?.label ?: if (strings.isArabic) "منبه الصباح" else "Morning Alarm") }
    var hour by remember { mutableIntStateOf(initial?.hour ?: 7) }
    var minute by remember { mutableIntStateOf(initial?.minute ?: 0) }
    var repeatMask by remember { mutableIntStateOf(initial?.repeatDaysMask ?: 0) }
    var toneKey by remember { mutableStateOf(initial?.toneKey ?: "ROYAL_CHIME") }
    var customUri by remember { mutableStateOf(initial?.customAudioUri) }
    var volume by remember { mutableFloatStateOf(initial?.volume ?: 0.85f) }
    var snoozeMinutes by remember { mutableIntStateOf(initial?.snoozeMinutes ?: 10) }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri ->
            if (uri != null) {
                try {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                } catch (_: Exception) {
                }
                customUri = uri.toString()
            }
        }
    )

    val dayLabels = if (strings.isArabic) {
        listOf("ح", "ن", "ث", "ر", "خ", "ج", "س")
    } else {
        listOf("S", "M", "T", "W", "T", "F", "S")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) strings.addAlarm else strings.editAlarm, color = mamo.goldBright) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text(strings.alarmLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = DateTimeUtils.formatAlarmTime(hour, minute, strings.isArabic),
                        style = MaterialTheme.typography.headlineMedium,
                        color = mamo.goldBright
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { hour = (hour + 1) % 24 }) { Text("+1h") }
                        OutlinedButton(onClick = { minute = (minute + 5) % 60 }) { Text("+5m") }
                    }
                }

                // Weekday repeat toggles
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    dayLabels.forEachIndexed { idx, dLabel ->
                        val bit = 1 shl idx
                        val selected = (repeatMask and bit) != 0
                        Surface(
                            onClick = {
                                repeatMask = if (selected) repeatMask and bit.inv() else repeatMask or bit
                            },
                            shape = CircleShape,
                            color = if (selected) mamo.goldBright else mamo.glassSurface,
                            border = BorderStroke(1.dp, mamo.glassBorder),
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = dLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) com.example.ui.theme.DarkNavy else mamo.textPrimary
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("ROYAL_CHIME", "GENTLE_BELL", "MIDNIGHT_CHORD").forEach { key ->
                        FilterChip(
                            selected = toneKey == key,
                            onClick = {
                                toneKey = key
                                ProceduralSoundEngine.playBuiltInTone(key, volume)
                            },
                            label = { Text(key) }
                        )
                    }
                }

                OutlinedButton(
                    onClick = { audioPicker.launch(arrayOf("audio/*")) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.AudioFile, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (customUri != null) "✓ ${strings.chooseAudioFile}" else strings.chooseAudioFile)
                }

                Text("${strings.volumeLabel}: ${(volume * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                Slider(value = volume, onValueChange = { volume = it }, valueRange = 0.1f..1f)

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(5, 10, 15).forEach { mins ->
                        FilterChip(
                            selected = snoozeMinutes == mins,
                            onClick = { snoozeMinutes = mins },
                            label = { Text("${strings.snoozeAction} $mins${strings.minutesShort}") }
                        )
                    }
                }
            }
        },
        confirmButton = {
            GoldPrimaryButton(
                text = strings.save,
                onClick = {
                    onSave(
                        (initial ?: AlarmEntity(label = label, hour = hour, minute = minute)).copy(
                            label = label.trim().ifBlank { "MAMO LIFE" },
                            hour = hour,
                            minute = minute,
                            repeatDaysMask = repeatMask,
                            isEnabled = true,
                            toneKey = toneKey,
                            customAudioUri = customUri,
                            volume = volume,
                            snoozeMinutes = snoozeMinutes
                        )
                    )
                }
            )
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } }
    )
}

private fun formatRepeatDays(mask: Int, isArabic: Boolean): String {
    if (mask == 0) return if (isArabic) "مرة واحدة" else "Once"
    if (mask == 0b1111111) return if (isArabic) "يومياً" else "Every day"
    val labels = if (isArabic) {
        listOf("أحد", "إثنين", "ثلاثاء", "أربعاء", "خميس", "جمعة", "سبت")
    } else {
        listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
    }
    return labels.filterIndexed { idx, _ -> (mask and (1 shl idx)) != 0 }.joinToString(" • ")
}
