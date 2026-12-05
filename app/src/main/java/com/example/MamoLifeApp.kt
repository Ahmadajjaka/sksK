package com.example

import android.app.Application
import android.util.Log
import androidx.work.Configuration
import com.example.core.backup.BackupWorker
import com.example.core.backup.OverdueCheckWorker
import com.example.core.voice.OfflineVoiceAssistant
import com.example.data.local.MamoDatabase
import com.example.data.repository.MamoRepository
import com.example.system.NotificationHelper
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MamoLifeApp : Application(), Configuration.Provider {

    lateinit var database: MamoDatabase
        private set

    lateinit var repository: MamoRepository
        private set

    lateinit var voiceAssistant: OfflineVoiceAssistant
        private set

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setMinimumLoggingLevel(Log.INFO)
            .build()

    override fun onCreate() {
        super.onCreate()
        database = MamoDatabase.getInstance(this)
        repository = MamoRepository(database)
        voiceAssistant = OfflineVoiceAssistant(this)
        NotificationHelper.ensureChannels(this)

        val handler = CoroutineExceptionHandler { _, throwable ->
            Log.e("MamoLifeApp", "Initialization error", throwable)
        }
        CoroutineScope(Dispatchers.IO + handler).launch {
            repository.ensureDefaults()
            val settings = repository.getSettingsOnce()
            BackupWorker.schedule(this@MamoLifeApp, settings.backupIntervalHours)
            OverdueCheckWorker.schedule(this@MamoLifeApp)
        }
    }
}
