package com.example.system

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.example.core.audio.LocalMediaPlayerManager
import com.example.core.audio.ProceduralSoundEngine
import com.example.core.i18n.ArabicStrings
import com.example.core.i18n.EnglishStrings
import com.example.core.time.DateTimeUtils
import com.example.data.local.MamoDatabase
import com.example.data.repository.MamoRepository
import com.example.ui.components.GlassCard
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.components.LuxuryBackdrop
import com.example.ui.components.MyDayTopHeader
import com.example.ui.theme.DeepEmeraldSplashColors
import com.example.ui.theme.LocalMamoColors
import com.example.ui.theme.MamoLifeTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class AlarmRingActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val alertType = intent.getStringExtra(AlarmTriggerReceiver.EXTRA_ALERT_TYPE)
            ?: AlarmTriggerReceiver.ALERT_TYPE_ALARM
        val alarmId = intent.getLongExtra(AlarmTriggerReceiver.EXTRA_ALARM_ID, -1L)
        val reminderId = intent.getLongExtra(AlarmTriggerReceiver.EXTRA_REMINDER_ID, -1L)
        val initialLabel = intent.getStringExtra(AlarmTriggerReceiver.EXTRA_ALARM_LABEL).orEmpty()
        val initialMessage = intent.getStringExtra(AlarmTriggerReceiver.EXTRA_ALERT_MESSAGE).orEmpty()
        val extraDuration = intent.getIntExtra(AlarmTriggerReceiver.EXTRA_DURATION_SECONDS, 0)

        val repo = MamoRepository(MamoDatabase.getInstance(applicationContext))

        setContent {
            var isArabic by remember { mutableStateOf(true) }
            var label by remember { mutableStateOf(initialLabel.ifBlank { "MY Day" }) }
            var message by remember { mutableStateOf(initialMessage) }
            var snoozeMinutes by remember { mutableIntStateOf(10) }
            var durationSeconds by remember { mutableIntStateOf(extraDuration) }
            var remainingSeconds by remember { mutableIntStateOf(extraDuration) }
            var audioStopped by remember { mutableStateOf(false) }
            var currentClockMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

            LaunchedEffect(Unit) {
                while (true) {
                    delay(1000L)
                    currentClockMillis = System.currentTimeMillis()
                }
            }

            val isReminder = alertType == AlarmTriggerReceiver.ALERT_TYPE_REMINDER

            LaunchedEffect(alarmId, reminderId, alertType) {
                val settings = repo.getSettingsOnce()
                val music = repo.getMusicSettingsOnce()
                isArabic = settings.languageCode == "ar"

                if (isReminder) {
                    val reminder = repo.getReminderById(reminderId)
                    if (reminder != null) {
                        label = reminder.title
                        message = reminder.message
                        durationSeconds = reminder.durationSeconds
                        remainingSeconds = reminder.durationSeconds
                    } else {
                        durationSeconds = extraDuration
                        remainingSeconds = extraDuration
                    }
                    if (!AlarmPlaybackController.isActivelyPlaying(alertType, reminderId)) {
                        val uri = reminder?.soundUri ?: music.reminderAudioUri
                        AlarmPlaybackController.startLoopingAlert(
                            context = applicationContext,
                            alertType = alertType,
                            itemId = reminderId,
                            customUri = uri,
                            toneKey = "GENTLE_BELL",
                            volume = music.masterVolume.coerceAtLeast(0.75f),
                            durationSeconds = durationSeconds,
                            onAutoCompleted = { audioStopped = true }
                        )
                    }
                } else {
                    val alarm = repo.getAlarmById(alarmId)
                    val toneKey = alarm?.toneKey ?: "ROYAL_CHIME"
                    val vol = alarm?.volume ?: music.masterVolume
                    if (alarm != null) {
                        label = alarm.label
                        snoozeMinutes = alarm.snoozeMinutes
                        durationSeconds = alarm.durationSeconds
                        remainingSeconds = alarm.durationSeconds
                    } else {
                        durationSeconds = extraDuration
                        remainingSeconds = extraDuration
                    }
                    if (!AlarmPlaybackController.isActivelyPlaying(alertType, alarmId)) {
                        val uri = alarm?.customAudioUri ?: music.alarmAudioUri
                        AlarmPlaybackController.startLoopingAlert(
                            context = applicationContext,
                            alertType = alertType,
                            itemId = alarmId,
                            customUri = uri,
                            toneKey = toneKey,
                            volume = vol.coerceAtLeast(0.75f),
                            durationSeconds = durationSeconds,
                            onAutoCompleted = { audioStopped = true }
                        )
                    }
                }
            }

            // Countdown UI sync when timed duration > 0
            LaunchedEffect(durationSeconds) {
                if (durationSeconds > 0) {
                    remainingSeconds = durationSeconds
                    while (remainingSeconds > 0) {
                        delay(1000L)
                        remainingSeconds--
                    }
                    audioStopped = true
                }
            }

            val strings = if (isArabic) ArabicStrings else EnglishStrings
            val pulse by rememberInfiniteTransition(label = "ringPulse").animateFloat(
                initialValue = 0.94f,
                targetValue = 1.08f,
                animationSpec = infiniteRepeatable(
                    animation = tween(900, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "pulseScale"
            )

            MamoLifeTheme(darkTheme = true) {
                CompositionLocalProvider(LocalMamoColors provides DeepEmeraldSplashColors) {
                    LuxuryBackdrop(galaxyEnabled = true, forceDeepEmeraldSplash = true) {
                        val mamo = LocalMamoColors.current
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .safeDrawingPadding()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            MyDayTopHeader()
                            Spacer(modifier = Modifier.height(16.dp))

                            Surface(
                                shape = CircleShape,
                                color = mamo.goldBright.copy(alpha = 0.18f),
                                border = BorderStroke(2.dp, mamo.goldBright),
                                modifier = Modifier
                                    .size(96.dp)
                                    .graphicsLayer {
                                        scaleX = pulse
                                        scaleY = pulse
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (isReminder) Icons.Default.NotificationsActive else Icons.Default.Alarm,
                                        contentDescription = label,
                                        tint = mamo.goldBright,
                                        modifier = Modifier.size(46.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(18.dp))

                            val ringContext = LocalContext.current
                            val is24Hour = android.text.format.DateFormat.is24HourFormat(ringContext)
                            Text(
                                text = DateTimeUtils.formatClockDigital(currentClockMillis, is24Hour, isArabic),
                                style = MaterialTheme.typography.displayLarge,
                                color = mamo.goldBright
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            if (durationSeconds > 0 && !audioStopped) {
                                Text(
                                    text = "${strings.alertDurationLabel}: ${remainingSeconds}${strings.secondsUnit}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = mamo.textSecondary
                                )
                            } else if (durationSeconds <= 0 && !audioStopped) {
                                Text(
                                    text = "${strings.alertDurationLabel}: ${strings.untilDismissed}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = mamo.goldAccent
                                )
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            GlassCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
                                Text(
                                    text = if (isReminder) strings.notifReminderHeader else strings.moduleAlarms,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = mamo.goldBright,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = mamo.textPrimary,
                                    textAlign = TextAlign.Center,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                if (message.isNotBlank() && message != label) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = message,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = mamo.textSecondary,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(28.dp))

                            if (isReminder) {
                                GoldPrimaryButton(
                                    text = strings.finishReminder,
                                    icon = Icons.Default.CheckCircle,
                                    onClick = {
                                        AlarmAudioService.stop(applicationContext)
                                        lifecycleScope.launch {
                                            repo.getReminderById(reminderId)?.let {
                                                repo.saveReminder(it.copy(isDismissed = true))
                                            }
                                            NotificationHelper.cancelReminderNotification(applicationContext, reminderId)
                                            finish()
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .testTag("finish_reminder_button")
                                )

                                Spacer(modifier = Modifier.height(12.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            AlarmAudioService.stop(applicationContext)
                                            lifecycleScope.launch {
                                                val nextTrigger = System.currentTimeMillis() + 600_000L
                                                val existing = repo.getReminderById(reminderId)
                                                if (existing != null) {
                                                    val updated = existing.copy(
                                                        triggerAtUtc = nextTrigger,
                                                        isTriggered = false,
                                                        isDismissed = false
                                                    )
                                                    repo.saveReminder(updated)
                                                    AlarmScheduler.scheduleReminder(applicationContext, updated)
                                                }
                                                NotificationHelper.cancelReminderNotification(applicationContext, reminderId)
                                                finish()
                                            }
                                        },
                                        shape = RoundedCornerShape(18.dp),
                                        border = BorderStroke(1.5.dp, mamo.goldBright),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(52.dp)
                                            .testTag("snooze_10m_reminder_button")
                                    ) {
                                        Icon(Icons.Default.Snooze, contentDescription = null, tint = mamo.goldBright)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(strings.notifSnooze10mAction, color = mamo.goldBright, fontWeight = FontWeight.Bold)
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            AlarmAudioService.stop(applicationContext)
                                            lifecycleScope.launch {
                                                val nextTrigger = System.currentTimeMillis() + 3_600_000L
                                                val existing = repo.getReminderById(reminderId)
                                                if (existing != null) {
                                                    val updated = existing.copy(
                                                        triggerAtUtc = nextTrigger,
                                                        isTriggered = false,
                                                        isDismissed = false
                                                    )
                                                    repo.saveReminder(updated)
                                                    AlarmScheduler.scheduleReminder(applicationContext, updated)
                                                }
                                                NotificationHelper.cancelReminderNotification(applicationContext, reminderId)
                                                finish()
                                            }
                                        },
                                        shape = RoundedCornerShape(18.dp),
                                        border = BorderStroke(1.5.dp, mamo.goldBright),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(52.dp)
                                            .testTag("remind_one_hour_button")
                                    ) {
                                        Icon(Icons.Default.Schedule, contentDescription = null, tint = mamo.goldBright)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(strings.remindInOneHour, color = mamo.goldBright, fontWeight = FontWeight.Bold)
                                    }
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            AlarmAudioService.stop(applicationContext)
                                            AlarmScheduler.scheduleSnooze(applicationContext, alarmId, label, snoozeMinutes)
                                            NotificationHelper.cancelAlarmNotification(applicationContext, alarmId)
                                            finish()
                                        },
                                        shape = RoundedCornerShape(18.dp),
                                        border = BorderStroke(1.5.dp, mamo.goldBright),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(54.dp)
                                    ) {
                                        Icon(Icons.Default.Snooze, contentDescription = null, tint = mamo.goldBright)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("${strings.snoozeAction} ($snoozeMinutes${strings.minutesShort})", color = mamo.goldBright)
                                    }

                                    GoldPrimaryButton(
                                        text = strings.dismissAction,
                                        icon = Icons.Default.Close,
                                        onClick = {
                                            AlarmAudioService.stop(applicationContext)
                                            NotificationHelper.cancelAlarmNotification(applicationContext, alarmId)
                                            finish()
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(54.dp)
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
