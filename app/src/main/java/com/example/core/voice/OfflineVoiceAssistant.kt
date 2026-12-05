package com.example.core.voice

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.example.core.time.DateTimeUtils
import com.example.data.local.entity.EventEntity
import com.example.data.local.entity.ReminderEntity
import com.example.data.local.entity.TaskEntity
import com.example.data.local.entity.TaskStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale
import java.util.UUID

data class VoiceEngineState(
    val isInitialized: Boolean = false,
    val arabicOfflineAvailable: Boolean = false,
    val englishOfflineAvailable: Boolean = false,
    val isSpeaking: Boolean = false,
    val speechRate: Float = 1.0f,
    val speechPitch: Float = 1.0f,
    val engineName: String = "",
    val lastSpokenText: String = ""
)

class OfflineVoiceAssistant(context: Context) {

    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null

    private val _state = MutableStateFlow(VoiceEngineState())
    val state: StateFlow<VoiceEngineState> = _state.asStateFlow()

    init {
        initializeTts()
    }

    fun initializeTts() {
        try {
            tts?.shutdown()
            tts = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val engine = tts ?: return@TextToSpeech
                    val arStatus = checkOfflineLanguage(engine, Locale("ar"))
                    val enStatus = checkOfflineLanguage(engine, Locale.ENGLISH)

                    engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            _state.update { it.copy(isSpeaking = true) }
                        }

                        override fun onDone(utteranceId: String?) {
                            _state.update { it.copy(isSpeaking = false) }
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            _state.update { it.copy(isSpeaking = false) }
                        }
                    })

                    _state.update {
                        it.copy(
                            isInitialized = true,
                            arabicOfflineAvailable = arStatus,
                            englishOfflineAvailable = enStatus,
                            engineName = engine.defaultEngine ?: "Android TTS"
                        )
                    }
                } else {
                    _state.update {
                        it.copy(
                            isInitialized = true,
                            arabicOfflineAvailable = false,
                            englishOfflineAvailable = false
                        )
                    }
                }
            }
        } catch (_: Exception) {
            _state.update { it.copy(isInitialized = true) }
        }
    }

    private fun checkOfflineLanguage(engine: TextToSpeech, locale: Locale): Boolean {
        return try {
            val availability = engine.isLanguageAvailable(locale)
            if (availability < TextToSpeech.LANG_AVAILABLE) return false
            val voices = engine.voices
            if (voices.isNullOrEmpty()) {
                true
            } else {
                voices.any { voice ->
                    voice.locale.language.equals(locale.language, ignoreCase = true) &&
                        !voice.isNetworkConnectionRequired
                }
            }
        } catch (_: Exception) {
            false
        }
    }

    fun setSpeechRate(rate: Float) {
        val clamped = rate.coerceIn(0.6f, 1.6f)
        _state.update { it.copy(speechRate = clamped) }
        tts?.setSpeechRate(clamped)
    }

    fun setSpeechPitch(pitch: Float) {
        val clamped = pitch.coerceIn(0.7f, 1.5f)
        _state.update { it.copy(speechPitch = clamped) }
        tts?.setPitch(clamped)
    }

    fun speak(text: String, isArabic: Boolean, volume: Float = 1.0f) {
        val engine = tts ?: return
        val locale = if (isArabic) Locale("ar") else Locale.ENGLISH
        try {
            val offlineVoice = engine.voices?.firstOrNull {
                it.locale.language.equals(locale.language, ignoreCase = true) &&
                    !it.isNetworkConnectionRequired
            }
            if (offlineVoice != null) {
                engine.voice = offlineVoice
            } else {
                engine.language = locale
            }
            engine.setSpeechRate(_state.value.speechRate)
            engine.setPitch(_state.value.speechPitch)
            val params = Bundle().apply {
                putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume.coerceIn(0.1f, 1.0f))
            }
            _state.update { it.copy(lastSpokenText = text) }
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, params, UUID.randomUUID().toString())
        } catch (_: Exception) {
            _state.update { it.copy(isSpeaking = false) }
        }
    }

    fun stop() {
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
        _state.update { it.copy(isSpeaking = false) }
    }

    fun shutdown() {
        try {
            tts?.shutdown()
        } catch (_: Exception) {
        }
        tts = null
    }

    fun buildDailyBriefing(
        isArabic: Boolean,
        userName: String,
        tasks: List<TaskEntity>,
        events: List<EventEntity>,
        reminders: List<ReminderEntity>
    ): String {
        val now = System.currentTimeMillis()
        val pendingTasks = tasks.filter { it.status != TaskStatus.COMPLETED.name }
        val completedTasks = tasks.filter { it.status == TaskStatus.COMPLETED.name }
        val overdueTasks = tasks.filter { it.status == TaskStatus.OVERDUE.name }
        val upcomingEvent = events.firstOrNull { it.startAtUtc > now }
        val nextReminder = reminders.firstOrNull { !it.isDismissed && it.triggerAtUtc > now }

        val greetingPrefix = if (isArabic) {
            when {
                DateTimeUtils.isMorning(now) -> "صباح الخير"
                DateTimeUtils.isAfternoon(now) -> "طاب يومك"
                else -> "مساء الخير"
            }
        } else {
            when {
                DateTimeUtils.isMorning(now) -> "Good morning"
                DateTimeUtils.isAfternoon(now) -> "Good afternoon"
                else -> "Good evening"
            }
        }
        val namePart = if (userName.isNotBlank()) " $userName" else ""

        if (isArabic) {
            val sb = StringBuilder()
            sb.append("$greetingPrefix$namePart. ")
            when {
                pendingTasks.isEmpty() && completedTasks.isNotEmpty() ->
                    sb.append("أحسنت، لقد أكملت جميع مهام اليوم. ")
                pendingTasks.isEmpty() ->
                    sb.append("لا توجد مهام مجدولة حالياً. ")
                else ->
                    sb.append("لديك ${pendingTasks.size} مهام متبقية اليوم، وقد أكملت ${completedTasks.size} مهام. ")
            }
            if (overdueTasks.isNotEmpty()) {
                sb.append("تنبيه، لديك ${overdueTasks.size} مهمة متأخرة عن موعدها. ")
            }
            if (upcomingEvent != null) {
                val mins = ((upcomingEvent.startAtUtc - now) / 60_000L).coerceAtLeast(1)
                if (mins <= 180) {
                    sb.append("لديك موعد ${upcomingEvent.title} بعد $mins دقيقة. ")
                } else {
                    sb.append("أقرب موعد قادم هو ${upcomingEvent.title} في الساعة ${DateTimeUtils.formatTime(upcomingEvent.startAtUtc, true)}. ")
                }
            }
            if (nextReminder != null) {
                sb.append("التذكير التالي: ${nextReminder.title}.")
            }
            return sb.toString().trim()
        } else {
            val sb = StringBuilder()
            sb.append("$greetingPrefix$namePart. ")
            when {
                pendingTasks.isEmpty() && completedTasks.isNotEmpty() ->
                    sb.append("Well done, you have completed all tasks for today. ")
                pendingTasks.isEmpty() ->
                    sb.append("You have no pending tasks right now. ")
                else ->
                    sb.append("You have ${pendingTasks.size} remaining tasks today and ${completedTasks.size} completed. ")
            }
            if (overdueTasks.isNotEmpty()) {
                sb.append("Alert: you have ${overdueTasks.size} overdue tasks. ")
            }
            if (upcomingEvent != null) {
                val mins = ((upcomingEvent.startAtUtc - now) / 60_000L).coerceAtLeast(1)
                if (mins <= 180) {
                    sb.append("You have an appointment, ${upcomingEvent.title}, in $mins minutes. ")
                } else {
                    sb.append("Your next event is ${upcomingEvent.title} at ${DateTimeUtils.formatTime(upcomingEvent.startAtUtc, false)}. ")
                }
            }
            if (nextReminder != null) {
                sb.append("Next reminder: ${nextReminder.title}.")
            }
            return sb.toString().trim()
        }
    }
}
