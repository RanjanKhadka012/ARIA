package com.example.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class TimeSlot(
    val dateIso: String,
    val startTime24h: String,
    val endTime24h: String,
    val durationMinutes: Int
)

object DateTimeUtils {
    private val isoDateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private val displayDateFormat = SimpleDateFormat("EEE, MMM d", Locale.US)
    private val displayFullDateFormat = SimpleDateFormat("EEEE, MMMM d", Locale.US)
    private val timestampFormat = SimpleDateFormat("MMM d, h:mm a", Locale.US)

    fun todayIso(): String = isoDateFormat.format(Calendar.getInstance().time)

    fun tomorrowIso(): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, 1)
        return isoDateFormat.format(cal.time)
    }

    fun addDays(dateIso: String, days: Int): String {
        val cal = parseDateCalendar(dateIso) ?: Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, days)
        return isoDateFormat.format(cal.time)
    }

    fun nextRecurrenceDate(currentDueIso: String, recurrence: String): String? {
        val base = currentDueIso.ifBlank { todayIso() }
        val today = todayIso()
        val anchor = if (base < today) today else base
        val cal = parseDateCalendar(anchor) ?: Calendar.getInstance()
        return when (recurrence.trim().uppercase()) {
            "DAILY" -> {
                cal.add(Calendar.DAY_OF_YEAR, 1)
                isoDateFormat.format(cal.time)
            }
            "WEEKDAYS" -> {
                cal.add(Calendar.DAY_OF_YEAR, 1)
                while (cal.get(Calendar.DAY_OF_WEEK) == Calendar.SATURDAY ||
                    cal.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY
                ) {
                    cal.add(Calendar.DAY_OF_YEAR, 1)
                }
                isoDateFormat.format(cal.time)
            }
            "WEEKLY" -> {
                cal.add(Calendar.DAY_OF_YEAR, 7)
                isoDateFormat.format(cal.time)
            }
            else -> null
        }
    }

    fun formatReadableDate(dateIso: String): String {
        val today = todayIso()
        val tomorrow = tomorrowIso()
        return when (dateIso) {
            today -> "Today · ${displayDateFormat.format(parseDateCalendar(dateIso)!!.time)}"
            tomorrow -> "Tomorrow · ${displayDateFormat.format(parseDateCalendar(dateIso)!!.time)}"
            else -> parseDateCalendar(dateIso)?.let { displayDateFormat.format(it.time) } ?: dateIso
        }
    }

    fun formatHeaderDate(dateIso: String): String {
        return parseDateCalendar(dateIso)?.let { displayFullDateFormat.format(it.time) } ?: dateIso
    }

    fun formatTimestamp(millis: Long): String {
        return timestampFormat.format(millis)
    }

    fun formatTime12h(time24h: String): String {
        val (h, m) = parseHourMinute(time24h) ?: return time24h
        val amPm = if (h >= 12) "PM" else "AM"
        val hour12 = when {
            h == 0 -> 12
            h > 12 -> h - 12
            else -> h
        }
        return String.format(Locale.US, "%d:%02d %s", hour12, m, amPm)
    }

    fun addMinutesToTime(dateIso: String, time24h: String, deltaMinutes: Int): Pair<String, String> {
        val cal = parseDateTimeCalendar(dateIso, time24h) ?: Calendar.getInstance()
        cal.add(Calendar.MINUTE, deltaMinutes)
        val newDate = isoDateFormat.format(cal.time)
        val newTime = String.format(
            Locale.US,
            "%02d:%02d",
            cal.get(Calendar.HOUR_OF_DAY),
            cal.get(Calendar.MINUTE)
        )
        return newDate to newTime
    }

    fun toEpochMillis(dateIso: String, time24h: String): Long {
        return parseDateTimeCalendar(dateIso, time24h)?.timeInMillis ?: System.currentTimeMillis()
    }

    fun findFreeSlots(
        dateIso: String,
        busyIntervalsMinutes: List<Pair<Int, Int>>,
        minSlotMinutes: Int = 30
    ): List<TimeSlot> {
        // Working day window: 08:00 (480) to 20:00 (1200)
        val dayStart = 8 * 60
        val dayEnd = 20 * 60
        val sorted = busyIntervalsMinutes
            .map { (s, e) -> s.coerceIn(dayStart, dayEnd) to e.coerceIn(dayStart, dayEnd) }
            .filter { it.second > it.first }
            .sortedBy { it.first }

        val merged = mutableListOf<Pair<Int, Int>>()
        for (interval in sorted) {
            if (merged.isEmpty() || interval.first > merged.last().second) {
                merged += interval
            } else {
                val last = merged.removeAt(merged.lastIndex)
                merged += last.first to maxOf(last.second, interval.second)
            }
        }

        val gaps = mutableListOf<TimeSlot>()
        var cursor = dayStart
        for ((busyStart, busyEnd) in merged) {
            if (busyStart - cursor >= minSlotMinutes) {
                gaps += TimeSlot(
                    dateIso = dateIso,
                    startTime24h = minutesToTime24h(cursor),
                    endTime24h = minutesToTime24h(busyStart),
                    durationMinutes = busyStart - cursor
                )
            }
            cursor = maxOf(cursor, busyEnd)
        }
        if (dayEnd - cursor >= minSlotMinutes) {
            gaps += TimeSlot(
                dateIso = dateIso,
                startTime24h = minutesToTime24h(cursor),
                endTime24h = minutesToTime24h(dayEnd),
                durationMinutes = dayEnd - cursor
            )
        }
        return gaps
    }

    fun time24hToMinutes(time24h: String): Int? {
        val (h, m) = parseHourMinute(time24h) ?: return null
        return h * 60 + m
    }

    fun minutesToTime24h(totalMinutes: Int): String {
        val clamped = totalMinutes.coerceIn(0, 23 * 60 + 59)
        return String.format(Locale.US, "%02d:%02d", clamped / 60, clamped % 60)
    }

    private fun parseHourMinute(time24h: String): Pair<Int, Int>? {
        val parts = time24h.trim().split(":")
        if (parts.size != 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return h to m
    }

    private fun parseDateCalendar(dateIso: String): Calendar? {
        return try {
            val date = isoDateFormat.parse(dateIso.trim()) ?: return null
            Calendar.getInstance().apply { time = date }
        } catch (_: Exception) {
            null
        }
    }

    private fun parseDateTimeCalendar(dateIso: String, time24h: String): Calendar? {
        val cal = parseDateCalendar(dateIso) ?: return null
        val (h, m) = parseHourMinute(time24h) ?: (9 to 0)
        cal.set(Calendar.HOUR_OF_DAY, h)
        cal.set(Calendar.MINUTE, m)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal
    }
}
