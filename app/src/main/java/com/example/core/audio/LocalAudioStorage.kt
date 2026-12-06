package com.example.core.audio

import android.content.Context
import android.media.MediaPlayer
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

data class ImportedAudioResult(
    val storedPath: String,
    val displayName: String,
    val isSuccess: Boolean,
    val errorReason: String? = null
)

object LocalAudioStorage {

    private const val AUDIO_DIR_NAME = "custom_audio"
    private const val MAX_AUDIO_BYTES = 50L * 1024L * 1024L // 50 MB safe limit
    private const val NAME_SEPARATOR = "__"

    suspend fun importAudioFromUri(
        context: Context,
        uri: Uri,
        slotPrefix: String
    ): ImportedAudioResult = withContext(Dispatchers.IO) {
        val rawName = resolveDisplayName(context, uri)
        val safeName = sanitizeFilename(rawName)
        val audioDir = File(context.filesDir, AUDIO_DIR_NAME).apply {
            if (!exists()) mkdirs()
        }
        val destFile = File(audioDir, "${slotPrefix}_${System.currentTimeMillis()}$NAME_SEPARATOR$safeName")

        try {
            val stream = context.contentResolver.openInputStream(uri)
            if (stream != null) {
                var totalBytes = 0L
                stream.use { input ->
                    FileOutputStream(destFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            totalBytes += read
                            if (totalBytes > MAX_AUDIO_BYTES) {
                                break
                            }
                            output.write(buffer, 0, read)
                        }
                    }
                }
                if (totalBytes <= 0L || totalBytes > MAX_AUDIO_BYTES) {
                    destFile.delete()
                    return@withContext ImportedAudioResult(
                        storedPath = "",
                        displayName = rawName,
                        isSuccess = false,
                        errorReason = "invalid_size"
                    )
                }
                if (!validatePlayableFile(destFile)) {
                    destFile.delete()
                    return@withContext ImportedAudioResult(
                        storedPath = "",
                        displayName = rawName,
                        isSuccess = false,
                        errorReason = "unplayable_audio"
                    )
                }
                return@withContext ImportedAudioResult(
                    storedPath = Uri.fromFile(destFile).toString(),
                    displayName = rawName,
                    isSuccess = true
                )
            } else {
                // Non-streamable system ringtone URIs (e.g. content://settings/system/alarm_alert)
                val playable = validatePlayableUri(context, uri)
                if (playable) {
                    return@withContext ImportedAudioResult(
                        storedPath = uri.toString(),
                        displayName = rawName,
                        isSuccess = true
                    )
                }
                return@withContext ImportedAudioResult(
                    storedPath = "",
                    displayName = rawName,
                    isSuccess = false,
                    errorReason = "open_stream_null"
                )
            }
        } catch (t: Throwable) {
            if (destFile.exists()) destFile.delete()
            return@withContext ImportedAudioResult(
                storedPath = "",
                displayName = rawName,
                isSuccess = false,
                errorReason = t.message
            )
        }
    }

    fun deleteManagedAudioIfOwned(context: Context, uriString: String?) {
        if (uriString.isNullOrBlank()) return
        try {
            val parsed = Uri.parse(uriString)
            if (parsed.scheme == "file") {
                val path = parsed.path ?: return
                val file = File(path)
                val ownedDir = File(context.filesDir, AUDIO_DIR_NAME)
                if (file.canonicalPath.startsWith(ownedDir.canonicalPath) && file.exists()) {
                    file.delete()
                }
            }
        } catch (_: Throwable) {
        }
    }

    fun displayNameForStoredPath(uriString: String?): String? {
        if (uriString.isNullOrBlank()) return null
        val tail = uriString.substringAfterLast('/')
        return if (tail.contains(NAME_SEPARATOR)) {
            tail.substringAfter(NAME_SEPARATOR).ifBlank { tail }
        } else {
            Uri.decode(tail).substringAfterLast('/').ifBlank { tail }
        }
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String {
        try {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val name = cursor.getString(idx)
                        if (!name.isNullOrBlank()) return name
                    }
                }
            }
        } catch (_: Throwable) {
        }
        val segment = uri.lastPathSegment?.substringAfterLast('/')
        return if (!segment.isNullOrBlank()) segment else "custom_audio.mp3"
    }

    private fun sanitizeFilename(raw: String): String {
        val cleaned = raw
            .replace(Regex("[\\\\/:*?\"<>|\\s]+"), "_")
            .trim('_')
            .take(48)
        return if (cleaned.isBlank()) "track.mp3" else cleaned
    }

    private fun validatePlayableFile(file: File): Boolean {
        val player = MediaPlayer()
        return try {
            player.setDataSource(file.absolutePath)
            player.prepare()
            true
        } catch (_: Throwable) {
            false
        } finally {
            try {
                player.release()
            } catch (_: Throwable) {
            }
        }
    }

    private fun validatePlayableUri(context: Context, uri: Uri): Boolean {
        val player = MediaPlayer()
        return try {
            player.setDataSource(context, uri)
            player.prepare()
            true
        } catch (_: Throwable) {
            false
        } finally {
            try {
                player.release()
            } catch (_: Throwable) {
            }
        }
    }
}
