package com.example.data.lms

import android.util.Log
import com.example.actions.PolicyGate
import com.example.data.local.CanvasAssignmentEntity
import com.example.util.DateTimeUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

data class CanvasUserProfile(
    val id: Long,
    val name: String,
    val primaryEmail: String?
)

/**
 * Real Canvas LMS REST API v1 client (OkHttp + Bearer personal access token).
 * Communicates strictly over HTTPS (or local dev loopback) with zero hardcoded credentials.
 */
class CanvasLmsClient {
    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    suspend fun verifyConnection(rawBaseUrl: String, token: String): Result<CanvasUserProfile> =
        withContext(Dispatchers.IO) {
            val baseUrl = PolicyGate.sanitizeCanvasBaseUrl(rawBaseUrl)
                ?: return@withContext Result.failure(
                    IllegalArgumentException("Enter a valid HTTPS Canvas URL (e.g., https://school.instructure.com).")
                )
            val cleanToken = token.trim()
            if (cleanToken.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Access token is required."))
            }

            try {
                val request = Request.Builder()
                    .url("$baseUrl/api/v1/users/self")
                    .header("Authorization", "Bearer $cleanToken")
                    .header("Accept", "application/json")
                    .get()
                    .build()

                httpClient.newCall(request).execute().use { resp ->
                    if (resp.code == 401 || resp.code == 403) {
                        return@use Result.failure(
                            IllegalStateException("Canvas rejected the access token (HTTP ${resp.code}).")
                        )
                    }
                    if (!resp.isSuccessful) {
                        return@use Result.failure(
                            IllegalStateException("Canvas returned HTTP ${resp.code}.")
                        )
                    }
                    val body = resp.body?.string().orEmpty()
                    val obj = JSONObject(body)
                    Result.success(
                        CanvasUserProfile(
                            id = obj.optLong("id", 0L),
                            name = obj.optString("name").ifBlank { obj.optString("short_name", "Canvas Student") },
                            primaryEmail = obj.optString("primary_email").ifBlank { null }
                        )
                    )
                }
            } catch (e: Exception) {
                Log.w(TAG, "Canvas profile verification failed", e)
                Result.failure(e)
            }
        }

    suspend fun fetchAssignments(rawBaseUrl: String, token: String): Result<List<CanvasAssignmentEntity>> =
        withContext(Dispatchers.IO) {
            val baseUrl = PolicyGate.sanitizeCanvasBaseUrl(rawBaseUrl)
                ?: return@withContext Result.failure(IllegalArgumentException("Invalid Canvas URL."))
            val cleanToken = token.trim()
            if (cleanToken.isEmpty()) {
                return@withContext Result.failure(IllegalStateException("Canvas access token is missing."))
            }

            try {
                // 1. Fetch active courses
                val coursesReq = Request.Builder()
                    .url("$baseUrl/api/v1/courses?enrollment_state=active&per_page=25")
                    .header("Authorization", "Bearer $cleanToken")
                    .header("Accept", "application/json")
                    .get()
                    .build()

                val courses = mutableListOf<Pair<Long, String>>()
                httpClient.newCall(coursesReq).execute().use { resp ->
                    if (resp.code == 401 || resp.code == 403) {
                        return@withContext Result.failure(
                            IllegalStateException("Canvas token expired or unauthorized (HTTP ${resp.code}).")
                        )
                    }
                    if (!resp.isSuccessful) {
                        return@withContext Result.failure(
                            IllegalStateException("Failed loading courses (HTTP ${resp.code}).")
                        )
                    }
                    val arr = JSONArray(resp.body?.string().orEmpty())
                    for (i in 0 until arr.length()) {
                        val c = arr.optJSONObject(i) ?: continue
                        val id = c.optLong("id", -1L)
                        if (id <= 0L) continue
                        val code = c.optString("course_code").trim()
                        val name = c.optString("name").trim()
                        val label = code.ifBlank { name.ifBlank { "Course $id" } }
                        courses += id to label
                    }
                }

                // 2. Fetch assignments per active course with submission state
                val collected = mutableListOf<CanvasAssignmentEntity>()
                val now = System.currentTimeMillis()
                for ((courseId, courseName) in courses.take(15)) {
                    val req = Request.Builder()
                        .url("$baseUrl/api/v1/courses/$courseId/assignments?include[]=submission&order_by=due_at&per_page=30")
                        .header("Authorization", "Bearer $cleanToken")
                        .header("Accept", "application/json")
                        .get()
                        .build()
                    runCatching {
                        httpClient.newCall(req).execute().use { resp ->
                            if (!resp.isSuccessful) return@use
                            val arr = JSONArray(resp.body?.string().orEmpty())
                            for (i in 0 until arr.length()) {
                                val item = arr.optJSONObject(i) ?: continue
                                val id = item.optLong("id", -1L)
                                if (id <= 0L) continue
                                if (!item.optBoolean("published", true)) continue

                                val title = item.optString("name").trim().ifBlank { "Untitled Assignment" }
                                val dueRaw = item.optString("due_at").trim().ifBlank { null }
                                    ?.takeUnless { it.equals("null", ignoreCase = true) }
                                val parsedDue = parseIsoUtcToLocal(dueRaw)
                                val points = if (item.has("points_possible") && !item.isNull("points_possible")) {
                                    item.optDouble("points_possible")
                                } else {
                                    null
                                }
                                val sub = item.optJSONObject("submission")
                                val workflow = sub?.optString("workflow_state").orEmpty()
                                val submitted = workflow in setOf("submitted", "graded", "pending_review") ||
                                    (sub != null && !sub.isNull("submitted_at") && sub.optString("submitted_at").isNotBlank())
                                val htmlUrl = item.optString("html_url").trim()

                                collected += CanvasAssignmentEntity(
                                    assignmentId = id,
                                    courseId = courseId,
                                    courseName = courseName,
                                    title = title,
                                    dueDateIso = parsedDue?.first,
                                    dueTime24h = parsedDue?.second,
                                    dueDisplay = if (parsedDue != null) {
                                        "${DateTimeUtils.formatReadableDate(parsedDue.first)} at ${DateTimeUtils.formatTime12h(parsedDue.second)}"
                                    } else {
                                        "No due date"
                                    },
                                    pointsPossible = points,
                                    submitted = submitted,
                                    htmlUrl = htmlUrl,
                                    syncedAtMillis = now
                                )
                            }
                        }
                    }
                }

                // Deduplicate and sort unsubmitted/upcoming first
                val sorted = collected
                    .distinctBy { it.assignmentId }
                    .sortedWith(
                        compareBy<CanvasAssignmentEntity> { it.submitted }
                            .thenBy { it.dueDateIso ?: "9999-12-31" }
                            .thenBy { it.dueTime24h ?: "23:59" }
                    )

                Result.success(sorted)
            } catch (e: Exception) {
                Log.w(TAG, "Canvas assignment sync failed", e)
                Result.failure(e)
            }
        }

    private fun parseIsoUtcToLocal(iso: String?): Pair<String, String>? {
        if (iso.isNullOrBlank()) return null
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss'Z'" to TimeZone.getTimeZone("UTC"),
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'" to TimeZone.getTimeZone("UTC"),
            "yyyy-MM-dd'T'HH:mm:ssXXX" to TimeZone.getDefault()
        )
        for ((pattern, tz) in patterns) {
            try {
                val parser = SimpleDateFormat(pattern, Locale.US).apply { timeZone = tz }
                val date: Date = parser.parse(iso) ?: continue
                val dateOut = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(date)
                val timeOut = SimpleDateFormat("HH:mm", Locale.US).format(date)
                return dateOut to timeOut
            } catch (_: Exception) {
            }
        }
        return null
    }

    companion object {
        private const val TAG = "CanvasLmsClient"
    }
}
