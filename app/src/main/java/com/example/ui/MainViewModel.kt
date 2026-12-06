package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.MamoLifeApp
import com.example.core.audio.LocalMediaPlayerManager
import com.example.core.backup.BackupManager
import com.example.core.backup.BackupOperationResult
import com.example.core.backup.BackupWorker
import com.example.core.backup.RestoreOperationResult
import com.example.core.security.SecurityCryptoManager
import com.example.core.time.DateTimeUtils
import com.example.data.local.entity.*
import com.example.system.AlarmScheduler
import com.example.system.SystemEventReceiver
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

sealed interface MamoUiState {
    data object Loading : MamoUiState
    data class Ready(
        val settings: SettingsEntity,
        val security: AppSecurityEntity,
        val musicSettings: MusicSettingsEntity,
        val categories: List<CategoryEntity>,
        val tasks: List<TaskEntity>,
        val notes: List<NoteEntity>,
        val reminders: List<ReminderEntity>,
        val alarms: List<AlarmEntity>,
        val events: List<EventEntity>,
        val goals: List<GoalEntity>,
        val habits: List<HabitEntity>,
        val habitRecords: List<HabitRecordEntity>,
        val backupHistory: List<BackupHistoryEntity>,
        val dailyStatistics: List<DailyStatisticsEntity>
    ) : MamoUiState
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as MamoLifeApp
    val repository = app.repository
    val voiceAssistant = app.voiceAssistant
    val mediaPlayer = LocalMediaPlayerManager(application)

    private val _splashFinished = MutableStateFlow(false)
    val splashFinished: StateFlow<Boolean> = _splashFinished.asStateFlow()

    private val _isUnlocked = MutableStateFlow(false)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _showDesignerWelcome = MutableStateFlow(false)
    val showDesignerWelcome: StateFlow<Boolean> = _showDesignerWelcome.asStateFlow()

    private var backgroundTimestampMs: Long = 0L
    private var skipNextAutoLock: Boolean = false

    fun suppressNextAutoLockOnce() {
        skipNextAutoLock = true
    }

    private val firstBundle = combine(
        repository.settings,
        repository.appSecurity,
        repository.musicSettings,
        repository.categories,
        repository.tasks
    ) { settings, security, music, categories, tasks ->
        FirstBundle(settings, security, music, categories, tasks)
    }

    private val secondBundle = combine(
        repository.notes,
        repository.reminders,
        repository.alarms,
        repository.events,
        repository.goals
    ) { notes, reminders, alarms, events, goals ->
        SecondBundle(notes, reminders, alarms, events, goals)
    }

    private val thirdBundle = combine(
        repository.habits,
        repository.habitRecords,
        repository.backupHistory,
        repository.dailyStatistics
    ) { habits, records, backups, stats ->
        ThirdBundle(habits, records, backups, stats)
    }

    val uiState: StateFlow<MamoUiState> = combine(firstBundle, secondBundle, thirdBundle) { f, s, t ->
        MamoUiState.Ready(
            settings = f.settings,
            security = f.security,
            musicSettings = f.musicSettings,
            categories = f.categories,
            tasks = f.tasks,
            notes = s.notes,
            reminders = s.reminders,
            alarms = s.alarms,
            events = s.events,
            goals = s.goals,
            habits = t.habits,
            habitRecords = t.records,
            backupHistory = t.backups,
            dailyStatistics = t.stats
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MamoUiState.Loading
    )

    init {
        viewModelScope.launch {
            repository.ensureDefaults()
            repository.markOverdueTasks()
        }
    }

    fun onSplashComplete() {
        _splashFinished.value = true
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun postBanner(msg: String) {
        _statusBanner.value = msg
    }

    fun onAppBackgrounded() {
        backgroundTimestampMs = System.currentTimeMillis()
    }

    fun onAppForegrounded(security: AppSecurityEntity) {
        if (skipNextAutoLock) {
            skipNextAutoLock = false
            backgroundTimestampMs = 0L
            return
        }
        if (!security.pinEnabled || backgroundTimestampMs == 0L) return
        val elapsedSec = (System.currentTimeMillis() - backgroundTimestampMs) / 1000L
        if (security.autoLockSeconds > 0 && elapsedSec >= security.autoLockSeconds) {
            _isUnlocked.value = false
        }
        backgroundTimestampMs = 0L
    }

    fun completeOnboarding(
        name: String,
        pin: String?,
        biometricEnabled: Boolean
    ) {
        viewModelScope.launch {
            val currentSettings = repository.getSettingsOnce()
            repository.updateSettings(
                currentSettings.copy(
                    userName = name.trim(),
                    onboardingCompleted = true
                )
            )
            if (!pin.isNullOrBlank() && SecurityCryptoManager.isValidPinFormat(pin)) {
                val hashed = SecurityCryptoManager.hashPin(pin)
                val sec = repository.getSecurityOnce()
                repository.updateSecurity(
                    sec.copy(
                        pinEnabled = true,
                        pinSaltBase64 = hashed.saltBase64,
                        pinHashBase64 = hashed.hashBase64,
                        pinLength = pin.length,
                        biometricEnabled = biometricEnabled,
                        lastUnlockedAtUtc = System.currentTimeMillis()
                    )
                )
            }
            _isUnlocked.value = true
            _showDesignerWelcome.value = true
            playWelcomeMusicIfConfigured()
        }
    }

    fun verifyPinAndUnlock(pin: String): Boolean {
        val current = (uiState.value as? MamoUiState.Ready)?.security ?: return false
        val valid = SecurityCryptoManager.verifyPin(pin, current.pinSaltBase64, current.pinHashBase64)
        if (valid) {
            _isUnlocked.value = true
            _showDesignerWelcome.value = true
            viewModelScope.launch {
                repository.updateSecurity(current.copy(lastUnlockedAtUtc = System.currentTimeMillis()))
                playWelcomeMusicIfConfigured()
            }
        }
        return valid
    }

    fun unlockViaBiometrics() {
        val current = (uiState.value as? MamoUiState.Ready)?.security ?: return
        _isUnlocked.value = true
        _showDesignerWelcome.value = true
        viewModelScope.launch {
            repository.updateSecurity(current.copy(lastUnlockedAtUtc = System.currentTimeMillis()))
            playWelcomeMusicIfConfigured()
        }
    }

    fun unlockNoPin() {
        if (!_isUnlocked.value) {
            _isUnlocked.value = true
            _showDesignerWelcome.value = true
            viewModelScope.launch {
                playWelcomeMusicIfConfigured()
            }
        }
    }

    fun dismissDesignerWelcome() {
        _showDesignerWelcome.value = false
    }

    private suspend fun playWelcomeMusicIfConfigured() {
        val music = repository.getMusicSettingsOnce()
        if (music.welcomeMusicEnabled && !music.welcomeAudioUri.isNullOrBlank()) {
            mediaPlayer.playUri(music.welcomeAudioUri, music.masterVolume, looping = false)
        }
    }

    // --- Security Management ---
    fun setPin(newPin: String, biometricEnabled: Boolean) {
        if (!SecurityCryptoManager.isValidPinFormat(newPin)) return
        viewModelScope.launch {
            val hashed = SecurityCryptoManager.hashPin(newPin)
            val sec = repository.getSecurityOnce()
            repository.updateSecurity(
                sec.copy(
                    pinEnabled = true,
                    pinSaltBase64 = hashed.saltBase64,
                    pinHashBase64 = hashed.hashBase64,
                    pinLength = newPin.length,
                    biometricEnabled = biometricEnabled
                )
            )
        }
    }

    fun disablePinAfterVerification(currentPin: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val sec = repository.getSecurityOnce()
            val ok = SecurityCryptoManager.verifyPin(currentPin, sec.pinSaltBase64, sec.pinHashBase64)
            if (ok) {
                repository.updateSecurity(
                    sec.copy(
                        pinEnabled = false,
                        pinSaltBase64 = "",
                        pinHashBase64 = "",
                        pinLength = 0,
                        biometricEnabled = false
                    )
                )
            }
            onResult(ok)
        }
    }

    fun updateSecurityOptions(
        biometricEnabled: Boolean? = null,
        autoLockSeconds: Int? = null,
        hideSensitiveContent: Boolean? = null
    ) {
        viewModelScope.launch {
            val sec = repository.getSecurityOnce()
            repository.updateSecurity(
                sec.copy(
                    biometricEnabled = biometricEnabled ?: sec.biometricEnabled,
                    autoLockSeconds = autoLockSeconds ?: sec.autoLockSeconds,
                    hideSensitiveContent = hideSensitiveContent ?: sec.hideSensitiveContent
                )
            )
        }
    }

    // --- Settings ---
    fun updateSettings(transform: (SettingsEntity) -> SettingsEntity) {
        viewModelScope.launch {
            val current = repository.getSettingsOnce()
            val updated = transform(current)
            repository.updateSettings(updated)
            if (updated.backupIntervalHours != current.backupIntervalHours) {
                BackupWorker.schedule(app, updated.backupIntervalHours)
            }
        }
    }

    fun updateMusicSettings(transform: (MusicSettingsEntity) -> MusicSettingsEntity) {
        viewModelScope.launch {
            val current = repository.getMusicSettingsOnce()
            repository.updateMusicSettings(transform(current))
        }
    }

    // --- Tasks & Reminders ---
    fun saveTask(
        task: TaskEntity,
        createReminder: Boolean = true,
        reminderDurationSeconds: Int? = null
    ) {
        viewModelScope.launch {
            val id = repository.saveTask(task)
            repository.getActiveRemindersBySource(ReminderSourceType.TASK.name, id).forEach {
                AlarmScheduler.cancelReminder(app, it.id)
            }
            repository.deleteRemindersBySource(ReminderSourceType.TASK.name, id)

            val due = task.dueAtUtc
            if (createReminder && due != null && task.status != TaskStatus.COMPLETED.name) {
                val now = System.currentTimeMillis()
                val leadMs = task.reminderLeadMinutes.coerceAtLeast(0) * 60_000L
                val rawTrigger = due - leadMs
                val trigger = when {
                    rawTrigger > now -> rawTrigger
                    due >= now - 60_000L -> now + 5_000L
                    else -> null
                }
                if (trigger != null) {
                    val settings = repository.getSettingsOnce()
                    val dur = reminderDurationSeconds ?: settings.defaultAlertDurationSeconds
                    val defaultBody = if (settings.languageCode == "ar") {
                        "حان وقت إنجاز مهمتك"
                    } else {
                        "Time to finish your task"
                    }
                    val remId = repository.saveReminder(
                        ReminderEntity(
                            title = task.title,
                            message = task.description.ifBlank { defaultBody },
                            triggerAtUtc = trigger,
                            sourceType = ReminderSourceType.TASK.name,
                            sourceId = id,
                            durationSeconds = dur
                        )
                    )
                    repository.getReminderById(remId)?.let { AlarmScheduler.scheduleReminder(app, it) }
                }
            }
        }
    }

    fun toggleTask(task: TaskEntity) {
        viewModelScope.launch {
            repository.toggleTaskCompletion(task)
            if (task.status != TaskStatus.COMPLETED.name) {
                repository.getActiveRemindersBySource(ReminderSourceType.TASK.name, task.id).forEach {
                    AlarmScheduler.cancelReminder(app, it.id)
                }
                repository.deleteRemindersBySource(ReminderSourceType.TASK.name, task.id)
            }
        }
    }

    fun deleteTask(task: TaskEntity) {
        viewModelScope.launch {
            repository.getActiveRemindersBySource(ReminderSourceType.TASK.name, task.id).forEach {
                AlarmScheduler.cancelReminder(app, it.id)
            }
            repository.deleteRemindersBySource(ReminderSourceType.TASK.name, task.id)
            repository.deleteTask(task)
        }
    }

    // --- Events ---
    fun saveEvent(event: EventEntity) {
        viewModelScope.launch {
            val id = repository.saveEvent(event)
            repository.getActiveRemindersBySource(ReminderSourceType.EVENT.name, id).forEach {
                AlarmScheduler.cancelReminder(app, it.id)
            }
            repository.deleteRemindersBySource(ReminderSourceType.EVENT.name, id)

            val now = System.currentTimeMillis()
            val rawTrigger = event.startAtUtc - (event.reminderOffsetMinutes.coerceAtLeast(0) * 60_000L)
            val trigger = when {
                event.reminderOffsetMinutes < 0 -> null
                rawTrigger > now -> rawTrigger
                event.startAtUtc > now -> event.startAtUtc
                else -> null
            }
            if (trigger != null) {
                val dur = repository.getSettingsOnce().defaultAlertDurationSeconds
                val remId = repository.saveReminder(
                    ReminderEntity(
                        title = event.title,
                        message = event.description,
                        triggerAtUtc = trigger,
                        sourceType = ReminderSourceType.EVENT.name,
                        sourceId = id,
                        durationSeconds = dur
                    )
                )
                repository.getReminderById(remId)?.let { AlarmScheduler.scheduleReminder(app, it) }
            }
        }
    }

    fun deleteEvent(event: EventEntity) {
        viewModelScope.launch {
            repository.getActiveRemindersBySource(ReminderSourceType.EVENT.name, event.id).forEach {
                AlarmScheduler.cancelReminder(app, it.id)
            }
            repository.deleteRemindersBySource(ReminderSourceType.EVENT.name, event.id)
            repository.deleteEvent(event)
        }
    }

    // --- Alarms ---
    fun saveAlarm(alarm: AlarmEntity) {
        viewModelScope.launch {
            val id = repository.saveAlarm(alarm)
            val saved = repository.getAlarmById(id) ?: alarm.copy(id = id)
            AlarmScheduler.scheduleAlarm(app, saved)
        }
    }

    fun toggleAlarm(alarm: AlarmEntity) {
        viewModelScope.launch {
            val updated = alarm.copy(isEnabled = !alarm.isEnabled)
            repository.saveAlarm(updated)
            AlarmScheduler.scheduleAlarm(app, updated)
        }
    }

    fun deleteAlarm(alarm: AlarmEntity) {
        viewModelScope.launch {
            AlarmScheduler.cancelAlarm(app, alarm.id)
            repository.deleteAlarm(alarm)
        }
    }

    // --- Reminders ---
    fun saveReminder(reminder: ReminderEntity) {
        viewModelScope.launch {
            val id = repository.saveReminder(reminder)
            repository.getReminderById(id)?.let { AlarmScheduler.scheduleReminder(app, it) }
        }
    }

    fun deleteReminder(reminder: ReminderEntity) {
        viewModelScope.launch {
            AlarmScheduler.cancelReminder(app, reminder.id)
            repository.deleteReminder(reminder)
        }
    }

    // --- Notes ---
    fun saveNote(note: NoteEntity) {
        viewModelScope.launch { repository.saveNote(note) }
    }

    fun deleteNote(note: NoteEntity) {
        viewModelScope.launch { repository.deleteNote(note) }
    }

    // --- Habits ---
    fun saveHabit(habit: HabitEntity) {
        viewModelScope.launch { repository.saveHabit(habit) }
    }

    fun toggleHabitToday(habitId: Long) {
        viewModelScope.launch {
            repository.toggleHabitForDay(habitId, DateTimeUtils.currentEpochDay())
        }
    }

    fun deleteHabit(habit: HabitEntity) {
        viewModelScope.launch { repository.deleteHabit(habit) }
    }

    // --- Goals ---
    fun saveGoal(goal: GoalEntity) {
        viewModelScope.launch { repository.saveGoal(goal) }
    }

    fun deleteGoal(goal: GoalEntity) {
        viewModelScope.launch { repository.deleteGoal(goal) }
    }

    // --- Backup & Restore ---
    fun createManualBackup(encryptionPassword: String? = null, onDone: (BackupOperationResult) -> Unit) {
        viewModelScope.launch {
            val settings = repository.getSettingsOnce()
            val result = BackupManager.createBackup(
                context = app,
                repo = repository,
                encryptionPassword = encryptionPassword,
                customTreeUriString = settings.backupTreeUri,
                prefix = "manual_backup"
            )
            onDone(result)
        }
    }

    fun restoreFromHistoryEntry(entry: BackupHistoryEntity, password: String? = null, onDone: (RestoreOperationResult) -> Unit) {
        viewModelScope.launch {
            val result = BackupManager.restoreFromLocalFile(app, repository, entry.destinationUri, password)
            onDone(result)
        }
    }

    fun restoreFromSafUri(uri: android.net.Uri, password: String? = null, onDone: (RestoreOperationResult) -> Unit) {
        viewModelScope.launch {
            val result = BackupManager.restoreFromUri(app, repository, uri, password)
            onDone(result)
        }
    }

    fun rescheduleAllOnLaunch() {
        viewModelScope.launch {
            SystemEventReceiver.rescheduleAll(app, repository)
        }
    }

    override fun onCleared() {
        mediaPlayer.stop()
        super.onCleared()
    }

    private data class FirstBundle(
        val settings: SettingsEntity,
        val security: AppSecurityEntity,
        val musicSettings: MusicSettingsEntity,
        val categories: List<CategoryEntity>,
        val tasks: List<TaskEntity>
    )

    private data class SecondBundle(
        val notes: List<NoteEntity>,
        val reminders: List<ReminderEntity>,
        val alarms: List<AlarmEntity>,
        val events: List<EventEntity>,
        val goals: List<GoalEntity>
    )

    private data class ThirdBundle(
        val habits: List<HabitEntity>,
        val records: List<HabitRecordEntity>,
        val backups: List<BackupHistoryEntity>,
        val stats: List<DailyStatisticsEntity>
    )
}
