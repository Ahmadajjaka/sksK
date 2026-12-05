package com.example.feature.hub

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.i18n.LocalStrings
import com.example.ui.MamoUiState
import com.example.ui.components.GlassCard
import com.example.ui.theme.LocalMamoColors

enum class HubDestination {
    NOTES, ALARMS, HABITS, GOALS, VOICE, SOUNDS, REPORTS, BACKUP, SECURITY, SETTINGS
}

private data class HubModuleItem(
    val destination: HubDestination,
    val title: String,
    val badge: String,
    val icon: ImageVector,
    val tag: String
)

@Composable
fun ModulesHubScreen(
    state: MamoUiState.Ready,
    onSelectModule: (HubDestination) -> Unit
) {
    val strings = LocalStrings.current
    val mamo = LocalMamoColors.current

    val modules = listOf(
        HubModuleItem(HubDestination.NOTES, strings.moduleNotes, "${state.notes.size}", Icons.Default.NoteAlt, "hub_notes"),
        HubModuleItem(HubDestination.ALARMS, strings.moduleAlarms, "${state.alarms.count { it.isEnabled }}", Icons.Default.Alarm, "hub_alarms"),
        HubModuleItem(HubDestination.HABITS, strings.moduleHabits, "${state.habits.size}", Icons.Default.LocalFireDepartment, "hub_habits"),
        HubModuleItem(HubDestination.GOALS, strings.moduleGoals, "${state.goals.size}", Icons.Default.Flag, "hub_goals"),
        HubModuleItem(HubDestination.VOICE, strings.moduleVoice, "TTS", Icons.Default.RecordVoiceOver, "hub_voice"),
        HubModuleItem(HubDestination.SOUNDS, strings.moduleSounds, "SAF", Icons.Default.MusicNote, "hub_sounds"),
        HubModuleItem(HubDestination.REPORTS, strings.moduleReports, "PDF", Icons.Default.Assessment, "hub_reports"),
        HubModuleItem(HubDestination.BACKUP, strings.moduleBackup, "${state.backupHistory.size}", Icons.Default.Backup, "hub_backup"),
        HubModuleItem(HubDestination.SECURITY, strings.moduleSecurity, if (state.security.pinEnabled) "PIN" else "OFF", Icons.Default.Security, "hub_security"),
        HubModuleItem(HubDestination.SETTINGS, strings.moduleSettings, if (strings.isArabic) "AR" else "EN", Icons.Default.Settings, "hub_settings")
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(8.dp))
        Text(strings.navHub, style = MaterialTheme.typography.headlineMedium, color = mamo.textPrimary)
        Text(strings.modulesHubSubtitle, style = MaterialTheme.typography.bodyMedium, color = mamo.textSecondary)
        Spacer(modifier = Modifier.height(14.dp))

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 152.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 96.dp)
        ) {
            items(modules, key = { it.destination.name }) { item ->
                GlassCard(
                    cornerRadius = 22.dp,
                    onClick = { onSelectModule(item.destination) },
                    modifier = Modifier.testTag(item.tag)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = item.title,
                            tint = mamo.goldBright,
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            text = item.badge,
                            style = MaterialTheme.typography.labelMedium,
                            color = mamo.goldAccent
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = mamo.textPrimary
                    )
                }
            }
        }
    }
}
