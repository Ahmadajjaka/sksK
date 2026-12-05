package com.example.feature.goals

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.i18n.LocalStrings
import com.example.core.time.DateTimeUtils
import com.example.data.local.entity.GoalEntity
import com.example.data.local.entity.GoalHorizon
import com.example.data.local.entity.TaskEntity
import com.example.data.local.entity.TaskStatus
import com.example.ui.MamoUiState
import com.example.ui.components.EmptyLuxuryState
import com.example.ui.components.GlassCard
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.theme.LocalMamoColors

@Composable
fun GoalsScreen(
    state: MamoUiState.Ready,
    onSaveGoal: (GoalEntity) -> Unit,
    onDeleteGoal: (GoalEntity) -> Unit
) {
    val strings = LocalStrings.current
    val mamo = LocalMamoColors.current

    var selectedHorizon by remember { mutableStateOf<String?>(null) }
    var editingGoal by remember { mutableStateOf<GoalEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }

    val filtered = remember(state.goals, selectedHorizon) {
        if (selectedHorizon == null) state.goals else state.goals.filter { it.horizon == selectedHorizon }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(strings.moduleGoals, style = MaterialTheme.typography.headlineMedium, color = mamo.textPrimary)
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedHorizon == null,
                    onClick = { selectedHorizon = null },
                    label = { Text(strings.allFilter) }
                )
                listOf(
                    GoalHorizon.DAILY.name to strings.horizonDaily,
                    GoalHorizon.WEEKLY.name to strings.horizonWeekly,
                    GoalHorizon.MONTHLY.name to strings.horizonMonthly,
                    GoalHorizon.YEARLY.name to strings.horizonYearly
                ).forEach { (key, label) ->
                    FilterChip(
                        selected = selectedHorizon == key,
                        onClick = { selectedHorizon = if (selectedHorizon == key) null else key },
                        label = { Text(label) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (filtered.isEmpty()) {
                EmptyLuxuryState(
                    icon = Icons.Default.Flag,
                    title = strings.moduleGoals,
                    subtitle = strings.addGoal
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filtered, key = { it.id }) { goal ->
                        val linkedIds = goal.linkedTaskIdsCsv.split(",").mapNotNull { it.trim().toLongOrNull() }
                        val linkedTasks = state.tasks.filter { linkedIds.contains(it.id) }
                        val computedProgress = if (linkedTasks.isNotEmpty()) {
                            (linkedTasks.count { it.status == TaskStatus.COMPLETED.name } * 100) / linkedTasks.size
                        } else {
                            goal.progressPercent
                        }

                        GlassCard(
                            cornerRadius = 20.dp,
                            onClick = {
                                editingGoal = goal
                                showEditor = true
                            }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(goal.title, style = MaterialTheme.typography.titleMedium, color = mamo.textPrimary)
                                    if (goal.description.isNotBlank()) {
                                        Text(goal.description, style = MaterialTheme.typography.bodyMedium, color = mamo.textSecondary)
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "${horizonLabel(goal.horizon, strings)} • ${DateTimeUtils.formatShortDate(DateTimeUtils.startOfEpochDayMillis(goal.endDateEpochDay), strings.isArabic)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = mamo.goldAccent
                                    )
                                }
                                IconButton(onClick = { onDeleteGoal(goal) }) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = strings.delete, tint = mamo.textSecondary)
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(strings.progressLabel, style = MaterialTheme.typography.labelMedium, color = mamo.textSecondary)
                                Text("$computedProgress%", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = mamo.goldBright)
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { (computedProgress / 100f).coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = if (computedProgress >= 100) mamo.success else mamo.goldBright,
                                trackColor = mamo.glassBorder.copy(alpha = 0.2f)
                            )
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                editingGoal = null
                showEditor = true
            },
            containerColor = mamo.goldBright,
            contentColor = com.example.ui.theme.DarkNavy,
            shape = CircleShape,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("add_goal_fab")
        ) {
            Icon(Icons.Default.Add, contentDescription = strings.addGoal)
        }
    }

    if (showEditor) {
        GoalEditorDialog(
            initial = editingGoal,
            tasks = state.tasks,
            onDismiss = { showEditor = false },
            onSave = { goal ->
                onSaveGoal(goal)
                showEditor = false
            }
        )
    }
}

@Composable
private fun GoalEditorDialog(
    initial: GoalEntity?,
    tasks: List<TaskEntity>,
    onDismiss: () -> Unit,
    onSave: (GoalEntity) -> Unit
) {
    val strings = LocalStrings.current
    val mamo = LocalMamoColors.current

    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var description by remember { mutableStateOf(initial?.description.orEmpty()) }
    var horizon by remember { mutableStateOf(initial?.horizon ?: GoalHorizon.MONTHLY.name) }
    var progress by remember { mutableFloatStateOf((initial?.progressPercent ?: 0).toFloat()) }
    var selectedTaskIds by remember {
        mutableStateOf(
            initial?.linkedTaskIdsCsv?.split(",")?.mapNotNull { it.trim().toLongOrNull() }?.toSet() ?: emptySet()
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.addGoal, color = mamo.goldBright) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(strings.goalTitle) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(strings.taskDescription) },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        GoalHorizon.DAILY.name to strings.horizonDaily,
                        GoalHorizon.WEEKLY.name to strings.horizonWeekly,
                        GoalHorizon.MONTHLY.name to strings.horizonMonthly,
                        GoalHorizon.YEARLY.name to strings.horizonYearly
                    ).forEach { (key, label) ->
                        FilterChip(
                            selected = horizon == key,
                            onClick = { horizon = key },
                            label = { Text(label) }
                        )
                    }
                }
                Text("${strings.progressLabel}: ${progress.toInt()}%", color = mamo.goldBright)
                Slider(
                    value = progress,
                    onValueChange = { progress = it },
                    valueRange = 0f..100f
                )
                if (tasks.isNotEmpty()) {
                    Text(strings.linkedTaskLabel, style = MaterialTheme.typography.labelMedium, color = mamo.textSecondary)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        tasks.take(6).forEach { task ->
                            val picked = selectedTaskIds.contains(task.id)
                            FilterChip(
                                selected = picked,
                                onClick = {
                                    selectedTaskIds = if (picked) selectedTaskIds - task.id else selectedTaskIds + task.id
                                },
                                label = { Text(task.title, maxLines = 1) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            GoldPrimaryButton(
                text = strings.save,
                enabled = title.isNotBlank(),
                onClick = {
                    val today = DateTimeUtils.currentEpochDay()
                    val durationDays = when (horizon) {
                        GoalHorizon.DAILY.name -> 1L
                        GoalHorizon.WEEKLY.name -> 7L
                        GoalHorizon.YEARLY.name -> 365L
                        else -> 30L
                    }
                    onSave(
                        (initial ?: GoalEntity(
                            title = title,
                            startDateEpochDay = today,
                            endDateEpochDay = today + durationDays
                        )).copy(
                            title = title.trim(),
                            description = description.trim(),
                            horizon = horizon,
                            progressPercent = progress.toInt(),
                            status = if (progress.toInt() >= 100) "COMPLETED" else "ACTIVE",
                            linkedTaskIdsCsv = selectedTaskIds.joinToString(",")
                        )
                    )
                }
            )
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } }
    )
}

private fun horizonLabel(horizon: String, strings: com.example.core.i18n.AppStrings): String = when (horizon) {
    GoalHorizon.DAILY.name -> strings.horizonDaily
    GoalHorizon.WEEKLY.name -> strings.horizonWeekly
    GoalHorizon.YEARLY.name -> strings.horizonYearly
    else -> strings.horizonMonthly
}
