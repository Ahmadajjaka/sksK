package com.example.feature.backup

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.core.backup.BackupOperationResult
import com.example.core.backup.RestoreOperationResult
import com.example.core.i18n.LocalStrings
import com.example.core.time.DateTimeUtils
import com.example.data.local.entity.BackupHistoryEntity
import com.example.data.local.entity.SettingsEntity
import com.example.ui.MamoUiState
import com.example.ui.components.EmptyLuxuryState
import com.example.ui.components.GlassCard
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.theme.LocalMamoColors

@Composable
fun BackupScreen(
    state: MamoUiState.Ready,
    onCreateBackup: (password: String?, onDone: (BackupOperationResult) -> Unit) -> Unit,
    onRestoreHistory: (BackupHistoryEntity, String?, (RestoreOperationResult) -> Unit) -> Unit,
    onRestoreUri: (Uri, String?, (RestoreOperationResult) -> Unit) -> Unit,
    onUpdateSettings: ((SettingsEntity) -> SettingsEntity) -> Unit,
    onBanner: (String) -> Unit
) {
    val context = LocalContext.current
    val strings = LocalStrings.current
    val mamo = LocalMamoColors.current
    val is24Hour = android.text.format.DateFormat.is24HourFormat(context)

    var showEncryptDialog by remember { mutableStateOf(false) }
    var passwordInput by remember { mutableStateOf("") }
    var pendingRestoreEntry by remember { mutableStateOf<BackupHistoryEntity?>(null) }
    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }
    var showRestorePasswordDialog by remember { mutableStateOf(false) }

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
        onResult = { treeUri ->
            if (treeUri != null) {
                try {
                    context.contentResolver.takePersistableUriPermission(
                        treeUri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                    )
                } catch (_: Exception) {
                }
                onUpdateSettings { it.copy(backupTreeUri = treeUri.toString()) }
            }
        }
    )

    val backupFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri ->
            if (uri != null) {
                pendingRestoreUri = uri
                pendingRestoreEntry = null
                showRestorePasswordDialog = true
            }
        }
    )

    val latest = state.backupHistory.firstOrNull()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(strings.backupTitle, style = MaterialTheme.typography.headlineMedium, color = mamo.textPrimary)
        }

        item {
            GlassCard(cornerRadius = 20.dp, elevated = true) {
                Text(strings.lastBackupLabel, style = MaterialTheme.typography.labelLarge, color = mamo.goldBright)
                Spacer(modifier = Modifier.height(4.dp))
                if (latest == null) {
                    Text(strings.neverBackedUp, style = MaterialTheme.typography.bodyMedium, color = mamo.textSecondary)
                } else {
                    Text(
                        text = "${DateTimeUtils.formatDateHeader(latest.createdAtUtc, strings.isArabic)} • ${DateTimeUtils.formatTime(latest.createdAtUtc, strings.isArabic, is24Hour)}",
                        style = MaterialTheme.typography.titleMedium,
                        color = mamo.textPrimary
                    )
                    Text(
                        text = "${latest.fileName} • ${latest.sizeBytes / 1024 + 1} KB • SHA-256 ✓",
                        style = MaterialTheme.typography.labelMedium,
                        color = mamo.success
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(strings.backupScheduleNote, style = MaterialTheme.typography.labelMedium, color = mamo.textSecondary)
            }
        }

        // Actions
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                GoldPrimaryButton(
                    text = strings.backupNowBtn,
                    icon = Icons.Default.Backup,
                    onClick = {
                        onCreateBackup(null) { res ->
                            when (res) {
                                is BackupOperationResult.Success -> onBanner(strings.backupSuccessMsg)
                                is BackupOperationResult.Error -> onBanner(res.reason)
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("backup_now_button")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            passwordInput = ""
                            showEncryptDialog = true
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.EnhancedEncryption, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.exportEncryptedBtn)
                    }

                    OutlinedButton(
                        onClick = { backupFilePicker.launch(arrayOf("*/*")) },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.restoreBackupBtn)
                    }
                }

                OutlinedButton(
                    onClick = { folderPicker.launch(null) },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.CreateNewFolder, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        if (state.settings.backupTreeUri != null) "✓ ${strings.chooseBackupFolderBtn}"
                        else strings.chooseBackupFolderBtn
                    )
                }
            }
        }

        // Auto Backup Interval
        item {
            GlassCard(cornerRadius = 18.dp) {
                Text(strings.autoBackupIntervalLabel, style = MaterialTheme.typography.titleMedium, color = mamo.textPrimary)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(12, 24, 48, 72).forEach { hours ->
                        FilterChip(
                            selected = state.settings.backupIntervalHours == hours,
                            onClick = { onUpdateSettings { it.copy(backupIntervalHours = hours) } },
                            label = { Text("${hours}h") }
                        )
                    }
                }
            }
        }

        if (state.backupHistory.isEmpty()) {
            item {
                EmptyLuxuryState(
                    icon = Icons.Default.History,
                    title = strings.backupTitle,
                    subtitle = strings.neverBackedUp
                )
            }
        } else {
            items(state.backupHistory, key = { it.id }) { entry ->
                GlassCard(cornerRadius = 18.dp, contentPadding = PaddingValues(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(entry.fileName, style = MaterialTheme.typography.titleMedium, color = mamo.textPrimary)
                            Text(
                                text = "${DateTimeUtils.formatShortDate(entry.createdAtUtc, strings.isArabic)} ${DateTimeUtils.formatTime(entry.createdAtUtc, strings.isArabic, is24Hour)} • ${entry.sizeBytes / 1024 + 1} KB",
                                style = MaterialTheme.typography.labelMedium,
                                color = mamo.goldAccent
                            )
                        }
                        TextButton(onClick = {
                            if (entry.isEncrypted) {
                                pendingRestoreEntry = entry
                                pendingRestoreUri = null
                                passwordInput = ""
                                showRestorePasswordDialog = true
                            } else {
                                onRestoreHistory(entry, null) { res ->
                                    when (res) {
                                        is RestoreOperationResult.Success -> onBanner(strings.restoreSuccessMsg)
                                        is RestoreOperationResult.Error -> onBanner("${strings.restoreFailedMsg}: ${res.reason}")
                                    }
                                }
                            }
                        }) {
                            Text(strings.restoreBackupBtn)
                        }
                    }
                }
            }
        }
    }

    if (showEncryptDialog) {
        AlertDialog(
            onDismissRequest = { showEncryptDialog = false },
            title = { Text(strings.exportEncryptedBtn, color = mamo.goldBright) },
            text = {
                OutlinedTextField(
                    value = passwordInput,
                    onValueChange = { passwordInput = it },
                    label = { Text(strings.passwordLabel) },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                GoldPrimaryButton(
                    text = strings.save,
                    enabled = passwordInput.length >= 6,
                    onClick = {
                        showEncryptDialog = false
                        onCreateBackup(passwordInput) { res ->
                            when (res) {
                                is BackupOperationResult.Success -> onBanner(strings.backupSuccessMsg)
                                is BackupOperationResult.Error -> onBanner(res.reason)
                            }
                        }
                    }
                )
            },
            dismissButton = { TextButton(onClick = { showEncryptDialog = false }) { Text(strings.cancel) } }
        )
    }

    if (showRestorePasswordDialog) {
        AlertDialog(
            onDismissRequest = { showRestorePasswordDialog = false },
            title = { Text(strings.restoreBackupBtn, color = mamo.goldBright) },
            text = {
                OutlinedTextField(
                    value = passwordInput,
                    onValueChange = { passwordInput = it },
                    label = { Text(strings.passwordLabel) },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                GoldPrimaryButton(
                    text = strings.restoreBackupBtn,
                    onClick = {
                        showRestorePasswordDialog = false
                        val pwd = passwordInput.ifBlank { null }
                        val entry = pendingRestoreEntry
                        val uri = pendingRestoreUri
                        if (entry != null) {
                            onRestoreHistory(entry, pwd) { res ->
                                when (res) {
                                    is RestoreOperationResult.Success -> onBanner(strings.restoreSuccessMsg)
                                    is RestoreOperationResult.Error -> onBanner("${strings.restoreFailedMsg}: ${res.reason}")
                                }
                            }
                        } else if (uri != null) {
                            onRestoreUri(uri, pwd) { res ->
                                when (res) {
                                    is RestoreOperationResult.Success -> onBanner(strings.restoreSuccessMsg)
                                    is RestoreOperationResult.Error -> onBanner("${strings.restoreFailedMsg}: ${res.reason}")
                                }
                            }
                        }
                    }
                )
            },
            dismissButton = { TextButton(onClick = { showRestorePasswordDialog = false }) { Text(strings.cancel) } }
        )
    }
}
