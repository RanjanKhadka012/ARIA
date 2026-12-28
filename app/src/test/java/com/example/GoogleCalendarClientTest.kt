package com.example

import com.example.data.calendar.GoogleCalendarClient
import com.example.util.DateTimeUtils
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GoogleCalendarClientTest {

    @Test
    fun `parseRfc3339Millis parses Z and offset timestamps`() {
        val utcMillis = GoogleCalendarClient.parseRfc3339Millis("2026-12-05T18:00:00Z")
        val offsetMillis = GoogleCalendarClient.parseRfc3339Millis("2026-12-05T10:00:00-08:00")
        assertNotNull(utcMillis)
        assertNotNull(offsetMillis)
        assertEquals(utcMillis, offsetMillis)
    }

    @Test
    fun `formatRfc3339 produces valid roundtrip RFC3339 string`() {
        val originalMillis = GoogleCalendarClient.parseRfc3339Millis("2026-12-05T15:30:00Z")!!
        val formatted = GoogleCalendarClient.formatRfc3339(originalMillis)
        val roundTrip = GoogleCalendarClient.parseRfc3339Millis(formatted)
        assertEquals(originalMillis, roundTrip)
    }

    @Test
    fun `parseEventEntity parses timed and all-day Google Calendar events`() {
        val client = GoogleCalendarClient()

        val timedJson = JSONObject(
            """
            {
              "id": "evt_123",
              "status": "confirmed",
              "summary": "SE4500 Team Sync",
              "description": "Sprint review",
              "location": "Engineering 204",
              "start": { "dateTime": "2026-12-05T14:00:00Z" },
              "end": { "dateTime": "2026-12-05T15:30:00Z" }
            }
            """.trimIndent()
        )
        val timed = client.parseEventEntity(timedJson)
        assertNotNull(timed)
        assertEquals("evt_123", timed!!.googleEventId)
        assertEquals("SE4500 Team Sync", timed.title)
        assertEquals(90, timed.durationMinutes)
        assertFalse(timed.isAllDay)
        assertTrue(timed.notes.contains("Sprint review"))
        assertTrue(timed.notes.contains("Engineering 204"))

        val allDayJson = JSONObject(
            """
            {
              "id": "evt_allday",
              "status": "confirmed",
              "summary": "Finals Week",
              "start": { "date": "2026-12-07" },
              "end": { "date": "2026-12-08" }
            }
            """.trimIndent()
        )
        val allDay = client.parseEventEntity(allDayJson)
        assertNotNull(allDay)
        assertTrue(allDay!!.isAllDay)
        assertEquals("2026-12-07", allDay.dateIso)

        val cancelledJson = JSONObject("""{ "id": "evt_cancel", "status": "cancelled" }""")
        assertNull(client.parseEventEntity(cancelledJson))
    }

    @Test
    fun `findFreeSlots handles busy blocks cleanly`() {
        val slots = DateTimeUtils.findFreeSlots(
            dateIso = "2026-12-05",
            busyIntervalsMinutes = listOf((9 * 60) to (11 * 60), (14 * 60) to (15 * 60)),
            minSlotMinutes = 60
        )
        assertEquals(3, slots.size)
        assertEquals("08:00", slots[0].startTime24h)
        assertEquals("11:00", slots[1].startTime24h)
        assertEquals("15:00", slots[2].startTime24h)
    }
}
