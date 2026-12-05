package com.example.system

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object NotificationHelper {

    const val CHANNEL_ALARMS = "mamo_alarms"
    const val CHANNEL_TASKS = "mamo_tasks"
    const val CHANNEL_EVENTS = "mamo_events"
    const val CHANNEL_HABITS = "mamo_habits"
    const val CHANNEL_OVERDUE = "mamo_overdue"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val channels = listOf(
            NotificationChannel(
                CHANNEL_ALARMS,
                "Alarms / المنبهات",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "MAMO LIFE local alarms"
                enableVibration(true)
            },
            NotificationChannel(
                CHANNEL_TASKS,
                "Task Reminders / تذكيرات المهام",
                NotificationManager.IMPORTANCE_HIGH
            ),
            NotificationChannel(
                CHANNEL_EVENTS,
                "Calendar Events / المواعيد",
                NotificationManager.IMPORTANCE_HIGH
            ),
            NotificationChannel(
                CHANNEL_HABITS,
                "Daily Habits / العادات اليومية",
                NotificationManager.IMPORTANCE_DEFAULT
            ),
            NotificationChannel(
                CHANNEL_OVERDUE,
                "Overdue Alerts / تنبيهات التأخير",
                NotificationManager.IMPORTANCE_HIGH
            )
        )
        channels.forEach { manager.createNotificationChannel(it) }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun showReminderNotification(
        context: Context,
        notificationId: Int,
        channelId: String,
        title: String,
        message: String
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingOpen = PendingIntent.getActivity(
            context,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingOpen)
            .build()

        NotificationManagerCompat.from(context).notify(notificationId, notification)
    }

    fun showAlarmNotification(
        context: Context,
        alarmId: Long,
        label: String,
        snoozeLabel: String,
        dismissLabel: String
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)

        val fullScreenIntent = Intent(context, AlarmRingActivity::class.java).apply {
            putExtra(AlarmTriggerReceiver.EXTRA_ALARM_ID, alarmId)
            putExtra(AlarmTriggerReceiver.EXTRA_ALARM_LABEL, label)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val fullScreenPending = PendingIntent.getActivity(
            context,
            alarmId.toInt() + 10_000,
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeIntent = Intent(context, AlarmTriggerReceiver::class.java).apply {
            action = AlarmTriggerReceiver.ACTION_SNOOZE_ALARM
            putExtra(AlarmTriggerReceiver.EXTRA_ALARM_ID, alarmId)
            putExtra(AlarmTriggerReceiver.EXTRA_ALARM_LABEL, label)
        }
        val snoozePending = PendingIntent.getBroadcast(
            context,
            alarmId.toInt() + 20_000,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dismissIntent = Intent(context, AlarmTriggerReceiver::class.java).apply {
            action = AlarmTriggerReceiver.ACTION_DISMISS_ALARM
            putExtra(AlarmTriggerReceiver.EXTRA_ALARM_ID, alarmId)
        }
        val dismissPending = PendingIntent.getBroadcast(
            context,
            alarmId.toInt() + 30_000,
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ALARMS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("MAMO LIFE • $label")
            .setContentText(label)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setFullScreenIntent(fullScreenPending, true)
            .addAction(0, snoozeLabel, snoozePending)
            .addAction(0, dismissLabel, dismissPending)
            .setOngoing(true)
            .build()

        NotificationManagerCompat.from(context).notify(alarmId.toInt() + 5000, notification)
    }

    fun cancelAlarmNotification(context: Context, alarmId: Long) {
        NotificationManagerCompat.from(context).cancel(alarmId.toInt() + 5000)
    }
}
