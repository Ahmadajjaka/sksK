package com.example.core.backup

import android.content.Context
import android.content.Intent
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.local.MamoDatabase
import com.example.data.local.entity.TaskStatus
import com.example.data.repository.MamoRepository
import com.example.system.AlarmAudioService
import com.example.system.AlarmRingActivity
import com.example.system.AlarmScheduler
import com.example.system.AlarmTriggerReceiver
import com.example.system.NotificationHelper
import java.util.concurrent.TimeUnit

class BackupWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val repo = MamoRepository(MamoDatabase.getInstance(applicationContext))
        val settings = repo.getSettingsOnce()
        val result = BackupManager.createBackup(
            context = applicationContext,
            repo = repo,
            customTreeUriString = settings.backupTreeUri,
            prefix = "auto_backup"
        )
        return when (result) {
            is BackupOperationResult.Success -> Result.success()
            is BackupOperationResult.Error -> Result.retry()
        }
    }

    companion object {
        private const val WORK_NAME = "mamo_life_periodic_local_backup"

        fun schedule(context: Context, intervalHours: Int) {
            val hours = intervalHours.coerceIn(6, 168).toLong()
            val request = PeriodicWorkRequestBuilder<BackupWorker>(hours, TimeUnit.HOURS).build()
            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }
    }
}

class OverdueCheckWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val repo = MamoRepository(MamoDatabase.getInstance(applicationContext))
        val settings = repo.getSettingsOnce()
        val isAr = settings.languageCode == "ar"
        val now = System.currentTimeMillis()
        repo.markOverdueTasks()

        // Safety-net sweep for due reminders that exact alarm restrictions may have deferred
        val activeReminders = repo.getActiveRemindersOnce()
        activeReminders.forEach { reminder ->
            if (!reminder.isTriggered && !reminder.isDismissed && reminder.triggerAtUtc <= now) {
                repo.saveReminder(reminder.copy(isTriggered = true))
                val duration = if (reminder.durationSeconds >= 0) {
                    reminder.durationSeconds
                } else {
                    settings.defaultAlertDurationSeconds
                }
                val body = reminder.message.ifBlank {
                    if (isAr) "حان وقت إنجاز مهمتك" else "Time to finish your task"
                }
                AlarmAudioService.start(
                    context = applicationContext,
                    alertType = AlarmTriggerReceiver.ALERT_TYPE_REMINDER,
                    alarmId = -1L,
                    reminderId = reminder.id,
                    label = reminder.title,
                    message = body,
                    durationSeconds = duration,
                    isArabic = isAr
                )
                NotificationHelper.showReminderFullScreenNotification(
                    context = applicationContext,
                    reminderId = reminder.id,
                    title = reminder.title,
                    message = body,
                    durationSeconds = duration,
                    finishLabel = if (isAr) "إنهاء التذكير" else "Finish Reminder",
                    oneHourLabel = if (isAr) "تذكيري بعد ساعة" else "Remind in 1h",
                    headerLabel = if (isAr) "تذكير بمهمة" else "Task Reminder",
                    doneLabel = if (isAr) "تم" else "Done",
                    snooze10mLabel = if (isAr) "تأجيل ١٠ دقائق" else "Snooze 10m"
                )
            } else if (!reminder.isDismissed && reminder.triggerAtUtc > now) {
                AlarmScheduler.scheduleReminder(applicationContext, reminder)
            }
        }

        if (settings.notificationsEnabled && settings.overdueAlertsEnabled) {
            val overdueCount = repo.exportSnapshotPayload().tasks.count { it.status == TaskStatus.OVERDUE.name }
            if (overdueCount > 0) {
                val title = if (isAr) "تنبيه المهام المتأخرة" else "Overdue Tasks Alert"
                val msg = if (isAr) {
                    "لديك $overdueCount مهام تجاوزت موعدها."
                } else {
                    "You have $overdueCount overdue tasks."
                }
                NotificationHelper.showReminderNotification(
                    context = applicationContext,
                    notificationId = 90_999,
                    channelId = NotificationHelper.CHANNEL_OVERDUE,
                    title = title,
                    message = msg
                )
            }
        }
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "mamo_life_overdue_check"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<OverdueCheckWorker>(1, TimeUnit.HOURS).build()
            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}

class ReminderFallbackWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val reminderId = inputData.getLong(KEY_REMINDER_ID, -1L)
        if (reminderId <= 0L) return Result.success()

        val repo = MamoRepository(MamoDatabase.getInstance(applicationContext))
        val reminder = repo.getReminderById(reminderId) ?: return Result.success()
        if (reminder.isDismissed || reminder.isTriggered) return Result.success()

        val settings = repo.getSettingsOnce()
        val isAr = settings.languageCode == "ar"
        val effectiveDuration = if (reminder.durationSeconds >= 0) {
            reminder.durationSeconds
        } else {
            settings.defaultAlertDurationSeconds
        }
        val body = reminder.message.ifBlank {
            if (isAr) "حان وقت إنجاز مهمتك" else "Time to finish your task"
        }

        repo.saveReminder(reminder.copy(isTriggered = true))
        NotificationHelper.ensureChannels(applicationContext)
        AlarmAudioService.start(
            context = applicationContext,
            alertType = AlarmTriggerReceiver.ALERT_TYPE_REMINDER,
            alarmId = -1L,
            reminderId = reminder.id,
            label = reminder.title,
            message = body,
            durationSeconds = effectiveDuration,
            isArabic = isAr
        )
        NotificationHelper.showReminderFullScreenNotification(
            context = applicationContext,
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
        try {
            val ringIntent = Intent(applicationContext, AlarmRingActivity::class.java).apply {
                putExtra(AlarmTriggerReceiver.EXTRA_ALERT_TYPE, AlarmTriggerReceiver.ALERT_TYPE_REMINDER)
                putExtra(AlarmTriggerReceiver.EXTRA_REMINDER_ID, reminder.id)
                putExtra(AlarmTriggerReceiver.EXTRA_ALARM_LABEL, reminder.title)
                putExtra(AlarmTriggerReceiver.EXTRA_ALERT_MESSAGE, body)
                putExtra(AlarmTriggerReceiver.EXTRA_DURATION_SECONDS, effectiveDuration)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            applicationContext.startActivity(ringIntent)
        } catch (_: Exception) {
        }
        return Result.success()
    }

    companion object {
        private const val KEY_REMINDER_ID = "reminder_id"

        private fun workName(reminderId: Long) = "myday_reminder_fallback_$reminderId"

        fun schedule(context: Context, reminderId: Long, triggerAtUtc: Long) {
            val delayMs = (triggerAtUtc - System.currentTimeMillis()).coerceAtLeast(1_000L)
            val data = Data.Builder().putLong(KEY_REMINDER_ID, reminderId).build()
            val request = OneTimeWorkRequestBuilder<ReminderFallbackWorker>()
                .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                .setInputData(data)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                workName(reminderId),
                ExistingWorkPolicy.REPLACE,
                request
            )
        }

        fun cancel(context: Context, reminderId: Long) {
            try {
                WorkManager.getInstance(context.applicationContext).cancelUniqueWork(workName(reminderId))
            } catch (_: Exception) {
            }
        }
    }
}
