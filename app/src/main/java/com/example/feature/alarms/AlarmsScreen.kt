package com.example.feature.alarms

import android.Manifest
import android.content.Intent
import android.os.Build
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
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
import com.example.core.audio.LocalAudioStorage
import com.example.core.audio.LocalMediaPlayerManager
import com.example.core.audio.ProceduralSoundEngine
import com.example.core.i18n.LocalStrings
import com.example.core.time.DateTimeUtils
import com.example.data.local.entity.AlarmEntity
import com.example.system.AlarmAudioService
import com.example.system.AlarmPlaybackController
import com.example.system.AlarmScheduler
import com.example.system.AlarmTriggerReceiver
import com.example.system.NotificationHelper
import com.example.ui.MamoUiState
import com.example.ui.components.AlertDurationChipRow
import com.example.ui.components.EmptyLuxuryState
import com.example.ui.components.GlassCard
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.components.MamoTimePickerDialog
import com.example.ui.components.TimePillButton
import com.example.ui.components.rememberLocalAudioPickerController
import com.example.ui.theme.LocalMamoColors
import org.json.JSONArray

@Composable
fun AlarmsScreen(
    state: MamoUiState.Ready,
    onSaveAlarm: (AlarmEntity) -> Unit,
    onToggleAlarm: (AlarmEntity) -> Unit,
    onDeleteAlarm: (AlarmEntity) -> Unit,
    onBeforeExternalPicker: () -> Unit = {},
    onBanner: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val strings = LocalStrings.current
    val mamo = LocalMamoColors.current
    val is24Hour = DateFormat.is24HourFormat(context)

    var hasNotificationPerm by remember { mutableStateOf(NotificationHelper.hasNotificationPermission(context)) }
    var canExact by remember { mutableStateOf(AlarmScheduler.canScheduleExact(context)) }
    var canFullScreen by remember { mutableStateOf(NotificationHelper.canUseFullScreenIntent(context)) }
    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            hasNotificationPerm = granted
            if (!granted) {
                NotificationHelper.openNotificationSettingsSafely(context)
            }
        }
    )

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasNotificationPerm = NotificationHelper.hasNotificationPermission(context)
                canExact = AlarmScheduler.canScheduleExact(context)
                canFullScreen = NotificationHelper.canUseFullScreenIntent(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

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
                            TextButton(onClick = {
                                try {
                                    notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } catch (_: Exception) {
                                    NotificationHelper.openNotificationSettingsSafely(context)
                                }
                            }) {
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
                                NotificationHelper.openExactAlarmSettingsSafely(context)
                            }) {
                                Text(strings.grantExactAlarm)
                            }
                        }
                    }
                }
            }

            if (!canFullScreen && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                item {
                    GlassCard(cornerRadius = 18.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = strings.fullScreenPermWarning,
                                style = MaterialTheme.typography.bodyMedium,
                                color = mamo.goldBright,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = {
                                NotificationHelper.openFullScreenIntentSettingsSafely(context)
                            }) {
                                Text(strings.grantFullScreenPerm)
                            }
                        }
                    }
                }
            }

            item {
                var testScheduledMsg by remember { mutableStateOf(false) }
                GlassCard(cornerRadius = 18.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                AlarmScheduler.scheduleTestNotificationIn5Seconds(
                                    context = context,
                                    title = if (strings.isArabic) "إنهاء التقرير" else "Finish Report",
                                    message = strings.notifTimeToFinish
                                )
                                testScheduledMsg = true
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.testBackgroundNotifBtn)
                        }
                        if (testScheduledMsg) {
                            Text(
                                text = strings.testBackgroundNotifScheduled,
                                style = MaterialTheme.typography.labelMedium,
                                color = mamo.goldBright
                            )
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
                                    text = DateTimeUtils.formatAlarmTime(alarm.hour, alarm.minute, strings.isArabic, is24Hour),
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
                                    onCheckedChange = {
                                        if (alarm.isEnabled && AlarmPlaybackController.isActivelyPlaying(AlarmTriggerReceiver.ALERT_TYPE_ALARM, alarm.id)) {
                                            AlarmAudioService.stop(context)
                                            NotificationHelper.cancelAlarmNotification(context, alarm.id)
                                        }
                                        onToggleAlarm(alarm)
                                    }
                                )
                                IconButton(onClick = {
                                    if (AlarmPlaybackController.isActivelyPlaying(AlarmTriggerReceiver.ALERT_TYPE_ALARM, alarm.id)) {
                                        AlarmAudioService.stop(context)
                                        NotificationHelper.cancelAlarmNotification(context, alarm.id)
                                    }
                                    onDeleteAlarm(alarm)
                                }) {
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
            defaultDurationSeconds = state.settings.defaultAlertDurationSeconds,
            onBeforeExternalPicker = onBeforeExternalPicker,
            onBanner = onBanner,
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
    defaultDurationSeconds: Int,
    onBeforeExternalPicker: () -> Unit,
    onBanner: (String) -> Unit,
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
    var durationSeconds by remember { mutableIntStateOf(initial?.durationSeconds ?: defaultDurationSeconds) }
    var showTimePicker by remember { mutableStateOf(false) }

    val previewPlayer = remember(context) { LocalMediaPlayerManager(context) }
    DisposableEffect(Unit) {
        onDispose { previewPlayer.stop() }
    }

    val audioPicker = rememberLocalAudioPickerController(
        slotPrefix = "alarm",
        onBeforeExternalPicker = onBeforeExternalPicker,
        onAudioImported = { storedPath, _ ->
            if (customUri != initial?.customAudioUri) {
                LocalAudioStorage.deleteManagedAudioIfOwned(context, customUri)
            }
            customUri = storedPath
        },
        onMessage = onBanner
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

                TimePillButton(
                    hour = hour,
                    minute = minute,
                    onClick = { showTimePicker = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("alarm_time_picker_btn")
                )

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
                    onClick = { audioPicker.openPrompt() },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("alarm_pick_audio_btn")
                ) {
                    Icon(Icons.Default.AudioFile, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    val trackName = LocalAudioStorage.displayNameForStoredPath(customUri)
                    Text(if (trackName != null) "✓ $trackName" else strings.chooseAudioFile)
                }

                if (customUri != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                previewPlayer.playUri(
                                    uriString = customUri,
                                    volume = volume,
                                    usage = android.media.AudioAttributes.USAGE_ALARM
                                )
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.previewSound)
                        }
                        TextButton(
                            onClick = {
                                previewPlayer.stop()
                                customUri = null
                            }
                        ) {
                            Text(strings.clearCustomSound, color = mamo.textSecondary)
                        }
                    }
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

                AlertDurationChipRow(
                    selectedSeconds = durationSeconds,
                    onSelect = { durationSeconds = it }
                )
            }
        },
        confirmButton = {
            GoldPrimaryButton(
                text = strings.save,
                onClick = {
                    onSave(
                        (initial ?: AlarmEntity(label = label, hour = hour, minute = minute)).copy(
                            label = label.trim().ifBlank { "MY Day" },
                            hour = hour,
                            minute = minute,
                            repeatDaysMask = repeatMask,
                            isEnabled = true,
                            toneKey = toneKey,
                            customAudioUri = customUri,
                            volume = volume,
                            snoozeMinutes = snoozeMinutes,
                            durationSeconds = durationSeconds
                        )
                    )
                }
            )
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } }
    )

    if (showTimePicker) {
        MamoTimePickerDialog(
            initialHour = hour,
            initialMinute = minute,
            onDismiss = { showTimePicker = false },
            onTimeSelected = { h, min ->
                hour = h
                minute = min
                showTimePicker = false
            }
        )
    }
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
