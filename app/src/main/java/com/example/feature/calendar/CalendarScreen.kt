package com.example.feature.calendar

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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Link
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.i18n.LocalStrings
import com.example.core.time.DateTimeUtils
import com.example.data.local.entity.EventEntity
import com.example.data.local.entity.RecurrenceType
import com.example.data.local.entity.TaskEntity
import com.example.ui.MamoUiState
import com.example.ui.components.EmptyLuxuryState
import com.example.ui.components.GlassCard
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.theme.LocalMamoColors
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

enum class CalendarViewMode { DAY, WEEK, MONTH }

@Composable
fun CalendarScreen(
    state: MamoUiState.Ready,
    openEditorSignal: Int,
    onSaveEvent: (EventEntity) -> Unit,
    onDeleteEvent: (EventEntity) -> Unit
) {
    val strings = LocalStrings.current
    val mamo = LocalMamoColors.current

    var viewMode by remember { mutableStateOf(CalendarViewMode.MONTH) }
    var monthOffset by remember { mutableIntStateOf(0) }
    var selectedEpochDay by remember { mutableLongStateOf(DateTimeUtils.currentEpochDay()) }
    var editingEvent by remember { mutableStateOf<EventEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }

    LaunchedEffect(openEditorSignal) {
        if (openEditorSignal > 0) {
            editingEvent = null
            showEditor = true
        }
    }

    val displayedMonthCal = remember(monthOffset) {
        Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, monthOffset)
        }
    }
    val monthHeader = remember(displayedMonthCal, strings.isArabic) {
        val locale = if (strings.isArabic) Locale("ar") else Locale.ENGLISH
        SimpleDateFormat("MMMM yyyy", locale).format(displayedMonthCal.time)
    }

    val visibleEvents = remember(state.events, selectedEpochDay, viewMode) {
        val rangeStart: Long
        val rangeEnd: Long
        when (viewMode) {
            CalendarViewMode.DAY, CalendarViewMode.MONTH -> {
                rangeStart = DateTimeUtils.startOfEpochDayMillis(selectedEpochDay)
                rangeEnd = DateTimeUtils.endOfEpochDayMillis(selectedEpochDay)
            }
            CalendarViewMode.WEEK -> {
                rangeStart = DateTimeUtils.startOfEpochDayMillis(selectedEpochDay - 3)
                rangeEnd = DateTimeUtils.endOfEpochDayMillis(selectedEpochDay + 3)
            }
        }
        state.events.filter { it.startAtUtc <= rangeEnd && it.endAtUtc >= rangeStart }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(strings.navCalendar, style = MaterialTheme.typography.headlineMedium, color = mamo.textPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(
                        CalendarViewMode.DAY to strings.dayView,
                        CalendarViewMode.WEEK to strings.weekView,
                        CalendarViewMode.MONTH to strings.monthView
                    ).forEach { (mode, label) ->
                        FilterChip(
                            selected = viewMode == mode,
                            onClick = { viewMode = mode },
                            label = { Text(label) }
                        )
                    }
                }
            }

            Text(
                text = "${DateTimeUtils.currentTimezoneDisplay()} • ${strings.timezoneAutoNote}",
                style = MaterialTheme.typography.labelMedium,
                color = mamo.textSecondary
            )

            Spacer(modifier = Modifier.height(10.dp))

            if (viewMode == CalendarViewMode.MONTH) {
                GlassCard(cornerRadius = 20.dp, contentPadding = PaddingValues(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { monthOffset-- }) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous Month", tint = mamo.goldAccent)
                        }
                        Text(monthHeader, style = MaterialTheme.typography.titleMedium, color = mamo.goldBright, fontWeight = FontWeight.Bold)
                        IconButton(onClick = { monthOffset++ }) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next Month", tint = mamo.goldAccent)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    val daysInMonth = displayedMonthCal.getActualMaximum(Calendar.DAY_OF_MONTH)
                    val firstDayOfWeek = displayedMonthCal.get(Calendar.DAY_OF_WEEK) - 1
                    val cells = List(firstDayOfWeek) { null } + (1..daysInMonth).toList()

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        cells.chunked(7).forEach { week ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                for (i in 0 until 7) {
                                    val dayNum = week.getOrNull(i)
                                    if (dayNum == null) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    } else {
                                        val cellCal = (displayedMonthCal.clone() as Calendar).apply {
                                            set(Calendar.DAY_OF_MONTH, dayNum)
                                        }
                                        val dayEpoch = DateTimeUtils.epochDayFromMillis(cellCal.timeInMillis)
                                        val start = DateTimeUtils.startOfEpochDayMillis(dayEpoch)
                                        val end = DateTimeUtils.endOfEpochDayMillis(dayEpoch)
                                        val hasEvent = state.events.any { it.startAtUtc <= end && it.endAtUtc >= start }
                                        val isSelected = dayEpoch == selectedEpochDay

                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(2.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(if (isSelected) mamo.goldBright else androidx.compose.ui.graphics.Color.Transparent)
                                                .clickable { selectedEpochDay = dayEpoch }
                                                .padding(vertical = 6.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text(
                                                    text = dayNum.toString(),
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = if (isSelected) com.example.ui.theme.DarkNavy else mamo.textPrimary,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                                    textAlign = TextAlign.Center
                                                )
                                                if (hasEvent) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(5.dp)
                                                            .clip(CircleShape)
                                                            .background(if (isSelected) com.example.ui.theme.DarkNavy else mamo.goldAccent)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            if (visibleEvents.isEmpty()) {
                EmptyLuxuryState(
                    icon = Icons.Default.Event,
                    title = DateTimeUtils.formatShortDate(DateTimeUtils.startOfEpochDayMillis(selectedEpochDay), strings.isArabic),
                    subtitle = strings.noEventsToday
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(visibleEvents, key = { it.id }) { event ->
                        val linkedTask = state.tasks.firstOrNull { it.id == event.linkedTaskId }
                        GlassCard(
                            cornerRadius = 18.dp,
                            contentPadding = PaddingValues(14.dp),
                            onClick = {
                                editingEvent = event
                                showEditor = true
                            }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(event.title, style = MaterialTheme.typography.titleMedium, color = mamo.textPrimary)
                                    Text(
                                        "${DateTimeUtils.formatShortDate(event.startAtUtc, strings.isArabic)} • ${DateTimeUtils.formatTime(event.startAtUtc, strings.isArabic)} - ${DateTimeUtils.formatTime(event.endAtUtc, strings.isArabic)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = mamo.goldAccent
                                    )
                                    if (linkedTask != null) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Icon(Icons.Default.Link, contentDescription = null, tint = mamo.goldBright, modifier = Modifier.size(14.dp))
                                            Text(linkedTask.title, style = MaterialTheme.typography.labelMedium, color = mamo.textSecondary)
                                        }
                                    }
                                }
                                IconButton(onClick = { onDeleteEvent(event) }) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = strings.delete, tint = mamo.textSecondary)
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                editingEvent = null
                showEditor = true
            },
            containerColor = mamo.goldBright,
            contentColor = com.example.ui.theme.DarkNavy,
            shape = CircleShape,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("add_event_fab")
        ) {
            Icon(Icons.Default.Add, contentDescription = strings.addEvent)
        }
    }

    if (showEditor) {
        EventEditorDialog(
            initial = editingEvent,
            selectedEpochDay = selectedEpochDay,
            tasks = state.tasks,
            onDismiss = { showEditor = false },
            onSave = { ev ->
                onSaveEvent(ev)
                showEditor = false
            }
        )
    }
}

@Composable
fun EventEditorDialog(
    initial: EventEntity?,
    selectedEpochDay: Long,
    tasks: List<TaskEntity>,
    onDismiss: () -> Unit,
    onSave: (EventEntity) -> Unit
) {
    val strings = LocalStrings.current
    val mamo = LocalMamoColors.current

    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var description by remember { mutableStateOf(initial?.description.orEmpty()) }
    var startHour by remember {
        mutableIntStateOf(
            if (initial != null) Calendar.getInstance().apply { timeInMillis = initial.startAtUtc }.get(Calendar.HOUR_OF_DAY) else 10
        )
    }
    var reminderOffset by remember { mutableIntStateOf(initial?.reminderOffsetMinutes ?: 30) }
    var linkedTaskId by remember { mutableStateOf(initial?.linkedTaskId) }
    var recurrence by remember { mutableStateOf(initial?.recurrenceRule ?: RecurrenceType.NONE.name) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) strings.addEvent else strings.editEvent, color = mamo.goldBright) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(strings.eventTitle) },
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
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${String.format("%02d:00", startHour)} - ${String.format("%02d:00", (startHour + 1) % 24)}", color = mamo.goldBright)
                    OutlinedButton(onClick = { startHour = (startHour + 1) % 24 }) { Text("+1h") }
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(10, 30, 60).forEach { mins ->
                        FilterChip(
                            selected = reminderOffset == mins,
                            onClick = { reminderOffset = mins },
                            label = { Text("$mins ${strings.minutesShort}") }
                        )
                    }
                }
                if (tasks.isNotEmpty()) {
                    Text(strings.linkedTaskLabel, style = MaterialTheme.typography.labelMedium, color = mamo.textSecondary)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = linkedTaskId == null,
                            onClick = { linkedTaskId = null },
                            label = { Text(strings.noLinkedTask) }
                        )
                        tasks.take(6).forEach { task ->
                            FilterChip(
                                selected = linkedTaskId == task.id,
                                onClick = { linkedTaskId = task.id },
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
                    val startBase = DateTimeUtils.startOfEpochDayMillis(selectedEpochDay)
                    val cal = Calendar.getInstance().apply {
                        timeInMillis = startBase
                        set(Calendar.HOUR_OF_DAY, startHour)
                        set(Calendar.MINUTE, 0)
                    }
                    val startUtc = cal.timeInMillis
                    val endUtc = startUtc + 3_600_000L
                    onSave(
                        (initial ?: EventEntity(
                            title = title,
                            startAtUtc = startUtc,
                            endAtUtc = endUtc,
                            zoneIdAtCreation = TimeZone.getDefault().id
                        )).copy(
                            title = title.trim(),
                            description = description.trim(),
                            startAtUtc = startUtc,
                            endAtUtc = endUtc,
                            zoneIdAtCreation = TimeZone.getDefault().id,
                            linkedTaskId = linkedTaskId,
                            reminderOffsetMinutes = reminderOffset,
                            recurrenceRule = recurrence
                        )
                    )
                }
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}
