package com.example.system

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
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
            pendingIntent = buildAlarmPendingIntent(context, alarm.id, alarm.label)
        )
        return triggerAt
    }

    fun scheduleSnooze(context: Context, alarmId: Long, label: String, snoozeMinutes: Int) {
        val triggerAt = System.currentTimeMillis() + snoozeMinutes.coerceAtLeast(1) * 60_000L
        scheduleExactOrFallback(
            context = context,
            triggerAtMillis = triggerAt,
            pendingIntent = buildAlarmPendingIntent(context, alarmId, label)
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
            pendingIntent = buildReminderPendingIntent(context, reminder.id)
        )
    }

    fun cancelReminder(context: Context, reminderId: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmManager.cancel(buildReminderPendingIntent(context, reminderId))
    }

    private fun scheduleExactOrFallback(
        context: Context,
        triggerAtMillis: Long,
        pendingIntent: PendingIntent
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        if (canScheduleExact(context)) {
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
}
