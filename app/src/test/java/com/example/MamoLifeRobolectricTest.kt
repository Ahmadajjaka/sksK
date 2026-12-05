package com.example

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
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
            "MAMO LIFE must never request INTERNET permission",
            permissions.contains(Manifest.permission.INTERNET)
        )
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
        var currentSettings = SettingsEntity(languageCode = "ar", themeMode = "DARK")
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

        composeRule.onNodeWithTag("lang_en_chip").performClick()
        composeRule.waitForIdle()
        assertEquals("en", currentSettings.languageCode)

        composeRule.onNodeWithTag("theme_light_chip").performClick()
        composeRule.waitForIdle()
        assertEquals("LIGHT", currentSettings.themeMode)
    }
}
