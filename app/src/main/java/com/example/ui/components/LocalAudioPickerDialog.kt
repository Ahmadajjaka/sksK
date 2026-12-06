package com.example.ui.components

import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.IntentCompat
import com.example.core.audio.LocalAudioStorage
import com.example.core.i18n.LocalStrings
import com.example.ui.theme.LocalMamoColors
import kotlinx.coroutines.launch

@Composable
fun rememberLocalAudioPickerController(
    slotPrefix: String,
    onBeforeExternalPicker: () -> Unit,
    onAudioImported: (storedPath: String, displayName: String) -> Unit,
    onMessage: (String) -> Unit
): LocalAudioPickerController {
    val context = LocalContext.current
    val strings = LocalStrings.current
    val scope = rememberCoroutineScope()

    var showDialog by remember { mutableStateOf(false) }
    var isImporting by remember { mutableStateOf(false) }

    fun handlePickedUri(uri: Uri?) {
        if (uri == null) return
        try {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (_: Throwable) {
        }
        isImporting = true
        scope.launch {
            val result = LocalAudioStorage.importAudioFromUri(
                context = context,
                uri = uri,
                slotPrefix = slotPrefix
            )
            isImporting = false
            if (result.isSuccess) {
                onAudioImported(result.storedPath, result.displayName)
                onMessage(strings.audioImportedSuccess)
                showDialog = false
            } else {
                onMessage(strings.audioImportFailed)
            }
        }
    }

    val openDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri -> handlePickedUri(uri) }
    )

    val getContentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
        onResult = { uri -> handlePickedUri(uri) }
    )

    val ringtoneLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
        onResult = { activityResult ->
            val data = activityResult.data ?: return@rememberLauncherForActivityResult
            val pickedUri = IntentCompat.getParcelableExtra(
                data,
                RingtoneManager.EXTRA_RINGTONE_PICKED_URI,
                Uri::class.java
            )
            handlePickedUri(pickedUri)
        }
    )

    fun launchSafeDocumentPicker() {
        onBeforeExternalPicker()
        try {
            openDocLauncher.launch(arrayOf("audio/*"))
            return
        } catch (_: Throwable) {
        }
        try {
            openDocLauncher.launch(arrayOf("*/*"))
            return
        } catch (_: Throwable) {
        }
        try {
            getContentLauncher.launch("audio/*")
            return
        } catch (_: Throwable) {
        }
        onMessage(strings.noAudioPickerAvailable)
    }

    fun launchSafeRingtonePicker() {
        onBeforeExternalPicker()
        try {
            val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, strings.pickSystemRingtoneBtn)
            }
            ringtoneLauncher.launch(intent)
        } catch (_: Throwable) {
            onMessage(strings.noAudioPickerAvailable)
        }
    }

    if (showDialog) {
        val mamo = LocalMamoColors.current
        AlertDialog(
            onDismissRequest = { if (!isImporting) showDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Default.AudioFile,
                    contentDescription = null,
                    tint = mamo.goldBright
                )
            },
            title = {
                Text(
                    text = strings.storageAccessTitle,
                    color = mamo.goldBright
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = strings.storageAccessBody,
                        style = MaterialTheme.typography.bodyMedium,
                        color = mamo.textPrimary
                    )
                    if (isImporting) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                color = mamo.goldBright,
                                strokeWidth = 2.5.dp
                            )
                        }
                    } else {
                        GoldPrimaryButton(
                            text = strings.pickFromDeviceStorageBtn,
                            icon = Icons.Default.FolderOpen,
                            onClick = { launchSafeDocumentPicker() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pick_storage_audio_btn")
                        )
                        OutlinedButton(
                            onClick = { launchSafeRingtonePicker() },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("pick_ringtone_audio_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.NotificationsActive,
                                contentDescription = null,
                                tint = mamo.goldBright
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.pickSystemRingtoneBtn)
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(
                    enabled = !isImporting,
                    onClick = { showDialog = false }
                ) {
                    Text(strings.cancel)
                }
            }
        )
    }

    return remember {
        LocalAudioPickerController(
            openPrompt = { showDialog = true }
        )
    }
}

class LocalAudioPickerController(
    val openPrompt: () -> Unit
)
