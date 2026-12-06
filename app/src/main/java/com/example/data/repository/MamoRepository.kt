package com.example.data.repository

import androidx.room.withTransaction
import com.example.core.time.DateTimeUtils
import com.example.data.local.MamoDatabase
import com.example.data.local.entity.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class MamoRepository(private val db: MamoDatabase) {

    val categories: Flow<List<CategoryEntity>> = db.categoryDao().observeAll()
    val tasks: Flow<List<TaskEntity>> = db.taskDao().observeAll()
    val notes: Flow<List<NoteEntity>> = db.noteDao().observeAll()
    val reminders: Flow<List<ReminderEntity>> = db.reminderDao().observeAll()
    val alarms: Flow<List<AlarmEntity>> = db.alarmDao().observeAll()
    val events: Flow<List<EventEntity>> = db.eventDao().observeAll()
    val goals: Flow<List<GoalEntity>> = db.goalDao().observeAll()
    val habits: Flow<List<HabitEntity>> = db.habitDao().observeAll()
    val habitRecords: Flow<List<HabitRecordEntity>> = db.habitRecordDao().observeAll()
    val settings: Flow<SettingsEntity> = db.settingsDao().observe().map { it ?: SettingsEntity() }
    val musicSettings: Flow<MusicSettingsEntity> = db.musicSettingsDao().observe().map { it ?: MusicSettingsEntity() }
    val backupHistory: Flow<List<BackupHistoryEntity>> = db.backupHistoryDao().observeAll()
    val dailyStatistics: Flow<List<DailyStatisticsEntity>> = db.dailyStatisticsDao().observeRecent()
    val appSecurity: Flow<AppSecurityEntity> = db.appSecurityDao().observe().map { it ?: AppSecurityEntity() }

    suspend fun ensureDefaults() {
        MamoDatabase.seedSystemDefaults(db)
    }

    // --- Settings & Security ---
    suspend fun getSettingsOnce(): SettingsEntity = db.settingsDao().getOnce() ?: SettingsEntity()
    suspend fun updateSettings(settings: SettingsEntity) = db.settingsDao().upsert(settings)

    suspend fun getMusicSettingsOnce(): MusicSettingsEntity = db.musicSettingsDao().getOnce() ?: MusicSettingsEntity()
    suspend fun updateMusicSettings(musicSettings: MusicSettingsEntity) = db.musicSettingsDao().upsert(musicSettings)

    suspend fun getSecurityOnce(): AppSecurityEntity = db.appSecurityDao().getOnce() ?: AppSecurityEntity()
    suspend fun updateSecurity(security: AppSecurityEntity) = db.appSecurityDao().upsert(security)

    // --- Tasks & Daily Stats Transaction ---
    suspend fun saveTask(task: TaskEntity): Long = db.withTransaction {
        val id = db.taskDao().insert(task)
        refreshTodayStatsInternal()
        id
    }

    suspend fun toggleTaskCompletion(task: TaskEntity) = db.withTransaction {
        val now = System.currentTimeMillis()
        val isNowCompleted = task.status != TaskStatus.COMPLETED.name
        val updated = task.copy(
            status = if (isNowCompleted) TaskStatus.COMPLETED.name else TaskStatus.NEW.name,
            completedAtUtc = if (isNowCompleted) now else null
        )
        db.taskDao().update(updated)
        refreshTodayStatsInternal()
    }

    suspend fun deleteTask(task: TaskEntity) = db.withTransaction {
        db.taskDao().delete(task)
        refreshTodayStatsInternal()
    }

    suspend fun markOverdueTasks() = db.withTransaction {
        val now = System.currentTimeMillis()
        val all = db.taskDao().getAllOnce()
        all.filter {
            it.status != TaskStatus.COMPLETED.name &&
                it.status != TaskStatus.OVERDUE.name &&
                it.dueAtUtc != null &&
                it.dueAtUtc < now
        }.forEach { overdue ->
            db.taskDao().update(overdue.copy(status = TaskStatus.OVERDUE.name))
        }
        refreshTodayStatsInternal()
    }

    // --- Notes ---
    suspend fun saveNote(note: NoteEntity): Long = db.noteDao().insert(note.copy(updatedAtUtc = System.currentTimeMillis()))
    suspend fun deleteNote(note: NoteEntity) = db.noteDao().delete(note)

    // --- Reminders ---
    suspend fun saveReminder(reminder: ReminderEntity): Long = db.reminderDao().insert(reminder)
    suspend fun deleteReminder(reminder: ReminderEntity) = db.reminderDao().delete(reminder)
    suspend fun getActiveRemindersOnce(): List<ReminderEntity> = db.reminderDao().getActiveOnce()
    suspend fun getReminderById(id: Long): ReminderEntity? = db.reminderDao().getById(id)
    suspend fun getActiveRemindersBySource(sourceType: String, sourceId: Long): List<ReminderEntity> =
        db.reminderDao().getActiveBySource(sourceType, sourceId)
    suspend fun deleteRemindersBySource(sourceType: String, sourceId: Long) =
        db.reminderDao().deleteBySource(sourceType, sourceId)

    // --- Alarms ---
    suspend fun saveAlarm(alarm: AlarmEntity): Long = db.alarmDao().insert(alarm)
    suspend fun deleteAlarm(alarm: AlarmEntity) = db.alarmDao().delete(alarm)
    suspend fun getEnabledAlarmsOnce(): List<AlarmEntity> = db.alarmDao().getEnabledOnce()
    suspend fun getAlarmById(id: Long): AlarmEntity? = db.alarmDao().getById(id)

    // --- Events ---
    suspend fun saveEvent(event: EventEntity): Long = db.eventDao().insert(event)
    suspend fun deleteEvent(event: EventEntity) = db.eventDao().delete(event)
    suspend fun getAllEventsOnce(): List<EventEntity> = db.eventDao().getAllOnce()

    // --- Goals ---
    suspend fun saveGoal(goal: GoalEntity): Long = db.goalDao().insert(goal)
    suspend fun deleteGoal(goal: GoalEntity) = db.goalDao().delete(goal)

    // --- Habits & Streaks Transaction ---
    suspend fun saveHabit(habit: HabitEntity): Long = db.withTransaction {
        val id = db.habitDao().insert(habit)
        refreshTodayStatsInternal()
        id
    }

    suspend fun deleteHabit(habit: HabitEntity) = db.withTransaction {
        db.habitDao().delete(habit)
        refreshTodayStatsInternal()
    }

    suspend fun toggleHabitForDay(habitId: Long, epochDay: Long) = db.withTransaction {
        val existing = db.habitRecordDao().getRecord(habitId, epochDay)
        if (existing == null) {
            db.habitRecordDao().insert(
                HabitRecordEntity(habitId = habitId, epochDay = epochDay, completed = true)
            )
        } else {
            db.habitRecordDao().delete(existing)
        }
        val habit = db.habitDao().getById(habitId) ?: return@withTransaction
        val records = db.habitRecordDao().getByHabitOnce(habitId)
            .filter { it.completed }
            .map { it.epochDay }
            .toSet()

        val today = DateTimeUtils.currentEpochDay()
        var streak = 0
        var cursor = if (records.contains(today)) today else today - 1
        while (records.contains(cursor)) {
            streak++
            cursor--
        }
        val best = maxOf(habit.bestStreak, streak)
        db.habitDao().update(habit.copy(currentStreak = streak, bestStreak = best))
        refreshTodayStatsInternal()
    }

    private suspend fun refreshTodayStatsInternal() {
        val today = DateTimeUtils.currentEpochDay()
        val startToday = DateTimeUtils.startOfEpochDayMillis(today)
        val endToday = DateTimeUtils.endOfEpochDayMillis(today)

        val allTasks = db.taskDao().getAllOnce()
        val todayTasks = allTasks.filter { task ->
            val due = task.dueAtUtc
            val completedAt = task.completedAtUtc
            (due != null && due in startToday..endToday) ||
                (completedAt != null && completedAt in startToday..endToday) ||
                (due == null && task.createdAtUtc in startToday..endToday) ||
                task.status != TaskStatus.COMPLETED.name
        }
        val tasksCompleted = todayTasks.count { it.status == TaskStatus.COMPLETED.name }
        val tasksTotal = todayTasks.size

        val activeHabits = db.habitDao().getAllOnce().filter { it.isActive }
        val todayHabitRecords = db.habitRecordDao().getAllOnce()
            .filter { it.epochDay == today && it.completed }
            .map { it.habitId }
            .toSet()
        val habitsCompleted = activeHabits.count { todayHabitRecords.contains(it.id) }
        val habitsTotal = activeHabits.size

        val totalItems = tasksTotal + habitsTotal
        val completedItems = tasksCompleted + habitsCompleted
        val score = if (totalItems == 0) 0 else ((completedItems * 100f) / totalItems).toInt()

        db.dailyStatisticsDao().upsert(
            DailyStatisticsEntity(
                epochDay = today,
                tasksCompleted = tasksCompleted,
                tasksTotal = tasksTotal,
                habitsCompleted = habitsCompleted,
                habitsTotal = habitsTotal,
                focusScore = score,
                updatedAtUtc = System.currentTimeMillis()
            )
        )
    }

    // --- Backup & Atomic Restore ---
    suspend fun exportSnapshotPayload(): BackupPayload {
        return BackupPayload(
            schemaVersion = MamoDatabase.SCHEMA_VERSION,
            exportedAtUtc = System.currentTimeMillis(),
            categories = db.categoryDao().getAllOnce(),
            tasks = db.taskDao().getAllOnce(),
            notes = db.noteDao().getAllOnce(),
            reminders = db.reminderDao().getAllOnce(),
            alarms = db.alarmDao().getAllOnce(),
            events = db.eventDao().getAllOnce(),
            goals = db.goalDao().getAllOnce(),
            habits = db.habitDao().getAllOnce(),
            habitRecords = db.habitRecordDao().getAllOnce(),
            settings = db.settingsDao().getOnce(),
            musicSettings = db.musicSettingsDao().getOnce(),
            dailyStatistics = db.dailyStatisticsDao().getAllOnce()
        )
    }

    suspend fun recordBackupHistory(entry: BackupHistoryEntity) = db.backupHistoryDao().insert(entry)

    suspend fun restoreFromPayloadTransaction(payload: BackupPayload) {
        db.withTransaction {
            db.habitRecordDao().deleteAll()
            db.habitDao().deleteAll()
            db.goalDao().deleteAll()
            db.eventDao().deleteAll()
            db.alarmDao().deleteAll()
            db.reminderDao().deleteAll()
            db.noteDao().deleteAll()
            db.taskDao().deleteAll()
            db.dailyStatisticsDao().deleteAll()
            db.categoryDao().deleteAll()

            if (payload.categories.isNotEmpty()) db.categoryDao().insertAll(payload.categories)
            if (payload.tasks.isNotEmpty()) db.taskDao().insertAll(payload.tasks)
            if (payload.notes.isNotEmpty()) db.noteDao().insertAll(payload.notes)
            if (payload.reminders.isNotEmpty()) db.reminderDao().insertAll(payload.reminders)
            if (payload.alarms.isNotEmpty()) db.alarmDao().insertAll(payload.alarms)
            if (payload.events.isNotEmpty()) db.eventDao().insertAll(payload.events)
            if (payload.goals.isNotEmpty()) db.goalDao().insertAll(payload.goals)
            if (payload.habits.isNotEmpty()) db.habitDao().insertAll(payload.habits)
            if (payload.habitRecords.isNotEmpty()) db.habitRecordDao().insertAll(payload.habitRecords)
            if (payload.dailyStatistics.isNotEmpty()) db.dailyStatisticsDao().insertAll(payload.dailyStatistics)
            payload.settings?.let { db.settingsDao().upsert(it) }
            payload.musicSettings?.let { db.musicSettingsDao().upsert(it) }

            MamoDatabase.seedSystemDefaults(db)
        }
    }

    suspend fun getDatabaseSummaryCounts(): Map<String, Int> {
        return mapOf(
            "tasks" to db.taskDao().getAllOnce().size,
            "notes" to db.noteDao().getAllOnce().size,
            "events" to db.eventDao().getAllOnce().size,
            "alarms" to db.alarmDao().getAllOnce().size,
            "habits" to db.habitDao().getAllOnce().size,
            "goals" to db.goalDao().getAllOnce().size,
            "reminders" to db.reminderDao().getAllOnce().size
        )
    }
}
