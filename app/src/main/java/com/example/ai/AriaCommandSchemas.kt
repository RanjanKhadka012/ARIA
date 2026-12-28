package com.example.ai

import com.google.firebase.ai.type.Schema

enum class AriaActionType(val wireValue: String) {
    CREATE_TASK("create_task"),
    COMPLETE_TASK("complete_task"),
    DELETE_TASK("delete_task"),
    CREATE_REMINDER("create_reminder"),
    DELETE_REMINDER("delete_reminder"),
    CREATE_CALENDAR_EVENT("create_calendar_event"),
    VIEW_CALENDAR("view_calendar"),
    FIND_FREE_SLOT("find_free_slot"),
    DELETE_CALENDAR_EVENT("delete_calendar_event"),
    SEND_EMAIL("send_email"),
    REPLY_EMAIL("reply_email"),
    TRACK_FOLLOW_UP("track_follow_up"),
    CHECK_EMAIL("check_email"),
    SAVE_MEMORY("save_memory"),
    RUN_ROUTINE("run_routine"),
    LIST_GOOGLE_DOCS("list_google_docs"),
    CREATE_GOOGLE_DOC("create_google_doc"),
    APPEND_GOOGLE_DOC("append_google_doc"),
    READ_GOOGLE_DOC("read_google_doc"),
    LIST_GOOGLE_SHEETS("list_google_sheets"),
    CREATE_GOOGLE_SHEET("create_google_sheet"),
    APPEND_GOOGLE_SHEET("append_google_sheet"),
    READ_GOOGLE_SHEET("read_google_sheet"),
    SEARCH_YOUTUBE("search_youtube"),
    PLAY_YOUTUBE_MUSIC("play_youtube_music"),
    CHECK_ASSIGNMENTS("check_assignments"),
    OPEN_APP("open_app"),
    OPEN_WEBSITE("open_website"),
    WEB_SEARCH("web_search"),
    DAILY_SUMMARY("daily_summary"),
    UNDO_LAST_ACTION("undo_last_action"),
    GENERAL_ANSWER("general_answer"),
    UNSUPPORTED("unsupported");

    companion object {
        fun fromWire(value: String?): AriaActionType =
            entries.firstOrNull { it.wireValue.equals(value?.trim(), ignoreCase = true) }
                ?: UNSUPPORTED
    }
}

data class PlannedStep(
    val stepNumber: Int,
    val actionType: AriaActionType,
    val titleOrSubject: String? = null,
    val descriptionOrBody: String? = null,
    val dateIso: String? = null,
    val time24h: String? = null,
    val durationMinutes: Int = 60,
    val priority: String = "Medium",
    val recipient: String? = null,
    val targetNameOrUrl: String? = null,
    val offsetMinutes: Int? = null,
    val accountEmail: String? = null,
    val recurrence: String? = null,
    val requiresConfirmation: Boolean = false
)

data class CommandPlan(
    val assistantReply: String,
    val needsClarification: Boolean = false,
    val clarificationQuestion: String? = null,
    val steps: List<PlannedStep> = emptyList()
)

data class NluResult(
    val plan: CommandPlan,
    val modelUsed: String,
    val fallbackUsed: Boolean,
    val fallbackReason: String? = null
)

object AriaSchemas {
    private val stepSchema = Schema.obj(
        properties = mapOf(
            "step_number" to Schema.integer(description = "1-based execution order"),
            "action_type" to Schema.enumeration(
                values = AriaActionType.entries.map { it.wireValue },
                description = "Supported ARIA action category"
            ),
            "title_or_subject" to Schema.string(description = "Task title, calendar event title, doc/sheet title, email subject, or video/song query"),
            "description_or_body" to Schema.string(description = "Reminder text, event notes, email body, doc text to write/append, or comma-separated sheet row values"),
            "date_iso" to Schema.string(description = "Date in YYYY-MM-DD format if specified"),
            "time_24h" to Schema.string(description = "Time in HH:MM 24-hour format if specified"),
            "duration_minutes" to Schema.integer(description = "Duration in minutes for calendar events or free slot search"),
            "priority" to Schema.enumeration(
                values = listOf("Low", "Medium", "High"),
                description = "Task priority"
            ),
            "recipient" to Schema.string(description = "Email recipient address or contact name"),
            "target_name_or_url" to Schema.string(description = "App name, website URL, web search query, existing doc/sheet title, or YouTube search query"),
            "offset_minutes" to Schema.integer(description = "Minutes before calendar event for event-relative reminders"),
            "account_email" to Schema.string(description = "Optional specific Gmail/Google account email if user requests a non-default account"),
            "recurrence" to Schema.enumeration(
                values = listOf("NONE", "DAILY", "WEEKDAYS", "WEEKLY"),
                description = "Optional recurrence cadence for recurring tasks/habits"
            ),
            "requires_confirmation" to Schema.boolean(description = "True for sensitive actions such as sending email or deleting items")
        ),
        optionalProperties = listOf(
            "title_or_subject",
            "description_or_body",
            "date_iso",
            "time_24h",
            "duration_minutes",
            "priority",
            "recipient",
            "target_name_or_url",
            "offset_minutes",
            "account_email",
            "recurrence"
        )
    )

    val commandPlanSchema = Schema.obj(
        properties = mapOf(
            "assistant_reply" to Schema.string(description = "Concise, helpful natural-language response for visual display and TTS"),
            "needs_clarification" to Schema.boolean(description = "True if critical parameters are missing"),
            "clarification_question" to Schema.string(description = "Short question asking for missing information"),
            "steps" to Schema.array(
                items = stepSchema,
                description = "Ordered sequence of actions to execute"
            )
        ),
        optionalProperties = listOf("clarification_question")
    )
}
