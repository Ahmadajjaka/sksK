package com.example.feature.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.core.i18n.LocalStrings
import com.example.data.local.entity.SettingsEntity
import com.example.system.AlarmScheduler
import com.example.ui.MamoUiState
import com.example.ui.components.BotanicalLeafDivider
import com.example.ui.components.GlassCard
import com.example.ui.components.MyDayTopHeader
import com.example.ui.theme.LocalMamoColors

@Composable
fun SettingsScreen(
    state: MamoUiState.Ready,
    onUpdateSettings: ((SettingsEntity) -> SettingsEntity) -> Unit,
    onOpenSounds: () -> Unit,
    onOpenAlarms: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenSecurity: () -> Unit,
    onOpenHub: () -> Unit = {},
    onOpenVoice: () -> Unit = {},
    onBanner: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val strings = LocalStrings.current
    val mamo = LocalMamoColors.current

    var editingProfile by remember { mutableStateOf(false) }
    var userNameInput by remember(state.settings.userName) { mutableStateOf(state.settings.userName) }
    var showAboutDetails by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                MyDayTopHeader()
                Text(
                    text = strings.settingsTitle,
                    style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold),
                    color = mamo.textPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                BotanicalLeafDivider()
            }
        }

        // My Account Card (Mockup 8)
        item {
            GlassCard(cornerRadius = 24.dp, elevated = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(mamo.goldBright, mamo.ringSecondaryAccent)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = strings.myAccountLabel,
                            tint = mamo.primaryButtonFg,
                            modifier = Modifier.size(32.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.myAccountLabel,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = mamo.textPrimary
                        )
                        Text(
                            text = state.settings.userName.ifBlank { strings.namePlaceholder },
                            style = MaterialTheme.typography.bodyMedium,
                            color = mamo.textSecondary
                        )
                    }

                    IconButton(onClick = { editingProfile = !editingProfile }) {
                        Icon(
                            imageVector = if (editingProfile) Icons.Default.Check else Icons.Default.Edit,
                            contentDescription = strings.edit,
                            tint = mamo.goldBright
                        )
                    }
                }

                AnimatedVisibility(visible = editingProfile) {
                    Column {
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = userNameInput,
                            onValueChange = {
                                userNameInput = it
                                onUpdateSettings { s -> s.copy(userName = it.trim()) }
                            },
                            label = { Text(strings.yourNameLabel) },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        // Appearance Card (Mockup 8 row + Light Botanical / Dark Milky Way chips + Motion switch)
        item {
            GlassCard(cornerRadius = 22.dp, contentPadding = PaddingValues(16.dp)) {
                SettingsRowHeader(
                    icon = Icons.Outlined.WbSunny,
                    title = strings.appearanceTitle,
                    subtitle = if (state.settings.themeMode == "DARK") strings.darkLuxuryMode else strings.lightLuxuryMode,
                    isArabic = strings.isArabic
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = state.settings.themeMode == "LIGHT",
                        onClick = { onUpdateSettings { it.copy(themeMode = "LIGHT") } },
                        label = { Text(strings.lightLuxuryMode) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("theme_light_chip")
                    )
                    FilterChip(
                        selected = state.settings.themeMode == "DARK",
                        onClick = { onUpdateSettings { it.copy(themeMode = "DARK", galaxyMotionEnabled = true) } },
                        label = { Text(strings.darkLuxuryMode) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("theme_dark_chip")
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(strings.galaxyMotionLabel, style = MaterialTheme.typography.bodyMedium, color = mamo.textPrimary)
                    Switch(
                        checked = state.settings.galaxyMotionEnabled,
                        onCheckedChange = { enabled -> onUpdateSettings { it.copy(galaxyMotionEnabled = enabled) } },
                        modifier = Modifier.testTag("galaxy_motion_switch")
                    )
                }
            }
        }

        // Language Card (Mockup 8 row + Arabic RTL / English LTR)
        item {
            GlassCard(cornerRadius = 22.dp, contentPadding = PaddingValues(16.dp)) {
                SettingsRowHeader(
                    icon = Icons.Outlined.Language,
                    title = strings.languageLabel,
                    subtitle = if (state.settings.languageCode == "ar") "العربية (RTL)" else "English (LTR)",
                    isArabic = strings.isArabic
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = state.settings.languageCode == "ar",
                        onClick = { onUpdateSettings { it.copy(languageCode = "ar") } },
                        label = { Text("العربية (RTL)") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("lang_ar_chip")
                    )
                    FilterChip(
                        selected = state.settings.languageCode == "en",
                        onClick = { onUpdateSettings { it.copy(languageCode = "en") } },
                        label = { Text("English (LTR)") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("lang_en_chip")
                    )
                }
            }
        }

        // Notifications & Alarms + 5-Second Outside-App Test Notification (Mockup 8 + Mockup 3)
        item {
            GlassCard(
                cornerRadius = 22.dp,
                contentPadding = PaddingValues(16.dp),
                onClick = onOpenAlarms
            ) {
                SettingsRowHeader(
                    icon = Icons.Outlined.Notifications,
                    title = strings.notificationsSettingsTitle,
                    subtitle = "${strings.moduleAlarms} (${state.alarms.count { it.isEnabled }})",
                    isArabic = strings.isArabic
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = {
                        AlarmScheduler.scheduleTestNotificationIn5Seconds(
                            context = context,
                            title = if (strings.isArabic) "إنهاء التقرير" else "Finish Report",
                            message = strings.notifTimeToFinish
                        )
                        onBanner(strings.testBackgroundNotifScheduled)
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("test_outside_notification_btn")
                ) {
                    Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.testBackgroundNotifBtn)
                }
            }
        }

        // Backup Row (Mockup 8)
        item {
            GlassCard(
                cornerRadius = 22.dp,
                contentPadding = PaddingValues(16.dp),
                onClick = onOpenBackup
            ) {
                SettingsRowHeader(
                    icon = Icons.Outlined.CloudUpload,
                    title = strings.moduleBackup,
                    subtitle = "${state.backupHistory.size}",
                    isArabic = strings.isArabic
                )
            }
        }

        // Sounds & Offline Voice Briefings Row (Mockup 8)
        item {
            GlassCard(
                cornerRadius = 22.dp,
                contentPadding = PaddingValues(16.dp),
                onClick = onOpenSounds
            ) {
                SettingsRowHeader(
                    icon = Icons.Default.GraphicEq,
                    title = strings.audioSummarySettingsTitle,
                    subtitle = strings.moduleSounds,
                    isArabic = strings.isArabic
                )
                Spacer(modifier = Modifier.height(8.dp))
                TextButton(
                    onClick = onOpenVoice,
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Icon(Icons.Default.RecordVoiceOver, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.moduleVoice, color = mamo.goldBright)
                }
            }
        }

        // Privacy & Security Row (Mockup 8)
        item {
            GlassCard(
                cornerRadius = 22.dp,
                contentPadding = PaddingValues(16.dp),
                onClick = onOpenSecurity
            ) {
                SettingsRowHeader(
                    icon = Icons.Outlined.Shield,
                    title = strings.moduleSecurity,
                    subtitle = if (state.security.pinEnabled) "PIN ON" else "PIN OFF",
                    isArabic = strings.isArabic
                )
            }
        }

        // Extra Tools Hub Row (Notes, Habits, Goals, Reports PDF)
        item {
            GlassCard(
                cornerRadius = 22.dp,
                contentPadding = PaddingValues(16.dp),
                onClick = onOpenHub,
                modifier = Modifier.testTag("settings_open_hub_card")
            ) {
                SettingsRowHeader(
                    icon = Icons.Outlined.Widgets,
                    title = strings.moreToolsTitle,
                    subtitle = "${strings.moduleNotes} • ${strings.moduleHabits} • ${strings.moduleGoals} • ${strings.moduleReports}",
                    isArabic = strings.isArabic
                )
            }
        }

        // About App Row (Mockup 8)
        item {
            GlassCard(
                cornerRadius = 22.dp,
                contentPadding = PaddingValues(16.dp),
                onClick = { showAboutDetails = !showAboutDetails }
            ) {
                SettingsRowHeader(
                    icon = Icons.Outlined.Info,
                    title = strings.aboutAppTitle,
                    subtitle = "${BuildConfig.VERSION_NAME} • 100% Offline",
                    isArabic = strings.isArabic
                )
                AnimatedVisibility(visible = showAboutDetails) {
                    Column {
                        Spacer(modifier = Modifier.height(12.dp))
                        HorizontalDivider(color = mamo.glassBorder.copy(alpha = 0.4f))
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("${strings.fontScaleLabel}: ${String.format("%.2fx", state.settings.fontScale)}", color = mamo.textPrimary)
                        Slider(
                            value = state.settings.fontScale,
                            onValueChange = { scale -> onUpdateSettings { it.copy(fontScale = scale) } },
                            valueRange = 0.85f..1.30f
                        )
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
                            Text(strings.notificationsSettingsTitle, color = mamo.textPrimary)
                            Switch(
                                checked = state.settings.notificationsEnabled,
                                onCheckedChange = { enabled -> onUpdateSettings { it.copy(notificationsEnabled = enabled) } }
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(strings.privacyPolicyTitle, style = MaterialTheme.typography.titleSmall, color = mamo.goldBright)
                        Text(strings.privacyPolicyBody, style = MaterialTheme.typography.bodyMedium, color = mamo.textSecondary)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "${strings.navTasks}: ${state.tasks.size} • ${strings.moduleNotes}: ${state.notes.size} • ${strings.navCalendar}: ${state.events.size} • ${strings.moduleAlarms}: ${state.alarms.size}",
                            style = MaterialTheme.typography.labelMedium,
                            color = mamo.goldBright
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsRowHeader(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isArabic: Boolean
) {
    val mamo = LocalMamoColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(mamo.softMintBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(imageVector = icon, contentDescription = title, tint = mamo.goldBright, modifier = Modifier.size(22.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = mamo.textPrimary
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = mamo.textSecondary
                )
            }
        }
        Icon(
            imageVector = if (isArabic) Icons.AutoMirrored.Filled.KeyboardArrowLeft else Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = mamo.textSecondary
        )
    }
}
