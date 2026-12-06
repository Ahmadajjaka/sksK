package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.local.dao.*
import com.example.data.local.entity.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        CategoryEntity::class,
        TaskEntity::class,
        NoteEntity::class,
        ReminderEntity::class,
        AlarmEntity::class,
        EventEntity::class,
        GoalEntity::class,
        HabitEntity::class,
        HabitRecordEntity::class,
        SettingsEntity::class,
        MusicSettingsEntity::class,
        BackupHistoryEntity::class,
        DailyStatisticsEntity::class,
        AppSecurityEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class MamoDatabase : RoomDatabase() {
    abstract fun categoryDao(): CategoryDao
    abstract fun taskDao(): TaskDao
    abstract fun noteDao(): NoteDao
    abstract fun reminderDao(): ReminderDao
    abstract fun alarmDao(): AlarmDao
    abstract fun eventDao(): EventDao
    abstract fun goalDao(): GoalDao
    abstract fun habitDao(): HabitDao
    abstract fun habitRecordDao(): HabitRecordDao
    abstract fun settingsDao(): SettingsDao
    abstract fun musicSettingsDao(): MusicSettingsDao
    abstract fun backupHistoryDao(): BackupHistoryDao
    abstract fun dailyStatisticsDao(): DailyStatisticsDao
    abstract fun appSecurityDao(): AppSecurityDao

    companion object {
        const val DATABASE_NAME = "mamo_life.db"
        const val SCHEMA_VERSION = 3

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_tasks_priority ON tasks(priority)"
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE reminders ADD COLUMN durationSeconds INTEGER NOT NULL DEFAULT 60")
                db.execSQL("ALTER TABLE alarms ADD COLUMN durationSeconds INTEGER NOT NULL DEFAULT 60")
                db.execSQL("ALTER TABLE settings ADD COLUMN defaultAlertDurationSeconds INTEGER NOT NULL DEFAULT 60")
                db.execSQL("ALTER TABLE settings ADD COLUMN galaxyMotionEnabled INTEGER NOT NULL DEFAULT 1")
            }
        }

        @Volatile
        private var INSTANCE: MamoDatabase? = null

        fun getInstance(context: Context): MamoDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    MamoDatabase::class.java,
                    DATABASE_NAME
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .addCallback(object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            CoroutineScope(Dispatchers.IO).launch {
                                INSTANCE?.let { seedSystemDefaults(it) }
                            }
                        }
                    })
                    .build()
                INSTANCE = instance
                instance
            }
        }

        suspend fun seedSystemDefaults(database: MamoDatabase) {
            if (database.settingsDao().getOnce() == null) {
                database.settingsDao().upsert(SettingsEntity())
            }
            if (database.musicSettingsDao().getOnce() == null) {
                database.musicSettingsDao().upsert(MusicSettingsEntity())
            }
            if (database.appSecurityDao().getOnce() == null) {
                database.appSecurityDao().upsert(AppSecurityEntity())
            }
            if (database.categoryDao().getAllOnce().isEmpty()) {
                database.categoryDao().insertAll(
                    listOf(
                        CategoryEntity(id = 1, nameAr = "العمل", nameEn = "Work", iconKey = "work", colorToken = "GOLD", scope = "TASK"),
                        CategoryEntity(id = 2, nameAr = "شخصي", nameEn = "Personal", iconKey = "person", colorToken = "SAPPHIRE", scope = "TASK"),
                        CategoryEntity(id = 3, nameAr = "الصحة", nameEn = "Health", iconKey = "health", colorToken = "EMERALD", scope = "HABIT"),
                        CategoryEntity(id = 4, nameAr = "التعلم", nameEn = "Learning", iconKey = "book", colorToken = "GOLD", scope = "NOTE")
                    )
                )
            }
        }
    }
}
