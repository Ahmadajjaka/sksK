package com.example.feature.sounds

import android.media.AudioAttributes
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.audio.LocalAudioStorage
import com.example.core.audio.LocalMediaPlayerManager
import com.example.core.audio.ProceduralSoundEngine
import com.example.core.i18n.LocalStrings
import com.example.data.local.entity.MusicSettingsEntity
import com.example.data.local.entity.SettingsEntity
import com.example.ui.MamoUiState
import com.example.ui.components.GlassCard
import com.example.ui.components.rememberLocalAudioPickerController
import com.example.ui.theme.LocalMamoColors

@Composable
fun SoundsScreen(
    state: MamoUiState.Ready,
    mediaPlayer: LocalMediaPlayerManager,
    onUpdateMusic: ((MusicSettingsEntity) -> MusicSettingsEntity) -> Unit,
    onUpdateSettings: ((SettingsEntity) -> SettingsEntity) -> Unit,
    onBanner: (String) -> Unit,
    onBeforeExternalPicker: () -> Unit = {}
) {
    val context = LocalContext.current
    val strings = LocalStrings.current
    val mamo = LocalMamoColors.current

    var isPlayingPreview by remember { mutableStateOf(false) }

    val welcomePicker = rememberLocalAudioPickerController(
        slotPrefix = "welcome",
        onBeforeExternalPicker = onBeforeExternalPicker,
        onAudioImported = { storedPath, _ ->
            LocalAudioStorage.deleteManagedAudioIfOwned(context, state.musicSettings.welcomeAudioUri)
            onUpdateMusic { it.copy(welcomeAudioUri = storedPath, welcomeMusicEnabled = true) }
        },
        onMessage = onBanner
    )

    val alarmPicker = rememberLocalAudioPickerController(
        slotPrefix = "alarm",
        onBeforeExternalPicker = onBeforeExternalPicker,
        onAudioImported = { storedPath, _ ->
            LocalAudioStorage.deleteManagedAudioIfOwned(context, state.musicSettings.alarmAudioUri)
            onUpdateMusic { it.copy(alarmAudioUri = storedPath) }
        },
        onMessage = onBanner
    )

    val reminderPicker = rememberLocalAudioPickerController(
        slotPrefix = "reminder",
        onBeforeExternalPicker = onBeforeExternalPicker,
        onAudioImported = { storedPath, _ ->
            LocalAudioStorage.deleteManagedAudioIfOwned(context, state.musicSettings.reminderAudioUri)
            onUpdateMusic { it.copy(reminderAudioUri = storedPath) }
        },
        onMessage = onBanner
    )

    DisposableEffect(Unit) {
        onDispose { mediaPlayer.stop() }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("sounds_lazy_list"),
        contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(strings.moduleSounds, style = MaterialTheme.typography.headlineMedium, color = mamo.textPrimary)
        }

        item {
            GlassCard(cornerRadius = 20.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${strings.volumeLabel}: ${(state.musicSettings.masterVolume * 100).toInt()}%", color = mamo.textPrimary)
                    if (isPlayingPreview) {
                        TextButton(onClick = {
                            mediaPlayer.stop()
                            isPlayingPreview = false
                        }) {
                            Icon(Icons.Default.Stop, contentDescription = strings.stopSound)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.stopSound)
                        }
                    }
                }
                Slider(
                    value = state.musicSettings.masterVolume,
                    onValueChange = { v -> onUpdateMusic { it.copy(masterVolume = v) } },
                    valueRange = 0.1f..1f
                )
            }
        }

        item {
            GlassCard(cornerRadius = 20.dp) {
                Text(strings.alertDurationLabel, style = MaterialTheme.typography.titleMedium, color = mamo.goldBright)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(0, 15, 30, 60, 120).forEach { secs ->
                        val label = if (secs == 0) strings.untilDismissed else "$secs${strings.secondsUnit}"
                        FilterChip(
                            selected = state.settings.defaultAlertDurationSeconds == secs,
                            onClick = { onUpdateSettings { it.copy(defaultAlertDurationSeconds = secs) } },
                            label = { Text(label) },
                            modifier = Modifier.testTag("default_duration_${secs}")
                        )
                    }
                }
            }
        }

        item {
            SoundSlotCard(
                title = strings.welcomeMusicLabel,
                uri = state.musicSettings.welcomeAudioUri,
                defaultLabel = "Built-in Luxury Chime",
                enabledSwitch = state.musicSettings.welcomeMusicEnabled,
                onToggleSwitch = { checked -> onUpdateMusic { it.copy(welcomeMusicEnabled = checked) } },
                onPickFile = { welcomePicker.openPrompt() },
                onPreview = {
                    val uri = state.musicSettings.welcomeAudioUri
                    if (uri.isNullOrBlank()) {
                        ProceduralSoundEngine.playBuiltInTone(
                            "MIDNIGHT_CHORD",
                            state.musicSettings.masterVolume,
                            AudioAttributes.USAGE_MEDIA
                        )
                    } else {
                        val ok = mediaPlayer.playUri(
                            uriString = uri,
                            volume = state.musicSettings.masterVolume,
                            usage = AudioAttributes.USAGE_MEDIA,
                            onCompleted = { isPlayingPreview = false },
                            onAccessError = {
                                isPlayingPreview = false
                                onBanner(strings.fileAccessLostWarning)
                                onUpdateMusic { it.copy(welcomeAudioUri = null) }
                            }
                        )
                        isPlayingPreview = ok
                    }
                },
                onClear = {
                    LocalAudioStorage.deleteManagedAudioIfOwned(context, state.musicSettings.welcomeAudioUri)
                    onUpdateMusic { it.copy(welcomeAudioUri = null, welcomeMusicEnabled = false) }
                },
                pickButtonTag = "pick_welcome_music_btn"
            )
        }

        item {
            SoundSlotCard(
                title = strings.alarmSoundLabel,
                uri = state.musicSettings.alarmAudioUri,
                defaultLabel = strings.systemDefaultAlarmTone,
                enabledSwitch = null,
                onToggleSwitch = {},
                onPickFile = { alarmPicker.openPrompt() },
                onPreview = {
                    val uri = state.musicSettings.alarmAudioUri
                    if (uri.isNullOrBlank()) {
                        ProceduralSoundEngine.playBuiltInTone(
                            "ROYAL_CHIME",
                            state.musicSettings.masterVolume,
                            AudioAttributes.USAGE_ALARM
                        )
                    } else {
                        val ok = mediaPlayer.playUri(
                            uriString = uri,
                            volume = state.musicSettings.masterVolume,
                            usage = AudioAttributes.USAGE_ALARM,
                            onCompleted = { isPlayingPreview = false },
                            onAccessError = {
                                isPlayingPreview = false
                                onBanner(strings.fileAccessLostWarning)
                                onUpdateMusic { it.copy(alarmAudioUri = null) }
                            }
                        )
                        isPlayingPreview = ok
                    }
                },
                onClear = {
                    LocalAudioStorage.deleteManagedAudioIfOwned(context, state.musicSettings.alarmAudioUri)
                    onUpdateMusic { it.copy(alarmAudioUri = null) }
                },
                pickButtonTag = "pick_alarm_music_btn"
            )
        }

        item {
            SoundSlotCard(
                title = strings.reminderSoundLabel,
                uri = state.musicSettings.reminderAudioUri,
                defaultLabel = strings.systemDefaultAlarmTone,
                enabledSwitch = null,
                onToggleSwitch = {},
                onPickFile = { reminderPicker.openPrompt() },
                onPreview = {
                    val uri = state.musicSettings.reminderAudioUri
                    if (uri.isNullOrBlank()) {
                        ProceduralSoundEngine.playBuiltInTone(
                            "GENTLE_BELL",
                            state.musicSettings.masterVolume,
                            AudioAttributes.USAGE_ALARM
                        )
                    } else {
                        val ok = mediaPlayer.playUri(
                            uriString = uri,
                            volume = state.musicSettings.masterVolume,
                            usage = AudioAttributes.USAGE_ALARM,
                            onCompleted = { isPlayingPreview = false },
                            onAccessError = {
                                isPlayingPreview = false
                                onBanner(strings.fileAccessLostWarning)
                                onUpdateMusic { it.copy(reminderAudioUri = null) }
                            }
                        )
                        isPlayingPreview = ok
                    }
                },
                onClear = {
                    LocalAudioStorage.deleteManagedAudioIfOwned(context, state.musicSettings.reminderAudioUri)
                    onUpdateMusic { it.copy(reminderAudioUri = null) }
                },
                pickButtonTag = "pick_reminder_music_btn"
            )
        }
    }
}

@Composable
private fun SoundSlotCard(
    title: String,
    uri: String?,
    defaultLabel: String,
    enabledSwitch: Boolean?,
    onToggleSwitch: (Boolean) -> Unit,
    onPickFile: () -> Unit,
    onPreview: () -> Unit,
    onClear: () -> Unit,
    pickButtonTag: String
) {
    val strings = LocalStrings.current
    val mamo = LocalMamoColors.current
    val displayText = LocalAudioStorage.displayNameForStoredPath(uri) ?: defaultLabel

    GlassCard(cornerRadius = 20.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = mamo.goldBright)
            if (enabledSwitch != null) {
                Switch(checked = enabledSwitch, onCheckedChange = onToggleSwitch)
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = displayText,
            style = MaterialTheme.typography.bodyMedium,
            color = mamo.textSecondary
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = onPickFile,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag(pickButtonTag)
            ) {
                Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(strings.chooseAudioFile)
            }
            OutlinedButton(onClick = onPreview, shape = RoundedCornerShape(12.dp)) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(strings.previewSound)
            }
        }
        if (uri != null) {
            TextButton(onClick = onClear) {
                Text(strings.clearCustomSound, color = mamo.textSecondary)
            }
        }
    }
}
