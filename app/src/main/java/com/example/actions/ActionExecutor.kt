package com.example.actions

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.ai.AriaActionType
import com.example.ai.PlannedStep
import com.example.data.local.AriaGoogleApp
import com.example.data.preferences.AriaPreferences
import com.example.data.repository.AriaRepository
import com.example.reminders.ReminderScheduler
import com.example.util.DateTimeUtils

enum class StepOutcomeStatus { DONE, FAILED, NOT_RUN, PENDING_CONFIRMATION }

data class StepExecutionReport(
    val stepNumber: Int,
    val label: String,
    val status: StepOutcomeStatus,
    val detail: String
)

data class ExecutionContext(
    var lastFoundSlotDateIso: String? = null,
    var lastFoundSlotTime24h: String? = null,
    var lastCreatedEventTitle: String? = null,
    var lastCreatedEventDateIso: String? = null,
    var lastCreatedEventTime24h: String? = null
)

data class BatchExecutionResult(
    val stepReports: List<StepExecutionReport>,
    val summaryNotes: List<String>,
    val haltedAtStep: PlannedStep? = null,
    val needsEmailAppAction: Boolean = false,
    val needsCanvasSetupAction: Boolean = false,
    val needsCalendarSetupAction: Boolean = false,
    val needsAppsHubAction: Boolean = false,
    val suggestedTabRoute: String? = null
)

class ActionExecutor(
    private val context: Context,
    private val repository: AriaRepository,
    private val silentGoogleTokenProvider: (suspend (accountEmail: String?) -> String?)? = null
) {
    private fun tokenProviderFor(explicitEmail: String?): (suspend (String) -> String?)? {
        val provider = silentGoogleTokenProvider ?: return null
        return { resolved -> provider(explicitEmail ?: resolved) }
    }

    suspend fun executeSteps(
        steps: List<PlannedStep>,
        rawCommand: String,
        prefs: AriaPreferences,
        confirmedSensitiveStep: PlannedStep? = null,
        execContext: ExecutionContext = ExecutionContext()
    ): BatchExecutionResult {
        val reports = mutableListOf<StepExecutionReport>()
        val notes = mutableListOf<String>()
        var suggestedTab: String? = null
        var emailInboxPrompt = false
        var canvasSetupPrompt = false
        var calendarSetupPrompt = false
        var appsHubPrompt = false

        for (index in steps.indices) {
            val step = steps[index]

            val isAlreadyConfirmed = confirmedSensitiveStep != null &&
                confirmedSensitiveStep.stepNumber == step.stepNumber &&
                confirmedSensitiveStep.actionType == step.actionType

            if (step.requiresConfirmation && !isAlreadyConfirmed) {
                reports += StepExecutionReport(
                    stepNumber = step.stepNumber,
                    label = describeStep(step),
                    status = StepOutcomeStatus.PENDING_CONFIRMATION,
                    detail = "Awaiting user approval"
                )
                for (rem in index + 1 until steps.size) {
                    reports += StepExecutionReport(
                        stepNumber = steps[rem].stepNumber,
                        label = describeStep(steps[rem]),
                        status = StepOutcomeStatus.NOT_RUN,
                        detail = "Waiting for confirmation"
                    )
                }
                return BatchExecutionResult(
                    stepReports = reports,
                    summaryNotes = notes,
                    haltedAtStep = step,
                    suggestedTabRoute = suggestedTab
                )
            }

            val outcome = executeSingleStep(step, rawCommand, prefs, execContext)
            if (outcome.success) {
                reports += StepExecutionReport(
                    stepNumber = step.stepNumber,
                    label = describeStep(step),
                    status = StepOutcomeStatus.DONE,
                    detail = outcome.message
                )
                notes += outcome.message
                if (outcome.suggestedTab != null) suggestedTab = outcome.suggestedTab
                if (outcome.needsEmailAppPrompt) emailInboxPrompt = true
                if (outcome.needsCanvasSetupPrompt) canvasSetupPrompt = true
                if (outcome.needsCalendarSetupPrompt) calendarSetupPrompt = true
                if (outcome.needsAppsHubPrompt) appsHubPrompt = true
            } else {
                reports += StepExecutionReport(
                    stepNumber = step.stepNumber,
                    label = describeStep(step),
                    status = StepOutcomeStatus.FAILED,
                    detail = outcome.message
                )
                notes += "Stopped at step ${step.stepNumber}: ${outcome.message}"
                if (outcome.needsAppsHubPrompt) appsHubPrompt = true
                for (rem in index + 1 until steps.size) {
                    reports += StepExecutionReport(
                        stepNumber = steps[rem].stepNumber,
                        label = describeStep(steps[rem]),
                        status = StepOutcomeStatus.NOT_RUN,
                        detail = "Not run because step ${step.stepNumber} failed"
                    )
                }
                return BatchExecutionResult(
                    stepReports = reports,
                    summaryNotes = notes,
                    needsEmailAppAction = emailInboxPrompt,
                    needsCanvasSetupAction = canvasSetupPrompt,
                    needsCalendarSetupAction = calendarSetupPrompt,
                    needsAppsHubAction = appsHubPrompt,
                    suggestedTabRoute = suggestedTab
                )
            }
        }

        return BatchExecutionResult(
            stepReports = reports,
            summaryNotes = notes,
            needsEmailAppAction = emailInboxPrompt,
            needsCanvasSetupAction = canvasSetupPrompt,
            needsCalendarSetupAction = calendarSetupPrompt,
            needsAppsHubAction = appsHubPrompt,
            suggestedTabRoute = suggestedTab
        )
    }

    private data class SingleStepOutcome(
        val success: Boolean,
        val message: String,
        val suggestedTab: String? = null,
        val needsEmailAppPrompt: Boolean = false,
        val needsCanvasSetupPrompt: Boolean = false,
        val needsCalendarSetupPrompt: Boolean = false,
        val needsAppsHubPrompt: Boolean = false
    )

    private suspend fun refreshGoogleCalendarIfStale(prefs: AriaPreferences) {
        if (!prefs.googleCalendarConnected) return
        val ageMs = System.currentTimeMillis() - prefs.googleCalendarLastSyncMillis
        if (ageMs > 60_000L) {
            repository.syncGoogleCalendarEvents(refreshTokenProvider = tokenProviderFor(null))
        }
    }

    private suspend fun executeSingleStep(
        step: PlannedStep,
        rawCommand: String,
        prefs: AriaPreferences,
        ctx: ExecutionContext
    ): SingleStepOutcome {
        return when (step.actionType) {
            AriaActionType.CREATE_TASK -> {
                val title = step.titleOrSubject ?: step.descriptionOrBody ?: "Untitled Task"
                val due = step.dateIso ?: DateTimeUtils.todayIso()
                val rec = step.recurrence?.trim()?.uppercase()?.takeIf { it in setOf("DAILY", "WEEKDAYS", "WEEKLY") } ?: "NONE"
                repository.addTask(
                    title = title,
                    dueDateIso = due,
                    priority = step.priority,
                    commandText = rawCommand,
                    recurrence = rec
                )
                val recSuffix = if (rec != "NONE") " · repeats ${rec.lowercase()}" else ""
                SingleStepOutcome(true, "Added task \"$title\" (due ${DateTimeUtils.formatReadableDate(due)}, ${step.priority}$recSuffix)")
            }

            AriaActionType.COMPLETE_TASK -> {
                val query = step.titleOrSubject ?: step.descriptionOrBody ?: rawCommand
                val completed = repository.completeTaskByTitle(query, rawCommand)
                if (completed) {
                    SingleStepOutcome(true, "Marked task matching \"$query\" complete.")
                } else {
                    repository.logAction("Complete task", rawCommand, "Failed", "Task not found")
                    SingleStepOutcome(false, "Could not find an open task matching \"$query\".")
                }
            }

            AriaActionType.DELETE_TASK -> {
                val query = step.titleOrSubject ?: step.descriptionOrBody ?: ""
                val task = repository.getPendingTasks().firstOrNull {
                    it.title.contains(query, ignoreCase = true)
                }
                if (task != null) {
                    repository.deleteTask(task, rawCommand)
                    SingleStepOutcome(true, "Deleted task \"${task.title}\".")
                } else {
                    repository.logAction("Delete task", rawCommand, "Failed", "Task not found")
                    SingleStepOutcome(false, "No matching task found to delete.")
                }
            }

            AriaActionType.FIND_FREE_SLOT -> {
                refreshGoogleCalendarIfStale(prefs)
                val dateIso = step.dateIso ?: DateTimeUtils.todayIso()
                val duration = step.durationMinutes.coerceIn(15, 480)
                val slots = repository.getFreeSlotsForDate(
                    dateIso = dateIso,
                    includeDeviceCalendar = prefs.deviceCalendarConnected,
                    minMinutes = duration,
                    includeGoogleCalendar = prefs.googleCalendarConnected
                )
                val chosen = slots.firstOrNull()
                val needsCalConnect = !prefs.googleCalendarConnected && !prefs.deviceCalendarConnected
                if (chosen != null) {
                    ctx.lastFoundSlotDateIso = chosen.dateIso
                    ctx.lastFoundSlotTime24h = chosen.startTime24h
                    repository.logAction("Found free time slot", rawCommand, "Success")
                    SingleStepOutcome(
                        success = true,
                        message = "Found open ${duration}-min slot on ${DateTimeUtils.formatReadableDate(chosen.dateIso)} at ${DateTimeUtils.formatTime12h(chosen.startTime24h)}.",
                        needsCalendarSetupPrompt = needsCalConnect
                    )
                } else {
                    repository.logAction("Find free time slot", rawCommand, "Failed", "No open block >= $duration min")
                    SingleStepOutcome(false, "No available ${duration}-minute slot found on ${DateTimeUtils.formatReadableDate(dateIso)}.")
                }
            }

            AriaActionType.CREATE_CALENDAR_EVENT -> {
                val title = step.titleOrSubject ?: "Scheduled Event"
                val dateIso = step.dateIso ?: ctx.lastFoundSlotDateIso ?: DateTimeUtils.todayIso()
                val startTime = step.time24h ?: ctx.lastFoundSlotTime24h ?: "09:00"
                val duration = step.durationMinutes
                val saved = repository.addCalendarEvent(
                    title = title,
                    dateIso = dateIso,
                    startTime24h = startTime,
                    durationMinutes = duration,
                    notes = step.descriptionOrBody.orEmpty(),
                    syncToDevice = prefs.deviceCalendarConnected,
                    syncToGoogle = prefs.googleCalendarConnected,
                    refreshTokenProvider = tokenProviderFor(step.accountEmail),
                    commandText = rawCommand
                )
                ctx.lastCreatedEventTitle = saved.title
                ctx.lastCreatedEventDateIso = saved.dateIso
                ctx.lastCreatedEventTime24h = saved.startTime24h
                val timeDisplay = DateTimeUtils.formatTime12h(saved.startTime24h)
                val calAccount = prefs.defaultEmailFor(AriaGoogleApp.CALENDAR) ?: prefs.googleCalendarAccount
                val syncTag = if (saved.googleEventId != null) {
                    " (synced to ${calAccount.ifBlank { "Google Calendar" }})"
                } else ""
                SingleStepOutcome(
                    true,
                    "Calendar event created: ${saved.title} · ${DateTimeUtils.formatReadableDate(saved.dateIso)} at $timeDisplay (${saved.durationMinutes}m)$syncTag"
                )
            }

            AriaActionType.VIEW_CALENDAR -> {
                refreshGoogleCalendarIfStale(prefs)
                val dateIso = step.dateIso ?: DateTimeUtils.todayIso()
                val events = repository.getCombinedEventsForDate(
                    dateIso = dateIso,
                    includeDeviceCalendar = prefs.deviceCalendarConnected,
                    includeGoogleCalendar = prefs.googleCalendarConnected
                )
                repository.logAction("Viewed calendar", rawCommand, "Success")
                val needsCalConnect = !prefs.googleCalendarConnected && !prefs.deviceCalendarConnected
                if (events.isEmpty()) {
                    val hint = if (needsCalConnect) " Connect Google Calendar below to see your Google events." else ""
                    SingleStepOutcome(
                        success = true,
                        message = "Your schedule is clear on ${DateTimeUtils.formatReadableDate(dateIso)}.$hint",
                        needsCalendarSetupPrompt = needsCalConnect
                    )
                } else {
                    val list = events.joinToString("; ") {
                        val whenStr = if (it.isAllDay) "All day" else "${DateTimeUtils.formatTime12h(it.startTime24h)} (${it.durationMinutes}m)"
                        "$whenStr ${it.title}"
                    }
                    SingleStepOutcome(
                        success = true,
                        message = "${DateTimeUtils.formatReadableDate(dateIso)}: $list",
                        needsCalendarSetupPrompt = needsCalConnect
                    )
                }
            }

            AriaActionType.DELETE_CALENDAR_EVENT -> {
                refreshGoogleCalendarIfStale(prefs)
                val dateIso = step.dateIso ?: DateTimeUtils.todayIso()
                val targetTitle = step.titleOrSubject.orEmpty()
                val events = repository.getCombinedEventsForDate(
                    dateIso = dateIso,
                    includeDeviceCalendar = prefs.deviceCalendarConnected,
                    includeGoogleCalendar = prefs.googleCalendarConnected
                )
                val match = events.firstOrNull {
                    targetTitle.isBlank() || it.title.contains(targetTitle, ignoreCase = true)
                }
                if (match != null && (match.id > 0L || !match.googleEventId.isNullOrBlank())) {
                    repository.deleteCalendarEvent(match, rawCommand, tokenProviderFor(step.accountEmail))
                    SingleStepOutcome(true, "Deleted calendar event \"${match.title}\".")
                } else {
                    repository.logAction("Delete calendar event", rawCommand, "Failed", "Event not found")
                    SingleStepOutcome(false, "Could not find a modifiable event matching \"$targetTitle\" on $dateIso.")
                }
            }

            AriaActionType.CREATE_REMINDER -> {
                val baseDate = step.dateIso ?: ctx.lastCreatedEventDateIso ?: DateTimeUtils.todayIso()
                val baseTime = step.time24h ?: ctx.lastCreatedEventTime24h ?: "09:00"
                val offset = step.offsetMinutes
                val (finalDate, finalTime) = if (offset != null && offset > 0) {
                    DateTimeUtils.addMinutesToTime(baseDate, baseTime, -offset)
                } else {
                    baseDate to baseTime
                }
                val desc = step.descriptionOrBody
                    ?: step.titleOrSubject
                    ?: ctx.lastCreatedEventTitle?.let { "$it starts soon" }
                    ?: "Reminder"

                val reminderId = repository.addReminder(
                    description = desc,
                    dateIso = finalDate,
                    time24h = finalTime,
                    relatedEventTitle = ctx.lastCreatedEventTitle,
                    offsetMinutes = offset,
                    commandText = rawCommand
                )
                val workId = ReminderScheduler.schedule(
                    context = context,
                    reminderId = reminderId,
                    description = desc,
                    dateIso = finalDate,
                    time24h = finalTime,
                    visualEnabled = prefs.visualNotifications,
                    audibleEnabled = prefs.audibleAlerts
                )
                repository.rescheduleReminder(
                    reminder = com.example.data.local.ReminderEntity(
                        id = reminderId,
                        description = desc,
                        dateIso = finalDate,
                        time24h = finalTime,
                        relatedEventTitle = ctx.lastCreatedEventTitle,
                        offsetMinutes = offset
                    ),
                    newDateIso = finalDate,
                    newTime24h = finalTime,
                    newWorkRequestId = workId
                )
                SingleStepOutcome(
                    true,
                    "Reminder set: $desc · ${DateTimeUtils.formatReadableDate(finalDate)} at ${DateTimeUtils.formatTime12h(finalTime)}"
                )
            }

            AriaActionType.DELETE_REMINDER -> {
                repository.logAction("Delete reminder", rawCommand, "Failed", "Use Reminders tab to delete a specific reminder")
                SingleStepOutcome(false, "Please select the reminder to delete in the Reminders tab.")
            }

            AriaActionType.SEND_EMAIL -> {
                val recipient = step.recipient.orEmpty()
                val subject = step.titleOrSubject.orEmpty()
                val body = step.descriptionOrBody.orEmpty()
                val resolvedEmail = repository.resolveAccountEmail(AriaGoogleApp.GMAIL, step.accountEmail)
                if (!resolvedEmail.isNullOrBlank()) {
                    val apiRes = repository.sendGmailViaApi(
                        explicitEmail = resolvedEmail,
                        to = recipient,
                        subject = subject,
                        body = body,
                        commandText = rawCommand,
                        refreshTokenProvider = tokenProviderFor(resolvedEmail)
                    )
                    if (apiRes.isSuccess) {
                        val used = apiRes.getOrThrow().accountEmail
                        return SingleStepOutcome(
                            success = true,
                            message = "Sent email via Gmail ($used) to $recipient.",
                            needsEmailAppPrompt = true
                        )
                    }
                }
                val launched = launchEmailComposer(recipient, subject, body)
                if (launched) {
                    repository.recordSentEmailRecipient(recipient, resolvedEmail.orEmpty())
                    repository.logAction("Opened email draft", rawCommand, "Success")
                    SingleStepOutcome(true, "Opened your email app with draft to $recipient.")
                } else {
                    repository.logAction("Send email", rawCommand, "Failed", "No Gmail token or email app")
                    SingleStepOutcome(false, "Connect a Gmail account in Apps or install an email app.")
                }
            }

            AriaActionType.REPLY_EMAIL -> {
                val query = step.recipient?.trim().orEmpty()
                val subjectHint = step.titleOrSubject?.trim().orEmpty()
                val body = step.descriptionOrBody?.trim().orEmpty()
                val msgsRes = repository.fetchGmailInbox(
                    explicitEmail = step.accountEmail,
                    query = if (query.isNotBlank()) query else subjectHint,
                    maxResults = 5,
                    refreshTokenProvider = silentGoogleTokenProvider
                )
                val target = msgsRes.getOrNull()?.data?.firstOrNull()
                if (target != null && body.isNotBlank()) {
                    val toEmail = com.example.data.google.GmailClient.parseEmailAddressHeader(target.from)
                        .firstOrNull()?.first ?: query
                    val sendRes = repository.sendGmailReplyViaApi(
                        to = toEmail,
                        subject = target.subject,
                        body = body,
                        threadId = target.threadId,
                        explicitEmail = step.accountEmail,
                        refreshTokenProvider = silentGoogleTokenProvider
                    )
                    sendRes.fold(
                        onSuccess = { SingleStepOutcome(true, "Replied to \"${target.subject}\" ($toEmail).", suggestedTab = "APPS") },
                        onFailure = { SingleStepOutcome(false, it.localizedMessage ?: "Failed to send reply.", needsAppsHubPrompt = true) }
                    )
                } else {
                    SingleStepOutcome(false, "Could not find a matching Gmail thread to reply to.", needsAppsHubPrompt = true)
                }
            }

            AriaActionType.TRACK_FOLLOW_UP -> {
                val contact = step.recipient?.trim().orEmpty().ifBlank { step.titleOrSubject?.trim().orEmpty() }
                if (contact.isBlank()) {
                    SingleStepOutcome(false, "Tell me who you want me to follow up on.")
                } else {
                    val delayMin = (step.offsetMinutes ?: 2880).coerceIn(15, 43_200) // default 2 days
                    val checkAfter = System.currentTimeMillis() + delayMin * 60_000L
                    val emailRes = repository.resolveEmailRecipient(contact, step.accountEmail, silentGoogleTokenProvider)
                    val resolvedEmail = (emailRes as? com.example.data.google.RecipientResolution.Resolved)?.candidate?.email.orEmpty()
                    val resolvedName = (emailRes as? com.example.data.google.RecipientResolution.Resolved)?.candidate?.displayName?.ifBlank { contact } ?: contact
                    repository.addFollowUp(
                        recipientName = resolvedName,
                        recipientEmail = resolvedEmail,
                        subject = step.titleOrSubject.orEmpty(),
                        accountEmail = step.accountEmail.orEmpty(),
                        checkAfterMillis = checkAfter,
                        notes = step.descriptionOrBody.orEmpty()
                    )
                    val checkLabel = if (delayMin >= 1440) "${delayMin / 1440} day(s)" else "${(delayMin / 60).coerceAtLeast(1)} hour(s)"
                    SingleStepOutcome(true, "Tracking follow-up for $resolvedName — I'll nudge you if there's no reply in $checkLabel.")
                }
            }

            AriaActionType.SAVE_MEMORY -> {
                val fact = step.descriptionOrBody?.trim().orEmpty().ifBlank { step.titleOrSubject?.trim().orEmpty() }
                if (fact.isBlank()) {
                    SingleStepOutcome(false, "Tell me what you'd like me to remember.")
                } else {
                    repository.saveMemoryNote(content = fact, category = "PREFERENCE", isPinned = true)
                    SingleStepOutcome(true, "Got it — I'll remember: \"$fact\".")
                }
            }

            AriaActionType.RUN_ROUTINE -> {
                val phrase = step.targetNameOrUrl?.trim().orEmpty().ifBlank { step.titleOrSubject?.trim().orEmpty() }
                val routine = repository.findRoutineByPhrase(phrase)
                if (routine == null) {
                    SingleStepOutcome(false, "No routine found matching \"$phrase\". You can create one in the Apps & Routines hub.")
                } else {
                    val commands = routine.commandsCsv.lines().map { it.trim() }.filter { it.isNotBlank() }
                    repository.markRoutineRun(routine.id)
                    SingleStepOutcome(
                        success = true,
                        message = "Running routine \"${routine.name}\" (${commands.size} steps): ${commands.joinToString(" → ")}"
                    )
                }
            }

            AriaActionType.CHECK_EMAIL -> {
                val query = step.targetNameOrUrl?.takeIf { it.isNotBlank() } ?: "in:inbox"
                val res = repository.fetchGmailInbox(
                    explicitEmail = step.accountEmail,
                    query = query,
                    maxResults = 6,
                    refreshTokenProvider = tokenProviderFor(step.accountEmail)
                )
                res.fold(
                    onSuccess = { scoped ->
                        repository.logAction("Checked Gmail (${scoped.accountEmail})", rawCommand, "Success")
                        val summary = if (scoped.data.isEmpty()) {
                            "Inbox for ${scoped.accountEmail} has no matching messages."
                        } else {
                            val lines = scoped.data.take(4).joinToString("; ") { msg ->
                                val tag = if (msg.isUnread) "[Unread] " else ""
                                val sender = msg.from.substringBefore("<").trim().ifBlank { msg.from }
                                "$tag${msg.subject} — $sender"
                            }
                            "Gmail (${scoped.accountEmail}): $lines"
                        }
                        SingleStepOutcome(
                            success = true,
                            message = summary,
                            needsEmailAppPrompt = true
                        )
                    },
                    onFailure = { err ->
                        repository.logAction("Check email", rawCommand, "Failed", err.localizedMessage)
                        SingleStepOutcome(
                            success = true,
                            message = "${err.localizedMessage ?: "Connect a Gmail account in Apps to read your inbox here."} You can also open the Gmail app directly.",
                            needsEmailAppPrompt = true,
                            needsAppsHubPrompt = true
                        )
                    }
                )
            }

            AriaActionType.LIST_GOOGLE_DOCS -> {
                val res = repository.listGoogleDocs(
                    explicitEmail = step.accountEmail,
                    query = step.targetNameOrUrl ?: step.titleOrSubject,
                    refreshTokenProvider = tokenProviderFor(step.accountEmail)
                )
                res.fold(
                    onSuccess = { scoped ->
                        repository.logAction("Listed Google Docs (${scoped.accountEmail})", rawCommand, "Success")
                        val summary = if (scoped.data.isEmpty()) {
                            "No Google Docs found for ${scoped.accountEmail}."
                        } else {
                            val names = scoped.data.take(5).joinToString(", ") { it.name }
                            "Google Docs (${scoped.accountEmail}): $names"
                        }
                        SingleStepOutcome(true, summary, needsAppsHubPrompt = true)
                    },
                    onFailure = { err ->
                        SingleStepOutcome(
                            false,
                            err.localizedMessage ?: "Connect a Google account for Docs in Apps.",
                            needsAppsHubPrompt = true
                        )
                    }
                )
            }

            AriaActionType.CREATE_GOOGLE_DOC -> {
                val title = step.titleOrSubject ?: step.targetNameOrUrl ?: "ARIA Document"
                val content = step.descriptionOrBody.orEmpty()
                val res = repository.createGoogleDoc(
                    explicitEmail = step.accountEmail,
                    title = title,
                    initialText = content,
                    commandText = rawCommand,
                    refreshTokenProvider = tokenProviderFor(step.accountEmail)
                )
                res.fold(
                    onSuccess = { scoped ->
                        openExternalUrl(scoped.data.webViewLink)
                        SingleStepOutcome(
                            true,
                            "Created Google Doc \"${scoped.data.name}\" in ${scoped.accountEmail}.",
                            needsAppsHubPrompt = true
                        )
                    },
                    onFailure = { err ->
                        SingleStepOutcome(
                            false,
                            err.localizedMessage ?: "Unable to create Google Doc.",
                            needsAppsHubPrompt = true
                        )
                    }
                )
            }

            AriaActionType.APPEND_GOOGLE_DOC -> {
                val docQuery = step.targetNameOrUrl ?: step.titleOrSubject ?: ""
                val text = step.descriptionOrBody.orEmpty()
                if (text.isBlank()) {
                    return SingleStepOutcome(false, "Specify the text you want to add to the Google Doc.")
                }
                val listRes = repository.listGoogleDocs(
                    explicitEmail = step.accountEmail,
                    query = docQuery.takeIf { it.isNotBlank() },
                    refreshTokenProvider = tokenProviderFor(step.accountEmail)
                )
                val docs = listRes.getOrElse { err ->
                    return SingleStepOutcome(
                        false,
                        err.localizedMessage ?: "Unable to access Google Docs.",
                        needsAppsHubPrompt = true
                    )
                }
                val target = docs.data.firstOrNull {
                    docQuery.isBlank() || it.name.contains(docQuery, ignoreCase = true)
                } ?: docs.data.firstOrNull()
                    ?: return SingleStepOutcome(false, "No Google Doc matching \"$docQuery\" was found in ${docs.accountEmail}.")

                val appendRes = repository.appendGoogleDoc(
                    explicitEmail = docs.accountEmail,
                    documentId = target.id,
                    titleHint = target.name,
                    textToAppend = text,
                    commandText = rawCommand,
                    refreshTokenProvider = tokenProviderFor(docs.accountEmail)
                )
                appendRes.fold(
                    onSuccess = {
                        SingleStepOutcome(true, "Added text to Google Doc \"${target.name}\" (${docs.accountEmail}).")
                    },
                    onFailure = { err ->
                        SingleStepOutcome(false, err.localizedMessage ?: "Failed to update Google Doc.")
                    }
                )
            }

            AriaActionType.READ_GOOGLE_DOC -> {
                val docQuery = step.targetNameOrUrl ?: step.titleOrSubject ?: ""
                val listRes = repository.listGoogleDocs(
                    explicitEmail = step.accountEmail,
                    query = docQuery.takeIf { it.isNotBlank() },
                    refreshTokenProvider = tokenProviderFor(step.accountEmail)
                )
                val docs = listRes.getOrElse { err ->
                    return SingleStepOutcome(false, err.localizedMessage ?: "Unable to access Google Docs.", needsAppsHubPrompt = true)
                }
                val target = docs.data.firstOrNull {
                    docQuery.isBlank() || it.name.contains(docQuery, ignoreCase = true)
                } ?: docs.data.firstOrNull()
                    ?: return SingleStepOutcome(false, "No Google Doc matching \"$docQuery\" found in ${docs.accountEmail}.")

                val previewRes = repository.readGoogleDoc(
                    explicitEmail = docs.accountEmail,
                    documentId = target.id,
                    refreshTokenProvider = tokenProviderFor(docs.accountEmail)
                )
                previewRes.fold(
                    onSuccess = { scoped ->
                        repository.logAction("Read Google Doc (${scoped.accountEmail})", target.name, "Success")
                        val preview = scoped.data.take(360).ifBlank { "(Document is empty)" }
                        SingleStepOutcome(true, "\"${target.name}\" (${scoped.accountEmail}): $preview")
                    },
                    onFailure = { err ->
                        SingleStepOutcome(false, err.localizedMessage ?: "Unable to read Google Doc.")
                    }
                )
            }

            AriaActionType.LIST_GOOGLE_SHEETS -> {
                val res = repository.listGoogleSheets(
                    explicitEmail = step.accountEmail,
                    query = step.targetNameOrUrl ?: step.titleOrSubject,
                    refreshTokenProvider = tokenProviderFor(step.accountEmail)
                )
                res.fold(
                    onSuccess = { scoped ->
                        repository.logAction("Listed Google Sheets (${scoped.accountEmail})", rawCommand, "Success")
                        val summary = if (scoped.data.isEmpty()) {
                            "No Google Sheets found for ${scoped.accountEmail}."
                        } else {
                            val names = scoped.data.take(5).joinToString(", ") { it.name }
                            "Google Sheets (${scoped.accountEmail}): $names"
                        }
                        SingleStepOutcome(true, summary, needsAppsHubPrompt = true)
                    },
                    onFailure = { err ->
                        SingleStepOutcome(false, err.localizedMessage ?: "Connect a Google account for Sheets in Apps.", needsAppsHubPrompt = true)
                    }
                )
            }

            AriaActionType.CREATE_GOOGLE_SHEET -> {
                val title = step.titleOrSubject ?: step.targetNameOrUrl ?: "ARIA Spreadsheet"
                val rowCells = step.descriptionOrBody
                    ?.split(",", "|")
                    ?.map { it.trim() }
                    ?.filter { it.isNotEmpty() }
                    .orEmpty()
                val res = repository.createGoogleSheet(
                    explicitEmail = step.accountEmail,
                    title = title,
                    initialRowValues = rowCells,
                    commandText = rawCommand,
                    refreshTokenProvider = tokenProviderFor(step.accountEmail)
                )
                res.fold(
                    onSuccess = { scoped ->
                        openExternalUrl(scoped.data.webViewLink)
                        SingleStepOutcome(
                            true,
                            "Created Google Sheet \"${scoped.data.name}\" in ${scoped.accountEmail}.",
                            needsAppsHubPrompt = true
                        )
                    },
                    onFailure = { err ->
                        SingleStepOutcome(false, err.localizedMessage ?: "Unable to create Google Sheet.", needsAppsHubPrompt = true)
                    }
                )
            }

            AriaActionType.APPEND_GOOGLE_SHEET -> {
                val sheetQuery = step.targetNameOrUrl ?: step.titleOrSubject ?: ""
                val rowCells = step.descriptionOrBody
                    ?.split(",", "|")
                    ?.map { it.trim() }
                    ?.filter { it.isNotEmpty() }
                    .orEmpty()
                if (rowCells.isEmpty()) {
                    return SingleStepOutcome(false, "Specify row values (comma-separated) to add to the Google Sheet.")
                }
                val listRes = repository.listGoogleSheets(
                    explicitEmail = step.accountEmail,
                    query = sheetQuery.takeIf { it.isNotBlank() },
                    refreshTokenProvider = tokenProviderFor(step.accountEmail)
                )
                val sheets = listRes.getOrElse { err ->
                    return SingleStepOutcome(false, err.localizedMessage ?: "Unable to access Google Sheets.", needsAppsHubPrompt = true)
                }
                val target = sheets.data.firstOrNull {
                    sheetQuery.isBlank() || it.name.contains(sheetQuery, ignoreCase = true)
                } ?: sheets.data.firstOrNull()
                    ?: return SingleStepOutcome(false, "No Google Sheet matching \"$sheetQuery\" found in ${sheets.accountEmail}.")

                val appendRes = repository.appendGoogleSheetRow(
                    explicitEmail = sheets.accountEmail,
                    spreadsheetId = target.id,
                    titleHint = target.name,
                    values = rowCells,
                    commandText = rawCommand,
                    refreshTokenProvider = tokenProviderFor(sheets.accountEmail)
                )
                appendRes.fold(
                    onSuccess = {
                        SingleStepOutcome(true, "Appended row (${rowCells.joinToString(", ")}) to \"${target.name}\" (${sheets.accountEmail}).")
                    },
                    onFailure = { err ->
                        SingleStepOutcome(false, err.localizedMessage ?: "Failed to update Google Sheet.")
                    }
                )
            }

            AriaActionType.READ_GOOGLE_SHEET -> {
                val sheetQuery = step.targetNameOrUrl ?: step.titleOrSubject ?: ""
                val listRes = repository.listGoogleSheets(
                    explicitEmail = step.accountEmail,
                    query = sheetQuery.takeIf { it.isNotBlank() },
                    refreshTokenProvider = tokenProviderFor(step.accountEmail)
                )
                val sheets = listRes.getOrElse { err ->
                    return SingleStepOutcome(false, err.localizedMessage ?: "Unable to access Google Sheets.", needsAppsHubPrompt = true)
                }
                val target = sheets.data.firstOrNull {
                    sheetQuery.isBlank() || it.name.contains(sheetQuery, ignoreCase = true)
                } ?: sheets.data.firstOrNull()
                    ?: return SingleStepOutcome(false, "No Google Sheet matching \"$sheetQuery\" found in ${sheets.accountEmail}.")

                val valuesRes = repository.readGoogleSheet(
                    explicitEmail = sheets.accountEmail,
                    spreadsheetId = target.id,
                    refreshTokenProvider = tokenProviderFor(sheets.accountEmail)
                )
                valuesRes.fold(
                    onSuccess = { scoped ->
                        repository.logAction("Read Google Sheet (${scoped.accountEmail})", target.name, "Success")
                        val preview = if (scoped.data.isEmpty()) {
                            "(Sheet is empty)"
                        } else {
                            scoped.data.take(4).joinToString(" | ") { row -> row.joinToString(", ") }
                        }
                        SingleStepOutcome(true, "\"${target.name}\" (${scoped.accountEmail}): $preview")
                    },
                    onFailure = { err ->
                        SingleStepOutcome(false, err.localizedMessage ?: "Unable to read Google Sheet.")
                    }
                )
            }

            AriaActionType.SEARCH_YOUTUBE,
            AriaActionType.PLAY_YOUTUBE_MUSIC -> {
                val isMusic = step.actionType == AriaActionType.PLAY_YOUTUBE_MUSIC
                val rawQuery = (step.targetNameOrUrl ?: step.titleOrSubject ?: step.descriptionOrBody ?: "").trim()
                val wantsPlaylists = rawQuery.contains("playlist", ignoreCase = true)
                val wantsLiked = rawQuery.contains("liked", ignoreCase = true) || rawQuery.contains("favorite", ignoreCase = true)

                val apiRes = when {
                    wantsPlaylists -> repository.fetchYouTubePlaylists(
                        forMusicApp = isMusic,
                        explicitEmail = step.accountEmail,
                        refreshTokenProvider = tokenProviderFor(step.accountEmail)
                    )
                    wantsLiked || rawQuery.isBlank() -> repository.fetchLikedYouTubeMedia(
                        forMusicApp = isMusic,
                        explicitEmail = step.accountEmail,
                        refreshTokenProvider = tokenProviderFor(step.accountEmail)
                    )
                    else -> repository.searchYouTubeMedia(
                        query = rawQuery,
                        forMusicApp = isMusic,
                        explicitEmail = step.accountEmail,
                        refreshTokenProvider = tokenProviderFor(step.accountEmail)
                    )
                }

                val appLabel = if (isMusic) "YouTube Music" else "YouTube"
                apiRes.fold(
                    onSuccess = { scoped ->
                        val first = scoped.data.firstOrNull()
                        if (first != null) {
                            openExternalUrl(
                                url = first.launchUrl(forMusicApp = isMusic),
                                preferredPackage = if (isMusic) {
                                    "com.google.android.apps.youtube.music"
                                } else {
                                    "com.google.android.youtube"
                                }
                            )
                            repository.logAction("Opened $appLabel (${scoped.accountEmail})", first.title, "Success")
                            SingleStepOutcome(
                                true,
                                "$appLabel (${scoped.accountEmail}): Opening \"${first.title}\" (${first.subtitle}).",
                                needsAppsHubPrompt = true
                            )
                        } else {
                            val searchUrl = if (isMusic) {
                                "https://music.youtube.com/search?q=${Uri.encode(rawQuery.ifBlank { "music" })}"
                            } else {
                                "https://www.youtube.com/results?search_query=${Uri.encode(rawQuery)}"
                            }
                            openExternalUrl(
                                url = searchUrl,
                                preferredPackage = if (isMusic) "com.google.android.apps.youtube.music" else "com.google.android.youtube"
                            )
                            SingleStepOutcome(true, "Searched $appLabel (${scoped.accountEmail}) for \"$rawQuery\".")
                        }
                    },
                    onFailure = {
                        val fallbackUrl = if (isMusic) {
                            if (rawQuery.isBlank()) "https://music.youtube.com"
                            else "https://music.youtube.com/search?q=${Uri.encode(rawQuery)}"
                        } else {
                            if (rawQuery.isBlank()) "https://www.youtube.com"
                            else "https://www.youtube.com/results?search_query=${Uri.encode(rawQuery)}"
                        }
                        val opened = openExternalUrl(
                            url = fallbackUrl,
                            preferredPackage = if (isMusic) "com.google.android.apps.youtube.music" else "com.google.android.youtube"
                        )
                        repository.logAction("Opened $appLabel search", rawCommand, if (opened) "Success" else "Failed")
                        SingleStepOutcome(
                            success = opened,
                            message = if (opened) {
                                "Opened $appLabel for \"$rawQuery\". Connect a Google account in Apps to sync your playlists & liked tracks."
                            } else {
                                "Unable to open $appLabel."
                            },
                            needsAppsHubPrompt = true
                        )
                    }
                )
            }

            AriaActionType.CHECK_ASSIGNMENTS -> {
                if (!prefs.canvasConnected) {
                    repository.logAction("Check Canvas assignments", rawCommand, "Failed", "Canvas LMS not connected")
                    SingleStepOutcome(
                        success = true,
                        message = "Canvas LMS is not connected yet. Tap Connect Canvas LMS below to enter your Canvas URL and access token.",
                        needsCanvasSetupPrompt = true
                    )
                } else {
                    val syncRes = repository.syncCanvasAssignments()
                    val items = syncRes.getOrElse { repository.getCanvasAssignmentsSnapshot() }
                    val pending = items.filter { !it.submitted }
                    repository.logAction("Checked Canvas assignments", rawCommand, "Success")
                    val summary = if (pending.isEmpty()) {
                        "You have no unsubmitted Canvas assignments right now."
                    } else {
                        val preview = pending.take(4).joinToString("; ") {
                            "${it.courseName}: ${it.title} (${it.dueDisplay})"
                        }
                        "Found ${pending.size} unsubmitted Canvas assignment(s): $preview"
                    }
                    SingleStepOutcome(
                        success = true,
                        message = summary,
                        suggestedTab = "TASKS"
                    )
                }
            }

            AriaActionType.OPEN_APP -> {
                val target = step.targetNameOrUrl.orEmpty()
                val pkg = PolicyGate.allowedApps.entries
                    .sortedByDescending { it.key.length }
                    .firstOrNull { target.contains(it.key, ignoreCase = true) }
                    ?.value
                val launchIntent = pkg?.let { context.packageManager.getLaunchIntentForPackage(it) }
                if (launchIntent != null) {
                    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(launchIntent)
                    repository.logAction("Opened application", rawCommand, "Success")
                    SingleStepOutcome(true, "Opened $target.")
                } else {
                    repository.logAction("Opened application", rawCommand, "Failed", "$target not installed")
                    SingleStepOutcome(false, "\"$target\" is not installed on this device.")
                }
            }

            AriaActionType.OPEN_WEBSITE -> {
                val url = PolicyGate.sanitizeHttpUrl(step.targetNameOrUrl)
                if (url != null) {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(intent)
                    repository.logAction("Opened website", rawCommand, "Success")
                    SingleStepOutcome(true, "Opened $url in browser.")
                } else {
                    repository.logAction("Opened website", rawCommand, "Failed", "Invalid URL")
                    SingleStepOutcome(false, "Invalid or unsafe URL.")
                }
            }

            AriaActionType.WEB_SEARCH -> {
                val q = step.targetNameOrUrl ?: rawCommand
                val url = "https://www.google.com/search?q=${Uri.encode(q)}"
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                repository.logAction("Web search", rawCommand, "Success")
                SingleStepOutcome(true, "Searched web for \"$q\".")
            }

            AriaActionType.DAILY_SUMMARY -> {
                refreshGoogleCalendarIfStale(prefs)
                val dateIso = step.dateIso ?: DateTimeUtils.todayIso()
                val events = repository.getCombinedEventsForDate(
                    dateIso = dateIso,
                    includeDeviceCalendar = prefs.deviceCalendarConnected,
                    includeGoogleCalendar = prefs.googleCalendarConnected
                )
                val tasks = repository.getPendingTasks()
                val slots = repository.getFreeSlotsForDate(
                    dateIso = dateIso,
                    includeDeviceCalendar = prefs.deviceCalendarConnected,
                    includeGoogleCalendar = prefs.googleCalendarConnected
                )
                repository.logAction("Daily summary", rawCommand, "Success")
                val evSummary = if (events.isEmpty()) "No events" else "${events.size} event(s)"
                val taskSummary = if (tasks.isEmpty()) "no pending tasks" else "${tasks.size} open task(s)"
                val freeSummary = slots.firstOrNull()?.let {
                    " Next free window: ${DateTimeUtils.formatTime12h(it.startTime24h)}–${DateTimeUtils.formatTime12h(it.endTime24h)}."
                }.orEmpty()
                SingleStepOutcome(
                    success = true,
                    message = "${DateTimeUtils.formatReadableDate(dateIso)}: $evSummary, $taskSummary.$freeSummary",
                    needsCalendarSetupPrompt = !prefs.googleCalendarConnected && !prefs.deviceCalendarConnected
                )
            }

            AriaActionType.UNDO_LAST_ACTION -> {
                val undoMsg = repository.undoLastReversibleAction()
                SingleStepOutcome(true, undoMsg)
            }

            AriaActionType.GENERAL_ANSWER -> {
                repository.logAction("Answered question", rawCommand, "Success")
                SingleStepOutcome(true, "Responded to query.")
            }

            AriaActionType.UNSUPPORTED -> {
                repository.logAction("Unsupported command", rawCommand, "Failed", "Action not supported")
                SingleStepOutcome(false, "That action is outside ARIA's supported capabilities.")
            }
        }
    }

    fun launchEmailComposer(recipient: String, subject: String, body: String): Boolean {
        return try {
            val uri = Uri.Builder()
                .scheme("mailto")
                .opaquePart(recipient)
                .build()
            val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, body)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(intent, "Send email with").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun openGmailApp(): Boolean {
        return try {
            val gm = context.packageManager.getLaunchIntentForPackage("com.google.android.gm")
            val intent = gm ?: Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_APP_EMAIL)
            }
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun openGoogleCalendarApp(): Boolean {
        return try {
            val cal = context.packageManager.getLaunchIntentForPackage("com.google.android.calendar")
            val intent = cal ?: Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_APP_CALENDAR)
            }
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun openCanvasUrl(rawUrl: String): Boolean {
        val url = PolicyGate.sanitizeHttpUrl(rawUrl) ?: return false
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun openExternalUrl(url: String, preferredPackage: String? = null): Boolean {
        val safeUrl = PolicyGate.sanitizeHttpUrl(url) ?: return false
        return try {
            if (!preferredPackage.isNullOrBlank()) {
                val targeted = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
                    `package` = preferredPackage
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                if (runCatching { context.startActivity(targeted) }.isSuccess) {
                    return true
                }
            }
            val fallback = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(fallback)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun describeStep(step: PlannedStep): String = when (step.actionType) {
        AriaActionType.CREATE_TASK -> "Create task: ${step.titleOrSubject ?: "Task"}"
        AriaActionType.COMPLETE_TASK -> "Complete task: ${step.titleOrSubject ?: "Task"}"
        AriaActionType.DELETE_TASK -> "Delete task: ${step.titleOrSubject ?: "Task"}"
        AriaActionType.CREATE_REMINDER -> "Set reminder: ${step.descriptionOrBody ?: step.titleOrSubject ?: "Reminder"}"
        AriaActionType.DELETE_REMINDER -> "Delete reminder"
        AriaActionType.CREATE_CALENDAR_EVENT -> "Create event: ${step.titleOrSubject ?: "Event"}"
        AriaActionType.VIEW_CALENDAR -> "Check calendar"
        AriaActionType.FIND_FREE_SLOT -> "Find available time slot"
        AriaActionType.DELETE_CALENDAR_EVENT -> "Delete calendar event"
        AriaActionType.SEND_EMAIL -> "Send email to ${step.recipient ?: "recipient"}"
        AriaActionType.REPLY_EMAIL -> "Reply to ${step.recipient ?: "email thread"}"
        AriaActionType.TRACK_FOLLOW_UP -> "Track follow-up with ${step.recipient ?: "contact"}"
        AriaActionType.CHECK_EMAIL -> "Check Gmail inbox"
        AriaActionType.SAVE_MEMORY -> "Remember preference"
        AriaActionType.RUN_ROUTINE -> "Run routine: ${step.targetNameOrUrl ?: "shortcut"}"
        AriaActionType.LIST_GOOGLE_DOCS -> "List Google Docs"
        AriaActionType.CREATE_GOOGLE_DOC -> "Create Google Doc: ${step.titleOrSubject ?: "Doc"}"
        AriaActionType.APPEND_GOOGLE_DOC -> "Update Google Doc: ${step.targetNameOrUrl ?: step.titleOrSubject ?: "Doc"}"
        AriaActionType.READ_GOOGLE_DOC -> "Read Google Doc: ${step.targetNameOrUrl ?: step.titleOrSubject ?: "Doc"}"
        AriaActionType.LIST_GOOGLE_SHEETS -> "List Google Sheets"
        AriaActionType.CREATE_GOOGLE_SHEET -> "Create Google Sheet: ${step.titleOrSubject ?: "Sheet"}"
        AriaActionType.APPEND_GOOGLE_SHEET -> "Add row to Sheet: ${step.targetNameOrUrl ?: step.titleOrSubject ?: "Sheet"}"
        AriaActionType.READ_GOOGLE_SHEET -> "Read Google Sheet: ${step.targetNameOrUrl ?: step.titleOrSubject ?: "Sheet"}"
        AriaActionType.SEARCH_YOUTUBE -> "Search YouTube: ${step.targetNameOrUrl ?: step.titleOrSubject ?: ""}"
        AriaActionType.PLAY_YOUTUBE_MUSIC -> "YouTube Music: ${step.targetNameOrUrl ?: step.titleOrSubject ?: "Library"}"
        AriaActionType.CHECK_ASSIGNMENTS -> "Check Canvas assignments"
        AriaActionType.OPEN_APP -> "Open ${step.targetNameOrUrl ?: "app"}"
        AriaActionType.OPEN_WEBSITE -> "Open ${step.targetNameOrUrl ?: "website"}"
        AriaActionType.WEB_SEARCH -> "Web search: ${step.targetNameOrUrl ?: ""}"
        AriaActionType.DAILY_SUMMARY -> "Generate daily summary"
        AriaActionType.UNDO_LAST_ACTION -> "Undo last action"
        AriaActionType.GENERAL_ANSWER -> "Answer question"
        AriaActionType.UNSUPPORTED -> "Unsupported request"
    }
}
