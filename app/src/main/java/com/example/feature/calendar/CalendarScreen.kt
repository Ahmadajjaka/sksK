package com.example.feature.calendar

import android.text.format.DateFormat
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
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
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
import com.example.ui.components.CircularGlassIconButton
import com.example.ui.components.DatePillButton
import com.example.ui.components.EmptyLuxuryState
import com.example.ui.components.GlassCard
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.components.MamoDatePickerDialog
import com.example.ui.components.MamoTimePickerDialog
import com.example.ui.components.MyDayTopHeader
import com.example.ui.components.TimePillButton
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
    onDeleteEvent: (EventEntity) -> Unit,
    onOpenProfileSettings: () -> Unit = {},
    onEditorSignalConsumed: () -> Unit = {}
) {
    val context = LocalContext.current
    val strings = LocalStrings.current
    val mamo = LocalMamoColors.current
    val is24Hour = DateFormat.is24HourFormat(context)

    var viewMode by remember { mutableStateOf(CalendarViewMode.MONTH) }
    var monthOffset by remember { mutableIntStateOf(0) }
    var selectedEpochDay by remember { mutableLongStateOf(DateTimeUtils.currentEpochDay()) }
    var editingEvent by remember { mutableStateOf<EventEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }

    LaunchedEffect(openEditorSignal) {
        if (openEditorSignal > 0) {
            editingEvent = null
            showEditor = true
            onEditorSignalConsumed()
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

    val weekdayNames = remember(strings.isArabic) {
        if (strings.isArabic) {
            listOf("الأحد", "الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت")
        } else {
            listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            MyDayTopHeader(
                leadingAction = {
                    CircularGlassIconButton(
                        icon = Icons.Default.Person,
                        contentDescription = strings.myAccountLabel,
                        onClick = onOpenProfileSettings
                    )
                }
            )
        }

        // Bold Title + Month Navigation Pill (Mockup 1)
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = strings.navCalendar,
                    style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold),
                    color = mamo.textPrimary
                )
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularGlassIconButton(
                        icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Previous Month",
                        onClick = { monthOffset-- }
                    )

                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = mamo.glassSurfaceElevated,
                        border = BorderStroke(1.dp, mamo.glassBorder)
                    ) {
                        Text(
                            text = monthHeader,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = mamo.textPrimary,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp)
                        )
                    }

                    CircularGlassIconButton(
                        icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Next Month",
                        onClick = { monthOffset++ }
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
        }

        if (viewMode == CalendarViewMode.MONTH) {
            item {
                GlassCard(cornerRadius = 24.dp, elevated = true, contentPadding = PaddingValues(14.dp)) {
                    // Weekday Header Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        weekdayNames.forEach { dayName ->
                            Text(
                                text = dayName,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = mamo.textSecondary,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    val daysInMonth = displayedMonthCal.getActualMaximum(Calendar.DAY_OF_MONTH)
                    val firstDayOfWeek = displayedMonthCal.get(Calendar.DAY_OF_WEEK) - 1
                    val cells = List(firstDayOfWeek) { null } + (1..daysInMonth).toList()

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        cells.chunked(7).forEach { week ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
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
                                        val hasActivity = state.events.any { it.startAtUtc <= end && it.endAtUtc >= start } ||
                                            state.tasks.any { it.dueAtUtc != null && it.dueAtUtc in start..end }
                                        val isSelected = dayEpoch == selectedEpochDay

                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable { selectedEpochDay = dayEpoch }
                                                .padding(vertical = 2.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .clip(CircleShape)
                                                    .background(if (isSelected) mamo.primaryButtonBg else Color.Transparent),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = dayNum.toString(),
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = if (isSelected) mamo.primaryButtonFg else mamo.textPrimary,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                    textAlign = TextAlign.Center
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(2.dp))
                                            if (hasActivity) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(5.dp)
                                                        .clip(CircleShape)
                                                        .background(mamo.goldBright)
                                                )
                                            } else {
                                                Spacer(modifier = Modifier.height(5.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Section Header: Upcoming Events (Mockup 1)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Eco,
                    contentDescription = null,
                    tint = mamo.goldBright,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = strings.upcomingEvents,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = mamo.textPrimary
                )
            }
        }

        if (visibleEvents.isEmpty()) {
            item {
                EmptyLuxuryState(
                    icon = Icons.Default.Event,
                    title = DateTimeUtils.formatShortDate(DateTimeUtils.startOfEpochDayMillis(selectedEpochDay), strings.isArabic),
                    subtitle = strings.noEventsToday
                )
            }
        } else {
            items(visibleEvents, key = { it.id }) { event ->
                val linkedTask = state.tasks.firstOrNull { it.id == event.linkedTaskId }
                GlassCard(
                    cornerRadius = 22.dp,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    onClick = {
                        editingEvent = event
                        showEditor = true
                    }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(mamo.softMintBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.EventAvailable,
                                contentDescription = null,
                                tint = mamo.goldBright,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = event.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = mamo.textPrimary
                            )
                            Spacer(modifier = Modifier.height(2.dp))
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
                                    text = "${DateTimeUtils.formatTime(event.startAtUtc, strings.isArabic, is24Hour)} - ${DateTimeUtils.formatTime(event.endAtUtc, strings.isArabic, is24Hour)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = mamo.textSecondary
                                )
                            }
                            if (linkedTask != null) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Default.Link, contentDescription = null, tint = mamo.goldBright, modifier = Modifier.size(14.dp))
                                    Text(linkedTask.title, style = MaterialTheme.typography.labelMedium, color = mamo.goldBright)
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

        // Full-width Emerald CTA Pill Button (Mockup 1)
        item {
            GoldPrimaryButton(
                text = strings.addEvent,
                icon = Icons.Default.Add,
                onClick = {
                    editingEvent = null
                    showEditor = true
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("add_event_fab")
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${DateTimeUtils.currentTimezoneDisplay()} • ${strings.timezoneAutoNote}",
                style = MaterialTheme.typography.labelMedium,
                color = mamo.textSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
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

    val startInitCal = remember(initial?.startAtUtc, selectedEpochDay) {
        Calendar.getInstance().apply {
            if (initial != null) {
                timeInMillis = initial.startAtUtc
            } else {
                timeInMillis = DateTimeUtils.startOfEpochDayMillis(selectedEpochDay)
                set(Calendar.HOUR_OF_DAY, 10)
                set(Calendar.MINUTE, 0)
            }
        }
    }
    val endInitCal = remember(initial?.endAtUtc, startInitCal) {
        Calendar.getInstance().apply {
            if (initial != null) {
                timeInMillis = initial.endAtUtc
            } else {
                timeInMillis = startInitCal.timeInMillis + 3_600_000L
            }
        }
    }

    var year by remember { mutableIntStateOf(startInitCal.get(Calendar.YEAR)) }
    var month by remember { mutableIntStateOf(startInitCal.get(Calendar.MONTH)) }
    var dayOfMonth by remember { mutableIntStateOf(startInitCal.get(Calendar.DAY_OF_MONTH)) }
    var startHour by remember { mutableIntStateOf(startInitCal.get(Calendar.HOUR_OF_DAY)) }
    var startMinute by remember { mutableIntStateOf(startInitCal.get(Calendar.MINUTE)) }
    var endHour by remember { mutableIntStateOf(endInitCal.get(Calendar.HOUR_OF_DAY)) }
    var endMinute by remember { mutableIntStateOf(endInitCal.get(Calendar.MINUTE)) }

    var showDatePicker by remember { mutableStateOf(false) }
    var showStartTimePicker by remember { mutableStateOf(false) }
    var showEndTimePicker by remember { mutableStateOf(false) }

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
                DatePillButton(
                    year = year,
                    month = month,
                    dayOfMonth = dayOfMonth,
                    onClick = { showDatePicker = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("event_date_picker_btn")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TimePillButton(
                        hour = startHour,
                        minute = startMinute,
                        onClick = { showStartTimePicker = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("event_start_time_picker_btn")
                    )
                    TimePillButton(
                        hour = endHour,
                        minute = endMinute,
                        onClick = { showEndTimePicker = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("event_end_time_picker_btn")
                    )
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
                    val startCal = Calendar.getInstance().apply {
                        set(year, month, dayOfMonth, startHour, startMinute, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    val endCal = Calendar.getInstance().apply {
                        set(year, month, dayOfMonth, endHour, endMinute, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    val startUtc = startCal.timeInMillis
                    val endUtc = if (endCal.timeInMillis > startUtc) endCal.timeInMillis else startUtc + 3_600_000L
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
    if (showStartTimePicker) {
        MamoTimePickerDialog(
            initialHour = startHour,
            initialMinute = startMinute,
            onDismiss = { showStartTimePicker = false },
            onTimeSelected = { h, min ->
                startHour = h
                startMinute = min
                showStartTimePicker = false
            }
        )
    }
    if (showEndTimePicker) {
        MamoTimePickerDialog(
            initialHour = endHour,
            initialMinute = endMinute,
            onDismiss = { showEndTimePicker = false },
            onTimeSelected = { h, min ->
                endHour = h
                endMinute = min
                showEndTimePicker = false
            }
        )
    }
}
