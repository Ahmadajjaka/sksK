package com.example.feature.dashboard

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.i18n.LocalStrings
import com.example.core.time.DateTimeUtils
import com.example.data.local.entity.*
import com.example.ui.MamoUiState
import com.example.ui.components.EmptyLuxuryState
import com.example.ui.components.GlassCard
import com.example.ui.components.MamoEmblemBadge
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LocalMamoColors
import kotlinx.coroutines.delay

enum class QuickAddTarget { TASK, NOTE, EVENT, REMINDER, HABIT }

@Composable
fun DashboardScreen(
    state: MamoUiState.Ready,
    isSpeaking: Boolean,
    onVoiceBriefingClick: () -> Unit,
    onToggleTask: (TaskEntity) -> Unit,
    onToggleHabitToday: (Long) -> Unit,
    onOpenTasks: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenNotes: () -> Unit,
    onOpenHabits: () -> Unit,
    onQuickAdd: (QuickAddTarget) -> Unit
) {
    val strings = LocalStrings.current
    val mamo = LocalMamoColors.current

    var currentMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            currentMillis = System.currentTimeMillis()
            delay(15_000L)
        }
    }

    var showQuickAddSheet by remember { mutableStateOf(false) }

    val todayEpochDay = DateTimeUtils.currentEpochDay()
    val startToday = DateTimeUtils.startOfEpochDayMillis(todayEpochDay)
    val endToday = DateTimeUtils.endOfEpochDayMillis(todayEpochDay)

    val activeTasks = remember(state.tasks) {
        state.tasks.filter { task ->
            val due = task.dueAtUtc
            (due != null && due in startToday..endToday) ||
                task.status != TaskStatus.COMPLETED.name
        }
    }
    val completedCount = remember(state.tasks) {
        state.tasks.count { it.status == TaskStatus.COMPLETED.name }
    }
    val remainingCount = remember(state.tasks) {
        state.tasks.count { it.status != TaskStatus.COMPLETED.name }
    }
    val totalCount = state.tasks.size
    val completionFraction = if (totalCount == 0) 0f else completedCount.toFloat() / totalCount.toFloat()
    val animatedProgress by animateFloatAsState(
        targetValue = completionFraction,
        animationSpec = tween(700),
        label = "dashboardProgress"
    )

    val nearestEvent = remember(state.events, currentMillis) {
        state.events.firstOrNull { it.endAtUtc >= currentMillis }
    }
    val nextReminder = remember(state.reminders, currentMillis) {
        state.reminders.firstOrNull { !it.isDismissed && it.triggerAtUtc >= currentMillis }
    }
    val todayCompletedHabits = remember(state.habitRecords, todayEpochDay) {
        state.habitRecords.filter { it.epochDay == todayEpochDay && it.completed }.map { it.habitId }.toSet()
    }
    val recentNotes = remember(state.notes) {
        state.notes.filter { !it.isArchived }.take(3)
    }

    val greeting = when {
        DateTimeUtils.isMorning(currentMillis) -> strings.goodMorning
        DateTimeUtils.isAfternoon(currentMillis) -> strings.goodAfternoon
        else -> strings.goodEvening
    }
    val greetingWithName = if (state.settings.userName.isNotBlank()) {
        "$greeting، ${state.settings.userName}"
    } else {
        greeting
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top Greeting & Digital Clock Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        MamoEmblemBadge(sizeDp = 42.dp)
                        Column {
                            Text(
                                text = greetingWithName,
                                style = MaterialTheme.typography.titleLarge,
                                color = mamo.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = DateTimeUtils.formatDateHeader(currentMillis, strings.isArabic),
                                style = MaterialTheme.typography.bodyMedium,
                                color = mamo.textSecondary
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = mamo.glassSurfaceElevated,
                        border = BorderStroke(1.dp, mamo.glassBorder)
                    ) {
                        Text(
                            text = DateTimeUtils.formatClockDigital(currentMillis),
                            style = MaterialTheme.typography.titleLarge,
                            color = mamo.goldBright,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            // Hero MY DAY Card
            item {
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("my_day_hero_card"),
                    elevated = true
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.myDayTitle,
                                style = MaterialTheme.typography.labelLarge,
                                color = mamo.goldBright
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = strings.todayStatus,
                                style = MaterialTheme.typography.headlineMedium,
                                color = mamo.textPrimary
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                StatPill(
                                    label = strings.completedLabel,
                                    value = completedCount.toString(),
                                    color = mamo.success
                                )
                                StatPill(
                                    label = strings.remainingLabel,
                                    value = remainingCount.toString(),
                                    color = mamo.goldBright
                                )
                            }
                        }

                        // Completion Ring
                        Box(
                            modifier = Modifier.size(92.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val strokeWidth = 9.dp.toPx()
                                drawArc(
                                    color = mamo.glassBorder.copy(alpha = 0.25f),
                                    startAngle = -90f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                                )
                                drawArc(
                                    color = mamo.goldBright,
                                    startAngle = -90f,
                                    sweepAngle = 360f * animatedProgress,
                                    useCenter = false,
                                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "${(completionFraction * 100).toInt()}%",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = mamo.goldBright
                                )
                                Text(
                                    text = strings.completionRate,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = mamo.textSecondary
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = mamo.glassBorder.copy(alpha = 0.25f))
                    Spacer(modifier = Modifier.height(12.dp))

                    // Nearest Event + Next Reminder + Voice Briefing Button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.nearestEvent,
                                style = MaterialTheme.typography.labelMedium,
                                color = mamo.textSecondary
                            )
                            Text(
                                text = nearestEvent?.let {
                                    "${it.title} • ${DateTimeUtils.formatTime(it.startAtUtc, strings.isArabic)}"
                                } ?: strings.noEventsToday,
                                style = MaterialTheme.typography.bodyMedium,
                                color = mamo.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.nextReminder,
                                style = MaterialTheme.typography.labelMedium,
                                color = mamo.textSecondary
                            )
                            Text(
                                text = nextReminder?.let {
                                    "${it.title} • ${DateTimeUtils.formatTime(it.triggerAtUtc, strings.isArabic)}"
                                } ?: strings.noRemindersToday,
                                style = MaterialTheme.typography.bodyMedium,
                                color = mamo.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Surface(
                        onClick = onVoiceBriefingClick,
                        shape = RoundedCornerShape(14.dp),
                        color = mamo.goldAccent.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, mamo.goldAccent.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dashboard_voice_briefing_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = if (isSpeaking) Icons.Default.GraphicEq else Icons.Default.RecordVoiceOver,
                                contentDescription = strings.voiceBriefingBtn,
                                tint = mamo.goldBright,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = strings.voiceBriefingBtn,
                                style = MaterialTheme.typography.labelLarge,
                                color = mamo.goldBright
                            )
                        }
                    }
                }
            }

            // Today's Tasks Preview
            item {
                SectionHeader(
                    title = strings.navTasks,
                    actionLabel = strings.allFilter,
                    onActionClick = onOpenTasks
                )
            }

            if (activeTasks.isEmpty()) {
                item {
                    EmptyLuxuryState(
                        icon = Icons.Default.CheckCircleOutline,
                        title = strings.navTasks,
                        subtitle = strings.noTasksToday
                    )
                }
            } else {
                items(activeTasks.take(4), key = { it.id }) { task ->
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 18.dp,
                        contentPadding = PaddingValues(14.dp),
                        onClick = { onToggleTask(task) }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val isDone = task.status == TaskStatus.COMPLETED.name
                            Checkbox(
                                checked = isDone,
                                onCheckedChange = { onToggleTask(task) }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = task.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (isDone) mamo.textSecondary else mamo.textPrimary,
                                    textDecoration = if (isDone) TextDecoration.LineThrough else null,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (task.dueAtUtc != null) {
                                    Text(
                                        text = "${DateTimeUtils.formatShortDate(task.dueAtUtc, strings.isArabic)} • ${DateTimeUtils.formatTime(task.dueAtUtc, strings.isArabic)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (task.status == TaskStatus.OVERDUE.name) mamo.danger else mamo.textSecondary
                                    )
                                }
                            }
                            PriorityChip(priority = task.priority)
                        }
                    }
                }
            }

            // Daily Habits Strip
            item {
                SectionHeader(
                    title = strings.dailyHabits,
                    actionLabel = strings.allFilter,
                    onActionClick = onOpenHabits
                )
                Spacer(modifier = Modifier.height(8.dp))
                val activeHabits = state.habits.filter { it.isActive }
                if (activeHabits.isEmpty()) {
                    EmptyLuxuryState(
                        icon = Icons.Default.LocalFireDepartment,
                        title = strings.dailyHabits,
                        subtitle = strings.presetHabitsTitle
                    )
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(activeHabits, key = { it.id }) { habit ->
                            val checked = todayCompletedHabits.contains(habit.id)
                            GlassCard(
                                cornerRadius = 18.dp,
                                elevated = checked,
                                onClick = { onToggleHabitToday(habit.id) },
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (checked) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                        contentDescription = habit.title,
                                        tint = if (checked) mamo.success else mamo.goldAccent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column {
                                        Text(
                                            text = habit.title,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = mamo.textPrimary
                                        )
                                        Text(
                                            text = "${habit.currentStreak} ${strings.daysUnit}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = mamo.goldAccent
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Upcoming Events & Reminders + Notes Summary
            item {
                SectionHeader(
                    title = strings.upcomingEvents,
                    actionLabel = strings.navCalendar,
                    onActionClick = onOpenCalendar
                )
                Spacer(modifier = Modifier.height(8.dp))
                val upcoming = state.events.filter { it.endAtUtc >= currentMillis }.take(2)
                if (upcoming.isEmpty()) {
                    EmptyLuxuryState(
                        icon = Icons.Default.Event,
                        title = strings.upcomingEvents,
                        subtitle = strings.noEventsToday
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        upcoming.forEach { ev ->
                            GlassCard(cornerRadius = 18.dp, contentPadding = PaddingValues(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(ev.title, style = MaterialTheme.typography.titleMedium, color = mamo.textPrimary)
                                        Text(
                                            "${DateTimeUtils.formatShortDate(ev.startAtUtc, strings.isArabic)} • ${DateTimeUtils.formatTime(ev.startAtUtc, strings.isArabic)}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = mamo.goldAccent
                                        )
                                    }
                                    Icon(Icons.Default.EventAvailable, contentDescription = null, tint = mamo.goldBright)
                                }
                            }
                        }
                    }
                }
            }

            item {
                SectionHeader(
                    title = strings.notesSummary,
                    actionLabel = strings.moduleNotes,
                    onActionClick = onOpenNotes
                )
                Spacer(modifier = Modifier.height(8.dp))
                if (recentNotes.isEmpty()) {
                    EmptyLuxuryState(
                        icon = Icons.Default.NoteAlt,
                        title = strings.moduleNotes,
                        subtitle = strings.noteBody
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        recentNotes.forEach { note ->
                            GlassCard(
                                cornerRadius = 18.dp,
                                contentPadding = PaddingValues(14.dp),
                                onClick = onOpenNotes
                            ) {
                                Text(note.title, style = MaterialTheme.typography.titleMedium, color = mamo.textPrimary)
                                Spacer(modifier = Modifier.height(2.dp))
                                val preview = if (note.isSensitive && state.settings.let { state.security.hideSensitiveContent }) {
                                    "••••••••••••"
                                } else {
                                    note.content
                                }
                                Text(
                                    text = preview,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = mamo.textSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Quick-Add Floating Action Button
        FloatingActionButton(
            onClick = { showQuickAddSheet = true },
            containerColor = mamo.goldBright,
            contentColor = com.example.ui.theme.DarkNavy,
            shape = CircleShape,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("dashboard_quick_add_fab")
        ) {
            Icon(Icons.Default.Add, contentDescription = strings.quickAddTitle)
        }
    }

    if (showQuickAddSheet) {
        AlertDialog(
            onDismissRequest = { showQuickAddSheet = false },
            title = { Text(strings.quickAddTitle, color = mamo.goldBright) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    QuickAddRow(Icons.Default.CheckBox, strings.addTask) {
                        showQuickAddSheet = false
                        onQuickAdd(QuickAddTarget.TASK)
                    }
                    QuickAddRow(Icons.Default.Event, strings.addEvent) {
                        showQuickAddSheet = false
                        onQuickAdd(QuickAddTarget.EVENT)
                    }
                    QuickAddRow(Icons.Default.NoteAdd, strings.addNote) {
                        showQuickAddSheet = false
                        onQuickAdd(QuickAddTarget.NOTE)
                    }
                    QuickAddRow(Icons.Default.NotificationsActive, strings.addReminder) {
                        showQuickAddSheet = false
                        onQuickAdd(QuickAddTarget.REMINDER)
                    }
                    QuickAddRow(Icons.Default.LocalFireDepartment, strings.addHabit) {
                        showQuickAddSheet = false
                        onQuickAdd(QuickAddTarget.HABIT)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showQuickAddSheet = false }) {
                    Text(strings.close)
                }
            }
        )
    }
}

@Composable
private fun QuickAddRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    val mamo = LocalMamoColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = mamo.glassSurface,
        border = BorderStroke(1.dp, mamo.glassBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(icon, contentDescription = label, tint = mamo.goldBright)
            Text(label, style = MaterialTheme.typography.titleMedium, color = mamo.textPrimary)
        }
    }
}

@Composable
private fun StatPill(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    val mamo = LocalMamoColors.current
    Column {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = color)
        Text(label, style = MaterialTheme.typography.labelMedium, color = mamo.textSecondary)
    }
}

@Composable
fun PriorityChip(priority: String) {
    val strings = LocalStrings.current
    val mamo = LocalMamoColors.current
    val (label, color) = when (priority) {
        TaskPriority.URGENT.name -> strings.priorityUrgent to mamo.danger
        TaskPriority.HIGH.name -> strings.priorityHigh to mamo.warning
        TaskPriority.LOW.name -> strings.priorityLow to mamo.success
        else -> strings.priorityMedium to mamo.goldAccent
    }
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = color.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}
