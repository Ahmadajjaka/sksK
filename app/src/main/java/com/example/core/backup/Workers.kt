package com.example.core.backup

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.local.MamoDatabase
import com.example.data.local.entity.TaskStatus
import com.example.data.repository.MamoRepository
import com.example.system.AlarmScheduler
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
                NotificationHelper.showReminderFullScreenNotification(
                    context = applicationContext,
                    reminderId = reminder.id,
                    title = reminder.title,
                    message = reminder.message.ifBlank {
                        if (isAr) "حان وقت إنجاز مهمتك" else "Time to finish your task"
                    },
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
