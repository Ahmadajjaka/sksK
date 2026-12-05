package com.example.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.core.audio.ProceduralSoundEngine
import com.example.core.time.DateTimeUtils
import com.example.data.local.MamoDatabase
import com.example.data.local.entity.ReminderSourceType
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
                            logs.put(DateTimeUtils.formatTime(now, isAr) + " • " + DateTimeUtils.formatShortDate(now, isAr))
                            val updatedAlarm = if (alarm.repeatDaysMask == 0) {
                                alarm.copy(isEnabled = false, lastFiredUtc = now, historyLogJson = logs.toString())
                            } else {
                                alarm.copy(lastFiredUtc = now, historyLogJson = logs.toString())
                            }
                            repo.saveAlarm(updatedAlarm)
                            if (updatedAlarm.isEnabled) {
                                AlarmScheduler.scheduleAlarm(appContext, updatedAlarm)
                            }

                            NotificationHelper.showAlarmNotification(
                                context = appContext,
                                alarmId = alarm.id,
                                label = alarm.label,
                                snoozeLabel = if (isAr) "غفوة" else "Snooze",
                                dismissLabel = if (isAr) "إيقاف" else "Dismiss"
                            )
                            ProceduralSoundEngine.playBuiltInTone(alarm.toneKey, alarm.volume)
                        }
                    }

                    ACTION_SNOOZE_ALARM -> {
                        val alarmId = intent.getLongExtra(EXTRA_ALARM_ID, -1L)
                        val alarm = repo.getAlarmById(alarmId)
                        val snoozeMins = alarm?.snoozeMinutes ?: settings.defaultSnoozeMinutes
                        val label = alarm?.label ?: intent.getStringExtra(EXTRA_ALARM_LABEL).orEmpty()
                        AlarmScheduler.scheduleSnooze(appContext, alarmId, label, snoozeMins)
                        NotificationHelper.cancelAlarmNotification(appContext, alarmId)
                    }

                    ACTION_DISMISS_ALARM -> {
                        val alarmId = intent.getLongExtra(EXTRA_ALARM_ID, -1L)
                        NotificationHelper.cancelAlarmNotification(appContext, alarmId)
                    }

                    ACTION_TRIGGER_REMINDER -> {
                        val reminderId = intent.getLongExtra(EXTRA_REMINDER_ID, -1L)
                        val reminder = repo.getReminderById(reminderId)
                        if (reminder != null && !reminder.isDismissed) {
                            repo.saveReminder(reminder.copy(isTriggered = true))
                            val channel = when (reminder.sourceType) {
                                ReminderSourceType.EVENT.name -> NotificationHelper.CHANNEL_EVENTS
                                ReminderSourceType.HABIT.name -> NotificationHelper.CHANNEL_HABITS
                                else -> NotificationHelper.CHANNEL_TASKS
                            }
                            NotificationHelper.showReminderNotification(
                                context = appContext,
                                notificationId = reminder.id.toInt() + 40_000,
                                channelId = channel,
                                title = reminder.title,
                                message = reminder.message.ifBlank { reminder.title }
                            )
                            ProceduralSoundEngine.playBuiltInTone("GENTLE_BELL", 0.7f)
                        }
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_TRIGGER_ALARM = "com.example.ACTION_TRIGGER_ALARM"
        const val ACTION_TRIGGER_REMINDER = "com.example.ACTION_TRIGGER_REMINDER"
        const val ACTION_SNOOZE_ALARM = "com.example.ACTION_SNOOZE_ALARM"
        const val ACTION_DISMISS_ALARM = "com.example.ACTION_DISMISS_ALARM"
        const val EXTRA_ALARM_ID = "extra_alarm_id"
        const val EXTRA_ALARM_LABEL = "extra_alarm_label"
        const val EXTRA_REMINDER_ID = "extra_reminder_id"
    }
}
