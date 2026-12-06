package com.example.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.core.time.DateTimeUtils
import com.example.data.local.MamoDatabase
import com.example.data.repository.MamoRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.TimeZone

class SystemEventReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action !in SUPPORTED_ACTIONS) return

        val pendingResult = goAsync()
        val appContext = context.applicationContext

        CoroutineScope(Dispatchers.IO).launch {
            try {
                NotificationHelper.ensureChannels(appContext)
                val repo = MamoRepository(MamoDatabase.getInstance(appContext))
                rescheduleAll(appContext, repo, action == Intent.ACTION_TIMEZONE_CHANGED)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private val SUPPORTED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED
        )

        suspend fun rescheduleAll(
            context: Context,
            repo: MamoRepository,
            timezoneChanged: Boolean = false
        ) {
            if (timezoneChanged) {
                val currentZoneId = TimeZone.getDefault().id
                val now = System.currentTimeMillis()
                repo.getAllEventsOnce()
                    .filter { it.startAtUtc > now && it.zoneIdAtCreation != currentZoneId }
                    .forEach { event ->
                        val adjustedStart = DateTimeUtils.adjustForTimezoneChange(
                            event.startAtUtc,
                            event.zoneIdAtCreation
                        )
                        val duration = (event.endAtUtc - event.startAtUtc).coerceAtLeast(0L)
                        repo.saveEvent(
                            event.copy(
                                startAtUtc = adjustedStart,
                                endAtUtc = adjustedStart + duration,
                                zoneIdAtCreation = currentZoneId
                            )
                        )
                    }
            }

            repo.getEnabledAlarmsOnce().forEach { alarm ->
                AlarmScheduler.scheduleAlarm(context, alarm)
            }
            repo.getActiveRemindersOnce().forEach { reminder ->
                AlarmScheduler.scheduleReminder(context, reminder)
            }
        }
    }
}
