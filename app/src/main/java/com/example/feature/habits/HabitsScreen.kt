package com.example.feature.habits

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.i18n.LocalStrings
import com.example.core.time.DateTimeUtils
import com.example.data.local.entity.HabitEntity
import com.example.ui.MamoUiState
import com.example.ui.components.EmptyLuxuryState
import com.example.ui.components.GlassCard
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.components.MamoTimePickerDialog
import com.example.ui.components.TimePillButton
import com.example.ui.theme.LocalMamoColors

@Composable
fun HabitsScreen(
    state: MamoUiState.Ready,
    openEditorSignal: Int,
    onSaveHabit: (HabitEntity) -> Unit,
    onToggleHabitToday: (Long) -> Unit,
    onDeleteHabit: (HabitEntity) -> Unit
) {
    val strings = LocalStrings.current
    val mamo = LocalMamoColors.current

    var chartModeMonthly by remember { mutableStateOf(false) }
    var showEditor by remember { mutableStateOf(false) }
    var editingHabit by remember { mutableStateOf<HabitEntity?>(null) }

    LaunchedEffect(openEditorSignal) {
        if (openEditorSignal > 0) {
            editingHabit = null
            showEditor = true
        }
    }

    val today = DateTimeUtils.currentEpochDay()
    val todayCompletedIds = remember(state.habitRecords, today) {
        state.habitRecords.filter { it.epochDay == today && it.completed }.map { it.habitId }.toSet()
    }

    val chartValues = remember(state.habitRecords, state.habits, chartModeMonthly, today) {
        val window = if (chartModeMonthly) 30 else 7
        val activeCount = state.habits.count { it.isActive }.coerceAtLeast(1)
        (window - 1 downTo 0).map { offset ->
            val d = today - offset
            val done = state.habitRecords.count { it.epochDay == d && it.completed }
            (done.toFloat() / activeCount.toFloat()).coerceIn(0f, 1f)
        }
    }

    val presets = remember(strings.isArabic) {
        if (strings.isArabic) {
            listOf("القراءة", "الرياضة", "شرب الماء", "الدراسة", "النوم المبكر")
        } else {
            listOf("Reading", "Exercise", "Drink Water", "Study", "Early Sleep")
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(strings.moduleHabits, style = MaterialTheme.typography.headlineMedium, color = mamo.textPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = !chartModeMonthly,
                            onClick = { chartModeMonthly = false },
                            label = { Text(strings.weekView) }
                        )
                        FilterChip(
                            selected = chartModeMonthly,
                            onClick = { chartModeMonthly = true },
                            label = { Text(strings.monthView) }
                        )
                    }
                }
            }

            // Native Weekly / Monthly Habit Completion Chart
            item {
                GlassCard(cornerRadius = 22.dp) {
                    Text(
                        text = if (chartModeMonthly) "${strings.monthView} • ${strings.completionRate}" else "${strings.weekView} • ${strings.completionRate}",
                        style = MaterialTheme.typography.titleMedium,
                        color = mamo.goldBright
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp)
                    ) {
                        val count = chartValues.size.coerceAtLeast(1)
                        val gap = if (count > 10) 4.dp.toPx() else 10.dp.toPx()
                        val barW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(3f)
                        chartValues.forEachIndexed { idx, value ->
                            val barH = (size.height * 0.85f * value).coerceAtLeast(6.dp.toPx())
                            val x = idx * (barW + gap)
                            val y = size.height - barH
                            drawRoundRect(
                                color = mamo.glassBorder.copy(alpha = 0.22f),
                                topLeft = Offset(x, 0f),
                                size = Size(barW, size.height),
                                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                            )
                            drawRoundRect(
                                color = if (value >= 0.75f) mamo.success else mamo.goldBright,
                                topLeft = Offset(x, y),
                                size = Size(barW, barH),
                                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                            )
                        }
                    }
                }
            }

            // One-tap Habit Preset Templates
            item {
                Text(strings.presetHabitsTitle, style = MaterialTheme.typography.labelLarge, color = mamo.textSecondary)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    presets.forEach { preset ->
                        AssistChip(
                            onClick = { onSaveHabit(HabitEntity(title = preset)) },
                            label = { Text("+ $preset") }
                        )
                    }
                }
            }

            if (state.habits.isEmpty()) {
                item {
                    EmptyLuxuryState(
                        icon = Icons.Default.LocalFireDepartment,
                        title = strings.moduleHabits,
                        subtitle = strings.presetHabitsTitle
                    )
                }
            } else {
                items(state.habits, key = { it.id }) { habit ->
                    val doneToday = todayCompletedIds.contains(habit.id)
                    GlassCard(
                        cornerRadius = 20.dp,
                        elevated = doneToday,
                        onClick = { onToggleHabitToday(habit.id) },
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { onToggleHabitToday(habit.id) }) {
                                Icon(
                                    imageVector = if (doneToday) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                    contentDescription = habit.title,
                                    tint = if (doneToday) mamo.success else mamo.goldAccent,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(habit.title, style = MaterialTheme.typography.titleMedium, color = mamo.textPrimary)
                                Text(
                                    text = "${strings.streakLabel}: ${habit.currentStreak} ${strings.daysUnit} • ${strings.bestStreakLabel}: ${habit.bestStreak}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = mamo.goldAccent
                                )
                                Text(
                                    text = "${strings.weeklyTargetLabel}: ${habit.weeklyTarget} ${strings.daysUnit}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = mamo.textSecondary
                                )
                            }
                            IconButton(onClick = {
                                editingHabit = habit
                                showEditor = true
                            }) {
                                Icon(Icons.Default.Edit, contentDescription = strings.edit, tint = mamo.textSecondary)
                            }
                            IconButton(onClick = { onDeleteHabit(habit) }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = strings.delete, tint = mamo.textSecondary)
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                editingHabit = null
                showEditor = true
            },
            containerColor = mamo.goldBright,
            contentColor = com.example.ui.theme.DarkNavy,
            shape = CircleShape,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("add_habit_fab")
        ) {
            Icon(Icons.Default.Add, contentDescription = strings.addHabit)
        }
    }

    if (showEditor) {
        HabitEditorDialog(
            initial = editingHabit,
            onDismiss = { showEditor = false },
            onSave = { habit ->
                onSaveHabit(habit)
                showEditor = false
            }
        )
    }
}

@Composable
fun HabitEditorDialog(
    initial: HabitEntity?,
    onDismiss: () -> Unit,
    onSave: (HabitEntity) -> Unit
) {
    val strings = LocalStrings.current
    val mamo = LocalMamoColors.current

    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var weeklyTarget by remember { mutableIntStateOf(initial?.weeklyTarget ?: 5) }
    val initMins = initial?.preferredTimeMinutes ?: 480
    var preferredHour by remember { mutableIntStateOf(initMins / 60) }
    var preferredMinute by remember { mutableIntStateOf(initMins % 60) }
    var showTimePicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.addHabit, color = mamo.goldBright) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(strings.habitTitle) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${strings.weeklyTargetLabel}: $weeklyTarget", color = mamo.textPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { weeklyTarget = (weeklyTarget - 1).coerceAtLeast(1) }) { Text("-") }
                        OutlinedButton(onClick = { weeklyTarget = (weeklyTarget + 1).coerceAtMost(7) }) { Text("+") }
                    }
                }
                TimePillButton(
                    hour = preferredHour,
                    minute = preferredMinute,
                    onClick = { showTimePicker = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("habit_time_picker_btn")
                )
            }
        },
        confirmButton = {
            GoldPrimaryButton(
                text = strings.save,
                enabled = title.isNotBlank(),
                onClick = {
                    onSave(
                        (initial ?: HabitEntity(title = title)).copy(
                            title = title.trim(),
                            weeklyTarget = weeklyTarget,
                            preferredTimeMinutes = preferredHour * 60 + preferredMinute
                        )
                    )
                }
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )

    if (showTimePicker) {
        MamoTimePickerDialog(
            initialHour = preferredHour,
            initialMinute = preferredMinute,
            onDismiss = { showTimePicker = false },
            onTimeSelected = { h, min ->
                preferredHour = h
                preferredMinute = min
                showTimePicker = false
            }
        )
    }
}
