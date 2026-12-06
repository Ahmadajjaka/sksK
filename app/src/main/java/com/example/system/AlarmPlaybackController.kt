package com.example.system

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import com.example.core.audio.ProceduralSoundEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

object AlarmPlaybackController {

    enum class PlaybackSource {
        NONE,
        CUSTOM_AUDIO,
        SYSTEM_RINGTONE,
        BUILTIN_LOOP
    }

    @Volatile
    private var isPlayingFlag: Boolean = false

    @Volatile
    private var activeType: String = ""

    @Volatile
    private var activeId: Long = -1L

    @Volatile
    var lastSource: PlaybackSource = PlaybackSource.NONE
        private set

    private var mediaPlayer: MediaPlayer? = null
    private var fallbackRingtone: Ringtone? = null
    private var durationJob: Job? = null
    private var focusRequest: AudioFocusRequest? = null

    private val focusListener = AudioManager.OnAudioFocusChangeListener { /* Keep alarm audible */ }

    @Synchronized
    fun isActivelyPlaying(alertType: String, itemId: Long): Boolean {
        return isPlayingFlag && activeType == alertType && activeId == itemId
    }

    @Synchronized
    fun isAnyPlaying(): Boolean = isPlayingFlag

    @Synchronized
    fun startLoopingAlert(
        context: Context,
        alertType: String,
        itemId: Long,
        customUri: String?,
        toneKey: String,
        volume: Float,
        durationSeconds: Int,
        onAutoCompleted: (() -> Unit)? = null
    ) {
        if (isActivelyPlaying(alertType, itemId)) return

        val appContext = context.applicationContext
        stopInternal(appContext, abandonFocus = false)

        activeType = alertType
        activeId = itemId
        isPlayingFlag = true

        requestAlarmAudioFocus(appContext)

        val clampedVol = volume.coerceIn(0.2f, 1.0f)

        // Tier 1: User-selected local music / custom URI on USAGE_ALARM looping continuously
        var started = false
        if (!customUri.isNullOrBlank()) {
            started = tryStartMediaPlayer(appContext, customUri, clampedVol)
            if (started) {
                lastSource = PlaybackSource.CUSTOM_AUDIO
            }
        }

        // Tier 2: Device's system default alarm/ringtone looping continuously on USAGE_ALARM
        if (!started) {
            val sysUri = resolveSystemAlarmUri(appContext)
            if (sysUri != null) {
                started = tryStartMediaPlayer(appContext, sysUri.toString(), clampedVol) ||
                    tryStartRingtone(appContext, sysUri)
                if (started) {
                    lastSource = PlaybackSource.SYSTEM_RINGTONE
                }
            }
        }

        // Tier 3: Continuous looping built-in chime fallback (never silent)
        if (!started) {
            ProceduralSoundEngine.startLoopingTone(
                toneKey = toneKey,
                volume = clampedVol.coerceAtLeast(0.85f),
                usage = AudioAttributes.USAGE_ALARM
            )
            lastSource = PlaybackSource.BUILTIN_LOOP
        }

        // durationSeconds <= 0 means loop continuously until user closes notification / dismisses
        if (durationSeconds > 0) {
            durationJob = CoroutineScope(Dispatchers.Main.immediate).launch {
                delay(durationSeconds * 1000L)
                stopAll(appContext)
                onAutoCompleted?.invoke()
            }
        }
    }

    @Synchronized
    fun stopAll(context: Context) {
        stopInternal(context.applicationContext, abandonFocus = true)
    }

    private fun stopInternal(appContext: Context, abandonFocus: Boolean) {
        durationJob?.cancel()
        durationJob = null

        ProceduralSoundEngine.stopLoopingTone()

        try {
            mediaPlayer?.stop()
        } catch (_: Throwable) {
        }
        try {
            mediaPlayer?.release()
        } catch (_: Throwable) {
        }
        mediaPlayer = null

        try {
            fallbackRingtone?.stop()
        } catch (_: Throwable) {
        }
        fallbackRingtone = null

        if (abandonFocus) {
            abandonAlarmAudioFocus(appContext)
        }

        isPlayingFlag = false
        activeType = ""
        activeId = -1L
        lastSource = PlaybackSource.NONE
    }

    fun resolveSystemAlarmUri(context: Context): Uri? {
        return try {
            RingtoneManager.getActualDefaultRingtoneUri(context, RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getActualDefaultRingtoneUri(context, RingtoneManager.TYPE_RINGTONE)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        } catch (_: Throwable) {
            null
        }
    }

    private fun tryStartMediaPlayer(context: Context, uriString: String, volume: Float): Boolean {
        var player: MediaPlayer? = null
        return try {
            val parsed = Uri.parse(uriString)
            player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                if (parsed.scheme == "file" && !parsed.path.isNullOrBlank()) {
                    val file = File(parsed.path!!)
                    if (!file.exists()) {
                        throw IllegalStateException("Audio file missing")
                    }
                    setDataSource(file.absolutePath)
                } else {
                    setDataSource(context, parsed)
                }
                isLooping = true
                setVolume(volume, volume)
                setOnErrorListener { _, _, _ ->
                    // Do not leave alarm silent if stream errors mid-ring
                    ProceduralSoundEngine.startLoopingTone("ROYAL_CHIME", 0.9f, AudioAttributes.USAGE_ALARM)
                    true
                }
                prepare()
                start()
            }
            mediaPlayer = player
            true
        } catch (_: Throwable) {
            try {
                player?.release()
            } catch (_: Throwable) {
            }
            false
        }
    }

    private fun tryStartRingtone(context: Context, uri: Uri): Boolean {
        return try {
            val ringtone = RingtoneManager.getRingtone(context, uri) ?: return false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                ringtone.audioAttributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                ringtone.isLooping = true
            }
            ringtone.play()
            fallbackRingtone = ringtone
            true
        } catch (_: Throwable) {
            false
        }
    }

    private fun requestAlarmAudioFocus(context: Context) {
        try {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setOnAudioFocusChangeListener(focusListener)
                    .build()
                focusRequest = req
                audioManager.requestAudioFocus(req)
            } else {
                @Suppress("DEPRECATION")
                audioManager.requestAudioFocus(
                    focusListener,
                    AudioManager.STREAM_ALARM,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT
                )
            }
        } catch (_: Throwable) {
        }
    }

    private fun abandonAlarmAudioFocus(context: Context) {
        try {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
                focusRequest = null
            } else {
                @Suppress("DEPRECATION")
                audioManager.abandonAudioFocus(focusListener)
            }
        } catch (_: Throwable) {
        }
    }
}
