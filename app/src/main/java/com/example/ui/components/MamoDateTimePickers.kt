package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.i18n.LocalStrings
import com.example.core.time.DateTimeUtils
import com.example.ui.theme.LocalMamoColors
import java.util.Calendar
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MamoDatePickerDialog(
    initialYear: Int,
    initialMonth: Int,
    initialDayOfMonth: Int,
    onDismiss: () -> Unit,
    onDateSelected: (year: Int, month: Int, dayOfMonth: Int) -> Unit
) {
    val strings = LocalStrings.current
    val initialUtcMillis = remember(initialYear, initialMonth, initialDayOfMonth) {
        Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(initialYear, initialMonth, initialDayOfMonth, 12, 0, 0)
        }.timeInMillis
    }
    val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialUtcMillis)

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            GoldPrimaryButton(
                text = strings.save,
                onClick = {
                    val millis = datePickerState.selectedDateMillis ?: initialUtcMillis
                    val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                        timeInMillis = millis
                    }
                    onDateSelected(
                        utcCal.get(Calendar.YEAR),
                        utcCal.get(Calendar.MONTH),
                        utcCal.get(Calendar.DAY_OF_MONTH)
                    )
                },
                modifier = Modifier.testTag("confirm_date_picker_btn")
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancel)
            }
        }
    ) {
        DatePicker(state = datePickerState)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MamoTimePickerDialog(
    initialHour: Int,
    initialMinute: Int,
    onDismiss: () -> Unit,
    onTimeSelected: (hour: Int, minute: Int) -> Unit
) {
    val context = LocalContext.current
    val strings = LocalStrings.current
    val mamo = LocalMamoColors.current
    val is24Hour = android.text.format.DateFormat.is24HourFormat(context)
    val timePickerState = rememberTimePickerState(
        initialHour = initialHour.coerceIn(0, 23),
        initialMinute = initialMinute.coerceIn(0, 59),
        is24Hour = is24Hour
    )
    var useKeyboardInput by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.selectTimeLabel,
                    color = mamo.goldBright,
                    style = MaterialTheme.typography.titleLarge
                )
                IconButton(
                    onClick = { useKeyboardInput = !useKeyboardInput },
                    modifier = Modifier.testTag("toggle_time_input_mode_btn")
                ) {
                    Icon(
                        imageVector = if (useKeyboardInput) Icons.Default.Schedule else Icons.Default.Keyboard,
                        contentDescription = strings.selectTimeLabel,
                        tint = mamo.goldBright
                    )
                }
            }
        },
        text = {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                if (useKeyboardInput) {
                    TimeInput(state = timePickerState)
                } else {
                    TimePicker(state = timePickerState)
                }
            }
        },
        confirmButton = {
            GoldPrimaryButton(
                text = strings.save,
                onClick = { onTimeSelected(timePickerState.hour, timePickerState.minute) },
                modifier = Modifier.testTag("confirm_time_picker_btn")
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancel)
            }
        }
    )
}

@Composable
fun DatePillButton(
    year: Int,
    month: Int,
    dayOfMonth: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val mamo = LocalMamoColors.current
    val displayText = remember(year, month, dayOfMonth, strings.isArabic) {
        val cal = Calendar.getInstance().apply {
            set(year, month, dayOfMonth, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        DateTimeUtils.formatShortDate(cal.timeInMillis, strings.isArabic) + " $year"
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = mamo.glassSurface,
        border = BorderStroke(1.dp, mamo.goldAccent.copy(alpha = 0.45f)),
        modifier = modifier.defaultMinSize(minHeight = 48.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.CalendarMonth,
                contentDescription = strings.selectDateLabel,
                tint = mamo.goldBright,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = displayText,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = mamo.textPrimary
            )
        }
    }
}

@Composable
fun TimePillButton(
    hour: Int,
    minute: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    prefix: String? = null
) {
    val context = LocalContext.current
    val strings = LocalStrings.current
    val mamo = LocalMamoColors.current
    val is24Hour = android.text.format.DateFormat.is24HourFormat(context)
    val formatted = DateTimeUtils.formatAlarmTime(hour, minute, strings.isArabic, is24Hour)
    val labelText = if (prefix != null) "$prefix: $formatted" else formatted

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = mamo.glassSurface,
        border = BorderStroke(1.dp, mamo.goldAccent.copy(alpha = 0.45f)),
        modifier = modifier.defaultMinSize(minHeight = 48.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.AccessTime,
                contentDescription = strings.selectTimeLabel,
                tint = mamo.goldBright,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = labelText,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = mamo.goldBright
            )
        }
    }
}

@Composable
fun AlertDurationChipRow(
    selectedSeconds: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val mamo = LocalMamoColors.current
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = strings.alertDurationLabel,
            style = MaterialTheme.typography.labelMedium,
            color = mamo.textSecondary
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(0, 15, 30, 60, 120).forEach { secs ->
                val label = if (secs == 0) strings.untilDismissed else "$secs${strings.secondsUnit}"
                FilterChip(
                    selected = selectedSeconds == secs,
                    onClick = { onSelect(secs) },
                    label = { Text(label) }
                )
            }
        }
    }
}
