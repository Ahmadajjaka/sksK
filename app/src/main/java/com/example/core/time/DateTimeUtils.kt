package com.example.core.time

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object DateTimeUtils {

    fun currentEpochMillis(): Long = System.currentTimeMillis()

    fun currentEpochDay(zone: TimeZone = TimeZone.getDefault()): Long {
        val cal = Calendar.getInstance(zone)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return epochDayFromLocalCalendar(cal)
    }

    fun epochDayFromMillis(millis: Long, zone: TimeZone = TimeZone.getDefault()): Long {
        val cal = Calendar.getInstance(zone).apply { timeInMillis = millis }
        return epochDayFromLocalCalendar(cal)
    }

    private fun epochDayFromLocalCalendar(cal: Calendar): Long {
        val year = cal.get(Calendar.YEAR)
        val dayOfYear = cal.get(Calendar.DAY_OF_YEAR)
        // Approximate monotonic local day key: YYYY * 1000 + dayOfYear? Better: exact Julian/Unix local day!
        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(year, cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH), 0, 0, 0)
        }
        return utcCal.timeInMillis / 86_400_000L
    }

    fun startOfEpochDayMillis(epochDay: Long, zone: TimeZone = TimeZone.getDefault()): Long {
        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = epochDay * 86_400_000L
        }
        val local = Calendar.getInstance(zone).apply {
            set(
                utcCal.get(Calendar.YEAR),
                utcCal.get(Calendar.MONTH),
                utcCal.get(Calendar.DAY_OF_MONTH),
                0, 0, 0
            )
            set(Calendar.MILLISECOND, 0)
        }
        return local.timeInMillis
    }

    fun endOfEpochDayMillis(epochDay: Long, zone: TimeZone = TimeZone.getDefault()): Long {
        val start = startOfEpochDayMillis(epochDay, zone)
        val cal = Calendar.getInstance(zone).apply {
            timeInMillis = start
            add(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MILLISECOND, -1)
        }
        return cal.timeInMillis
    }

    fun formatDateHeader(millis: Long, isArabic: Boolean): String {
        val locale = if (isArabic) Locale("ar") else Locale.ENGLISH
        val pattern = if (isArabic) "EEEE، d MMMM yyyy" else "EEEE, MMM d, yyyy"
        return SimpleDateFormat(pattern, locale).apply {
            timeZone = TimeZone.getDefault()
        }.format(Date(millis))
    }

    fun formatShortDate(millis: Long, isArabic: Boolean): String {
        val locale = if (isArabic) Locale("ar") else Locale.ENGLISH
        val pattern = if (isArabic) "d MMM" else "MMM d"
        return SimpleDateFormat(pattern, locale).apply {
            timeZone = TimeZone.getDefault()
        }.format(Date(millis))
    }

    fun formatTime(millis: Long, isArabic: Boolean, is24Hour: Boolean = false): String {
        val locale = if (isArabic) Locale("ar") else Locale.ENGLISH
        val pattern = if (is24Hour) "HH:mm" else "hh:mm a"
        return SimpleDateFormat(pattern, locale).apply {
            timeZone = TimeZone.getDefault()
        }.format(Date(millis))
    }

    fun formatClockDigital(millis: Long, is24Hour: Boolean = true, isArabic: Boolean = false): String {
        val locale = if (isArabic) Locale("ar") else Locale.ENGLISH
        val pattern = if (is24Hour) "HH:mm" else "hh:mm a"
        return SimpleDateFormat(pattern, locale).apply {
            timeZone = TimeZone.getDefault()
        }.format(Date(millis))
    }

    fun formatLiveClock(millis: Long, isArabic: Boolean, is24Hour: Boolean): String {
        val locale = if (isArabic) Locale("ar") else Locale.ENGLISH
        val pattern = if (is24Hour) "HH:mm:ss" else "hh:mm:ss a"
        return SimpleDateFormat(pattern, locale).apply {
            timeZone = TimeZone.getDefault()
        }.format(Date(millis))
    }

    fun formatAlarmTime(hour: Int, minute: Int, isArabic: Boolean, is24Hour: Boolean = false): String {
        val zone = TimeZone.getDefault()
        val cal = Calendar.getInstance(zone).apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
        }
        val locale = if (isArabic) Locale("ar") else Locale.ENGLISH
        val pattern = if (is24Hour) "HH:mm" else "hh:mm a"
        return SimpleDateFormat(pattern, locale).apply {
            timeZone = zone
        }.format(cal.time)
    }

    fun isMorning(millis: Long = System.currentTimeMillis()): Boolean {
        val hour = Calendar.getInstance().apply { timeInMillis = millis }.get(Calendar.HOUR_OF_DAY)
        return hour in 4..11
    }

    fun isAfternoon(millis: Long = System.currentTimeMillis()): Boolean {
        val hour = Calendar.getInstance().apply { timeInMillis = millis }.get(Calendar.HOUR_OF_DAY)
        return hour in 12..16
    }

    fun currentTimezoneDisplay(): String {
        val tz = TimeZone.getDefault()
        return "${tz.id} (${tz.getDisplayName(false, TimeZone.SHORT)})"
    }

    fun computeNextAlarmTriggerMillis(
        hour: Int,
        minute: Int,
        repeatDaysMask: Int,
        nowMillis: Long = System.currentTimeMillis(),
        zone: TimeZone = TimeZone.getDefault()
    ): Long {
        val candidate = Calendar.getInstance(zone).apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (repeatDaysMask == 0) {
            if (candidate.timeInMillis <= nowMillis) {
                candidate.add(Calendar.DAY_OF_MONTH, 1)
            }
            return candidate.timeInMillis
        }
        for (offset in 0..7) {
            val check = (candidate.clone() as Calendar).apply {
                add(Calendar.DAY_OF_MONTH, offset)
            }
            val dayIndex = check.get(Calendar.DAY_OF_WEEK) - 1 // Sunday = 0 .. Saturday = 6
            val bit = 1 shl dayIndex
            if ((repeatDaysMask and bit) != 0 && check.timeInMillis > nowMillis) {
                return check.timeInMillis
            }
        }
        candidate.add(Calendar.DAY_OF_MONTH, 1)
        return candidate.timeInMillis
    }

    /**
     * Recomputes wall-clock adjusted UTC epoch when a future event was created in another timezone
     * or across DST shifts if the user opted for local wall-clock anchoring.
     */
    fun adjustForTimezoneChange(
        originalUtc: Long,
        originalZoneId: String,
        targetZone: TimeZone = TimeZone.getDefault()
    ): Long {
        val oldZone = TimeZone.getTimeZone(originalZoneId)
        val oldOffset = oldZone.getOffset(originalUtc)
        val newOffset = targetZone.getOffset(originalUtc)
        return originalUtc + (oldOffset - newOffset)
    }
}
