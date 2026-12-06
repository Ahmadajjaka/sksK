package com.example.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.core.backup.ReminderFallbackWorker
import com.example.core.time.DateTimeUtils
import com.example.data.local.MamoDatabase
import com.example.data.repository.MamoRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.json.JSONArray

class AlarmTriggerReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        val action = intent.action

        CoroutineScope(Dispatchers.IO).launch {
            try {
                NotificationHelper.ensureChannels(appContext)
                val repo = MamoRepository(MamoDatabase.getInstance(appContext))
                val settings = repo.getSettingsOnce()
                val isAr = settings.languageCode == "ar"

                when (action) {
                    ACTION_TRIGGER_ALARM -> {
                        val alarmId = intent.getLongExtra(EXTRA_ALARM_ID, -1L)
                        val alarm = repo.getAlarmById(alarmId)
                        if (alarm != null && alarm.isEnabled) {
                            val now = System.currentTimeMillis()
                            val logs = try {
                                JSONArray(alarm.historyLogJson)
                            } catch (_: Exception) {
                                JSONArray()
                            }
                            val is24Hour = android.text.format.DateFormat.is24HourFormat(appContext)
                            logs.put(DateTimeUtils.formatTime(now, isAr, is24Hour) + " • " + DateTimeUtils.formatShortDate(now, isAr))
                            val updatedAlarm = if (alarm.repeatDaysMask == 0) {
                                alarm.copy(isEnabled = false, lastFiredUtc = now, historyLogJson = logs.toString())
                            } else {
                                alarm.copy(lastFiredUtc = now, historyLogJson = logs.toString())
                            }
                            repo.saveAlarm(updatedAlarm)
                            if (updatedAlarm.isEnabled) {
                                AlarmScheduler.scheduleAlarm(appContext, updatedAlarm)
                            }

                            AlarmAudioService.start(
                                context = appContext,
                                alertType = ALERT_TYPE_ALARM,
                                alarmId = alarm.id,
                                reminderId = -1L,
                                label = alarm.label,
                                message = alarm.label,
                                durationSeconds = alarm.durationSeconds,
                                isArabic = isAr
                            )
                            NotificationHelper.showAlarmNotification(
                                context = appContext,
                                alarmId = alarm.id,
                                label = alarm.label,
                                durationSeconds = alarm.durationSeconds,
                                snoozeLabel = if (isAr) "غفوة" else "Snooze",
                                dismissLabel = if (isAr) "إيقاف" else "Dismiss"
                            )
                            launchRingActivity(
                                context = appContext,
                                alertType = ALERT_TYPE_ALARM,
                                alarmId = alarm.id,
                                reminderId = -1L,
                                label = alarm.label,
                                message = alarm.label,
                                durationSeconds = alarm.durationSeconds
                            )
                        }
                    }

                    ACTION_SNOOZE_ALARM -> {
                        val alarmId = intent.getLongExtra(EXTRA_ALARM_ID, -1L)
                        AlarmAudioService.stop(appContext)
                        val alarm = repo.getAlarmById(alarmId)
                        val snoozeMins = alarm?.snoozeMinutes ?: settings.defaultSnoozeMinutes
                        val label = alarm?.label ?: intent.getStringExtra(EXTRA_ALARM_LABEL).orEmpty()
                        AlarmScheduler.scheduleSnooze(appContext, alarmId, label, snoozeMins)
                        NotificationHelper.cancelAlarmNotification(appContext, alarmId)
                    }

                    ACTION_DISMISS_ALARM -> {
                        val alarmId = intent.getLongExtra(EXTRA_ALARM_ID, -1L)
                        AlarmAudioService.stop(appContext)
                        NotificationHelper.cancelAlarmNotification(appContext, alarmId)
                    }

                    ACTION_TRIGGER_REMINDER -> {
                        val reminderId = intent.getLongExtra(EXTRA_REMINDER_ID, -1L)
                        ReminderFallbackWorker.cancel(appContext, reminderId)
                        val reminder = repo.getReminderById(reminderId)
                        if (reminder != null && !reminder.isDismissed && !reminder.isTriggered) {
                            repo.saveReminder(reminder.copy(isTriggered = true))
                            val effectiveDuration = if (reminder.durationSeconds >= 0) {
                                reminder.durationSeconds
                            } else {
                                settings.defaultAlertDurationSeconds
                            }
                            val body = reminder.message.ifBlank {
                                if (isAr) "حان وقت إنجاز مهمتك" else "Time to finish your task"
                            }
                            AlarmAudioService.start(
                                context = appContext,
                                alertType = ALERT_TYPE_REMINDER,
                                alarmId = -1L,
                                reminderId = reminder.id,
                                label = reminder.title,
                                message = body,
                                durationSeconds = effectiveDuration,
                                isArabic = isAr
                            )
                            NotificationHelper.showReminderFullScreenNotification(
                                context = appContext,
                                reminderId = reminder.id,
                                title = reminder.title,
                                message = body,
                                durationSeconds = effectiveDuration,
                                finishLabel = if (isAr) "إنهاء التذكير" else "Finish Reminder",
                                oneHourLabel = if (isAr) "تذكيري بعد ساعة" else "Remind in 1h",
                                headerLabel = if (isAr) "تذكير بمهمة" else "Task Reminder",
                                doneLabel = if (isAr) "تم" else "Done",
                                snooze10mLabel = if (isAr) "تأجيل ١٠ دقائق" else "Snooze 10m"
                            )
                            launchRingActivity(
                                context = appContext,
                                alertType = ALERT_TYPE_REMINDER,
                                alarmId = -1L,
                                reminderId = reminder.id,
                                label = reminder.title,
                                message = body,
                                durationSeconds = effectiveDuration
                            )
                        }
                    }

                    ACTION_SNOOZE_10M_REMINDER -> {
                        val reminderId = intent.getLongExtra(EXTRA_REMINDER_ID, -1L)
                        AlarmAudioService.stop(appContext)
                        val reminder = repo.getReminderById(reminderId)
                        if (reminder != null) {
                            val nextTrigger = System.currentTimeMillis() + 600_000L
                            val updated = reminder.copy(
                                triggerAtUtc = nextTrigger,
                                isTriggered = false,
                                isDismissed = false
                            )
                            repo.saveReminder(updated)
                            AlarmScheduler.scheduleReminder(appContext, updated)
                        }
                        NotificationHelper.cancelReminderNotification(appContext, reminderId)
                    }

                    ACTION_REMIND_ONE_HOUR -> {
                        val reminderId = intent.getLongExtra(EXTRA_REMINDER_ID, -1L)
                        AlarmAudioService.stop(appContext)
                        val reminder = repo.getReminderById(reminderId)
                        if (reminder != null) {
                            val nextTrigger = System.currentTimeMillis() + 3_600_000L
                            val updated = reminder.copy(
                                triggerAtUtc = nextTrigger,
                                isTriggered = false,
                                isDismissed = false
                            )
                            repo.saveReminder(updated)
                            AlarmScheduler.scheduleReminder(appContext, updated)
                        }
                        NotificationHelper.cancelReminderNotification(appContext, reminderId)
                    }

                    ACTION_FINISH_REMINDER -> {
                        val reminderId = intent.getLongExtra(EXTRA_REMINDER_ID, -1L)
                        AlarmAudioService.stop(appContext)
                        val reminder = repo.getReminderById(reminderId)
                        if (reminder != null) {
                            repo.saveReminder(reminder.copy(isDismissed = true))
                        }
                        NotificationHelper.cancelReminderNotification(appContext, reminderId)
                    }

                    ACTION_TEST_OUTSIDE_NOTIFICATION -> {
                        val title = intent.getStringExtra(EXTRA_ALARM_LABEL)
                            ?.takeIf { it.isNotBlank() }
                            ?: if (isAr) "إنهاء التقرير" else "Finish Report"
                        val message = intent.getStringExtra(EXTRA_ALERT_MESSAGE)
                            ?.takeIf { it.isNotBlank() }
                            ?: if (isAr) "حان وقت إنجاز مهمتك" else "Time to finish your task"
                        NotificationHelper.showOutsideAppTestNotification(
                            context = appContext,
                            title = title,
                            message = message,
                            headerLabel = if (isAr) "تذكير بمهمة" else "Task Reminder",
                            doneLabel = if (isAr) "تم" else "Done",
                            snooze10mLabel = if (isAr) "تأجيل ١٠ دقائق" else "Snooze 10m"
                        )
                    }

                    ACTION_DISMISS_TEST_NOTIF -> {
                        NotificationHelper.cancelTestNotification(appContext)
                    }

                    ACTION_SNOOZE_TEST_NOTIF -> {
                        val title = intent.getStringExtra(EXTRA_ALARM_LABEL)
                            ?.takeIf { it.isNotBlank() }
                            ?: if (isAr) "إنهاء التقرير" else "Finish Report"
                        val message = intent.getStringExtra(EXTRA_ALERT_MESSAGE)
                            ?.takeIf { it.isNotBlank() }
                            ?: if (isAr) "حان وقت إنجاز مهمتك" else "Time to finish your task"
                        NotificationHelper.cancelTestNotification(appContext)
                        AlarmScheduler.scheduleTestNotificationIn5Seconds(
                            context = appContext,
                            title = title,
                            message = message,
                            delayMillis = 600_000L
                        )
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun launchRingActivity(
        context: Context,
        alertType: String,
        alarmId: Long,
        reminderId: Long,
        label: String,
        message: String,
        durationSeconds: Int
    ) {
        try {
            val ringIntent = Intent(context, AlarmRingActivity::class.java).apply {
                putExtra(EXTRA_ALERT_TYPE, alertType)
                putExtra(EXTRA_ALARM_ID, alarmId)
                putExtra(EXTRA_REMINDER_ID, reminderId)
                putExtra(EXTRA_ALARM_LABEL, label)
                putExtra(EXTRA_ALERT_MESSAGE, message)
                putExtra(EXTRA_DURATION_SECONDS, durationSeconds)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            context.startActivity(ringIntent)
        } catch (_: Exception) {
            // Background launch restrictions rely on the full-screen intent notification above
        }
    }

    companion object {
        const val ACTION_TRIGGER_ALARM = "com.example.ACTION_TRIGGER_ALARM"
        const val ACTION_TRIGGER_REMINDER = "com.example.ACTION_TRIGGER_REMINDER"
        const val ACTION_SNOOZE_ALARM = "com.example.ACTION_SNOOZE_ALARM"
        const val ACTION_DISMISS_ALARM = "com.example.ACTION_DISMISS_ALARM"
        const val ACTION_SNOOZE_10M_REMINDER = "com.example.ACTION_SNOOZE_10M_REMINDER"
        const val ACTION_REMIND_ONE_HOUR = "com.example.ACTION_REMIND_ONE_HOUR"
        const val ACTION_FINISH_REMINDER = "com.example.ACTION_FINISH_REMINDER"
        const val ACTION_TEST_OUTSIDE_NOTIFICATION = "com.example.ACTION_TEST_OUTSIDE_NOTIFICATION"
        const val ACTION_DISMISS_TEST_NOTIF = "com.example.ACTION_DISMISS_TEST_NOTIF"
        const val ACTION_SNOOZE_TEST_NOTIF = "com.example.ACTION_SNOOZE_TEST_NOTIF"

        const val EXTRA_ALERT_TYPE = "extra_alert_type"
        const val ALERT_TYPE_ALARM = "ALARM"
        const val ALERT_TYPE_REMINDER = "REMINDER"

        const val EXTRA_ALARM_ID = "extra_alarm_id"
        const val EXTRA_ALARM_LABEL = "extra_alarm_label"
        const val EXTRA_ALERT_MESSAGE = "extra_alert_message"
        const val EXTRA_REMINDER_ID = "extra_reminder_id"
        const val EXTRA_DURATION_SECONDS = "extra_duration_seconds"
    }
}
