package com.example.system

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.MainActivity
import com.example.core.backup.ReminderFallbackWorker
import com.example.core.time.DateTimeUtils
import com.example.data.local.entity.AlarmEntity
import com.example.data.local.entity.ReminderEntity

object AlarmScheduler {

    fun canScheduleExact(context: Context): Boolean {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    fun scheduleAlarm(context: Context, alarm: AlarmEntity): Long? {
        cancelAlarm(context, alarm.id)
        if (!alarm.isEnabled) return null

        val triggerAt = DateTimeUtils.computeNextAlarmTriggerMillis(
            hour = alarm.hour,
            minute = alarm.minute,
            repeatDaysMask = alarm.repeatDaysMask
        )
        scheduleExactOrFallback(
            context = context,
            triggerAtMillis = triggerAt,
            pendingIntent = buildAlarmPendingIntent(context, alarm.id, alarm.label),
            useAlarmClock = true
        )
        return triggerAt
    }

    fun scheduleSnooze(context: Context, alarmId: Long, label: String, snoozeMinutes: Int) {
        val triggerAt = System.currentTimeMillis() + snoozeMinutes.coerceAtLeast(1) * 60_000L
        scheduleExactOrFallback(
            context = context,
            triggerAtMillis = triggerAt,
            pendingIntent = buildAlarmPendingIntent(context, alarmId, label),
            useAlarmClock = true
        )
    }

    fun cancelAlarm(context: Context, alarmId: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmManager.cancel(buildAlarmPendingIntent(context, alarmId, ""))
    }

    fun scheduleReminder(context: Context, reminder: ReminderEntity) {
        cancelReminder(context, reminder.id)
        if (reminder.isDismissed || reminder.triggerAtUtc <= System.currentTimeMillis()) return
        scheduleExactOrFallback(
            context = context,
            triggerAtMillis = reminder.triggerAtUtc,
            pendingIntent = buildReminderPendingIntent(context, reminder.id),
            useAlarmClock = true
        )
        try {
            ReminderFallbackWorker.schedule(context, reminder.id, reminder.triggerAtUtc)
        } catch (_: Exception) {
        }
    }

    fun scheduleSnooze10MinReminder(context: Context, reminderId: Long): Long {
        val triggerAt = System.currentTimeMillis() + 600_000L
        scheduleExactOrFallback(
            context = context,
            triggerAtMillis = triggerAt,
            pendingIntent = buildReminderPendingIntent(context, reminderId),
            useAlarmClock = true
        )
        try {
            ReminderFallbackWorker.schedule(context, reminderId, triggerAt)
        } catch (_: Exception) {
        }
        return triggerAt
    }

    fun cancelReminder(context: Context, reminderId: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmManager.cancel(buildReminderPendingIntent(context, reminderId))
        ReminderFallbackWorker.cancel(context, reminderId)
    }

    fun scheduleTestNotificationIn5Seconds(
        context: Context,
        title: String,
        message: String,
        delayMillis: Long = 5_000L
    ): Long {
        val triggerAt = System.currentTimeMillis() + delayMillis.coerceAtLeast(1_000L)
        scheduleExactOrFallback(
            context = context,
            triggerAtMillis = triggerAt,
            pendingIntent = buildTestNotificationPendingIntent(context, title, message),
            useAlarmClock = true
        )
        return triggerAt
    }

    private fun scheduleExactOrFallback(
        context: Context,
        triggerAtMillis: Long,
        pendingIntent: PendingIntent,
        useAlarmClock: Boolean = true
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        if (canScheduleExact(context)) {
            if (useAlarmClock) {
                try {
                    val showIntent = PendingIntent.getActivity(
                        context,
                        0,
                        Intent(context, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        },
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    alarmManager.setAlarmClock(
                        AlarmManager.AlarmClockInfo(triggerAtMillis, showIntent),
                        pendingIntent
                    )
                    return
                } catch (_: SecurityException) {
                    // Fallback below
                }
            }
            try {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
                return
            } catch (_: SecurityException) {
                // Fallback below if exact permission revoked at runtime
            }
        }
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            triggerAtMillis,
            pendingIntent
        )
    }

    private fun buildAlarmPendingIntent(context: Context, alarmId: Long, label: String): PendingIntent {
        val intent = Intent(context, AlarmTriggerReceiver::class.java).apply {
            action = AlarmTriggerReceiver.ACTION_TRIGGER_ALARM
            putExtra(AlarmTriggerReceiver.EXTRA_ALARM_ID, alarmId)
            putExtra(AlarmTriggerReceiver.EXTRA_ALARM_LABEL, label)
        }
        return PendingIntent.getBroadcast(
            context,
            alarmId.toInt() + 1000,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildReminderPendingIntent(context: Context, reminderId: Long): PendingIntent {
        val intent = Intent(context, AlarmTriggerReceiver::class.java).apply {
            action = AlarmTriggerReceiver.ACTION_TRIGGER_REMINDER
            putExtra(AlarmTriggerReceiver.EXTRA_REMINDER_ID, reminderId)
        }
        return PendingIntent.getBroadcast(
            context,
            reminderId.toInt() + 50_000,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildTestNotificationPendingIntent(
        context: Context,
        title: String,
        message: String
    ): PendingIntent {
        val intent = Intent(context, AlarmTriggerReceiver::class.java).apply {
            action = AlarmTriggerReceiver.ACTION_TEST_OUTSIDE_NOTIFICATION
            putExtra(AlarmTriggerReceiver.EXTRA_ALARM_LABEL, title)
            putExtra(AlarmTriggerReceiver.EXTRA_ALERT_MESSAGE, message)
        }
        return PendingIntent.getBroadcast(
            context,
            99_105,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
