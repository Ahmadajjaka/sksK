package com.example.system

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object NotificationHelper {

    const val CHANNEL_ALARMS = "mamo_alarms"
    const val CHANNEL_ALARMS_ACTIVE = "myday_alarms_active_v3"
    const val CHANNEL_REMINDERS_V2 = "myday_reminders_v2"
    const val CHANNEL_REMINDERS_ACTIVE = "myday_reminders_active_v3"
    const val CHANNEL_TASKS = "mamo_tasks"
    const val CHANNEL_EVENTS = "mamo_events"
    const val CHANNEL_HABITS = "mamo_habits"
    const val CHANNEL_OVERDUE = "mamo_overdue"

    const val TEST_NOTIFICATION_ID = 99_105

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val alarmTone = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        val notifTone = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val alarmAudioAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val notifAudioAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val channels = listOf(
            NotificationChannel(
                CHANNEL_ALARMS_ACTIVE,
                "My Day Active Alarms / رنين منبه My Day",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Continuous alarm playback notification"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 400, 220, 400)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setSound(null, null)
                setShowBadge(true)
            },
            NotificationChannel(
                CHANNEL_REMINDERS_ACTIVE,
                "My Day Active Reminders / تنبيهات المهام المستمرة",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Continuous reminder playback notification"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 280, 160, 280)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setSound(null, null)
                setShowBadge(true)
            },
            NotificationChannel(
                CHANNEL_ALARMS,
                "My Day Alarms / منبهات My Day",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "MY Day full-screen alarms and lock-screen alerts"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 350, 200, 350)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setSound(alarmTone, alarmAudioAttrs)
                setShowBadge(true)
            },
            NotificationChannel(
                CHANNEL_REMINDERS_V2,
                "My Day Task Reminders / تذكيرات المهام",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "MY Day background & lock-screen task reminders"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 260, 140, 260)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setSound(notifTone, notifAudioAttrs)
                setShowBadge(true)
            },
            NotificationChannel(
                CHANNEL_TASKS,
                "Task Reminders / تذكيرات المهام",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                enableVibration(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            },
            NotificationChannel(
                CHANNEL_EVENTS,
                "Calendar Events / المواعيد",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                enableVibration(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            },
            NotificationChannel(
                CHANNEL_HABITS,
                "Daily Habits / العادات اليومية",
                NotificationManager.IMPORTANCE_DEFAULT
            ),
            NotificationChannel(
                CHANNEL_OVERDUE,
                "Overdue Alerts / تنبيهات التأخير",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                enableVibration(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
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

    fun canUseFullScreenIntent(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.canUseFullScreenIntent()
        } else {
            true
        }
    }

    fun openNotificationSettingsSafely(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                return true
            } catch (_: Exception) {
            }
        }
        return openAppDetailsSettingsSafely(context)
    }

    fun openExactAlarmSettingsSafely(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                    data = Uri.parse("package:${context.packageName}")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                return true
            } catch (_: Exception) {
            }
        }
        return openNotificationSettingsSafely(context)
    }

    fun openFullScreenIntentSettingsSafely(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            try {
                val intent = Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
                    data = Uri.parse("package:${context.packageName}")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                return true
            } catch (_: Exception) {
            }
        }
        return openNotificationSettingsSafely(context)
    }

    private fun openAppDetailsSettingsSafely(context: Context): Boolean {
        return try {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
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
            .setSubText("MY Day")
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setContentIntent(pendingOpen)
            .build()

        NotificationManagerCompat.from(context).notify(notificationId, notification)
    }

    fun buildReminderFullScreenNotification(
        context: Context,
        reminderId: Long,
        title: String,
        message: String,
        durationSeconds: Int,
        finishLabel: String,
        oneHourLabel: String,
        headerLabel: String = "تذكير بمهمة",
        doneLabel: String = "تم",
        snooze10mLabel: String = "تأجيل ١٠ دقائق"
    ): Notification {
        ensureChannels(context)

        val fullScreenIntent = Intent(context, AlarmRingActivity::class.java).apply {
            putExtra(AlarmTriggerReceiver.EXTRA_ALERT_TYPE, AlarmTriggerReceiver.ALERT_TYPE_REMINDER)
            putExtra(AlarmTriggerReceiver.EXTRA_REMINDER_ID, reminderId)
            putExtra(AlarmTriggerReceiver.EXTRA_ALARM_LABEL, title)
            putExtra(AlarmTriggerReceiver.EXTRA_ALERT_MESSAGE, message)
            putExtra(AlarmTriggerReceiver.EXTRA_DURATION_SECONDS, durationSeconds)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val fullScreenPending = PendingIntent.getActivity(
            context,
            reminderId.toInt() + 70_000,
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val doneIntent = Intent(context, AlarmTriggerReceiver::class.java).apply {
            action = AlarmTriggerReceiver.ACTION_FINISH_REMINDER
            putExtra(AlarmTriggerReceiver.EXTRA_REMINDER_ID, reminderId)
        }
        val donePending = PendingIntent.getBroadcast(
            context,
            reminderId.toInt() + 90_000,
            doneIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snooze10mIntent = Intent(context, AlarmTriggerReceiver::class.java).apply {
            action = AlarmTriggerReceiver.ACTION_SNOOZE_10M_REMINDER
            putExtra(AlarmTriggerReceiver.EXTRA_REMINDER_ID, reminderId)
        }
        val snooze10mPending = PendingIntent.getBroadcast(
            context,
            reminderId.toInt() + 95_000,
            snooze10mIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val oneHourIntent = Intent(context, AlarmTriggerReceiver::class.java).apply {
            action = AlarmTriggerReceiver.ACTION_REMIND_ONE_HOUR
            putExtra(AlarmTriggerReceiver.EXTRA_REMINDER_ID, reminderId)
        }
        val oneHourPending = PendingIntent.getBroadcast(
            context,
            reminderId.toInt() + 80_000,
            oneHourIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val cleanBody = message.ifBlank { title }
        val expandedText = "$title\n$cleanBody"

        return NotificationCompat.Builder(context, CHANNEL_REMINDERS_ACTIVE)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setSubText("MY Day")
            .setContentTitle("$headerLabel • $title")
            .setContentText(cleanBody)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .setBigContentTitle("$headerLabel • $title")
                    .bigText(expandedText)
            )
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setDefaults(NotificationCompat.DEFAULT_VIBRATE)
            .setContentIntent(fullScreenPending)
            .setFullScreenIntent(fullScreenPending, true)
            .setDeleteIntent(donePending)
            .addAction(0, doneLabel.ifBlank { finishLabel }, donePending)
            .addAction(0, snooze10mLabel, snooze10mPending)
            .addAction(0, oneHourLabel, oneHourPending)
            .setOngoing(true)
            .build()
    }

    fun showReminderFullScreenNotification(
        context: Context,
        reminderId: Long,
        title: String,
        message: String,
        durationSeconds: Int,
        finishLabel: String,
        oneHourLabel: String,
        headerLabel: String = "تذكير بمهمة",
        doneLabel: String = "تم",
        snooze10mLabel: String = "تأجيل ١٠ دقائق"
    ) {
        if (!hasNotificationPermission(context)) return
        val notification = buildReminderFullScreenNotification(
            context = context,
            reminderId = reminderId,
            title = title,
            message = message,
            durationSeconds = durationSeconds,
            finishLabel = finishLabel,
            oneHourLabel = oneHourLabel,
            headerLabel = headerLabel,
            doneLabel = doneLabel,
            snooze10mLabel = snooze10mLabel
        )
        NotificationManagerCompat.from(context).notify(reminderId.toInt() + 40_000, notification)
    }

    fun showOutsideAppTestNotification(
        context: Context,
        title: String,
        message: String,
        headerLabel: String = "تذكير بمهمة",
        doneLabel: String = "تم",
        snooze10mLabel: String = "تأجيل ١٠ دقائق"
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            context,
            TEST_NOTIFICATION_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val doneIntent = Intent(context, AlarmTriggerReceiver::class.java).apply {
            action = AlarmTriggerReceiver.ACTION_DISMISS_TEST_NOTIF
        }
        val donePending = PendingIntent.getBroadcast(
            context,
            TEST_NOTIFICATION_ID + 1,
            doneIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeIntent = Intent(context, AlarmTriggerReceiver::class.java).apply {
            action = AlarmTriggerReceiver.ACTION_SNOOZE_TEST_NOTIF
            putExtra(AlarmTriggerReceiver.EXTRA_ALARM_LABEL, title)
            putExtra(AlarmTriggerReceiver.EXTRA_ALERT_MESSAGE, message)
        }
        val snoozePending = PendingIntent.getBroadcast(
            context,
            TEST_NOTIFICATION_ID + 2,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_REMINDERS_V2)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setSubText("MY Day")
            .setContentTitle("$headerLabel • $title")
            .setContentText(message)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .setBigContentTitle("$headerLabel • $title")
                    .bigText("$title\n$message")
            )
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setContentIntent(openPending)
            .addAction(0, doneLabel, donePending)
            .addAction(0, snooze10mLabel, snoozePending)
            .build()

        NotificationManagerCompat.from(context).notify(TEST_NOTIFICATION_ID, notification)
    }

    fun cancelTestNotification(context: Context) {
        NotificationManagerCompat.from(context).cancel(TEST_NOTIFICATION_ID)
    }

    fun cancelReminderNotification(context: Context, reminderId: Long) {
        NotificationManagerCompat.from(context).cancel(reminderId.toInt() + 40_000)
    }

    fun buildAlarmNotification(
        context: Context,
        alarmId: Long,
        label: String,
        durationSeconds: Int,
        snoozeLabel: String,
        dismissLabel: String
    ): Notification {
        ensureChannels(context)

        val fullScreenIntent = Intent(context, AlarmRingActivity::class.java).apply {
            putExtra(AlarmTriggerReceiver.EXTRA_ALERT_TYPE, AlarmTriggerReceiver.ALERT_TYPE_ALARM)
            putExtra(AlarmTriggerReceiver.EXTRA_ALARM_ID, alarmId)
            putExtra(AlarmTriggerReceiver.EXTRA_ALARM_LABEL, label)
            putExtra(AlarmTriggerReceiver.EXTRA_DURATION_SECONDS, durationSeconds)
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

        return NotificationCompat.Builder(context, CHANNEL_ALARMS_ACTIVE)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setSubText("MY Day")
            .setContentTitle("MY Day • $label")
            .setContentText(label)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setDefaults(NotificationCompat.DEFAULT_VIBRATE)
            .setContentIntent(fullScreenPending)
            .setFullScreenIntent(fullScreenPending, true)
            .setDeleteIntent(dismissPending)
            .addAction(0, snoozeLabel, snoozePending)
            .addAction(0, dismissLabel, dismissPending)
            .setOngoing(true)
            .build()
    }

    fun showAlarmNotification(
        context: Context,
        alarmId: Long,
        label: String,
        durationSeconds: Int,
        snoozeLabel: String,
        dismissLabel: String
    ) {
        if (!hasNotificationPermission(context)) return
        val notification = buildAlarmNotification(
            context = context,
            alarmId = alarmId,
            label = label,
            durationSeconds = durationSeconds,
            snoozeLabel = snoozeLabel,
            dismissLabel = dismissLabel
        )
        NotificationManagerCompat.from(context).notify(alarmId.toInt() + 5000, notification)
    }

    fun cancelAlarmNotification(context: Context, alarmId: Long) {
        NotificationManagerCompat.from(context).cancel(alarmId.toInt() + 5000)
    }
}
