package com.example.feature.tasks

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.i18n.LocalStrings
import com.example.core.time.DateTimeUtils
import com.example.data.local.entity.*
import com.example.feature.dashboard.PriorityChip
import com.example.ui.MamoUiState
import com.example.ui.components.EmptyLuxuryState
import com.example.ui.components.GlassCard
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.theme.LocalMamoColors
import java.util.Calendar

@Composable
fun TasksScreen(
    state: MamoUiState.Ready,
    openEditorSignal: Int,
    onSaveTask: (TaskEntity, Boolean) -> Unit,
    onToggleTask: (TaskEntity) -> Unit,
    onDeleteTask: (TaskEntity) -> Unit
) {
    val strings = LocalStrings.current
    val mamo = LocalMamoColors.current

    var searchQuery by remember { mutableStateOf("") }
    var selectedStatusFilter by remember { mutableStateOf<String?>(null) }
    var selectedPriorityFilter by remember { mutableStateOf<String?>(null) }
    var isCalendarMode by remember { mutableStateOf(false) }
    var selectedEpochDay by remember { mutableLongStateOf(DateTimeUtils.currentEpochDay()) }
    var editingTask by remember { mutableStateOf<TaskEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }

    LaunchedEffect(openEditorSignal) {
        if (openEditorSignal > 0) {
            editingTask = null
            showEditor = true
        }
    }

    val filteredTasks = remember(state.tasks, searchQuery, selectedStatusFilter, selectedPriorityFilter, isCalendarMode, selectedEpochDay) {
        state.tasks.filter { task ->
            val matchesQuery = searchQuery.isBlank() ||
                task.title.contains(searchQuery, ignoreCase = true) ||
                task.description.contains(searchQuery, ignoreCase = true)
            val matchesStatus = selectedStatusFilter == null || task.status == selectedStatusFilter
            val matchesPriority = selectedPriorityFilter == null || task.priority == selectedPriorityFilter
            val matchesCalendarDay = if (!isCalendarMode) {
                true
            } else {
                val start = DateTimeUtils.startOfEpochDayMillis(selectedEpochDay)
                val end = DateTimeUtils.endOfEpochDayMillis(selectedEpochDay)
                task.dueAtUtc != null && task.dueAtUtc in start..end
            }
            matchesQuery && matchesStatus && matchesPriority && matchesCalendarDay
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            // Header + List/Calendar Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.navTasks,
                    style = MaterialTheme.typography.headlineMedium,
                    color = mamo.textPrimary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = !isCalendarMode,
                        onClick = { isCalendarMode = false },
                        label = { Text(strings.listView) },
                        leadingIcon = { Icon(Icons.Default.ViewList, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                    FilterChip(
                        selected = isCalendarMode,
                        onClick = { isCalendarMode = true },
                        label = { Text(strings.calendarView) },
                        leadingIcon = { Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Search Input
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(strings.searchTasksHint) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = strings.searchTasksHint, tint = mamo.goldAccent) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tasks_search_input")
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Status & Priority Filters
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedStatusFilter == null,
                    onClick = { selectedStatusFilter = null },
                    label = { Text(strings.allFilter) }
                )
                listOf(
                    TaskStatus.NEW.name to strings.statusNew,
                    TaskStatus.IN_PROGRESS.name to strings.statusInProgress,
                    TaskStatus.COMPLETED.name to strings.statusCompleted,
                    TaskStatus.OVERDUE.name to strings.statusOverdue
                ).forEach { (key, label) ->
                    FilterChip(
                        selected = selectedStatusFilter == key,
                        onClick = { selectedStatusFilter = if (selectedStatusFilter == key) null else key },
                        label = { Text(label) }
                    )
                }
                listOf(
                    TaskPriority.URGENT.name to strings.priorityUrgent,
                    TaskPriority.HIGH.name to strings.priorityHigh
                ).forEach { (key, label) ->
                    FilterChip(
                        selected = selectedPriorityFilter == key,
                        onClick = { selectedPriorityFilter = if (selectedPriorityFilter == key) null else key },
                        label = { Text(label) }
                    )
                }
            }

            if (isCalendarMode) {
                Spacer(modifier = Modifier.height(8.dp))
                TasksMonthMiniStrip(
                    tasks = state.tasks,
                    selectedEpochDay = selectedEpochDay,
                    onSelectDay = { selectedEpochDay = it }
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (filteredTasks.isEmpty()) {
                EmptyLuxuryState(
                    icon = Icons.Default.TaskAlt,
                    title = strings.navTasks,
                    subtitle = strings.noTasksToday
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredTasks, key = { it.id }) { task ->
                        val cat = state.categories.firstOrNull { it.id == task.categoryId }
                        val isDone = task.status == TaskStatus.COMPLETED.name
                        GlassCard(
                            cornerRadius = 20.dp,
                            contentPadding = PaddingValues(14.dp),
                            onClick = {
                                editingTask = task
                                showEditor = true
                            }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = isDone,
                                    onCheckedChange = { onToggleTask(task) }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = task.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (isDone) mamo.textSecondary else mamo.textPrimary,
                                        textDecoration = if (isDone) TextDecoration.LineThrough else null
                                    )
                                    if (task.description.isNotBlank()) {
                                        Text(
                                            text = task.description,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = mamo.textSecondary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        PriorityChip(priority = task.priority)
                                        if (cat != null) {
                                            Text(
                                                text = if (strings.isArabic) cat.nameAr else cat.nameEn,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = mamo.goldAccent
                                            )
                                        }
                                        if (task.dueAtUtc != null) {
                                            Text(
                                                text = "${DateTimeUtils.formatShortDate(task.dueAtUtc, strings.isArabic)} ${DateTimeUtils.formatTime(task.dueAtUtc, strings.isArabic)}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (task.status == TaskStatus.OVERDUE.name) mamo.danger else mamo.textSecondary
                                            )
                                        }
                                    }
                                }
                                IconButton(onClick = { onDeleteTask(task) }) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = strings.delete,
                                        tint = mamo.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                editingTask = null
                showEditor = true
            },
            containerColor = mamo.goldBright,
            contentColor = com.example.ui.theme.DarkNavy,
            shape = CircleShape,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("add_task_fab")
        ) {
            Icon(Icons.Default.Add, contentDescription = strings.addTask)
        }
    }

    if (showEditor) {
        TaskEditorDialog(
            initial = editingTask,
            categories = state.categories,
            onDismiss = { showEditor = false },
            onSave = { task, withReminder ->
                onSaveTask(task, withReminder)
                showEditor = false
            }
        )
    }
}

@Composable
private fun TasksMonthMiniStrip(
    tasks: List<TaskEntity>,
    selectedEpochDay: Long,
    onSelectDay: (Long) -> Unit
) {
    val strings = LocalStrings.current
    val mamo = LocalMamoColors.current
    val today = DateTimeUtils.currentEpochDay()
    val days = remember(today) { (-2..11).map { today + it } }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        days.forEach { day ->
            val start = DateTimeUtils.startOfEpochDayMillis(day)
            val end = DateTimeUtils.endOfEpochDayMillis(day)
            val hasTask = tasks.any { it.dueAtUtc != null && it.dueAtUtc in start..end }
            val selected = day == selectedEpochDay
            Surface(
                onClick = { onSelectDay(day) },
                shape = RoundedCornerShape(14.dp),
                color = if (selected) mamo.goldBright else mamo.glassSurface,
                border = BorderStroke(1.dp, if (selected) mamo.goldBright else mamo.glassBorder)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = DateTimeUtils.formatShortDate(start, strings.isArabic),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (selected) com.example.ui.theme.DarkNavy else mamo.textPrimary
                    )
                    if (hasTask) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (selected) com.example.ui.theme.DarkNavy else mamo.goldBright)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TaskEditorDialog(
    initial: TaskEntity?,
    categories: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onSave: (TaskEntity, Boolean) -> Unit
) {
    val strings = LocalStrings.current
    val mamo = LocalMamoColors.current

    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var description by remember { mutableStateOf(initial?.description.orEmpty()) }
    var priority by remember { mutableStateOf(initial?.priority ?: TaskPriority.MEDIUM.name) }
    var status by remember { mutableStateOf(initial?.status ?: TaskStatus.NEW.name) }
    var recurrence by remember { mutableStateOf(initial?.recurrenceRule ?: RecurrenceType.NONE.name) }
    var categoryId by remember { mutableStateOf(initial?.categoryId ?: categories.firstOrNull()?.id) }
    var dayOffset by remember {
        mutableIntStateOf(
            if (initial?.dueAtUtc != null) {
                (DateTimeUtils.epochDayFromMillis(initial.dueAtUtc) - DateTimeUtils.currentEpochDay()).toInt().coerceAtLeast(0)
            } else 0
        )
    }
    var hour by remember {
        mutableIntStateOf(
            if (initial?.dueAtUtc != null) {
                Calendar.getInstance().apply { timeInMillis = initial.dueAtUtc }.get(Calendar.HOUR_OF_DAY)
            } else 18
        )
    }
    var minute by remember {
        mutableIntStateOf(
            if (initial?.dueAtUtc != null) {
                Calendar.getInstance().apply { timeInMillis = initial.dueAtUtc }.get(Calendar.MINUTE)
            } else 0
        )
    }
    var attachReminder by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) strings.addTask else strings.editTask, color = mamo.goldBright) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(strings.taskTitle) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("task_title_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(strings.taskDescription) },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(strings.priorityLabel, style = MaterialTheme.typography.labelMedium, color = mamo.textSecondary)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        TaskPriority.LOW.name to strings.priorityLow,
                        TaskPriority.MEDIUM.name to strings.priorityMedium,
                        TaskPriority.HIGH.name to strings.priorityHigh,
                        TaskPriority.URGENT.name to strings.priorityUrgent
                    ).forEach { (key, label) ->
                        FilterChip(
                            selected = priority == key,
                            onClick = { priority = key },
                            label = { Text(label) }
                        )
                    }
                }

                if (initial != null) {
                    Text(strings.statusLabel, style = MaterialTheme.typography.labelMedium, color = mamo.textSecondary)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            TaskStatus.NEW.name to strings.statusNew,
                            TaskStatus.IN_PROGRESS.name to strings.statusInProgress,
                            TaskStatus.COMPLETED.name to strings.statusCompleted
                        ).forEach { (key, label) ->
                            FilterChip(
                                selected = status == key,
                                onClick = { status = key },
                                label = { Text(label) }
                            )
                        }
                    }
                }

                // Due date offset + Hour stepper
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("+${dayOffset}d • ${String.format("%02d:%02d", hour, minute)}", style = MaterialTheme.typography.bodyMedium, color = mamo.goldBright)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedButton(onClick = { dayOffset = (dayOffset + 1).coerceAtMost(30) }) { Text("+1d") }
                        OutlinedButton(onClick = { hour = (hour + 1) % 24 }) { Text("+1h") }
                    }
                }

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        RecurrenceType.NONE.name to strings.recurrenceNone,
                        RecurrenceType.DAILY.name to strings.recurrenceDaily,
                        RecurrenceType.WEEKLY.name to strings.recurrenceWeekly,
                        RecurrenceType.MONTHLY.name to strings.recurrenceMonthly
                    ).forEach { (key, label) ->
                        FilterChip(
                            selected = recurrence == key,
                            onClick = { recurrence = key },
                            label = { Text(label) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(strings.addReminder, style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = attachReminder, onCheckedChange = { attachReminder = it })
                }
            }
        },
        confirmButton = {
            GoldPrimaryButton(
                text = strings.save,
                enabled = title.isNotBlank(),
                onClick = {
                    val cal = Calendar.getInstance().apply {
                        add(Calendar.DAY_OF_MONTH, dayOffset)
                        set(Calendar.HOUR_OF_DAY, hour)
                        set(Calendar.MINUTE, minute)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    val result = (initial ?: TaskEntity(title = title)).copy(
                        title = title.trim(),
                        description = description.trim(),
                        dueAtUtc = cal.timeInMillis,
                        priority = priority,
                        status = status,
                        categoryId = categoryId,
                        recurrenceRule = recurrence
                    )
                    onSave(result, attachReminder)
                },
                modifier = Modifier.testTag("save_task_button")
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}
