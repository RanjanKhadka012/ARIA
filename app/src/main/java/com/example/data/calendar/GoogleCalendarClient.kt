package com.example.data.calendar

import com.example.data.local.GoogleCalendarEventEntity
import com.example.util.DateTimeUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

data class GoogleCalendarProfile(
    val calendarId: String,
    val summary: String,
    val timeZone: String
)

class GoogleAuthUnauthorizedException(message: String) : IOException(message)

/**
 * Direct Google Calendar API v3 client using OkHttp and OAuth 2.0 Bearer tokens
 * issued via Google Identity Services AuthorizationClient.
 */
class GoogleCalendarClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()
) {
    suspend fun fetchPrimaryCalendarInfo(accessToken: String): Result<GoogleCalendarProfile> =
        withContext(Dispatchers.IO) {
            runCatching {
                val request = Request.Builder()
                    .url("$BASE_URL/calendars/primary")
                    .header("Authorization", "Bearer $accessToken")
                    .header("Accept", "application/json")
                    .get()
                    .build()

                httpClient.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (response.code == 401) {
                        throw GoogleAuthUnauthorizedException("Google Calendar authorization expired.")
                    }
                    if (!response.isSuccessful) {
                        throw IOException(extractGoogleApiError(body, response.code))
                    }
                    val json = JSONObject(body)
                    GoogleCalendarProfile(
                        calendarId = json.optString("id", "primary"),
                        summary = json.optString("summary", "Primary Calendar"),
                        timeZone = json.optString("timeZone", TimeZone.getDefault().id)
                    )
                }
            }
        }

    suspend fun fetchEventsForRange(
        accessToken: String,
        startDateIso: String,
        endDateIso: String
    ): Result<List<GoogleCalendarEventEntity>> = withContext(Dispatchers.IO) {
        runCatching {
            val timeMin = formatRfc3339(DateTimeUtils.toEpochMillis(startDateIso, "00:00"))
            val endMillis = DateTimeUtils.toEpochMillis(endDateIso, "23:59") + 59_000L
            val timeMax = formatRfc3339(endMillis)

            val collected = mutableListOf<GoogleCalendarEventEntity>()
            var pageToken: String? = null
            var pages = 0

            do {
                val urlBuilder = "$BASE_URL/calendars/primary/events".toHttpUrl().newBuilder()
                    .addQueryParameter("singleEvents", "true")
                    .addQueryParameter("orderBy", "startTime")
                    .addQueryParameter("maxResults", "250")
                    .addQueryParameter("timeMin", timeMin)
                    .addQueryParameter("timeMax", timeMax)
                if (!pageToken.isNullOrBlank()) {
                    urlBuilder.addQueryParameter("pageToken", pageToken)
                }

                val request = Request.Builder()
                    .url(urlBuilder.build())
                    .header("Authorization", "Bearer $accessToken")
                    .header("Accept", "application/json")
                    .get()
                    .build()

                httpClient.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (response.code == 401) {
                        throw GoogleAuthUnauthorizedException("Google Calendar authorization expired.")
                    }
                    if (!response.isSuccessful) {
                        throw IOException(extractGoogleApiError(body, response.code))
                    }

                    val json = JSONObject(body)
                    val items = json.optJSONArray("items")
                    if (items != null) {
                        for (i in 0 until items.length()) {
                            val obj = items.optJSONObject(i) ?: continue
                            parseEventEntity(obj)?.let { collected += it }
                        }
                    }
                    pageToken = json.optString("nextPageToken").takeIf { it.isNotBlank() }
                }
                pages++
            } while (pageToken != null && pages < 5)

            collected
        }
    }

    suspend fun createEvent(
        accessToken: String,
        title: String,
        dateIso: String,
        startTime24h: String,
        durationMinutes: Int,
        description: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val startMillis = DateTimeUtils.toEpochMillis(dateIso, startTime24h)
            val endMillis = startMillis + durationMinutes.coerceIn(15, 720) * 60_000L
            val tzId = TimeZone.getDefault().id

            val payload = JSONObject().apply {
                put("summary", title.trim())
                if (description.isNotBlank()) put("description", description.trim())
                put("start", JSONObject().apply {
                    put("dateTime", formatRfc3339(startMillis))
                    put("timeZone", tzId)
                })
                put("end", JSONObject().apply {
                    put("dateTime", formatRfc3339(endMillis))
                    put("timeZone", tzId)
                })
            }

            val request = Request.Builder()
                .url("$BASE_URL/calendars/primary/events")
                .header("Authorization", "Bearer $accessToken")
                .header("Accept", "application/json")
                .post(payload.toString().toRequestBody(JSON_MEDIA))
                .build()

            httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (response.code == 401) {
                    throw GoogleAuthUnauthorizedException("Google Calendar authorization expired.")
                }
                if (!response.isSuccessful) {
                    throw IOException(extractGoogleApiError(body, response.code))
                }
                val created = JSONObject(body)
                created.optString("id").takeIf { it.isNotBlank() }
                    ?: throw IOException("Google Calendar did not return an event ID.")
            }
        }
    }

    suspend fun updateEvent(
        accessToken: String,
        googleEventId: String,
        title: String,
        dateIso: String,
        startTime24h: String,
        durationMinutes: Int,
        description: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val startMillis = DateTimeUtils.toEpochMillis(dateIso, startTime24h)
            val endMillis = startMillis + durationMinutes.coerceIn(15, 720) * 60_000L
            val tzId = TimeZone.getDefault().id

            val payload = JSONObject().apply {
                put("summary", title.trim())
                put("description", description.trim())
                put("start", JSONObject().apply {
                    put("dateTime", formatRfc3339(startMillis))
                    put("timeZone", tzId)
                })
                put("end", JSONObject().apply {
                    put("dateTime", formatRfc3339(endMillis))
                    put("timeZone", tzId)
                })
            }

            val request = Request.Builder()
                .url("$BASE_URL/calendars/primary/events/$googleEventId")
                .header("Authorization", "Bearer $accessToken")
                .header("Accept", "application/json")
                .patch(payload.toString().toRequestBody(JSON_MEDIA))
                .build()

            httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (response.code == 401) {
                    throw GoogleAuthUnauthorizedException("Google Calendar authorization expired.")
                }
                if (!response.isSuccessful) {
                    throw IOException(extractGoogleApiError(body, response.code))
                }
            }
        }
    }

    suspend fun deleteEvent(accessToken: String, googleEventId: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val request = Request.Builder()
                    .url("$BASE_URL/calendars/primary/events/$googleEventId")
                    .header("Authorization", "Bearer $accessToken")
                    .delete()
                    .build()

                httpClient.newCall(request).execute().use { response ->
                    if (response.code == 401) {
                        throw GoogleAuthUnauthorizedException("Google Calendar authorization expired.")
                    }
                    if (!response.isSuccessful && response.code != 404 && response.code != 410) {
                        val body = response.body?.string().orEmpty()
                        throw IOException(extractGoogleApiError(body, response.code))
                    }
                }
            }
        }

    internal fun parseEventEntity(obj: JSONObject): GoogleCalendarEventEntity? {
        if (obj.optString("status") == "cancelled") return null
        val id = obj.optString("id").takeIf { it.isNotBlank() } ?: return null
        val title = obj.optString("summary").trim().ifBlank { "Untitled Event" }
        val description = obj.optString("description", "").trim()
        val location = obj.optString("location", "").trim()
        val htmlLink = obj.optString("htmlLink", "")

        val startObj = obj.optJSONObject("start") ?: return null
        val endObj = obj.optJSONObject("end")

        val allDayDate = startObj.optString("date").takeIf { it.isNotBlank() }
        if (allDayDate != null) {
            return GoogleCalendarEventEntity(
                googleEventId = id,
                title = title,
                dateIso = allDayDate,
                startTime24h = "00:00",
                durationMinutes = 60,
                notes = listOfNotNull(
                    description.takeIf { it.isNotBlank() },
                    location.takeIf { it.isNotBlank() }?.let { "Location: $it" }
                ).joinToString(" · "),
                location = location,
                htmlLink = htmlLink,
                isAllDay = true
            )
        }

        val startDateTime = startObj.optString("dateTime").takeIf { it.isNotBlank() } ?: return null
        val startMillis = parseRfc3339Millis(startDateTime) ?: return null
        val endMillis = endObj?.optString("dateTime")
            ?.takeIf { it.isNotBlank() }
            ?.let { parseRfc3339Millis(it) }
            ?: (startMillis + 3_600_000L)

        val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val timeFmt = SimpleDateFormat("HH:mm", Locale.US)
        val durationMin = ((endMillis - startMillis) / 60_000L).toInt().coerceIn(15, 1440)

        return GoogleCalendarEventEntity(
            googleEventId = id,
            title = title,
            dateIso = dateFmt.format(Date(startMillis)),
            startTime24h = timeFmt.format(Date(startMillis)),
            durationMinutes = durationMin,
            notes = listOfNotNull(
                description.takeIf { it.isNotBlank() },
                location.takeIf { it.isNotBlank() }?.let { "Location: $it" }
            ).joinToString(" · "),
            location = location,
            htmlLink = htmlLink,
            isAllDay = false
        )
    }

    private fun extractGoogleApiError(body: String, code: Int): String {
        val msg = runCatching {
            JSONObject(body).optJSONObject("error")?.optString("message")
        }.getOrNull()
        return if (!msg.isNullOrBlank()) {
            "Google Calendar error ($code): $msg"
        } else {
            "Google Calendar request failed with HTTP $code."
        }
    }

    companion object {
        private const val BASE_URL = "https://www.googleapis.com/calendar/v3"
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
        private val RFC3339_REGEX = Regex(
            """^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2}):(\d{2})(?:\.\d+)?(Z|[+-]\d{2}:?\d{2})$"""
        )

        fun formatRfc3339(epochMillis: Long): String {
            val tz = TimeZone.getDefault()
            val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply {
                timeZone = tz
            }
            val offsetMillis = tz.getOffset(epochMillis)
            val sign = if (offsetMillis >= 0) "+" else "-"
            val absMinutes = kotlin.math.abs(offsetMillis) / 60_000
            val offH = absMinutes / 60
            val offM = absMinutes % 60
            return "${sdf.format(Date(epochMillis))}$sign${String.format(Locale.US, "%02d:%02d", offH, offM)}"
        }

        fun parseRfc3339Millis(value: String): Long? {
            val match = RFC3339_REGEX.matchEntire(value.trim()) ?: return null
            val year = match.groupValues[1].toInt()
            val month = match.groupValues[2].toInt() - 1
            val day = match.groupValues[3].toInt()
            val hour = match.groupValues[4].toInt()
            val minute = match.groupValues[5].toInt()
            val second = match.groupValues[6].toInt()
            val zoneToken = match.groupValues[7]
            val tzId = if (zoneToken == "Z") {
                "UTC"
            } else {
                val clean = zoneToken.replace(":", "")
                val formatted = "${clean.substring(0, 3)}:${clean.substring(3, 5)}"
                "GMT$formatted"
            }
            return Calendar.getInstance(TimeZone.getTimeZone(tzId)).apply {
                set(year, month, day, hour, minute, second)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }
    }
}
