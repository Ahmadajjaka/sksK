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
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

object ProceduralSoundEngine {

    private var splashJob: Job? = null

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

    fun playBuiltInTone(toneKey: String, volume: Float = 0.8f) {
        CoroutineScope(Dispatchers.Default).launch {
            try {
                val amp = (volume.coerceIn(0.1f, 1.0f) * 0.35).toDouble()
                when (toneKey) {
                    "GENTLE_BELL" -> playToneSequence(
                        listOf(
                            ToneNote(587.33, 280, amp),
                            ToneNote(880.0, 420, amp)
                        ),
                        AudioAttributes.USAGE_NOTIFICATION
                    )
                    "MIDNIGHT_CHORD" -> playChord(
                        listOf(220.0, 277.18, 329.63, 440.0),
                        800,
                        amp,
                        AudioAttributes.USAGE_ALARM
                    )
                    else -> playToneSequence(
                        listOf(
                            ToneNote(523.25, 220, amp),
                            ToneNote(659.25, 220, amp),
                            ToneNote(783.99, 460, amp)
                        ),
                        AudioAttributes.USAGE_ALARM
                    )
                }
            } catch (_: Exception) {
            }
        }
    }

    private data class ToneNote(val freqHz: Double, val durationMs: Int, val amplitude: Double)

    private fun playToneSequence(notes: List<ToneNote>, usage: Int) {
        for (note in notes) {
            writePcmSamples(
                durationMs = note.durationMs,
                usage = usage
            ) { t ->
                val env = exp(-t * 3.8) * (1.0 - exp(-t * 45.0))
                val fundamental = sin(2.0 * PI * note.freqHz * t)
                val harmonic = 0.28 * sin(2.0 * PI * note.freqHz * 2.0 * t)
                (fundamental + harmonic) * note.amplitude * env
            }
        }
    }

    private fun playChord(freqs: List<Double>, durationMs: Int, amplitude: Double, usage: Int) {
        writePcmSamples(durationMs, usage) { t ->
            val env = exp(-t * 2.4) * (1.0 - exp(-t * 35.0))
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

        track.write(buffer, 0, buffer.size)
        track.play()
        Thread.sleep(durationMs.toLong())
        track.stop()
        track.release()
    }
}

class LocalMediaPlayerManager(private val context: Context) {
    private var mediaPlayer: MediaPlayer? = null

    fun playUri(
        uriString: String?,
        volume: Float = 0.8f,
        looping: Boolean = false,
        onAccessError: () -> Unit = {}
    ): Boolean {
        stop()
        if (uriString.isNullOrBlank()) return false
        return try {
            val uri = Uri.parse(uriString)
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                setDataSource(context, uri)
                isLooping = looping
                setVolume(volume.coerceIn(0f, 1f), volume.coerceIn(0f, 1f))
                prepare()
                start()
            }
            mediaPlayer = player
            true
        } catch (_: Exception) {
            onAccessError()
            false
        }
    }

    fun stop() {
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {
        }
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null
    }
}
