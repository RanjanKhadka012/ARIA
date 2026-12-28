package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class AriaGoogleApp(val label: String, val shortLabel: String) {
    GMAIL("Gmail", "Gmail"),
    CALENDAR("Google Calendar", "Calendar"),
    DOCS("Google Docs", "Docs"),
    SHEETS("Google Sheets", "Sheets"),
    YOUTUBE("YouTube", "YouTube"),
    YOUTUBE_MUSIC("YouTube Music", "YT Music")
}

@Entity(tableName = "connected_google_accounts")
data class ConnectedGoogleAccountEntity(
    @PrimaryKey val email: String,
    val displayName: String,
    val grantedScopesCsv: String = "",
    val addedAtMillis: Long = System.currentTimeMillis(),
    val label: String = "",
    val lastUsedAtMillis: Long = 0L
)

@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val dueDateIso: String,
    val priority: String = "Medium",
    val isCompleted: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val recurrence: String = "NONE", // "NONE", "DAILY", "WEEKDAYS", "WEEKLY"
    val streakCount: Int = 0,
    val lastCompletedDateIso: String? = null
)

@Entity(tableName = "reminders")
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val description: String,
    val dateIso: String,
    val time24h: String,
    val relatedEventTitle: String? = null,
    val offsetMinutes: Int? = null,
    val isDismissed: Boolean = false,
    val workRequestId: String? = null,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "calendar_events")
data class CalendarEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val dateIso: String,
    val startTime24h: String,
    val durationMinutes: Int = 60,
    val notes: String = "",
    val deviceEventId: Long? = null,
    val googleEventId: String? = null,
    val isAllDay: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "google_calendar_events")
data class GoogleCalendarEventEntity(
    @PrimaryKey val googleEventId: String,
    val title: String,
    val dateIso: String,
    val startTime24h: String,
    val durationMinutes: Int = 60,
    val notes: String = "",
    val location: String = "",
    val htmlLink: String = "",
    val isAllDay: Boolean = false,
    val syncedAtMillis: Long = System.currentTimeMillis()
) {
    fun toCalendarEventEntity(): CalendarEventEntity = CalendarEventEntity(
        id = 0L,
        title = title,
        dateIso = dateIso,
        startTime24h = startTime24h,
        durationMinutes = durationMinutes,
        notes = notes,
        googleEventId = googleEventId,
        isAllDay = isAllDay,
        createdAtMillis = syncedAtMillis
    )
}

@Entity(tableName = "action_history")
data class ActionHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMillis: Long = System.currentTimeMillis(),
    val actionType: String,
    val commandText: String,
    val outcome: String, // "Success", "Failed", "Cancelled"
    val errorDetail: String? = null,
    val undoKind: String? = null,
    val undoPayloadJson: String? = null,
    val undoConsumed: Boolean = false
)

@Entity(tableName = "canvas_assignments")
data class CanvasAssignmentEntity(
    @PrimaryKey val assignmentId: Long,
    val courseId: Long,
    val courseName: String,
    val title: String,
    val dueDateIso: String?,
    val dueTime24h: String?,
    val dueDisplay: String,
    val pointsPossible: Double?,
    val submitted: Boolean,
    val htmlUrl: String,
    val syncedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "email_contacts")
data class EmailContactEntity(
    @PrimaryKey val email: String,
    val displayName: String,
    val source: String = "MANUAL", // "SENT", "RECEIVED", "DIRECTORY", "CONTACT", "MANUAL"
    val sentCount: Int = 0,
    val lastEmailedMillis: Long = 0L,
    val organization: String = "",
    val accountEmail: String = "",
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "follow_ups")
data class FollowUpEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val recipientName: String,
    val recipientEmail: String = "",
    val subject: String = "",
    val threadId: String = "",
    val accountEmail: String = "",
    val checkAfterMillis: Long,
    val status: String = "PENDING", // "PENDING", "REPLIED", "NOTIFIED", "DISMISSED"
    val notes: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "routines")
data class RoutineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val triggerPhrase: String,
    val commandsCsv: String, // newline-separated voice/text commands to chain
    val description: String = "",
    val lastRunMillis: Long = 0L,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "memory_notes")
data class MemoryNoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: String = "PREFERENCE", // "PREFERENCE", "NOTE", "CONTEXT"
    val content: String,
    val isPinned: Boolean = true,
    val createdAtMillis: Long = System.currentTimeMillis()
)

