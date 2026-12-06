package com.example.feature.tasks

import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.i18n.LocalStrings
import com.example.core.time.DateTimeUtils
import com.example.data.local.entity.*
import com.example.ui.MamoUiState
import com.example.ui.components.AlertDurationChipRow
import com.example.ui.components.BotanicalLeafDivider
import com.example.ui.components.CircularGlassIconButton
import com.example.ui.components.EmptyLuxuryState
import com.example.ui.components.GlassCard
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.components.LuxuryBackdrop
import com.example.ui.components.MamoDatePickerDialog
import com.example.ui.components.MamoTimePickerDialog
import com.example.ui.components.MyDayTopHeader
import com.example.ui.theme.LocalMamoColors
import java.util.Calendar

private enum class TasksScopeFilter { ALL, TODAY, UPCOMING }

@Composable
fun TasksScreen(
    state: MamoUiState.Ready,
    openEditorSignal: Int,
    onSaveTask: (TaskEntity, Boolean, Int) -> Unit,
    onToggleTask: (TaskEntity) -> Unit,
    onDeleteTask: (TaskEntity) -> Unit,
    onEditorSignalConsumed: () -> Unit = {}
) {
    val context = LocalContext.current
    val strings = LocalStrings.current
    val mamo = LocalMamoColors.current
    val is24Hour = DateFormat.is24HourFormat(context)

    var showSearchBar by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var scopeFilter by remember { mutableStateOf(TasksScopeFilter.ALL) }
    var filterBySelectedDay by remember { mutableStateOf(false) }
    var selectedEpochDay by remember { mutableLongStateOf(DateTimeUtils.currentEpochDay()) }
    var showFilterDatePicker by remember { mutableStateOf(false) }

    var editingTask by remember { mutableStateOf<TaskEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }

    LaunchedEffect(openEditorSignal) {
        if (openEditorSignal > 0) {
            editingTask = null
            showEditor = true
            onEditorSignalConsumed()
        }
    }

    val todayStart = DateTimeUtils.startOfEpochDayMillis(DateTimeUtils.currentEpochDay())
    val todayEnd = DateTimeUtils.endOfEpochDayMillis(DateTimeUtils.currentEpochDay())

    val filteredTasks = remember(
        state.tasks,
        searchQuery,
        scopeFilter,
        filterBySelectedDay,
        selectedEpochDay
    ) {
        state.tasks.filter { task ->
            val matchesQuery = searchQuery.isBlank() ||
                task.title.contains(searchQuery, ignoreCase = true) ||
                task.description.contains(searchQuery, ignoreCase = true)

            val matchesScope = when (scopeFilter) {
                TasksScopeFilter.ALL -> true
                TasksScopeFilter.TODAY -> task.dueAtUtc != null && task.dueAtUtc in todayStart..todayEnd
                TasksScopeFilter.UPCOMING -> task.dueAtUtc != null && task.dueAtUtc > todayEnd
            }

            val matchesDatePill = if (!filterBySelectedDay) {
                true
            } else {
                val start = DateTimeUtils.startOfEpochDayMillis(selectedEpochDay)
                val end = DateTimeUtils.endOfEpochDayMillis(selectedEpochDay)
                task.dueAtUtc != null && task.dueAtUtc in start..end
            }
            matchesQuery && matchesScope && matchesDatePill
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            MyDayTopHeader(
                trailingAction = {
                    CircularGlassIconButton(
                        icon = if (showSearchBar) Icons.Default.Close else Icons.Default.Search,
                        contentDescription = strings.searchTasksHint,
                        onClick = {
                            showSearchBar = !showSearchBar
                            if (!showSearchBar) searchQuery = ""
                        },
                        modifier = Modifier.testTag("tasks_search_toggle")
                    )
                }
            )

            Text(
                text = strings.navTasks,
                style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold),
                color = mamo.textPrimary
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Date Filter Pill matching Mockup 5
            Surface(
                onClick = { showFilterDatePicker = true },
                shape = RoundedCornerShape(24.dp),
                color = mamo.glassSurface,
                border = BorderStroke(
                    1.dp,
                    if (filterBySelectedDay) mamo.goldBright else mamo.glassBorder
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CalendarMonth,
                        contentDescription = null,
                        tint = mamo.goldBright,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = DateTimeUtils.formatDateHeader(
                            DateTimeUtils.startOfEpochDayMillis(selectedEpochDay),
                            strings.isArabic
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        color = mamo.textPrimary
                    )
                    if (filterBySelectedDay) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = strings.allFilter,
                            tint = mamo.goldBright,
                            modifier = Modifier
                                .size(16.dp)
                                .clickable { filterBySelectedDay = false }
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = null,
                            tint = mamo.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            AnimatedVisibility(visible = showSearchBar) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(strings.searchTasksHint) },
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = null, tint = mamo.goldBright)
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                        .testTag("tasks_search_input")
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 3 Pill Filter Tabs: All / Today / Upcoming (Mockup 5)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                listOf(
                    TasksScopeFilter.ALL to strings.allFilter,
                    TasksScopeFilter.TODAY to strings.tasksTodayFilter,
                    TasksScopeFilter.UPCOMING to strings.tasksUpcomingFilter
                ).forEach { (tab, label) ->
                    val selected = scopeFilter == tab
                    Surface(
                        onClick = { scopeFilter = tab },
                        shape = RoundedCornerShape(24.dp),
                        color = if (selected) mamo.primaryButtonBg else mamo.softMintBg,
                        border = BorderStroke(
                            1.dp,
                            if (selected) mamo.primaryButtonBg else mamo.glassBorder
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) mamo.primaryButtonFg else mamo.textPrimary,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (filteredTasks.isEmpty()) {
                EmptyLuxuryState(
                    icon = Icons.Default.TaskAlt,
                    title = strings.navTasks,
                    subtitle = strings.noTasksToday
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(bottom = 100.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filteredTasks, key = { it.id }) { task ->
                        val cat = state.categories.firstOrNull { it.id == task.categoryId }
                        val isDone = task.status == TaskStatus.COMPLETED.name
                        GlassCard(
                            cornerRadius = 22.dp,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                            onClick = {
                                editingTask = task
                                showEditor = true
                            }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                // Category Badge Pill (Mockup 5)
                                val catName = cat?.let { if (strings.isArabic) it.nameAr else it.nameEn }
                                    ?: (if (strings.isArabic) "تنظيم" else "Task")
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = mamo.softMintBg,
                                    border = BorderStroke(1.dp, mamo.glassBorder)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Label,
                                            contentDescription = null,
                                            tint = mamo.goldBright,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = catName,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = mamo.goldBright,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1
                                        )
                                    }
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = task.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isDone) mamo.textSecondary else mamo.textPrimary,
                                        textDecoration = if (isDone) TextDecoration.LineThrough else null,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (task.dueAtUtc != null) {
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Schedule,
                                                contentDescription = null,
                                                tint = mamo.textSecondary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = DateTimeUtils.formatTime(task.dueAtUtc, strings.isArabic, is24Hour),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (task.status == TaskStatus.OVERDUE.name) mamo.danger else mamo.textSecondary
                                            )
                                        }
                                    }
                                }

                                // Circular Check Toggle (Mockup 5)
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(if (isDone) mamo.goldBright else Color.Transparent)
                                        .border(
                                            width = 1.8.dp,
                                            color = if (isDone) mamo.goldBright else mamo.textSecondary.copy(alpha = 0.55f),
                                            shape = CircleShape
                                        )
                                        .clickable { onToggleTask(task) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isDone) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = strings.statusCompleted,
                                            tint = mamo.primaryButtonFg,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }

                                IconButton(
                                    onClick = { onDeleteTask(task) },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = strings.delete,
                                        tint = mamo.textSecondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Circular Emerald Add FAB (Mockup 5)
        FloatingActionButton(
            onClick = {
                editingTask = null
                showEditor = true
            },
            containerColor = mamo.primaryButtonBg,
            contentColor = mamo.primaryButtonFg,
            shape = CircleShape,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("add_task_fab")
        ) {
            Icon(Icons.Default.Add, contentDescription = strings.addTask, modifier = Modifier.size(28.dp))
        }
    }

    if (showFilterDatePicker) {
        val initCal = Calendar.getInstance().apply {
            timeInMillis = DateTimeUtils.startOfEpochDayMillis(selectedEpochDay)
        }
        MamoDatePickerDialog(
            initialYear = initCal.get(Calendar.YEAR),
            initialMonth = initCal.get(Calendar.MONTH),
            initialDayOfMonth = initCal.get(Calendar.DAY_OF_MONTH),
            onDismiss = { showFilterDatePicker = false },
            onDateSelected = { y, m, d ->
                val c = Calendar.getInstance().apply {
                    set(y, m, d, 12, 0, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                selectedEpochDay = DateTimeUtils.epochDayFromMillis(c.timeInMillis)
                filterBySelectedDay = true
                showFilterDatePicker = false
            }
        )
    }

    if (showEditor) {
        NewTaskFullScreenSheet(
            initial = editingTask,
            categories = state.categories,
            defaultDurationSeconds = state.settings.defaultAlertDurationSeconds,
            onDismiss = { showEditor = false },
            onSave = { task, withReminder, durationSec ->
                onSaveTask(task, withReminder, durationSec)
                showEditor = false
            }
        )
    }
}

@Composable
fun NewTaskFullScreenSheet(
    initial: TaskEntity?,
    categories: List<CategoryEntity>,
    defaultDurationSeconds: Int = 60,
    onDismiss: () -> Unit,
    onSave: (TaskEntity, Boolean, Int) -> Unit
) {
    val context = LocalContext.current
    val strings = LocalStrings.current
    val mamo = LocalMamoColors.current
    val is24Hour = DateFormat.is24HourFormat(context)

    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var description by remember { mutableStateOf(initial?.description.orEmpty()) }
    var priority by remember { mutableStateOf(initial?.priority ?: TaskPriority.MEDIUM.name) }
    var status by remember { mutableStateOf(initial?.status ?: TaskStatus.NEW.name) }
    var recurrence by remember { mutableStateOf(initial?.recurrenceRule ?: RecurrenceType.NONE.name) }
    var categoryId by remember { mutableStateOf(initial?.categoryId ?: categories.firstOrNull()?.id) }

    val initialCal = remember(initial?.dueAtUtc) {
        Calendar.getInstance().apply {
            if (initial?.dueAtUtc != null) {
                timeInMillis = initial.dueAtUtc
            } else {
                add(Calendar.MINUTE, 5)
            }
        }
    }
    var year by remember { mutableIntStateOf(initialCal.get(Calendar.YEAR)) }
    var month by remember { mutableIntStateOf(initialCal.get(Calendar.MONTH)) }
    var dayOfMonth by remember { mutableIntStateOf(initialCal.get(Calendar.DAY_OF_MONTH)) }
    var hour by remember { mutableIntStateOf(initialCal.get(Calendar.HOUR_OF_DAY)) }
    var minute by remember { mutableIntStateOf(initialCal.get(Calendar.MINUTE)) }

    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var attachReminder by remember { mutableStateOf(true) }
    var durationSeconds by remember { mutableIntStateOf(defaultDurationSeconds) }

    val selectedDateDisplay = remember(year, month, dayOfMonth, strings.isArabic) {
        val c = Calendar.getInstance().apply {
            set(year, month, dayOfMonth, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        DateTimeUtils.formatDateHeader(c.timeInMillis, strings.isArabic)
    }
    val selectedTimeDisplay = remember(hour, minute, strings.isArabic, is24Hour) {
        DateTimeUtils.formatAlarmTime(hour, minute, strings.isArabic, is24Hour)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BackHandler(onBack = onDismiss)

        LuxuryBackdrop {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MyDayTopHeader(
                    leadingAction = {
                        CircularGlassIconButton(
                            icon = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = strings.cancel,
                            onClick = onDismiss
                        )
                    }
                )

                Text(
                    text = if (initial == null) strings.addTask else strings.editTask,
                    style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold),
                    color = mamo.textPrimary
                )
                BotanicalLeafDivider()

                Spacer(modifier = Modifier.height(2.dp))

                // Card 1: Task Title (Mockup 4)
                GlassCard(cornerRadius = 22.dp, contentPadding = PaddingValues(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, tint = mamo.goldBright, modifier = Modifier.size(18.dp))
                        Text(strings.taskTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = mamo.textPrimary)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        placeholder = { Text(strings.taskNameHint) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = mamo.softMintBg.copy(alpha = 0.55f),
                            unfocusedContainerColor = mamo.softMintBg.copy(alpha = 0.45f),
                            focusedBorderColor = mamo.goldBright,
                            unfocusedBorderColor = Color.Transparent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("task_title_input")
                    )
                }

                // Card 2: Task Details (Mockup 4)
                GlassCard(cornerRadius = 22.dp, contentPadding = PaddingValues(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Description, contentDescription = null, tint = mamo.goldBright, modifier = Modifier.size(18.dp))
                        Text(strings.taskDetailsLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = mamo.textPrimary)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        placeholder = { Text(strings.taskDetailsHint) },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = mamo.softMintBg.copy(alpha = 0.55f),
                            unfocusedContainerColor = mamo.softMintBg.copy(alpha = 0.45f),
                            focusedBorderColor = mamo.goldBright,
                            unfocusedBorderColor = Color.Transparent
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Card 3: Date Picker Row (Mockup 4)
                GlassCard(
                    cornerRadius = 20.dp,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    onClick = { showDatePicker = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("task_date_picker_btn")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Outlined.CalendarMonth, contentDescription = null, tint = mamo.goldBright, modifier = Modifier.size(20.dp))
                            Text(strings.dateFieldLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = mamo.textPrimary)
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(selectedDateDisplay, style = MaterialTheme.typography.bodyMedium, color = mamo.textSecondary)
                            Icon(
                                imageVector = if (strings.isArabic) Icons.AutoMirrored.Filled.KeyboardArrowLeft else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = mamo.textSecondary
                            )
                        }
                    }
                }

                // Card 4: Analog Clock Hands / Manual Time Picker Row (Mockup 4)
                GlassCard(
                    cornerRadius = 20.dp,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    onClick = { showTimePicker = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("task_time_picker_btn")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Outlined.Schedule, contentDescription = null, tint = mamo.goldBright, modifier = Modifier.size(20.dp))
                            Text(strings.timeFieldLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = mamo.textPrimary)
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(selectedTimeDisplay, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = mamo.goldBright)
                            Icon(
                                imageVector = if (strings.isArabic) Icons.AutoMirrored.Filled.KeyboardArrowLeft else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = mamo.textSecondary
                            )
                        }
                    }
                }

                // Card 5: Priority Radio Pills (Mockup 4)
                GlassCard(cornerRadius = 22.dp, contentPadding = PaddingValues(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Flag, contentDescription = null, tint = mamo.goldBright, modifier = Modifier.size(18.dp))
                        Text(strings.priorityLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = mamo.textPrimary)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            TaskPriority.LOW.name to strings.priorityLow,
                            TaskPriority.MEDIUM.name to strings.priorityMedium,
                            TaskPriority.HIGH.name to strings.priorityHigh,
                            TaskPriority.URGENT.name to strings.priorityUrgent
                        ).forEach { (key, label) ->
                            val selected = priority == key
                            Surface(
                                onClick = { priority = key },
                                shape = RoundedCornerShape(18.dp),
                                color = if (selected) mamo.softMintBg else Color.Transparent,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) mamo.goldBright else mamo.glassBorder
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clip(CircleShape)
                                            .border(
                                                width = 1.5.dp,
                                                color = if (selected) mamo.goldBright else mamo.textSecondary,
                                                shape = CircleShape
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (selected) {
                                            Box(
                                                modifier = Modifier
                                                    .size(7.dp)
                                                    .clip(CircleShape)
                                                    .background(mamo.goldBright)
                                            )
                                        }
                                    }
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = mamo.textPrimary
                                    )
                                }
                            }
                        }
                    }
                }

                // Card 6: Reminder Toggle + Music Alert Duration (Mockup 4)
                GlassCard(cornerRadius = 22.dp, contentPadding = PaddingValues(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Outlined.Notifications, contentDescription = null, tint = mamo.goldBright, modifier = Modifier.size(20.dp))
                            Text(strings.reminderToggleLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = mamo.textPrimary)
                        }
                        Switch(checked = attachReminder, onCheckedChange = { attachReminder = it })
                    }
                    AnimatedVisibility(visible = attachReminder) {
                        Column {
                            Spacer(modifier = Modifier.height(10.dp))
                            AlertDurationChipRow(
                                selectedSeconds = durationSeconds,
                                onSelect = { durationSeconds = it }
                            )
                        }
                    }
                }

                // Card 7: Category & Recurrence Selector (Mockup 4)
                GlassCard(cornerRadius = 22.dp, contentPadding = PaddingValues(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Outlined.LocalOffer, contentDescription = null, tint = mamo.goldBright, modifier = Modifier.size(18.dp))
                        Text(strings.categoryLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = mamo.textPrimary)
                    }
                    if (categories.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            categories.forEach { cat ->
                                val selected = categoryId == cat.id
                                FilterChip(
                                    selected = selected,
                                    onClick = { categoryId = cat.id },
                                    label = { Text(if (strings.isArabic) cat.nameAr else cat.nameEn) }
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                    if (initial != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Save CTA Button (Mockup 4)
                GoldPrimaryButton(
                    text = strings.saveTaskBtn,
                    enabled = title.isNotBlank(),
                    onClick = {
                        val cal = Calendar.getInstance().apply {
                            set(year, month, dayOfMonth, hour, minute, 0)
                            set(Calendar.MILLISECOND, 0)
                        }
                        val result = (initial ?: TaskEntity(title = title)).copy(
                            title = title.trim(),
                            description = description.trim(),
                            dueAtUtc = cal.timeInMillis,
                            priority = priority,
                            status = status,
                            categoryId = categoryId,
                            recurrenceRule = recurrence,
                            reminderLeadMinutes = 0
                        )
                        onSave(result, attachReminder, durationSeconds)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("save_task_button")
                )

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showDatePicker) {
        MamoDatePickerDialog(
            initialYear = year,
            initialMonth = month,
            initialDayOfMonth = dayOfMonth,
            onDismiss = { showDatePicker = false },
            onDateSelected = { y, m, d ->
                year = y
                month = m
                dayOfMonth = d
                showDatePicker = false
            }
        )
    }

    if (showTimePicker) {
        MamoTimePickerDialog(
            initialHour = hour,
            initialMinute = minute,
            onDismiss = { showTimePicker = false },
            onTimeSelected = { h, min ->
                hour = h
                minute = min
                showTimePicker = false
            }
        )
    }
}
