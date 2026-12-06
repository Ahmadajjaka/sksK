package com.example.core.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.net.Uri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

object ProceduralSoundEngine {

    private var splashJob: Job? = null
    private var loopToneJob: Job? = null

    fun playSplashCinematicCue(muted: Boolean) {
        if (muted) return
        splashJob?.cancel()
        splashJob = CoroutineScope(Dispatchers.Default).launch {
            try {
                // 0.0s: Low cinematic sub-bass pad swell
                playToneSequence(
                    notes = listOf(
                        ToneNote(freqHz = 98.0, durationMs = 950, amplitude = 0.22),
                        ToneNote(freqHz = 146.83, durationMs = 800, amplitude = 0.16)
                    ),
                    usage = AudioAttributes.USAGE_MEDIA
                )
                delay(450)
                // 1.5s - 3.8s: Soft metallic gold chimes during MAMO formation
                playToneSequence(
                    notes = listOf(
                        ToneNote(freqHz = 523.25, durationMs = 280, amplitude = 0.14),
                        ToneNote(freqHz = 659.25, durationMs = 300, amplitude = 0.15),
                        ToneNote(freqHz = 783.99, durationMs = 320, amplitude = 0.16)
                    ),
                    usage = AudioAttributes.USAGE_MEDIA
                )
                delay(550)
                // 4.2s: Warm luxury chord upon LIFE & tagline reveal
                playChord(
                    freqs = listOf(261.63, 329.63, 392.00, 493.88, 587.33),
                    durationMs = 950,
                    amplitude = 0.20,
                    usage = AudioAttributes.USAGE_MEDIA
                )
            } catch (_: Exception) {
                // AudioTrack may be unavailable in headless test environments
            }
        }
    }

    fun stopSplashCue() {
        splashJob?.cancel()
        splashJob = null
    }

    fun playBuiltInTone(
        toneKey: String,
        volume: Float = 0.85f,
        usage: Int = AudioAttributes.USAGE_ALARM
    ) {
        CoroutineScope(Dispatchers.Default).launch {
            playBuiltInSequenceOnce(toneKey, volume, usage)
        }
    }

    fun startLoopingTone(
        toneKey: String,
        volume: Float = 0.9f,
        usage: Int = AudioAttributes.USAGE_ALARM
    ) {
        stopLoopingTone()
        loopToneJob = CoroutineScope(Dispatchers.Default).launch {
            while (isActive) {
                playBuiltInSequenceOnce(toneKey, volume, usage)
                delay(450L)
            }
        }
    }

    fun stopLoopingTone() {
        loopToneJob?.cancel()
        loopToneJob = null
    }

    private fun playBuiltInSequenceOnce(
        toneKey: String,
        volume: Float,
        usage: Int
    ) {
        try {
            val amp = (volume.coerceIn(0.15f, 1.0f) * 0.78).toDouble()
            when (toneKey) {
                "GENTLE_BELL" -> playToneSequence(
                    listOf(
                        ToneNote(587.33, 300, amp),
                        ToneNote(880.0, 450, amp)
                    ),
                    usage
                )
                "MIDNIGHT_CHORD" -> playChord(
                    listOf(220.0, 277.18, 329.63, 440.0),
                    900,
                    amp,
                    usage
                )
                else -> playToneSequence(
                    listOf(
                        ToneNote(523.25, 240, amp),
                        ToneNote(659.25, 240, amp),
                        ToneNote(783.99, 480, amp)
                    ),
                    usage
                )
            }
        } catch (_: Throwable) {
        }
    }

    private data class ToneNote(val freqHz: Double, val durationMs: Int, val amplitude: Double)

    private fun playToneSequence(notes: List<ToneNote>, usage: Int) {
        for (note in notes) {
            writePcmSamples(
                durationMs = note.durationMs,
                usage = usage
            ) { t ->
                val env = exp(-t * 3.4) * (1.0 - exp(-t * 45.0))
                val fundamental = sin(2.0 * PI * note.freqHz * t)
                val harmonic = 0.30 * sin(2.0 * PI * note.freqHz * 2.0 * t)
                (fundamental + harmonic) * note.amplitude * env
            }
        }
    }

    private fun playChord(freqs: List<Double>, durationMs: Int, amplitude: Double, usage: Int) {
        writePcmSamples(durationMs, usage) { t ->
            val env = exp(-t * 2.2) * (1.0 - exp(-t * 35.0))
            val sum = freqs.sumOf { f -> sin(2.0 * PI * f * t) } / freqs.size.coerceAtLeast(1)
            sum * amplitude * env
        }
    }

    private fun writePcmSamples(
        durationMs: Int,
        usage: Int,
        sampleFn: (Double) -> Double
    ) {
        val sampleRate = 22050
        val count = (sampleRate * durationMs) / 1000
        if (count <= 0) return
        val buffer = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val s = sampleFn(t).coerceIn(-1.0, 1.0)
            buffer[i] = (s * Short.MAX_VALUE).toInt().toShort()
        }
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(buffer.size * 2)

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(usage)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minBuf)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()

        try {
            track.write(buffer, 0, buffer.size)
            track.play()
            Thread.sleep(durationMs.toLong())
            track.stop()
        } finally {
            track.release()
        }
    }
}

class LocalMediaPlayerManager(private val context: Context) {
    private var mediaPlayer: MediaPlayer? = null

    fun playUri(
        uriString: String?,
        volume: Float = 0.8f,
        looping: Boolean = false,
        usage: Int = AudioAttributes.USAGE_MEDIA,
        onCompleted: () -> Unit = {},
        onAccessError: () -> Unit = {}
    ): Boolean {
        stop()
        if (uriString.isNullOrBlank()) return false
        var player: MediaPlayer? = null
        return try {
            val parsed = Uri.parse(uriString)
            player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(usage)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                if (parsed.scheme == "file" && !parsed.path.isNullOrBlank()) {
                    val file = File(parsed.path!!)
                    if (!file.exists()) {
                        throw IllegalStateException("Local audio file missing")
                    }
                    setDataSource(file.absolutePath)
                } else {
                    setDataSource(context, parsed)
                }
                isLooping = looping
                val clampedVol = volume.coerceIn(0.05f, 1f)
                setVolume(clampedVol, clampedVol)
                setOnCompletionListener {
                    if (!looping) {
                        stop()
                        onCompleted()
                    }
                }
                setOnErrorListener { _, _, _ ->
                    stop()
                    onAccessError()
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
            onAccessError()
            false
        }
    }

    fun stop() {
        try {
            mediaPlayer?.stop()
        } catch (_: Throwable) {
        }
        try {
            mediaPlayer?.release()
        } catch (_: Throwable) {
        }
        mediaPlayer = null
    }
}
