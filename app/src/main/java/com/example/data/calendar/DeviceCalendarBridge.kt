package com.example.data.calendar

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.data.local.CalendarEventEntity
import com.example.util.DateTimeUtils
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Real Android CalendarContract bridge for reading, creating, and deleting
 * events on the user's device calendar when READ_CALENDAR / WRITE_CALENDAR are granted.
 */
class DeviceCalendarBridge(private val context: Context) {

    fun hasReadPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED

    fun hasWritePermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED

    fun readEventsForRange(startDateIso: String, endDateIso: String): List<CalendarEventEntity> {
        if (!hasReadPermission()) return emptyList()
        val startMillis = DateTimeUtils.toEpochMillis(startDateIso, "00:00")
        val endMillis = DateTimeUtils.toEpochMillis(endDateIso, "23:59") + 59_000L
        val results = mutableListOf<CalendarEventEntity>()

        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().apply {
            ContentUris.appendId(this, startMillis)
            ContentUris.appendId(this, endMillis)
        }.build()

        val projection = arrayOf(
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.DESCRIPTION,
            CalendarContract.Instances.ALL_DAY
        )

        val localDateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val utcDateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val timeFmt = SimpleDateFormat("HH:mm", Locale.US)

        try {
            context.contentResolver.query(
                uri,
                projection,
                null,
                null,
                "${CalendarContract.Instances.BEGIN} ASC"
            )?.use { cursor ->
                val idxId = cursor.getColumnIndex(CalendarContract.Instances.EVENT_ID)
                val idxTitle = cursor.getColumnIndex(CalendarContract.Instances.TITLE)
                val idxBegin = cursor.getColumnIndex(CalendarContract.Instances.BEGIN)
                val idxEnd = cursor.getColumnIndex(CalendarContract.Instances.END)
                val idxDesc = cursor.getColumnIndex(CalendarContract.Instances.DESCRIPTION)
                val idxAllDay = cursor.getColumnIndex(CalendarContract.Instances.ALL_DAY)

                while (cursor.moveToNext()) {
                    val eventId = if (idxId >= 0) cursor.getLong(idxId) else continue
                    val title = if (idxTitle >= 0) cursor.getString(idxTitle).orEmpty() else "Event"
                    val begin = if (idxBegin >= 0) cursor.getLong(idxBegin) else continue
                    val end = if (idxEnd >= 0) cursor.getLong(idxEnd) else begin + 3_600_000L
                    val desc = if (idxDesc >= 0) cursor.getString(idxDesc).orEmpty() else ""
                    val isAllDay = idxAllDay >= 0 && cursor.getInt(idxAllDay) == 1

                    val dateIso = if (isAllDay) {
                        utcDateFmt.format(Date(begin))
                    } else {
                        localDateFmt.format(Date(begin))
                    }
                    // All-day instances stored in UTC can bleed slightly into adjacent local day queries
                    if (dateIso < startDateIso || dateIso > endDateIso) continue

                    val durationMin = if (isAllDay) 60 else ((end - begin) / 60_000L).toInt().coerceIn(15, 1440)
                    results += CalendarEventEntity(
                        id = 0L,
                        title = title.ifBlank { "Untitled Event" },
                        dateIso = dateIso,
                        startTime24h = if (isAllDay) "00:00" else timeFmt.format(Date(begin)),
                        durationMinutes = durationMin,
                        notes = desc,
                        deviceEventId = eventId,
                        isAllDay = isAllDay
                    )
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error reading device calendar events", e)
        }
        return results
    }

    fun insertDeviceEvent(event: CalendarEventEntity): Long? {
        if (!hasWritePermission() || !hasReadPermission()) return null
        val calendarId = findPrimaryCalendarId() ?: return null
        val startMillis = DateTimeUtils.toEpochMillis(event.dateIso, event.startTime24h)
        val endMillis = startMillis + event.durationMinutes * 60_000L

        val values = ContentValues().apply {
            put(CalendarContract.Events.DTSTART, startMillis)
            put(CalendarContract.Events.DTEND, endMillis)
            put(CalendarContract.Events.TITLE, event.title)
            put(CalendarContract.Events.DESCRIPTION, event.notes)
            put(CalendarContract.Events.CALENDAR_ID, calendarId)
            put(CalendarContract.Events.EVENT_TIMEZONE, TimeZone.getDefault().id)
        }
        return try {
            val inserted = context.contentResolver.insert(CalendarContract.Events.CONTENT_URI, values)
            inserted?.lastPathSegment?.toLongOrNull()
        } catch (e: Exception) {
            Log.e(TAG, "Failed inserting device calendar event", e)
            null
        }
    }

    fun deleteDeviceEvent(deviceEventId: Long): Boolean {
        if (!hasWritePermission()) return false
        return try {
            val uri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, deviceEventId)
            context.contentResolver.delete(uri, null, null) > 0
        } catch (e: Exception) {
            Log.e(TAG, "Failed deleting device calendar event", e)
            false
        }
    }

    fun getAvailableCalendarCount(): Int {
        if (!hasReadPermission()) return 0
        return try {
            context.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI,
                arrayOf(CalendarContract.Calendars._ID),
                null,
                null,
                null
            )?.use { it.count } ?: 0
        } catch (_: Exception) {
            0
        }
    }

    private fun findPrimaryCalendarId(): Long? {
        val projection = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.IS_PRIMARY
        )
        return try {
            context.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI,
                projection,
                "${CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL} >= ?",
                arrayOf(CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR.toString()),
                "${CalendarContract.Calendars.IS_PRIMARY} DESC, ${CalendarContract.Calendars.VISIBLE} DESC"
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getLong(0) else null
            } ?: context.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI,
                projection,
                "${CalendarContract.Calendars.VISIBLE} = 1",
                null,
                "${CalendarContract.Calendars.IS_PRIMARY} DESC"
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getLong(0) else null
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed querying primary calendar id", e)
            null
        }
    }

    companion object {
        private const val TAG = "DeviceCalendarBridge"
    }
}
