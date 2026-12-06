package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
enum class TaskPriority { LOW, MEDIUM, HIGH, URGENT }

@Serializable
enum class TaskStatus { NEW, IN_PROGRESS, COMPLETED, OVERDUE }

@Serializable
enum class RecurrenceType { NONE, DAILY, WEEKLY, MONTHLY }

@Serializable
enum class GoalHorizon { DAILY, WEEKLY, MONTHLY, YEARLY }

@Serializable
enum class ReminderSourceType { CUSTOM, TASK, EVENT, HABIT }

// 1. Categories
@Serializable
@Entity(
    tableName = "categories",
    indices = [Index(value = ["scope"])]
)
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nameAr: String,
    val nameEn: String,
    val iconKey: String,
    val colorToken: String,
    val scope: String = "TASK"
)

// 2. Tasks
@Serializable
@Entity(
    tableName = "tasks",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["dueAtUtc"]),
        Index(value = ["status"]),
        Index(value = ["categoryId"]),
        Index(value = ["priority"])
    ]
)
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String = "",
    val dueAtUtc: Long? = null,
    val priority: String = TaskPriority.MEDIUM.name,
    val status: String = TaskStatus.NEW.name,
    val categoryId: Long? = null,
    val recurrenceRule: String = RecurrenceType.NONE.name,
    val reminderLeadMinutes: Int = 15,
    val completedAtUtc: Long? = null,
    val createdAtUtc: Long = System.currentTimeMillis()
)

// 3. Notes
@Serializable
@Entity(
    tableName = "notes",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["isPinned"]),
        Index(value = ["isArchived"]),
        Index(value = ["updatedAtUtc"]),
        Index(value = ["categoryId"])
    ]
)
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val content: String,
    val colorToken: String = "OBSIDIAN",
    val categoryId: Long? = null,
    val isPinned: Boolean = false,
    val isArchived: Boolean = false,
    val isSensitive: Boolean = false,
    val createdAtUtc: Long = System.currentTimeMillis(),
    val updatedAtUtc: Long = System.currentTimeMillis()
)

// 4. Reminders
@Serializable
@Entity(
    tableName = "reminders",
    indices = [
        Index(value = ["triggerAtUtc"]),
        Index(value = ["sourceType", "sourceId"])
    ]
)
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val message: String = "",
    val triggerAtUtc: Long,
    val sourceType: String = ReminderSourceType.CUSTOM.name,
    val sourceId: Long = 0L,
    val isTriggered: Boolean = false,
    val isDismissed: Boolean = false,
    val soundUri: String? = null,
    val durationSeconds: Int = 60
)

// 5. Alarms
@Serializable
@Entity(
    tableName = "alarms",
    indices = [Index(value = ["isEnabled"])]
)
data class AlarmEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val hour: Int,
    val minute: Int,
    val repeatDaysMask: Int = 0,
    val isEnabled: Boolean = true,
    val toneKey: String = "ROYAL_CHIME",
    val customAudioUri: String? = null,
    val volume: Float = 0.85f,
    val snoozeMinutes: Int = 10,
    val lastFiredUtc: Long? = null,
    val historyLogJson: String = "[]",
    val durationSeconds: Int = 60
)

// 6. Events
@Serializable
@Entity(
    tableName = "events",
    foreignKeys = [
        ForeignKey(
            entity = TaskEntity::class,
            parentColumns = ["id"],
            childColumns = ["linkedTaskId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["startAtUtc"]),
        Index(value = ["linkedTaskId"])
    ]
)
data class EventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String = "",
    val startAtUtc: Long,
    val endAtUtc: Long,
    val zoneIdAtCreation: String,
    val isAllDay: Boolean = false,
    val linkedTaskId: Long? = null,
    val reminderOffsetMinutes: Int = 30,
    val recurrenceRule: String = RecurrenceType.NONE.name,
    val colorToken: String = "GOLD"
)

// 7. Goals
@Serializable
@Entity(
    tableName = "goals",
    indices = [Index(value = ["horizon"])]
)
data class GoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String = "",
    val horizon: String = GoalHorizon.MONTHLY.name,
    val startDateEpochDay: Long,
    val endDateEpochDay: Long,
    val progressPercent: Int = 0,
    val status: String = "ACTIVE",
    val linkedTaskIdsCsv: String = ""
)

// 8. Habits
@Serializable
@Entity(
    tableName = "habits",
    indices = [Index(value = ["isActive"])]
)
data class HabitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val categoryId: Long? = null,
    val preferredTimeMinutes: Int = 8 * 60,
    val recurrenceMask: Int = 0b1111111,
    val weeklyTarget: Int = 5,
    val currentStreak: Int = 0,
    val bestStreak: Int = 0,
    val isActive: Boolean = true,
    val createdAtUtc: Long = System.currentTimeMillis()
)

// 9. HabitRecords
@Serializable
@Entity(
    tableName = "habit_records",
    foreignKeys = [
        ForeignKey(
            entity = HabitEntity::class,
            parentColumns = ["id"],
            childColumns = ["habitId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["habitId", "epochDay"], unique = true),
        Index(value = ["epochDay"])
    ]
)
data class HabitRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val habitId: Long,
    val epochDay: Long,
    val completed: Boolean = true,
    val completedAtUtc: Long = System.currentTimeMillis()
)

// 10. Settings
@Serializable
@Entity(tableName = "settings")
data class SettingsEntity(
    @PrimaryKey val id: Int = 1,
    val languageCode: String = "ar",
    val themeMode: String = "LIGHT",
    val fontScale: Float = 1.0f,
    val notificationsEnabled: Boolean = true,
    val overdueAlertsEnabled: Boolean = true,
    val defaultSnoozeMinutes: Int = 10,
    val splashSoundMuted: Boolean = false,
    val userName: String = "",
    val onboardingCompleted: Boolean = false,
    val backupIntervalHours: Int = 24,
    val backupTreeUri: String? = null,
    val defaultAlertDurationSeconds: Int = 60,
    val galaxyMotionEnabled: Boolean = true
)

// 11. MusicSettings
@Serializable
@Entity(tableName = "music_settings")
data class MusicSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val welcomeAudioUri: String? = null,
    val alarmAudioUri: String? = null,
    val reminderAudioUri: String? = null,
    val masterVolume: Float = 0.8f,
    val welcomeMusicEnabled: Boolean = false
)

// 12. BackupHistory
@Serializable
@Entity(
    tableName = "backup_history",
    indices = [Index(value = ["createdAtUtc"])]
)
data class BackupHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val createdAtUtc: Long,
    val fileName: String,
    val destinationUri: String,
    val sizeBytes: Long,
    val isEncrypted: Boolean,
    val checksumSha256: String,
    val schemaVersion: Int,
    val status: String
)

// 13. DailyStatistics
@Serializable
@Entity(tableName = "daily_statistics")
data class DailyStatisticsEntity(
    @PrimaryKey val epochDay: Long,
    val tasksCompleted: Int = 0,
    val tasksTotal: Int = 0,
    val habitsCompleted: Int = 0,
    val habitsTotal: Int = 0,
    val focusScore: Int = 0,
    val updatedAtUtc: Long = System.currentTimeMillis()
)

// 14. AppSecurity
@Serializable
@Entity(tableName = "app_security")
data class AppSecurityEntity(
    @PrimaryKey val id: Int = 1,
    val pinEnabled: Boolean = false,
    val pinSaltBase64: String = "",
    val pinHashBase64: String = "",
    val pinLength: Int = 0,
    val biometricEnabled: Boolean = false,
    val autoLockSeconds: Int = 120,
    val hideSensitiveContent: Boolean = true,
    val lastUnlockedAtUtc: Long = 0L
)

@Serializable
data class BackupPayload(
    val schemaVersion: Int,
    val exportedAtUtc: Long,
    val categories: List<CategoryEntity>,
    val tasks: List<TaskEntity>,
    val notes: List<NoteEntity>,
    val reminders: List<ReminderEntity>,
    val alarms: List<AlarmEntity>,
    val events: List<EventEntity>,
    val goals: List<GoalEntity>,
    val habits: List<HabitEntity>,
    val habitRecords: List<HabitRecordEntity>,
    val settings: SettingsEntity?,
    val musicSettings: MusicSettingsEntity?,
    val dailyStatistics: List<DailyStatisticsEntity>
)
