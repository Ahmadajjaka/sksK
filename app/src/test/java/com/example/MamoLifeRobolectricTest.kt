package com.example

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.backup.BackupManager
import com.example.core.backup.BackupOperationResult
import com.example.core.backup.RestoreOperationResult
import com.example.core.i18n.ArabicStrings
import com.example.core.i18n.EnglishStrings
import com.example.core.i18n.LocalStrings
import com.example.core.security.SecurityCryptoManager
import com.example.core.time.DateTimeUtils
import com.example.data.local.MamoDatabase
import com.example.data.local.entity.*
import com.example.data.repository.MamoRepository
import com.example.feature.settings.SettingsScreen
import com.example.feature.sounds.SoundsScreen
import com.example.core.audio.LocalMediaPlayerManager
import com.example.system.AlarmScheduler
import com.example.system.SystemEventReceiver
import com.example.ui.MamoUiState
import com.example.ui.theme.MamoLifeTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MamoLifeRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: MamoDatabase
    private lateinit var repo: MamoRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, MamoDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = MamoRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `offline manifest contains no internet permission`() {
        val info = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS
        )
        val permissions = info.requestedPermissions?.toList().orEmpty()
        assertFalse(
            "My Day must never request INTERNET permission",
            permissions.contains(Manifest.permission.INTERNET)
        )
        assertFalse(
            "My Day must use SAF instead of broad READ_EXTERNAL_STORAGE",
            permissions.contains(Manifest.permission.READ_EXTERNAL_STORAGE)
        )
        assertTrue(
            "My Day must declare FOREGROUND_SERVICE_MEDIA_PLAYBACK for continuous alarm ringing",
            permissions.contains(Manifest.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK)
        )
        assertEquals("My Day", context.getString(R.string.app_name))
        assertEquals("مع أطيب التحيات،\nأحمد نوار المامو", ArabicStrings.designerSignature)
    }

    @Test
    fun `task and note crud persist and update daily statistics`() = runTest {
        repo.ensureDefaults()
        val taskId = repo.saveTask(
            TaskEntity(
                title = "اختبار مهمة",
                description = "تفاصيل المهمة",
                priority = TaskPriority.HIGH.name,
                dueAtUtc = DateTimeUtils.startOfEpochDayMillis(DateTimeUtils.currentEpochDay()) + 43_200_000L
            )
        )
        assertTrue(taskId > 0)

        val savedTasks = repo.tasks.first()
        assertEquals(1, savedTasks.size)
        assertEquals("اختبار مهمة", savedTasks.first().title)

        repo.toggleTaskCompletion(savedTasks.first())
        val updated = repo.tasks.first().first()
        assertEquals(TaskStatus.COMPLETED.name, updated.status)

        val stats = repo.dailyStatistics.first()
        assertTrue(stats.isNotEmpty())
        assertEquals(1, stats.first().tasksCompleted)

        val noteId = repo.saveNote(NoteEntity(title = "ملاحظة هامة", content = "محتوى محفوظ محلياً", isPinned = true))
        assertTrue(noteId > 0)
        assertEquals(1, repo.notes.first().size)

        repo.deleteTask(updated)
        assertTrue(repo.tasks.first().isEmpty())
    }

    @Test
    fun `habit streak increments when completed today`() = runTest {
        repo.ensureDefaults()
        val habitId = repo.saveHabit(HabitEntity(title = "القراءة"))
        repo.toggleHabitForDay(habitId, DateTimeUtils.currentEpochDay())
        val habit = repo.habits.first().first()
        assertEquals(1, habit.currentStreak)
        assertEquals(1, habit.bestStreak)
    }

    @Test
    fun `pin hashing verifies correct pin and rejects wrong pin`() {
        assertTrue(SecurityCryptoManager.isValidPinFormat("12345"))
        assertFalse(SecurityCryptoManager.isValidPinFormat("123"))
        assertFalse(SecurityCryptoManager.isValidPinFormat("12a45"))

        val hashed = SecurityCryptoManager.hashPin("54321")
        assertNotEquals("54321", hashed.hashBase64)
        assertTrue(SecurityCryptoManager.verifyPin("54321", hashed.saltBase64, hashed.hashBase64))
        assertFalse(SecurityCryptoManager.verifyPin("00000", hashed.saltBase64, hashed.hashBase64))
    }

    @Test
    fun `encrypted backup and verified restore recover deleted user data`() = runTest {
        repo.ensureDefaults()
        repo.saveTask(TaskEntity(title = "Task Before Backup"))
        repo.saveNote(NoteEntity(title = "Secret Note", content = "Encrypted Content"))

        val backupRes = BackupManager.createBackup(
            context = context,
            repo = repo,
            encryptionPassword = "StrongPassword123!"
        )
        assertTrue(backupRes is BackupOperationResult.Success)
        val entry = (backupRes as BackupOperationResult.Success).entry

        // Wipe task to simulate data loss
        repo.tasks.first().forEach { repo.deleteTask(it) }
        assertTrue(repo.tasks.first().isEmpty())

        // Wrong password must fail safely
        val badRestore = BackupManager.restoreFromLocalFile(context, repo, entry.destinationUri, "WrongPass")
        assertTrue(badRestore is RestoreOperationResult.Error)

        // Correct password must restore cleanly
        val goodRestore = BackupManager.restoreFromLocalFile(context, repo, entry.destinationUri, "StrongPassword123!")
        assertTrue(goodRestore is RestoreOperationResult.Success)
        assertEquals("Task Before Backup", repo.tasks.first().first().title)
        assertEquals("Secret Note", repo.notes.first().first().title)

        // Corrupt checksum in envelope must fail checksum verification
        val file = File(entry.destinationUri)
        file.writeText(file.readText().replace(entry.checksumSha256, "0".repeat(64)))
        val badChecksum = BackupManager.restoreFromLocalFile(context, repo, entry.destinationUri, "StrongPassword123!")
        assertTrue(badChecksum is RestoreOperationResult.Error)
    }

    @Test
    fun `alarm scheduling and timezone change reschedule future events`() = runTest {
        repo.ensureDefaults()
        val alarmId = repo.saveAlarm(AlarmEntity(label = "Fajr", hour = 5, minute = 0, isEnabled = true))
        val alarm = repo.getAlarmById(alarmId)!!
        val trigger = AlarmScheduler.scheduleAlarm(context, alarm)
        assertNotNull(trigger)

        val futureUtc = System.currentTimeMillis() + 86_400_000L
        repo.saveEvent(
            EventEntity(
                title = "Meeting",
                startAtUtc = futureUtc,
                endAtUtc = futureUtc + 3_600_000L,
                zoneIdAtCreation = "UTC"
            )
        )
        val originalTz = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("Asia/Riyadh"))
            SystemEventReceiver.rescheduleAll(context, repo, timezoneChanged = true)
            val updatedEvent = repo.getAllEventsOnce().first()
            assertEquals("Asia/Riyadh", updatedEvent.zoneIdAtCreation)
            assertNotEquals(futureUtc, updatedEvent.startAtUtc)
        } finally {
            TimeZone.setDefault(originalTz)
        }
    }

    @Test
    fun `settings screen switches language and theme mode`() {
        var currentSettings by androidx.compose.runtime.mutableStateOf(
            SettingsEntity(languageCode = "ar", themeMode = "DARK")
        )
        composeRule.setContent {
            MamoLifeTheme(darkTheme = currentSettings.themeMode == "DARK") {
                androidx.compose.runtime.CompositionLocalProvider(
                    LocalStrings provides if (currentSettings.languageCode == "ar") ArabicStrings else EnglishStrings
                ) {
                    SettingsScreen(
                        state = MamoUiState.Ready(
                            settings = currentSettings,
                            security = AppSecurityEntity(),
                            musicSettings = MusicSettingsEntity(),
                            categories = emptyList(),
                            tasks = emptyList(),
                            notes = emptyList(),
                            reminders = emptyList(),
                            alarms = emptyList(),
                            events = emptyList(),
                            goals = emptyList(),
                            habits = emptyList(),
                            habitRecords = emptyList(),
                            backupHistory = emptyList(),
                            dailyStatistics = emptyList()
                        ),
                        onUpdateSettings = { fn -> currentSettings = fn(currentSettings) },
                        onOpenSounds = {},
                        onOpenAlarms = {},
                        onOpenBackup = {},
                        onOpenSecurity = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("lang_en_chip").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("en", currentSettings.languageCode)

        composeRule.onNodeWithTag("theme_light_chip").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("LIGHT", currentSettings.themeMode)

        composeRule.onNodeWithTag("galaxy_motion_switch").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertFalse(currentSettings.galaxyMotionEnabled)
    }

    @Test
    fun `room v3 alert duration defaults to continuous until dismissed`() = runTest {
        repo.ensureDefaults()
        val settings = repo.getSettingsOnce()
        assertEquals(0, settings.defaultAlertDurationSeconds)
        assertTrue(settings.galaxyMotionEnabled)

        repo.updateSettings(settings.copy(defaultAlertDurationSeconds = 120, galaxyMotionEnabled = false))
        val updatedSettings = repo.getSettingsOnce()
        assertEquals(120, updatedSettings.defaultAlertDurationSeconds)
        assertFalse(updatedSettings.galaxyMotionEnabled)

        val remId = repo.saveReminder(
            ReminderEntity(
                title = "اختبار التذكير",
                triggerAtUtc = System.currentTimeMillis() + 600_000L,
                durationSeconds = 0
            )
        )
        val savedRem = repo.getReminderById(remId)
        assertNotNull(savedRem)
        assertEquals(0, savedRem!!.durationSeconds)

        val alarmId = repo.saveAlarm(
            AlarmEntity(
                label = "اختبار المنبه",
                hour = 6,
                minute = 30,
                durationSeconds = 120
            )
        )
        val savedAlarm = repo.getAlarmById(alarmId)
        assertNotNull(savedAlarm)
        assertEquals(120, savedAlarm!!.durationSeconds)
    }

    @Test
    fun `sounds screen updates default alert duration`() {
        var currentSettings = SettingsEntity(defaultAlertDurationSeconds = 60)
        val player = LocalMediaPlayerManager(context)
        composeRule.setContent {
            MamoLifeTheme(darkTheme = true) {
                androidx.compose.runtime.CompositionLocalProvider(LocalStrings provides ArabicStrings) {
                    SoundsScreen(
                        state = MamoUiState.Ready(
                            settings = currentSettings,
                            security = AppSecurityEntity(),
                            musicSettings = MusicSettingsEntity(),
                            categories = emptyList(),
                            tasks = emptyList(),
                            notes = emptyList(),
                            reminders = emptyList(),
                            alarms = emptyList(),
                            events = emptyList(),
                            goals = emptyList(),
                            habits = emptyList(),
                            habitRecords = emptyList(),
                            backupHistory = emptyList(),
                            dailyStatistics = emptyList()
                        ),
                        mediaPlayer = player,
                        onUpdateMusic = {},
                        onUpdateSettings = { fn -> currentSettings = fn(currentSettings) },
                        onBanner = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("default_duration_120").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(120, currentSettings.defaultAlertDurationSeconds)

        composeRule.onNodeWithTag("default_duration_0").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(0, currentSettings.defaultAlertDurationSeconds)
    }

    @Test
    fun `outside app notification and 10m snooze scheduler create channels and future triggers`() {
        com.example.system.NotificationHelper.ensureChannels(context)
        val snoozeAt = AlarmScheduler.scheduleSnooze10MinReminder(context, reminderId = 42L)
        assertTrue(snoozeAt > System.currentTimeMillis() + 500_000L)

        val testNotifAt = AlarmScheduler.scheduleTestNotificationIn5Seconds(
            context = context,
            title = "إنهاء التقرير",
            message = ArabicStrings.notifTimeToFinish
        )
        assertTrue(testNotifAt >= System.currentTimeMillis() + 3_000L)
    }

    @Test
    fun `tasks default to exact time reminders and live local clock supports 12h and 24h`() {
        val task = TaskEntity(title = "مهمة دقيقة")
        assertEquals(0, task.reminderLeadMinutes)

        val sampleCal = java.util.Calendar.getInstance(TimeZone.getDefault()).apply {
            set(java.util.Calendar.HOUR_OF_DAY, 15)
            set(java.util.Calendar.MINUTE, 5)
            set(java.util.Calendar.SECOND, 9)
        }
        val formatted24 = DateTimeUtils.formatTime(sampleCal.timeInMillis, isArabic = false, is24Hour = true)
        val formatted12 = DateTimeUtils.formatTime(sampleCal.timeInMillis, isArabic = false, is24Hour = false)
        assertEquals("15:05", formatted24)
        assertTrue(formatted12.startsWith("03:05"))

        val live24 = DateTimeUtils.formatLiveClock(sampleCal.timeInMillis, isArabic = false, is24Hour = true)
        assertEquals("15:05:09", live24)
    }

    @Test
    fun `arabic tts normalizer applies diacritics and expands time markers cleanly`() {
        val input = "صباح الخير • اختبار MY Day الساعة 9:00 ص و 4:00 م"
        val normalized = com.example.core.voice.OfflineVoiceAssistant.normalizeArabicForSpeech(input)
        assertTrue(normalized.contains("صَبَاحُ الْخَيْرِ"))
        assertTrue(normalized.contains("ماي داي"))
        assertTrue(normalized.contains("صَبَاحاً"))
        assertTrue(normalized.contains("مَسَاءً"))
        assertFalse(normalized.contains("MY Day"))
    }

    @Test
    fun `notification and alarm settings openers handle missing activities safely`() {
        com.example.system.NotificationHelper.openNotificationSettingsSafely(context)
        com.example.system.NotificationHelper.openExactAlarmSettingsSafely(context)
        com.example.system.NotificationHelper.openFullScreenIntentSettingsSafely(context)
    }

    @Test
    fun `bottom navigation switches to tasks and reliably returns to home tab`() {
        val app = ApplicationProvider.getApplicationContext<MamoLifeApp>()
        val viewModel = com.example.ui.MainViewModel(app)
        val readyState = MamoUiState.Ready(
            settings = SettingsEntity(
                languageCode = "ar",
                themeMode = "LIGHT",
                onboardingCompleted = true,
                galaxyMotionEnabled = false
            ),
            security = AppSecurityEntity(pinEnabled = false),
            musicSettings = MusicSettingsEntity(),
            categories = emptyList(),
            tasks = emptyList(),
            notes = emptyList(),
            reminders = emptyList(),
            alarms = emptyList(),
            events = emptyList(),
            goals = emptyList(),
            habits = emptyList(),
            habitRecords = emptyList(),
            backupHistory = emptyList(),
            dailyStatistics = emptyList()
        )

        composeRule.setContent {
            MamoLifeTheme(darkTheme = false) {
                androidx.compose.runtime.CompositionLocalProvider(LocalStrings provides ArabicStrings) {
                    com.example.ui.MamoRootApp(
                        viewModel = viewModel,
                        uiState = readyState,
                        splashFinished = true,
                        isUnlocked = true,
                        statusBanner = null
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dashboard_live_clock").assertExists()

        composeRule.onNodeWithTag("tab_tasks").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("add_task_fab").assertExists()

        composeRule.onNodeWithTag("tab_today").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dashboard_live_clock").assertExists()
    }

    @Test
    fun `alarm playback controller loops continuously and stops cleanly on dismiss`() {
        com.example.system.AlarmPlaybackController.startLoopingAlert(
            context = context,
            alertType = com.example.system.AlarmTriggerReceiver.ALERT_TYPE_ALARM,
            itemId = 77L,
            customUri = null,
            toneKey = "ROYAL_CHIME",
            volume = 0.9f,
            durationSeconds = 0
        )
        assertTrue(
            com.example.system.AlarmPlaybackController.isActivelyPlaying(
                com.example.system.AlarmTriggerReceiver.ALERT_TYPE_ALARM,
                77L
            )
        )
        assertNotEquals(
            com.example.system.AlarmPlaybackController.PlaybackSource.NONE,
            com.example.system.AlarmPlaybackController.lastSource
        )
        com.example.system.AlarmPlaybackController.stopAll(context)
        assertFalse(com.example.system.AlarmPlaybackController.isAnyPlaying())
    }

    @Test
    fun `local audio storage parses display names and handles invalid uri safely`() = runTest {
        assertEquals(
            "morning_azkar.mp3",
            com.example.core.audio.LocalAudioStorage.displayNameForStoredPath(
                "file:///data/user/0/com.example/files/custom_audio/alarm_12345__morning_azkar.mp3"
            )
        )
        val res = com.example.core.audio.LocalAudioStorage.importAudioFromUri(
            context = context,
            uri = android.net.Uri.parse("content://nonexistent.provider/missing_track.mp3"),
            slotPrefix = "alarm"
        )
        assertFalse(res.isSuccess)
    }

    @Test
    fun `sounds screen opens storage access dialog safely when adding local music`() {
        val player = LocalMediaPlayerManager(context)
        composeRule.setContent {
            MamoLifeTheme(darkTheme = false) {
                androidx.compose.runtime.CompositionLocalProvider(LocalStrings provides ArabicStrings) {
                    SoundsScreen(
                        state = MamoUiState.Ready(
                            settings = SettingsEntity(defaultAlertDurationSeconds = 0),
                            security = AppSecurityEntity(),
                            musicSettings = MusicSettingsEntity(),
                            categories = emptyList(),
                            tasks = emptyList(),
                            notes = emptyList(),
                            reminders = emptyList(),
                            alarms = emptyList(),
                            events = emptyList(),
                            goals = emptyList(),
                            habits = emptyList(),
                            habitRecords = emptyList(),
                            backupHistory = emptyList(),
                            dailyStatistics = emptyList()
                        ),
                        mediaPlayer = player,
                        onUpdateMusic = {},
                        onUpdateSettings = {},
                        onBanner = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("sounds_lazy_list")
            .performScrollToNode(hasTestTag("pick_alarm_music_btn"))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pick_alarm_music_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pick_storage_audio_btn").assertExists()
        composeRule.onNodeWithTag("pick_ringtone_audio_btn").assertExists()
    }
}
