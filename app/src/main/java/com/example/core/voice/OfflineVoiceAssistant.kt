package com.example.core.voice

import android.content.Context
import android.media.AudioManager
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.text.format.DateFormat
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
                        !voice.isNetworkConnectionRequired &&
                        !voice.features.contains("notInstalled")
                }
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun selectBestOfflineVoice(engine: TextToSpeech, isArabic: Boolean): Voice? {
        val targetLang = if (isArabic) "ar" else "en"
        val voices = try {
            engine.voices
        } catch (_: Exception) {
            null
        } ?: return null

        val candidates = voices.filter { voice ->
            !voice.isNetworkConnectionRequired &&
                voice.locale.language.equals(targetLang, ignoreCase = true)
        }
        if (candidates.isEmpty()) return null

        return candidates.maxByOrNull { voice ->
            var score = voice.quality * 10
            if (!voice.features.contains("notInstalled")) {
                score += 10_000
            }
            if (isArabic) {
                score += when (voice.locale.country.uppercase(Locale.ROOT)) {
                    "SA" -> 500
                    "XA" -> 420
                    "AE" -> 380
                    "EG" -> 340
                    "JO" -> 300
                    "" -> 120
                    else -> 80
                }
            } else {
                score += when (voice.locale.country.uppercase(Locale.ROOT)) {
                    "US" -> 400
                    "GB" -> 350
                    else -> 100
                }
            }
            score -= voice.latency.coerceAtMost(500) / 10
            score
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
        val spokenText = if (isArabic) normalizeArabicForSpeech(text) else text
        try {
            val offlineVoice = selectBestOfflineVoice(engine, isArabic)
            if (offlineVoice != null) {
                engine.voice = offlineVoice
            } else {
                engine.language = locale
            }
            val effectiveRate = if (isArabic && _state.value.speechRate == 1.0f) {
                0.93f
            } else {
                _state.value.speechRate
            }
            engine.setSpeechRate(effectiveRate)
            engine.setPitch(_state.value.speechPitch)
            val params = Bundle().apply {
                putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume.coerceIn(0.1f, 1.0f))
                putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_MUSIC)
            }
            _state.update { it.copy(lastSpokenText = spokenText) }
            engine.speak(spokenText, TextToSpeech.QUEUE_FLUSH, params, UUID.randomUUID().toString())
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
        val is24Hour = DateFormat.is24HourFormat(appContext)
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
                    sb.append("أقرب موعد قادم هو ${upcomingEvent.title} في الساعة ${DateTimeUtils.formatTime(upcomingEvent.startAtUtc, true, is24Hour)}. ")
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
                    sb.append("Your next event is ${upcomingEvent.title} at ${DateTimeUtils.formatTime(upcomingEvent.startAtUtc, false, is24Hour)}. ")
                }
            }
            if (nextReminder != null) {
                sb.append("Next reminder: ${nextReminder.title}.")
            }
            return sb.toString().trim()
        }
    }

    companion object {
        private val TIME_AM_REGEX = Regex("([0-9\u0660-\u0669])\\s*ص(?=\\s|$|[.،,:])")
        private val TIME_PM_REGEX = Regex("([0-9\u0660-\u0669])\\s*م(?=\\s|$|[.،,:])")
        private val MULTI_SPACE_REGEX = Regex("\\s{2,}")

        private val ARABIC_DIACRITIC_PHRASES = listOf(
            "صباح الخير" to "صَبَاحُ الْخَيْرِ",
            "مساء الخير" to "مَسَاءُ الْخَيْرِ",
            "طاب يومك" to "طَابَ يَوْمُكَ",
            "أحمد نوار المامو" to "أَحْمَد نَوَّار الْمَامُو",
            "لا توجد" to "لَا تُوجَدُ",
            "التذكير التالي" to "التَّذْكِيرُ التَّالِي",
            "مرحباً" to "مَرْحَباً",
            "مرحبا" to "مَرْحَباً",
            "أهلاً" to "أَهْلاً",
            "أهلا" to "أَهْلاً",
            "أحسنت" to "أَحْسَنْتَ",
            "لديك" to "لَدَيْكَ",
            "اليوم" to "الْيَوْمَ",
            "تطبيق" to "تَطْبِيقِ",
            "العربي" to "الْعَرَبِيِّ",
            "المحلي" to "الْمَحَلِّيِّ",
            "الساعة" to "السَّاعَةُ",
            "موعدك" to "مَوْعِدُكَ",
            "موعد" to "مَوْعِدٌ",
            "مهمة" to "مُهِمَّةٌ",
            "مهام" to "مَهَامُّ",
            "متبقية" to "مُتَبَقِّيَةٌ",
            "مكتملة" to "مُكْتَمِلَةٌ",
            "متأخرة" to "مُتَأَخِّرَةٌ",
            "تنبيه" to "تَنْبِيهٌ",
            "دقيقة" to "دَقِيقَةً",
            "دقائق" to "دَقَائِقَ",
            "تذكير" to "تَذْكِيرٌ"
        )

        fun normalizeArabicForSpeech(text: String): String {
            var out = text
                .replace("MY Day", "ماي داي", ignoreCase = true)
                .replace("Mamo Life", "مامو لايف", ignoreCase = true)
                .replace("Mamo", "مامو", ignoreCase = true)
                .replace("PDF", "بي دي إف", ignoreCase = true)
                .replace("PIN", "الرَّمْزُ السِّرِّيُّ", ignoreCase = true)
                .replace(" • ", "، ")
                .replace(" | ", "، ")
                .replace(" - ", "، ")
                .replace(",", "،")

            out = TIME_AM_REGEX.replace(out, "$1 صَبَاحاً")
            out = TIME_PM_REGEX.replace(out, "$1 مَسَاءً")

            ARABIC_DIACRITIC_PHRASES.forEach { (plain, vocalized) ->
                val pattern = Regex("(?<![\\p{IsArabic}\\u064B-\\u065F])${Regex.escape(plain)}(?![\\p{IsArabic}\\u064B-\\u065F])")
                out = pattern.replace(out, vocalized)
            }

            return MULTI_SPACE_REGEX.replace(out, " ").trim()
        }
    }
}
