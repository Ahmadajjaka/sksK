package com.example.system

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.data.local.MamoDatabase
import com.example.data.repository.MamoRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class AlarmAudioService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            AlarmPlaybackController.stopAll(applicationContext)
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val alertType = intent?.getStringExtra(AlarmTriggerReceiver.EXTRA_ALERT_TYPE)
            ?: AlarmTriggerReceiver.ALERT_TYPE_ALARM
        val alarmId = intent?.getLongExtra(AlarmTriggerReceiver.EXTRA_ALARM_ID, -1L) ?: -1L
        val reminderId = intent?.getLongExtra(AlarmTriggerReceiver.EXTRA_REMINDER_ID, -1L) ?: -1L
        val label = intent?.getStringExtra(AlarmTriggerReceiver.EXTRA_ALARM_LABEL)
            ?.takeIf { it.isNotBlank() } ?: "MY Day"
        val message = intent?.getStringExtra(AlarmTriggerReceiver.EXTRA_ALERT_MESSAGE)
            ?.takeIf { it.isNotBlank() } ?: label
        val extraDuration = intent?.getIntExtra(AlarmTriggerReceiver.EXTRA_DURATION_SECONDS, 0) ?: 0
        val isAr = intent?.getBooleanExtra(EXTRA_IS_ARABIC, true) ?: true

        val isReminder = alertType == AlarmTriggerReceiver.ALERT_TYPE_REMINDER
        val notifId = if (isReminder) {
            reminderId.toInt() + 40_000
        } else {
            alarmId.toInt() + 5000
        }

        NotificationHelper.ensureChannels(applicationContext)

        // Immediately enter foreground synchronously so Android never throws ForegroundServiceDidNotStartInTimeException
        val notification = if (isReminder) {
            NotificationHelper.buildReminderFullScreenNotification(
                context = applicationContext,
                reminderId = reminderId,
                title = label,
                message = message,
                durationSeconds = extraDuration,
                finishLabel = if (isAr) "إنهاء التذكير" else "Finish Reminder",
                oneHourLabel = if (isAr) "تذكيري بعد ساعة" else "Remind in 1h",
                headerLabel = if (isAr) "تذكير بمهمة" else "Task Reminder",
                doneLabel = if (isAr) "تم" else "Done",
                snooze10mLabel = if (isAr) "تأجيل ١٠ دقائق" else "Snooze 10m"
            )
        } else {
            NotificationHelper.buildAlarmNotification(
                context = applicationContext,
                alarmId = alarmId,
                label = label,
                durationSeconds = extraDuration,
                snoozeLabel = if (isAr) "غفوة" else "Snooze",
                dismissLabel = if (isAr) "إيقاف" else "Dismiss"
            )
        }

        try {
            val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            } else {
                0
            }
            ServiceCompat.startForeground(this, notifId, notification, fgsType)
        } catch (_: Throwable) {
            // If foreground promotion fails on an unusual OEM build, fallback notification is still posted by receiver
        }

        serviceScope.launch {
            val repo = MamoRepository(MamoDatabase.getInstance(applicationContext))
            val settings = repo.getSettingsOnce()
            val music = repo.getMusicSettingsOnce()

            if (isReminder) {
                val reminder = repo.getReminderById(reminderId)
                val uri = reminder?.soundUri ?: music.reminderAudioUri
                val duration = reminder?.durationSeconds ?: extraDuration
                AlarmPlaybackController.startLoopingAlert(
                    context = applicationContext,
                    alertType = alertType,
                    itemId = reminderId,
                    customUri = uri,
                    toneKey = "GENTLE_BELL",
                    volume = music.masterVolume.coerceAtLeast(0.75f),
                    durationSeconds = duration,
                    onAutoCompleted = {
                        NotificationHelper.cancelReminderNotification(applicationContext, reminderId)
                        ServiceCompat.stopForeground(this@AlarmAudioService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                        stopSelf()
                    }
                )
            } else {
                val alarm = repo.getAlarmById(alarmId)
                val uri = alarm?.customAudioUri ?: music.alarmAudioUri
                val toneKey = alarm?.toneKey ?: "ROYAL_CHIME"
                val vol = alarm?.volume ?: music.masterVolume
                val duration = alarm?.durationSeconds ?: extraDuration
                AlarmPlaybackController.startLoopingAlert(
                    context = applicationContext,
                    alertType = alertType,
                    itemId = alarmId,
                    customUri = uri,
                    toneKey = toneKey,
                    volume = vol.coerceAtLeast(0.75f),
                    durationSeconds = duration,
                    onAutoCompleted = {
                        NotificationHelper.cancelAlarmNotification(applicationContext, alarmId)
                        ServiceCompat.stopForeground(this@AlarmAudioService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                        stopSelf()
                    }
                )
            }
        }

        return START_NOT_STICKY
    }

    override fun onDestroy() {
        AlarmPlaybackController.stopAll(applicationContext)
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.example.ACTION_ALARM_AUDIO_START"
        const val ACTION_STOP = "com.example.ACTION_ALARM_AUDIO_STOP"
        const val EXTRA_IS_ARABIC = "extra_is_arabic"

        fun start(
            context: Context,
            alertType: String,
            alarmId: Long,
            reminderId: Long,
            label: String,
            message: String,
            durationSeconds: Int,
            isArabic: Boolean
        ) {
            val intent = Intent(context, AlarmAudioService::class.java).apply {
                action = ACTION_START
                putExtra(AlarmTriggerReceiver.EXTRA_ALERT_TYPE, alertType)
                putExtra(AlarmTriggerReceiver.EXTRA_ALARM_ID, alarmId)
                putExtra(AlarmTriggerReceiver.EXTRA_REMINDER_ID, reminderId)
                putExtra(AlarmTriggerReceiver.EXTRA_ALARM_LABEL, label)
                putExtra(AlarmTriggerReceiver.EXTRA_ALERT_MESSAGE, message)
                putExtra(AlarmTriggerReceiver.EXTRA_DURATION_SECONDS, durationSeconds)
                putExtra(EXTRA_IS_ARABIC, isArabic)
            }
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (_: Throwable) {
                // Fallback for headless tests or restricted environments
            }
        }

        fun stop(context: Context) {
            AlarmPlaybackController.stopAll(context)
            try {
                context.stopService(Intent(context, AlarmAudioService::class.java))
            } catch (_: Throwable) {
            }
        }
    }
}
