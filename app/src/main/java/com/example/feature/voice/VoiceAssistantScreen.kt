package com.example.feature.voice

import android.content.Intent
import android.speech.tts.TextToSpeech
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.i18n.LocalStrings
import com.example.core.time.DateTimeUtils
import com.example.core.voice.OfflineVoiceAssistant
import com.example.data.local.entity.TaskStatus
import com.example.ui.MamoUiState
import com.example.ui.components.GlassCard
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.theme.LocalMamoColors

@Composable
fun VoiceAssistantScreen(
    state: MamoUiState.Ready,
    voiceAssistant: OfflineVoiceAssistant
) {
    val context = LocalContext.current
    val strings = LocalStrings.current
    val mamo = LocalMamoColors.current
    val ttsState by voiceAssistant.state.collectAsStateWithLifecycle()

    val isReadyForLanguage = if (strings.isArabic) ttsState.arabicOfflineAvailable else ttsState.englishOfflineAvailable

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(strings.voiceAssistantTitle, style = MaterialTheme.typography.headlineMedium, color = mamo.textPrimary)
        }

        // Engine & Offline Arabic Availability Card
        item {
            GlassCard(cornerRadius = 20.dp, elevated = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = (if (isReadyForLanguage) mamo.success else mamo.warning).copy(alpha = 0.16f),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (ttsState.isSpeaking) Icons.Default.GraphicEq else Icons.Default.RecordVoiceOver,
                                contentDescription = strings.voiceAssistantTitle,
                                tint = if (isReadyForLanguage) mamo.success else mamo.warning
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                !ttsState.isInitialized -> strings.voiceStatusChecking
                                strings.isArabic && ttsState.arabicOfflineAvailable -> strings.voiceArabicReady
                                strings.isArabic && !ttsState.arabicOfflineAvailable -> strings.voiceArabicMissing
                                else -> strings.voiceEnglishReady
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = mamo.textPrimary
                        )
                        if (ttsState.engineName.isNotBlank()) {
                            Text(
                                text = ttsState.engineName,
                                style = MaterialTheme.typography.labelMedium,
                                color = mamo.goldAccent
                            )
                        }
                    }
                }

                if (strings.isArabic && ttsState.isInitialized && !ttsState.arabicOfflineAvailable) {
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = {
                            try {
                                context.startActivity(
                                    Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                )
                            } catch (_: Exception) {
                                try {
                                    context.startActivity(
                                        Intent("com.android.settings.TTS_SETTINGS").apply {
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                    )
                                } catch (_: Exception) {
                                }
                            }
                        }
                    ) {
                        Text("TTS Settings")
                    }
                }
            }
        }

        // Test & Daily Briefing Controls
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GoldPrimaryButton(
                    text = strings.voiceReadSummaryBtn,
                    icon = Icons.Default.PlayArrow,
                    onClick = {
                        val briefing = voiceAssistant.buildDailyBriefing(
                            isArabic = strings.isArabic,
                            userName = state.settings.userName,
                            tasks = state.tasks,
                            events = state.events,
                            reminders = state.reminders
                        )
                        voiceAssistant.speak(briefing, strings.isArabic, state.musicSettings.masterVolume)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("voice_read_summary_btn")
                )

                OutlinedButton(
                    onClick = {
                        if (ttsState.isSpeaking) {
                            voiceAssistant.stop()
                        } else {
                            val testText = if (strings.isArabic) {
                                "مرحباً، هذا اختبار للصوت العربي المحلي في تطبيق ماي داي."
                            } else {
                                "Hello, this is a local offline voice test for My Day."
                            }
                            voiceAssistant.speak(testText, strings.isArabic, state.musicSettings.masterVolume)
                        }
                    },
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.height(50.dp)
                ) {
                    Icon(if (ttsState.isSpeaking) Icons.Default.Stop else Icons.Default.VolumeUp, contentDescription = strings.voiceTestBtn)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (ttsState.isSpeaking) strings.stopSound else strings.voiceTestBtn)
                }
            }
        }

        // Rate & Pitch Controls
        item {
            GlassCard(cornerRadius = 20.dp) {
                Text("${strings.speechRateLabel}: ${String.format("%.2fx", ttsState.speechRate)}", color = mamo.textPrimary)
                Slider(
                    value = ttsState.speechRate,
                    onValueChange = { voiceAssistant.setSpeechRate(it) },
                    valueRange = 0.6f..1.6f
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text("${strings.speechPitchLabel}: ${String.format("%.2fx", ttsState.speechPitch)}", color = mamo.textPrimary)
                Slider(
                    value = ttsState.speechPitch,
                    onValueChange = { voiceAssistant.setSpeechPitch(it) },
                    valueRange = 0.7f..1.5f
                )
            }
        }

        // Quick Offline Spoken Commands
        item {
            GlassCard(cornerRadius = 20.dp) {
                Text(strings.voiceCommandsTitle, style = MaterialTheme.typography.titleMedium, color = mamo.goldBright)
                Spacer(modifier = Modifier.height(10.dp))

                val pending = state.tasks.count { it.status != TaskStatus.COMPLETED.name }
                val completed = state.tasks.count { it.status == TaskStatus.COMPLETED.name }
                val overdue = state.tasks.count { it.status == TaskStatus.OVERDUE.name }
                val nextEvent = state.events.firstOrNull { it.startAtUtc > System.currentTimeMillis() }

                val commands = listOf(
                    strings.navToday to voiceAssistant.buildDailyBriefing(strings.isArabic, state.settings.userName, state.tasks, state.events, state.reminders),
                    strings.navTasks to if (strings.isArabic) {
                        "لديك $pending مهام متبقية، وأكملت $completed مهام."
                    } else {
                        "You have $pending remaining tasks and $completed completed tasks."
                    },
                    strings.upcomingEvents to if (nextEvent != null) {
                        val is24Hour = android.text.format.DateFormat.is24HourFormat(context)
                        if (strings.isArabic) {
                            "موعدك القادم ${nextEvent.title} الساعة ${DateTimeUtils.formatTime(nextEvent.startAtUtc, true, is24Hour)}"
                        } else {
                            "Your next event is ${nextEvent.title} at ${DateTimeUtils.formatTime(nextEvent.startAtUtc, false, is24Hour)}"
                        }
                    } else {
                        strings.noEventsToday
                    },
                    strings.statusOverdue to if (overdue > 0) {
                        if (strings.isArabic) "تنبيه، لديك $overdue مهام متأخرة." else "Alert, you have $overdue overdue tasks."
                    } else {
                        if (strings.isArabic) "أحسنت، لا توجد مهام متأخرة." else "Great job, you have no overdue tasks."
                    }
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    commands.forEach { (label, spoken) ->
                        Surface(
                            onClick = { voiceAssistant.speak(spoken, strings.isArabic, state.musicSettings.masterVolume) },
                            shape = RoundedCornerShape(14.dp),
                            color = mamo.glassSurfaceElevated,
                            border = BorderStroke(1.dp, mamo.glassBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(label, style = MaterialTheme.typography.titleMedium, color = mamo.textPrimary)
                                Icon(Icons.Default.PlayCircleOutline, contentDescription = label, tint = mamo.goldBright)
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(strings.voiceCommandNote, style = MaterialTheme.typography.labelMedium, color = mamo.textSecondary)
            }
        }
    }
}
