package com.example.core.backup

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Base64
import com.example.core.security.SecurityCryptoManager
import com.example.data.local.MamoDatabase
import com.example.data.local.entity.BackupHistoryEntity
import com.example.data.local.entity.BackupPayload
import com.example.data.repository.MamoRepository
import com.example.system.SystemEventReceiver
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Serializable
data class MamoBackupEnvelope(
    val magic: String = "MAMO_LIFE_BACKUP_V1",
    val schemaVersion: Int,
    val createdAtUtc: Long,
    val encrypted: Boolean,
    val checksumSha256: String,
    val payloadBase64: String
)

sealed class BackupOperationResult {
    data class Success(val entry: BackupHistoryEntity) : BackupOperationResult()
    data class Error(val reason: String) : BackupOperationResult()
}

sealed class RestoreOperationResult {
    data class Success(val restoredAtUtc: Long) : RestoreOperationResult()
    data class Error(val reason: String) : RestoreOperationResult()
}

object BackupManager {

    private const val MAX_LOCAL_BACKUPS = 10
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    fun getLocalBackupDir(context: Context): File {
        return File(context.filesDir, "backups").apply { mkdirs() }
    }

    suspend fun createBackup(
        context: Context,
        repo: MamoRepository,
        encryptionPassword: String? = null,
        customTreeUriString: String? = null,
        prefix: String = "mamo_backup"
    ): BackupOperationResult {
        return try {
            val payload = repo.exportSnapshotPayload()
            val payloadBytes = json.encodeToString(payload).toByteArray(Charsets.UTF_8)
            val checksum = SecurityCryptoManager.sha256Hex(payloadBytes)
            val isEncrypted = !encryptionPassword.isNullOrBlank()
            val finalBytes = if (isEncrypted) {
                SecurityCryptoManager.encryptWithPassword(payloadBytes, encryptionPassword!!)
            } else {
                payloadBytes
            }

            val envelope = MamoBackupEnvelope(
                schemaVersion = MamoDatabase.SCHEMA_VERSION,
                createdAtUtc = System.currentTimeMillis(),
                encrypted = isEncrypted,
                checksumSha256 = checksum,
                payloadBase64 = Base64.encodeToString(finalBytes, Base64.NO_WRAP)
            )
            val envelopeBytes = json.encodeToString(envelope).toByteArray(Charsets.UTF_8)

            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.ENGLISH).format(Date())
            val ext = if (isEncrypted) "mamolife.enc" else "mamolife.json"
            val fileName = "${prefix}_$stamp.$ext"

            val localFile = File(getLocalBackupDir(context), fileName)
            localFile.writeBytes(envelopeBytes)
            trimOldBackups(getLocalBackupDir(context))

            var destinationUri = localFile.absolutePath
            if (!customTreeUriString.isNullOrBlank()) {
                writeToSafTree(context, Uri.parse(customTreeUriString), fileName, envelopeBytes)?.let { safUri ->
                    destinationUri = safUri.toString()
                }
            }

            val entry = BackupHistoryEntity(
                createdAtUtc = System.currentTimeMillis(),
                fileName = fileName,
                destinationUri = destinationUri,
                sizeBytes = envelopeBytes.size.toLong(),
                isEncrypted = isEncrypted,
                checksumSha256 = checksum,
                schemaVersion = MamoDatabase.SCHEMA_VERSION,
                status = "VERIFIED"
            )
            repo.recordBackupHistory(entry)
            BackupOperationResult.Success(entry)
        } catch (e: Exception) {
            BackupOperationResult.Error(e.message ?: "Backup failed")
        }
    }

    suspend fun restoreFromBytes(
        context: Context,
        repo: MamoRepository,
        rawBytes: ByteArray,
        password: String? = null
    ): RestoreOperationResult {
        return try {
            val envelope = json.decodeFromString<MamoBackupEnvelope>(rawBytes.toString(Charsets.UTF_8))
            if (envelope.magic != "MAMO_LIFE_BACKUP_V1") {
                return RestoreOperationResult.Error("Invalid backup header")
            }
            if (envelope.schemaVersion > MamoDatabase.SCHEMA_VERSION) {
                return RestoreOperationResult.Error("Incompatible newer database schema version ${envelope.schemaVersion}")
            }

            val decodedBytes = Base64.decode(envelope.payloadBase64, Base64.NO_WRAP)
            val plainPayloadBytes = if (envelope.encrypted) {
                if (password.isNullOrBlank()) {
                    return RestoreOperationResult.Error("Password required for encrypted backup")
                }
                SecurityCryptoManager.decryptWithPassword(decodedBytes, password)
            } else {
                decodedBytes
            }

            val actualChecksum = SecurityCryptoManager.sha256Hex(plainPayloadBytes)
            if (!actualChecksum.equals(envelope.checksumSha256, ignoreCase = true)) {
                return RestoreOperationResult.Error("Backup checksum verification failed")
            }

            val payload = json.decodeFromString<BackupPayload>(plainPayloadBytes.toString(Charsets.UTF_8))

            // Safety snapshot before overwriting user database
            createBackup(context, repo, prefix = "pre_restore_safety")

            // Atomic transactional restore
            repo.restoreFromPayloadTransaction(payload)

            // Reschedule all alarms and reminders after restore
            SystemEventReceiver.rescheduleAll(context, repo)

            RestoreOperationResult.Success(System.currentTimeMillis())
        } catch (e: Exception) {
            RestoreOperationResult.Error(e.message ?: "Restore verification failed")
        }
    }

    suspend fun restoreFromUri(
        context: Context,
        repo: MamoRepository,
        uri: Uri,
        password: String? = null
    ): RestoreOperationResult {
        return try {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return RestoreOperationResult.Error("Unable to open backup file")
            restoreFromBytes(context, repo, bytes, password)
        } catch (e: Exception) {
            RestoreOperationResult.Error(e.message ?: "Unable to read backup URI")
        }
    }

    suspend fun restoreFromLocalFile(
        context: Context,
        repo: MamoRepository,
        pathOrUri: String,
        password: String? = null
    ): RestoreOperationResult {
        return if (pathOrUri.startsWith("content://")) {
            restoreFromUri(context, repo, Uri.parse(pathOrUri), password)
        } else {
            val file = File(pathOrUri)
            if (!file.exists()) {
                RestoreOperationResult.Error("Backup file not found")
            } else {
                restoreFromBytes(context, repo, file.readBytes(), password)
            }
        }
    }

    private fun trimOldBackups(dir: File) {
        val files = dir.listFiles()?.sortedByDescending { it.lastModified() } ?: return
        if (files.size > MAX_LOCAL_BACKUPS) {
            files.drop(MAX_LOCAL_BACKUPS).forEach { it.delete() }
        }
    }

    private fun writeToSafTree(
        context: Context,
        treeUri: Uri,
        fileName: String,
        bytes: ByteArray
    ): Uri? {
        return try {
            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
            val createdUri = DocumentsContract.createDocument(
                context.contentResolver,
                parentDocUri,
                "application/octet-stream",
                fileName
            ) ?: return null
            context.contentResolver.openOutputStream(createdUri)?.use { out ->
                out.write(bytes)
                out.flush()
            }
            createdUri
        } catch (_: Exception) {
            null
        }
    }
}
