package com.example.feature.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.core.i18n.LocalStrings
import com.example.data.local.entity.SettingsEntity
import com.example.ui.MamoUiState
import com.example.ui.components.GlassCard
import com.example.ui.theme.LocalMamoColors

@Composable
fun SettingsScreen(
    state: MamoUiState.Ready,
    onUpdateSettings: ((SettingsEntity) -> SettingsEntity) -> Unit,
    onOpenSounds: () -> Unit,
    onOpenAlarms: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenSecurity: () -> Unit
) {
    val strings = LocalStrings.current
    val mamo = LocalMamoColors.current

    var userNameInput by remember(state.settings.userName) { mutableStateOf(state.settings.userName) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(strings.settingsTitle, style = MaterialTheme.typography.headlineMedium, color = mamo.textPrimary)
        }

        // User Profile Name
        item {
            GlassCard(cornerRadius = 18.dp) {
                OutlinedTextField(
                    value = userNameInput,
                    onValueChange = {
                        userNameInput = it
                        onUpdateSettings { s -> s.copy(userName = it.trim()) }
                    },
                    label = { Text(strings.yourNameLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Language Switch (Arabic RTL / English LTR)
        item {
            GlassCard(cornerRadius = 18.dp) {
                Text(strings.languageLabel, style = MaterialTheme.typography.titleMedium, color = mamo.goldBright)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilterChip(
                        selected = state.settings.languageCode == "ar",
                        onClick = { onUpdateSettings { it.copy(languageCode = "ar") } },
                        label = { Text("العربية (RTL)") },
                        modifier = Modifier.testTag("lang_ar_chip")
                    )
                    FilterChip(
                        selected = state.settings.languageCode == "en",
                        onClick = { onUpdateSettings { it.copy(languageCode = "en") } },
                        label = { Text("English (LTR)") },
                        modifier = Modifier.testTag("lang_en_chip")
                    )
                }
            }
        }

        // Theme Mode (Dark Luxury / Light Luxury)
        item {
            GlassCard(cornerRadius = 18.dp) {
                Text(strings.themeModeLabel, style = MaterialTheme.typography.titleMedium, color = mamo.goldBright)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilterChip(
                        selected = state.settings.themeMode == "DARK",
                        onClick = { onUpdateSettings { it.copy(themeMode = "DARK") } },
                        label = { Text(strings.darkLuxuryMode) },
                        modifier = Modifier.testTag("theme_dark_chip")
                    )
                    FilterChip(
                        selected = state.settings.themeMode == "LIGHT",
                        onClick = { onUpdateSettings { it.copy(themeMode = "LIGHT") } },
                        label = { Text(strings.lightLuxuryMode) },
                        modifier = Modifier.testTag("theme_light_chip")
                    )
                }
            }
        }

        // Font Scale & Splash Sound
        item {
            GlassCard(cornerRadius = 18.dp) {
                Text("${strings.fontScaleLabel}: ${String.format("%.2fx", state.settings.fontScale)}", color = mamo.textPrimary)
                Slider(
                    value = state.settings.fontScale,
                    onValueChange = { scale -> onUpdateSettings { it.copy(fontScale = scale) } },
                    valueRange = 0.85f..1.30f
                )
                HorizontalDivider(color = mamo.glassBorder.copy(alpha = 0.25f))
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(strings.splashSoundLabel, color = mamo.textPrimary)
                    Switch(
                        checked = !state.settings.splashSoundMuted,
                        onCheckedChange = { enabled -> onUpdateSettings { it.copy(splashSoundMuted = !enabled) } }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(strings.navCalendar, color = mamo.textPrimary)
                    Switch(
                        checked = state.settings.notificationsEnabled,
                        onCheckedChange = { enabled -> onUpdateSettings { it.copy(notificationsEnabled = enabled) } }
                    )
                }
            }
        }

        // Quick Module Shortcuts
        item {
            GlassCard(cornerRadius = 18.dp) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onOpenSounds, modifier = Modifier.weight(1f)) { Text(strings.moduleSounds) }
                    OutlinedButton(onClick = onOpenAlarms, modifier = Modifier.weight(1f)) { Text(strings.moduleAlarms) }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onOpenBackup, modifier = Modifier.weight(1f)) { Text(strings.moduleBackup) }
                    OutlinedButton(onClick = onOpenSecurity, modifier = Modifier.weight(1f)) { Text(strings.moduleSecurity) }
                }
            }
        }

        // Local Database Summary
        item {
            GlassCard(cornerRadius = 18.dp) {
                Text(strings.databaseStatsTitle, style = MaterialTheme.typography.titleMedium, color = mamo.goldBright)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "${strings.navTasks}: ${state.tasks.size} • ${strings.moduleNotes}: ${state.notes.size} • ${strings.navCalendar}: ${state.events.size} • ${strings.moduleAlarms}: ${state.alarms.size} • ${strings.moduleHabits}: ${state.habits.size} • ${strings.moduleGoals}: ${state.goals.size}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = mamo.textSecondary
                )
            }
        }

        // Privacy Policy & Version
        item {
            GlassCard(cornerRadius = 18.dp) {
                Text(strings.privacyPolicyTitle, style = MaterialTheme.typography.titleMedium, color = mamo.goldBright)
                Spacer(modifier = Modifier.height(6.dp))
                Text(strings.privacyPolicyBody, style = MaterialTheme.typography.bodyMedium, color = mamo.textSecondary)
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "${strings.appVersionLabel}: ${BuildConfig.VERSION_NAME} (Offline Room v2)",
                    style = MaterialTheme.typography.labelMedium,
                    color = mamo.goldAccent
                )
            }
        }
    }
}
