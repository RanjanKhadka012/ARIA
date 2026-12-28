package com.example.data.repository

import com.example.data.calendar.DeviceCalendarBridge
import com.example.data.calendar.GoogleAuthUnauthorizedException
import com.example.data.calendar.GoogleCalendarAuthManager
import com.example.data.calendar.GoogleCalendarClient
import com.example.data.calendar.GoogleCalendarProfile
import com.example.ai.AiProvider
import com.example.ai.AiRuntimeConfig
import com.example.data.google.EmailRecipientResolver
import com.example.data.google.GmailClient
import com.example.data.google.GmailMessageSummary
import com.example.data.google.GmailThreadMessage
import com.example.data.google.GoogleContactsClient
import com.example.data.google.GoogleWorkspaceClient
import com.example.data.google.RecipientResolution
import com.example.data.google.WorkspaceFileSummary
import com.example.data.google.YouTubeClient
import com.example.data.google.YouTubeMediaItem
import com.example.data.lms.CanvasLmsClient
import com.example.data.lms.CanvasUserProfile
import com.example.data.local.ActionHistoryEntity
import com.example.data.local.AriaDao
import com.example.data.local.AriaGoogleApp
import com.example.data.local.CalendarEventEntity
import com.example.data.local.CanvasAssignmentEntity
import com.example.data.local.ConnectedGoogleAccountEntity
import com.example.data.local.EmailContactEntity
import com.example.data.local.FollowUpEntity
import com.example.data.local.GoogleCalendarEventEntity
import com.example.data.local.MemoryNoteEntity
import com.example.data.local.ReminderEntity
import com.example.data.local.RoutineEntity
import com.example.data.local.TaskEntity
import com.example.data.preferences.AriaPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.security.KeystoreCryptoVault
import com.example.ui.theme.AppThemeMode
import com.example.util.DateTimeUtils
import com.example.util.TimeSlot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import org.json.JSONObject

data class AccountScopedResult<T>(
    val accountEmail: String,
    val data: T
)

class AriaRepository(
    private val dao: AriaDao,
    private val calendarBridge: DeviceCalendarBridge,
    private val prefsRepo: UserPreferencesRepository,
    private val vault: KeystoreCryptoVault,
    private val canvasClient: CanvasLmsClient = CanvasLmsClient(),
    private val googleCalendarClient: GoogleCalendarClient = GoogleCalendarClient(),
    private val gmailClient: GmailClient = GmailClient(),
    private val contactsClient: GoogleContactsClient = GoogleContactsClient(),
    private val workspaceClient: GoogleWorkspaceClient = GoogleWorkspaceClient(),
    private val youTubeClient: YouTubeClient = YouTubeClient()
) {
    val connectedAccountsFlow: Flow<List<ConnectedGoogleAccountEntity>> =
        dao.observeConnectedGoogleAccounts()
    val emailContactsFlow: Flow<List<EmailContactEntity>> = dao.observeEmailContacts()
    val followUpsFlow: Flow<List<FollowUpEntity>> = dao.observeFollowUps()
    val routinesFlow: Flow<List<RoutineEntity>> = dao.observeRoutines()
    val memoryNotesFlow: Flow<List<MemoryNoteEntity>> = dao.observeMemoryNotes()
    val tasksFlow: Flow<List<TaskEntity>> = dao.observeTasks()
    val remindersFlow: Flow<List<ReminderEntity>> = dao.observeReminders()
    val localEventsFlow: Flow<List<CalendarEventEntity>> = dao.observeCalendarEvents()
    val googleEventsFlow: Flow<List<GoogleCalendarEventEntity>> = dao.observeGoogleCalendarEvents()
    val historyFlow: Flow<List<ActionHistoryEntity>> = dao.observeHistory()
    val canvasAssignmentsFlow: Flow<List<CanvasAssignmentEntity>> = dao.observeCanvasAssignments()
    val preferencesFlow: Flow<AriaPreferences> = prefsRepo.preferencesFlow

    // --- Tasks (FR-7.1..FR-7.3 + Recurring Habits & Streaks) ---
    suspend fun addTask(
        title: String,
        dueDateIso: String,
        priority: String,
        commandText: String = "Manual task creation",
        recurrence: String = "NONE"
    ): Long {
        val cleanPriority = when (priority.trim().lowercase()) {
            "high" -> "High"
            "low" -> "Low"
            else -> "Medium"
        }
        val cleanRecurrence = when (recurrence.trim().uppercase()) {
            "DAILY", "WEEKDAYS", "WEEKLY" -> recurrence.trim().uppercase()
            else -> "NONE"
        }
        val id = dao.insertTask(
            TaskEntity(
                title = title.trim(),
                dueDateIso = dueDateIso.ifBlank { DateTimeUtils.todayIso() },
                priority = cleanPriority,
                recurrence = cleanRecurrence
            )
        )
        dao.insertHistory(
            ActionHistoryEntity(
                actionType = if (cleanRecurrence != "NONE") "Created recurring task" else "Created task",
                commandText = commandText,
                outcome = "Success",
                undoKind = UNDO_DELETE_TASK,
                undoPayloadJson = JSONObject().put("id", id).toString()
            )
        )
        return id
    }

    suspend fun toggleTaskCompletion(task: TaskEntity, commandText: String = "Updated task status"): String? {
        val today = DateTimeUtils.todayIso()
        val nextDue = if (!task.isCompleted && task.recurrence != "NONE") {
            DateTimeUtils.nextRecurrenceDate(task.dueDateIso, task.recurrence)
        } else {
            null
        }
        if (nextDue != null) {
            val newStreak = task.streakCount + 1
            dao.updateTask(
                task.copy(
                    dueDateIso = nextDue,
                    streakCount = newStreak,
                    lastCompletedDateIso = today,
                    isCompleted = false
                )
            )
            dao.insertHistory(
                ActionHistoryEntity(
                    actionType = "Completed recurring task",
                    commandText = "$commandText (${task.title} · streak $newStreak)",
                    outcome = "Success"
                )
            )
            return "Streak $newStreak! Next due ${DateTimeUtils.formatReadableDate(nextDue)}."
        }
        val next = !task.isCompleted
        dao.setTaskCompleted(task.id, next)
        dao.insertHistory(
            ActionHistoryEntity(
                actionType = if (next) "Completed task" else "Reopened task",
                commandText = "$commandText (${task.title})",
                outcome = "Success",
                undoKind = UNDO_TOGGLE_TASK,
                undoPayloadJson = JSONObject()
                    .put("id", task.id)
                    .put("prevCompleted", task.isCompleted)
                    .toString()
            )
        )
        return null
    }

    suspend fun completeTaskByTitle(queryTitle: String, commandText: String): Boolean {
        val pending = dao.getPendingTasks()
        val match = pending.firstOrNull {
            it.title.contains(queryTitle, ignoreCase = true) ||
                queryTitle.contains(it.title, ignoreCase = true)
        } ?: return false
        dao.setTaskCompleted(match.id, true)
        dao.insertHistory(
            ActionHistoryEntity(
                actionType = "Completed task",
                commandText = commandText,
                outcome = "Success",
                undoKind = UNDO_TOGGLE_TASK,
                undoPayloadJson = JSONObject()
                    .put("id", match.id)
                    .put("prevCompleted", false)
                    .toString()
            )
        )
        return true
    }

    suspend fun deleteTask(task: TaskEntity, commandText: String = "Deleted task") {
        dao.deleteTaskById(task.id)
        dao.insertHistory(
            ActionHistoryEntity(
                actionType = "Deleted task",
                commandText = "$commandText (${task.title})",
                outcome = "Success",
                undoKind = UNDO_RESTORE_TASK,
                undoPayloadJson = JSONObject()
                    .put("title", task.title)
                    .put("dueDateIso", task.dueDateIso)
                    .put("priority", task.priority)
                    .put("isCompleted", task.isCompleted)
                    .toString()
            )
        )
    }

    // --- Reminders (FR-6.1..FR-6.5) ---
    suspend fun addReminder(
        description: String,
        dateIso: String,
        time24h: String,
        relatedEventTitle: String? = null,
        offsetMinutes: Int? = null,
        workRequestId: String? = null,
        commandText: String = "Created reminder"
    ): Long {
        val id = dao.insertReminder(
            ReminderEntity(
                description = description.trim(),
                dateIso = dateIso,
                time24h = time24h,
                relatedEventTitle = relatedEventTitle,
                offsetMinutes = offsetMinutes,
                workRequestId = workRequestId
            )
        )
        dao.insertHistory(
            ActionHistoryEntity(
                actionType = "Created reminder",
                commandText = commandText,
                outcome = "Success",
                undoKind = UNDO_DELETE_REMINDER,
                undoPayloadJson = JSONObject().put("id", id).toString()
            )
        )
        return id
    }

    suspend fun rescheduleReminder(
        reminder: ReminderEntity,
        newDateIso: String,
        newTime24h: String,
        newWorkRequestId: String?
    ) {
        val updated = reminder.copy(
            dateIso = newDateIso,
            time24h = newTime24h,
            isDismissed = false,
            workRequestId = newWorkRequestId
        )
        dao.updateReminder(updated)
        dao.insertHistory(
            ActionHistoryEntity(
                actionType = "Rescheduled reminder",
                commandText = "${reminder.description} -> $newDateIso $newTime24h",
                outcome = "Success"
            )
        )
    }

    suspend fun dismissReminder(reminder: ReminderEntity) {
        dao.updateReminder(reminder.copy(isDismissed = true))
    }

    suspend fun deleteReminder(reminder: ReminderEntity, commandText: String = "Deleted reminder") {
        dao.deleteReminderById(reminder.id)
        dao.insertHistory(
            ActionHistoryEntity(
                actionType = "Deleted reminder",
                commandText = "$commandText (${reminder.description})",
                outcome = "Success",
                undoKind = UNDO_RESTORE_REMINDER,
                undoPayloadJson = JSONObject()
                    .put("description", reminder.description)
                    .put("dateIso", reminder.dateIso)
                    .put("time24h", reminder.time24h)
                    .put("relatedEventTitle", reminder.relatedEventTitle ?: "")
                    .put("offsetMinutes", reminder.offsetMinutes ?: -1)
                    .toString()
            )
        )
    }

    // --- Multi-Account Google / Gmail OAuth Integration ---
    suspend fun getConnectedAccountsSnapshot(): List<ConnectedGoogleAccountEntity> =
        dao.getConnectedGoogleAccountsSnapshot()

    suspend fun resolveAccountEmail(
        app: AriaGoogleApp,
        explicitEmail: String? = null
    ): String? {
        val explicit = explicitEmail?.trim()?.lowercase()?.takeIf { it.isNotBlank() }
        if (explicit != null) return explicit

        val prefs = prefsRepo.preferencesFlow.first()
        prefs.defaultEmailFor(app)?.let { return it }

        if (app == AriaGoogleApp.CALENDAR) {
            prefs.googleCalendarAccount.trim().lowercase().takeIf { it.isNotBlank() }?.let { return it }
        }
        return dao.getConnectedGoogleAccountsSnapshot().firstOrNull()?.email
    }

    suspend fun connectGoogleAccountWithToken(
        accessToken: String,
        grantedScopes: Set<String> = emptySet(),
        preferredEmail: String? = null,
        targetAppForDefault: AriaGoogleApp? = null
    ): Result<ConnectedGoogleAccountEntity> {
        val userInfoRes = GoogleCalendarAuthManager.fetchUserInfo(accessToken)
        var resolvedEmail = userInfoRes.getOrNull()?.email?.trim()?.lowercase().orEmpty()
        var resolvedName = userInfoRes.getOrNull()?.displayName?.trim().orEmpty()

        if (resolvedEmail.isBlank()) {
            resolvedEmail = gmailClient.fetchProfileEmail(accessToken).getOrNull().orEmpty()
        }
        if (resolvedEmail.isBlank()) {
            val calProfile = googleCalendarClient.fetchPrimaryCalendarInfo(accessToken).getOrNull()
            resolvedEmail = calProfile?.calendarId?.trim()?.lowercase().orEmpty()
            if (resolvedName.isBlank()) {
                resolvedName = calProfile?.summary.orEmpty()
            }
        }
        if (resolvedEmail.isBlank()) {
            resolvedEmail = preferredEmail?.trim()?.lowercase().orEmpty()
        }
        if (resolvedEmail.isBlank()) {
            val err = userInfoRes.exceptionOrNull()
                ?: IllegalStateException("Could not determine Google account email after authorization.")
            logAction("Google account connection failed", "OAuth", "Failed", err.localizedMessage)
            return Result.failure(err)
        }

        if (resolvedName.isBlank()) {
            resolvedName = resolvedEmail.substringBefore("@")
        }

        val existing = dao.getConnectedGoogleAccount(resolvedEmail)
        val mergedScopes = existing?.grantedScopesCsv
            ?.split(',')
            ?.map { it.trim() }
            ?.filter { it.isNotBlank() }
            ?.toMutableSet()
            ?: mutableSetOf()
        mergedScopes.addAll(grantedScopes.filter { it.isNotBlank() })

        val entity = ConnectedGoogleAccountEntity(
            email = resolvedEmail,
            displayName = resolvedName,
            grantedScopesCsv = mergedScopes.sorted().joinToString(","),
            addedAtMillis = existing?.addedAtMillis ?: System.currentTimeMillis()
        )

        vault.putEncrypted(oauthTokenKey(resolvedEmail), accessToken)
        dao.upsertConnectedGoogleAccount(entity)

        val appsToAssign = deriveAppsFromScopes(mergedScopes).toMutableSet()
        if (targetAppForDefault != null) {
            appsToAssign += targetAppForDefault
        }
        if (appsToAssign.isEmpty()) {
            appsToAssign += AriaGoogleApp.entries
        }
        prefsRepo.assignDefaultsIfMissing(resolvedEmail, appsToAssign)

        // If user explicitly added/authorized for a specific app and wants it set or it was missing
        val calDefault = resolveAccountEmail(AriaGoogleApp.CALENDAR)
        if (calDefault.equals(resolvedEmail, ignoreCase = true)) {
            vault.putEncrypted(VAULT_GCAL_TOKEN, accessToken)
            prefsRepo.setGoogleCalendarConnectionState(
                connected = true,
                account = resolvedEmail,
                syncMillis = 0L
            )
            syncGoogleCalendarEvents(accountEmail = resolvedEmail)
        }

        logAction("Connected Google account", resolvedEmail, "Success")
        return Result.success(entity)
    }

    suspend fun setDefaultAccountForApp(
        app: AriaGoogleApp,
        email: String,
        refreshTokenProvider: (suspend (String) -> String?)? = null
    ) {
        val clean = email.trim().lowercase()
        prefsRepo.setDefaultAccountForApp(app, clean)
        logAction("Set default ${app.label} account", clean, "Success")
        if (app == AriaGoogleApp.CALENDAR && clean.isNotBlank()) {
            vault.getDecrypted(oauthTokenKey(clean))?.let { token ->
                vault.putEncrypted(VAULT_GCAL_TOKEN, token)
            }
            syncGoogleCalendarEvents(refreshTokenProvider = refreshTokenProvider, accountEmail = clean)
        }
    }

    suspend fun removeGoogleAccount(
        email: String,
        refreshTokenProvider: (suspend (String) -> String?)? = null
    ) {
        val clean = email.trim().lowercase()
        vault.remove(oauthTokenKey(clean))
        dao.deleteConnectedGoogleAccount(clean)
        val remaining = dao.getConnectedGoogleAccountsSnapshot()
        val fallback = remaining.firstOrNull()?.email
        prefsRepo.replaceRemovedAccountDefaults(clean, fallback)
        if (fallback == null) {
            vault.remove(VAULT_GCAL_TOKEN)
            dao.clearGoogleCalendarEvents()
        } else {
            val newCal = resolveAccountEmail(AriaGoogleApp.CALENDAR)
            if (newCal != null) {
                vault.getDecrypted(oauthTokenKey(newCal))?.let { vault.putEncrypted(VAULT_GCAL_TOKEN, it) }
                syncGoogleCalendarEvents(refreshTokenProvider = refreshTokenProvider, accountEmail = newCal)
            }
        }
        logAction("Removed Google account", clean, "Success")
    }

    suspend fun storeRefreshedToken(email: String, accessToken: String) {
        val clean = email.trim().lowercase()
        if (clean.isNotBlank()) {
            vault.putEncrypted(oauthTokenKey(clean), accessToken)
        }
        val calEmail = resolveAccountEmail(AriaGoogleApp.CALENDAR)
        if (calEmail.equals(clean, ignoreCase = true)) {
            vault.putEncrypted(VAULT_GCAL_TOKEN, accessToken)
        }
    }

    private fun deriveAppsFromScopes(scopes: Set<String>): Set<AriaGoogleApp> {
        if (scopes.isEmpty()) return AriaGoogleApp.entries.toSet()
        val out = mutableSetOf<AriaGoogleApp>()
        for (s in scopes) {
            when {
                s.contains("gmail", ignoreCase = true) -> out += AriaGoogleApp.GMAIL
                s.contains("calendar", ignoreCase = true) -> out += AriaGoogleApp.CALENDAR
                s.contains("documents", ignoreCase = true) -> out += AriaGoogleApp.DOCS
                s.contains("spreadsheets", ignoreCase = true) -> out += AriaGoogleApp.SHEETS
                s.contains("drive", ignoreCase = true) -> {
                    out += AriaGoogleApp.DOCS
                    out += AriaGoogleApp.SHEETS
                }
                s.contains("youtube", ignoreCase = true) -> {
                    out += AriaGoogleApp.YOUTUBE
                    out += AriaGoogleApp.YOUTUBE_MUSIC
                }
            }
        }
        return out
    }

    private suspend fun <T> withAccountTokenRetry(
        app: AriaGoogleApp,
        explicitEmail: String? = null,
        refreshTokenProvider: (suspend (String) -> String?)? = null,
        block: suspend (email: String, accessToken: String) -> Result<T>
    ): Result<AccountScopedResult<T>> {
        val targetEmail = resolveAccountEmail(app, explicitEmail)
        var token = if (!targetEmail.isNullOrBlank()) {
            vault.getDecrypted(oauthTokenKey(targetEmail))
                ?: if (app == AriaGoogleApp.CALENDAR) vault.getDecrypted(VAULT_GCAL_TOKEN) else null
        } else if (app == AriaGoogleApp.CALENDAR) {
            vault.getDecrypted(VAULT_GCAL_TOKEN)
        } else {
            null
        }

        if (token.isNullOrBlank() && refreshTokenProvider != null && !targetEmail.isNullOrBlank()) {
            token = refreshTokenProvider(targetEmail)?.also { refreshed ->
                storeRefreshedToken(targetEmail, refreshed)
            }
        }
        if (token.isNullOrBlank()) {
            val who = targetEmail?.let { " for $it" } ?: ""
            return Result.failure(
                IllegalStateException("${app.label} is not authorized$who. Add or authorize a Google account in Apps.")
            )
        }

        val emailLabel = targetEmail ?: "Primary"
        val first = block(emailLabel, token)
        if (first.exceptionOrNull() is GoogleAuthUnauthorizedException &&
            refreshTokenProvider != null &&
            !targetEmail.isNullOrBlank()
        ) {
            val refreshed = refreshTokenProvider(targetEmail)
            if (!refreshed.isNullOrBlank()) {
                storeRefreshedToken(targetEmail, refreshed)
                return block(emailLabel, refreshed).map { AccountScopedResult(emailLabel, it) }
            }
        }
        return first.map { AccountScopedResult(emailLabel, it) }
    }

    // --- Google Calendar OAuth Integration (per-account + legacy compatible) ---
    suspend fun connectGoogleCalendarWithToken(accessToken: String): Result<GoogleCalendarProfile> {
        val profileRes = googleCalendarClient.fetchPrimaryCalendarInfo(accessToken)
        if (profileRes.isFailure) {
            val err = profileRes.exceptionOrNull()!!
            logAction("Google Calendar connection failed", "OAuth", "Failed", err.localizedMessage)
            return Result.failure(err)
        }
        val profile = profileRes.getOrThrow()
        vault.putEncrypted(VAULT_GCAL_TOKEN, accessToken)
        val accountLabel = profile.calendarId.ifBlank { profile.summary }.trim().lowercase()
        prefsRepo.setGoogleCalendarConnectionState(
            connected = true,
            account = accountLabel,
            syncMillis = 0L
        )
        if (accountLabel.contains("@")) {
            vault.putEncrypted(oauthTokenKey(accountLabel), accessToken)
            val existing = dao.getConnectedGoogleAccount(accountLabel)
            if (existing == null) {
                dao.upsertConnectedGoogleAccount(
                    ConnectedGoogleAccountEntity(
                        email = accountLabel,
                        displayName = profile.summary.ifBlank { accountLabel.substringBefore("@") },
                        grantedScopesCsv = GoogleCalendarAuthManager.CALENDAR_SCOPES.joinToString(",") { it.scopeUri }
                    )
                )
            }
            prefsRepo.assignDefaultsIfMissing(accountLabel, listOf(AriaGoogleApp.CALENDAR))
        }
        logAction("Connected Google Calendar", accountLabel, "Success")
        syncGoogleCalendarEvents(accountEmail = accountLabel.takeIf { it.contains("@") })
        return Result.success(profile)
    }

    suspend fun syncGoogleCalendarEvents(
        refreshTokenProvider: (suspend (String) -> String?)? = null,
        accountEmail: String? = null
    ): Result<List<GoogleCalendarEventEntity>> {
        val today = DateTimeUtils.todayIso()
        val startIso = DateTimeUtils.addDays(today, -7)
        val endIso = DateTimeUtils.addDays(today, 30)

        val scoped = withAccountTokenRetry(
            app = AriaGoogleApp.CALENDAR,
            explicitEmail = accountEmail,
            refreshTokenProvider = refreshTokenProvider
        ) { _, token ->
            googleCalendarClient.fetchEventsForRange(token, startIso, endIso)
        }

        return scoped.map { it.data }.onSuccess { list ->
            dao.replaceAllGoogleCalendarEvents(list)
            prefsRepo.setGoogleCalendarLastSyncMillis(System.currentTimeMillis())
        }
    }

    suspend fun disconnectGoogleCalendar() {
        vault.remove(VAULT_GCAL_TOKEN)
        dao.clearGoogleCalendarEvents()
        prefsRepo.setGoogleCalendarConnectionState(connected = false, account = "", syncMillis = 0L)
        prefsRepo.setDefaultAccountForApp(AriaGoogleApp.CALENDAR, "")
        logAction("Disconnected Google Calendar", "Cleared encrypted token & cached events", "Success")
    }

    // --- Gmail Integration (uses default GMAIL account or explicit override) ---
    suspend fun fetchGmailInbox(
        explicitEmail: String? = null,
        query: String = "in:inbox",
        maxResults: Int = 10,
        refreshTokenProvider: (suspend (String) -> String?)? = null
    ): Result<AccountScopedResult<List<GmailMessageSummary>>> {
        val res = withAccountTokenRetry(AriaGoogleApp.GMAIL, explicitEmail, refreshTokenProvider) { _, token ->
            gmailClient.fetchRecentMessages(token, query, maxResults)
        }
        res.onSuccess { scoped ->
            learnContactsFromInboxMessages(scoped.data, scoped.accountEmail)
        }
        return res
    }

    suspend fun sendGmailViaApi(
        explicitEmail: String? = null,
        to: String,
        subject: String,
        body: String,
        commandText: String = "Sent Gmail message",
        refreshTokenProvider: (suspend (String) -> String?)? = null
    ): Result<AccountScopedResult<String>> {
        val res = withAccountTokenRetry(
            AriaGoogleApp.GMAIL,
            explicitEmail,
            refreshTokenProvider
        ) { _, token ->
            gmailClient.sendMessage(token, to, subject, body)
        }
        res.onSuccess { scoped ->
            recordSentEmailRecipient(to, scoped.accountEmail)
            logAction("Sent Gmail (${scoped.accountEmail})", "To: $to · $subject", "Success")
        }.onFailure { err ->
            logAction("Gmail send failed", commandText, "Failed", err.localizedMessage)
        }
        return res
    }

    suspend fun fetchGmailThread(
        threadId: String,
        explicitEmail: String? = null,
        refreshTokenProvider: (suspend (String) -> String?)? = null
    ): Result<AccountScopedResult<List<GmailThreadMessage>>> =
        withAccountTokenRetry(AriaGoogleApp.GMAIL, explicitEmail, refreshTokenProvider) { _, token ->
            gmailClient.fetchThreadMessages(token, threadId)
        }

    suspend fun sendGmailReplyViaApi(
        to: String,
        subject: String,
        body: String,
        threadId: String,
        inReplyToMessageId: String? = null,
        explicitEmail: String? = null,
        refreshTokenProvider: (suspend (String) -> String?)? = null
    ): Result<AccountScopedResult<String>> {
        val res = withAccountTokenRetry(AriaGoogleApp.GMAIL, explicitEmail, refreshTokenProvider) { _, token ->
            gmailClient.sendReplyMessage(token, to, subject, body, threadId, inReplyToMessageId)
        }
        res.onSuccess { scoped ->
            recordSentEmailRecipient(to, scoped.accountEmail)
            logAction("Replied in Gmail (${scoped.accountEmail})", "To: $to · $subject", "Success")
        }.onFailure { err ->
            logAction("Gmail reply failed", "To: $to · $subject", "Failed", err.localizedMessage)
        }
        return res
    }

    suspend fun checkFollowUpReplied(
        followUp: FollowUpEntity,
        refreshTokenProvider: (suspend (String) -> String?)? = null
    ): Result<Boolean> {
        val res = withAccountTokenRetry(
            AriaGoogleApp.GMAIL,
            followUp.accountEmail.ifBlank { null },
            refreshTokenProvider
        ) { acct, token ->
            gmailClient.hasReplySince(
                accessToken = token,
                threadId = followUp.threadId,
                recipientEmail = followUp.recipientEmail,
                afterMillis = followUp.createdAtMillis,
                myEmail = acct
            )
        }
        return res.map { it.data }
    }

    // --- Smart Email Contacts, Sent History & Org Directory ---
    suspend fun recordSentEmailRecipient(rawTo: String, accountEmail: String = "") {
        val now = System.currentTimeMillis()
        val parsed = GmailClient.parseEmailAddressHeader(rawTo)
        val pairs = if (parsed.isNotEmpty()) {
            parsed
        } else if (EmailRecipientResolver.isExactEmail(rawTo)) {
            listOf(rawTo.trim().lowercase() to "")
        } else {
            emptyList()
        }
        for ((email, parsedName) in pairs) {
            val existing = dao.getEmailContactByEmail(email)
            val resolvedName = existing?.displayName?.takeIf { it.isNotBlank() && !it.equals(email.substringBefore("@"), true) }
                ?: parsedName.ifBlank { existing?.displayName.orEmpty().ifBlank { email.substringBefore("@") } }
            dao.upsertEmailContact(
                EmailContactEntity(
                    email = email,
                    displayName = resolvedName,
                    source = "SENT",
                    sentCount = (existing?.sentCount ?: 0) + 1,
                    lastEmailedMillis = now,
                    organization = existing?.organization.orEmpty(),
                    accountEmail = accountEmail.ifBlank { existing?.accountEmail.orEmpty() },
                    updatedAtMillis = now
                )
            )
        }
    }

    private suspend fun learnContactsFromInboxMessages(
        messages: List<GmailMessageSummary>,
        accountEmail: String
    ) {
        val now = System.currentTimeMillis()
        for (msg in messages) {
            for ((email, parsedName) in GmailClient.parseEmailAddressHeader(msg.from)) {
                val existing = dao.getEmailContactByEmail(email)
                if (existing == null) {
                    dao.upsertEmailContact(
                        EmailContactEntity(
                            email = email,
                            displayName = parsedName.ifBlank { email.substringBefore("@") },
                            source = "RECEIVED",
                            sentCount = 0,
                            lastEmailedMillis = 0L,
                            accountEmail = accountEmail,
                            updatedAtMillis = now
                        )
                    )
                } else if (existing.displayName.equals(email.substringBefore("@"), true) && parsedName.isNotBlank()) {
                    dao.upsertEmailContact(existing.copy(displayName = parsedName, updatedAtMillis = now))
                }
            }
        }
    }

    suspend fun syncEmailContactsFromSentAndDirectory(
        explicitEmail: String? = null,
        queryHint: String? = null,
        refreshTokenProvider: (suspend (String) -> String?)? = null
    ): Int {
        var addedOrUpdated = 0
        val now = System.currentTimeMillis()
        val gmailQuery = if (!queryHint.isNullOrBlank()) "in:sent to:$queryHint" else "in:sent"
        val sentRes = withAccountTokenRetry(AriaGoogleApp.GMAIL, explicitEmail, refreshTokenProvider) { _, token ->
            gmailClient.fetchSentRecipients(token, query = gmailQuery, maxResults = if (queryHint.isNullOrBlank()) 35 else 20)
        }
        sentRes.getOrNull()?.let { scoped ->
            for (hit in scoped.data) {
                val existing = dao.getEmailContactByEmail(hit.email)
                val name = hit.displayName.ifBlank {
                    existing?.displayName.orEmpty().ifBlank { hit.email.substringBefore("@") }
                }
                val count = maxOf(existing?.sentCount ?: 0, hit.sentCount)
                val lastMillis = maxOf(existing?.lastEmailedMillis ?: 0L, hit.lastSentMillis)
                dao.upsertEmailContact(
                    EmailContactEntity(
                        email = hit.email,
                        displayName = name,
                        source = "SENT",
                        sentCount = count,
                        lastEmailedMillis = lastMillis,
                        organization = existing?.organization.orEmpty(),
                        accountEmail = scoped.accountEmail,
                        updatedAtMillis = now
                    )
                )
                addedOrUpdated++
            }
        }

        // Also query Google People API (Contacts + Organization Directory) if token holds those scopes
        val targetEmail = resolveAccountEmail(AriaGoogleApp.GMAIL, explicitEmail)
        val token = targetEmail?.let { vault.getDecrypted(oauthTokenKey(it)) }
        if (!token.isNullOrBlank()) {
            val directoryPeople = buildList {
                if (!queryHint.isNullOrBlank()) {
                    contactsClient.searchContacts(token, queryHint).getOrNull()?.let { addAll(it) }
                    contactsClient.searchOrganizationDirectory(token, queryHint).getOrNull()?.let { addAll(it) }
                } else {
                    contactsClient.fetchConnections(token, pageSize = 100).getOrNull()?.let { addAll(it) }
                }
            }
            for (person in directoryPeople) {
                val existing = dao.getEmailContactByEmail(person.email)
                dao.upsertEmailContact(
                    EmailContactEntity(
                        email = person.email,
                        displayName = person.displayName.ifBlank { existing?.displayName.orEmpty() },
                        source = if ((existing?.sentCount ?: 0) > 0) "SENT" else person.source,
                        sentCount = existing?.sentCount ?: 0,
                        lastEmailedMillis = existing?.lastEmailedMillis ?: 0L,
                        organization = person.organization.ifBlank { existing?.organization.orEmpty() },
                        accountEmail = targetEmail,
                        updatedAtMillis = now
                    )
                )
                addedOrUpdated++
            }
        }
        return addedOrUpdated
    }

    suspend fun resolveEmailRecipient(
        rawQuery: String,
        explicitAccountEmail: String? = null,
        refreshTokenProvider: (suspend (String) -> String?)? = null
    ): RecipientResolution {
        val cleanQuery = rawQuery.trim()
        if (cleanQuery.isBlank() || EmailRecipientResolver.isExactEmail(cleanQuery)) {
            return EmailRecipientResolver.resolve(cleanQuery, dao.getAllEmailContacts())
        }
        // Check local cache first
        var localContacts = dao.getAllEmailContacts()
        // Always enrich from Gmail sent history + org directory/contacts when searching a name
        syncEmailContactsFromSentAndDirectory(
            explicitEmail = explicitAccountEmail,
            queryHint = cleanQuery,
            refreshTokenProvider = refreshTokenProvider
        )
        localContacts = dao.getAllEmailContacts()
        return EmailRecipientResolver.resolve(cleanQuery, localContacts)
    }

    suspend fun saveManualEmailContact(email: String, displayName: String, organization: String = "") {
        val cleanEmail = email.trim().lowercase()
        if (!EmailRecipientResolver.isExactEmail(cleanEmail)) return
        val existing = dao.getEmailContactByEmail(cleanEmail)
        dao.upsertEmailContact(
            EmailContactEntity(
                email = cleanEmail,
                displayName = displayName.trim().ifBlank { existing?.displayName.orEmpty().ifBlank { cleanEmail.substringBefore("@") } },
                source = existing?.source ?: "MANUAL",
                sentCount = existing?.sentCount ?: 0,
                lastEmailedMillis = existing?.lastEmailedMillis ?: 0L,
                organization = organization.trim().ifBlank { existing?.organization.orEmpty() },
                accountEmail = existing?.accountEmail.orEmpty(),
                updatedAtMillis = System.currentTimeMillis()
            )
        )
    }

    // --- Google Docs Integration ---
    suspend fun listGoogleDocs(
        explicitEmail: String? = null,
        query: String? = null,
        refreshTokenProvider: (suspend (String) -> String?)? = null
    ): Result<AccountScopedResult<List<WorkspaceFileSummary>>> =
        withAccountTokenRetry(AriaGoogleApp.DOCS, explicitEmail, refreshTokenProvider) { _, token ->
            workspaceClient.listGoogleDocs(token, query)
        }

    suspend fun createGoogleDoc(
        explicitEmail: String? = null,
        title: String,
        initialText: String = "",
        commandText: String = "Created Google Doc",
        refreshTokenProvider: (suspend (String) -> String?)? = null
    ): Result<AccountScopedResult<WorkspaceFileSummary>> {
        val res = withAccountTokenRetry(
            AriaGoogleApp.DOCS,
            explicitEmail,
            refreshTokenProvider
        ) { _, token ->
            workspaceClient.createDocument(token, title, initialText)
        }
        res.onSuccess { scoped ->
            logAction("Created Google Doc (${scoped.accountEmail})", scoped.data.name, "Success")
        }
        return res
    }

    suspend fun appendGoogleDoc(
        explicitEmail: String? = null,
        documentId: String,
        titleHint: String = "",
        textToAppend: String,
        commandText: String = "Updated Google Doc",
        refreshTokenProvider: (suspend (String) -> String?)? = null
    ): Result<AccountScopedResult<Unit>> {
        val res = withAccountTokenRetry(
            AriaGoogleApp.DOCS,
            explicitEmail,
            refreshTokenProvider
        ) { _, token ->
            workspaceClient.appendTextToDocument(token, documentId, textToAppend)
        }
        res.onSuccess { scoped ->
            logAction(
                "Updated Google Doc (${scoped.accountEmail})",
                titleHint.ifBlank { documentId },
                "Success"
            )
        }
        return res
    }

    suspend fun readGoogleDoc(
        explicitEmail: String? = null,
        documentId: String,
        refreshTokenProvider: (suspend (String) -> String?)? = null
    ): Result<AccountScopedResult<String>> =
        withAccountTokenRetry(AriaGoogleApp.DOCS, explicitEmail, refreshTokenProvider) { _, token ->
            workspaceClient.readDocumentPreview(token, documentId)
        }

    // --- Google Sheets Integration ---
    suspend fun listGoogleSheets(
        explicitEmail: String? = null,
        query: String? = null,
        refreshTokenProvider: (suspend (String) -> String?)? = null
    ): Result<AccountScopedResult<List<WorkspaceFileSummary>>> =
        withAccountTokenRetry(AriaGoogleApp.SHEETS, explicitEmail, refreshTokenProvider) { _, token ->
            workspaceClient.listGoogleSheets(token, query)
        }

    suspend fun createGoogleSheet(
        explicitEmail: String? = null,
        title: String,
        initialRowValues: List<String> = emptyList(),
        commandText: String = "Created Google Sheet",
        refreshTokenProvider: (suspend (String) -> String?)? = null
    ): Result<AccountScopedResult<WorkspaceFileSummary>> {
        val rows = if (initialRowValues.isNotEmpty()) listOf(initialRowValues) else emptyList()
        val res = withAccountTokenRetry(
            AriaGoogleApp.SHEETS,
            explicitEmail,
            refreshTokenProvider
        ) { _, token ->
            workspaceClient.createSpreadsheet(token, title, rows)
        }
        res.onSuccess { scoped ->
            logAction("Created Google Sheet (${scoped.accountEmail})", scoped.data.name, "Success")
        }
        return res
    }

    suspend fun readGoogleSheet(
        explicitEmail: String? = null,
        spreadsheetId: String,
        range: String = "A1:F20",
        refreshTokenProvider: (suspend (String) -> String?)? = null
    ): Result<AccountScopedResult<List<List<String>>>> =
        withAccountTokenRetry(AriaGoogleApp.SHEETS, explicitEmail, refreshTokenProvider) { _, token ->
            workspaceClient.readSpreadsheetValues(token, spreadsheetId, range)
        }

    suspend fun appendGoogleSheetRow(
        explicitEmail: String? = null,
        spreadsheetId: String,
        titleHint: String = "",
        values: List<String>,
        commandText: String = "Updated Google Sheet",
        refreshTokenProvider: (suspend (String) -> String?)? = null
    ): Result<AccountScopedResult<Unit>> {
        val res = withAccountTokenRetry(
            AriaGoogleApp.SHEETS,
            explicitEmail,
            refreshTokenProvider
        ) { _, token ->
            workspaceClient.appendSpreadsheetRow(token, spreadsheetId, values)
        }
        res.onSuccess { scoped ->
            logAction(
                "Updated Google Sheet (${scoped.accountEmail})",
                titleHint.ifBlank { spreadsheetId },
                "Success"
            )
        }
        return res
    }

    // --- YouTube & YouTube Music Integration ---
    suspend fun fetchYouTubePlaylists(
        forMusicApp: Boolean = false,
        explicitEmail: String? = null,
        refreshTokenProvider: (suspend (String) -> String?)? = null
    ): Result<AccountScopedResult<List<YouTubeMediaItem>>> {
        val app = if (forMusicApp) AriaGoogleApp.YOUTUBE_MUSIC else AriaGoogleApp.YOUTUBE
        return withAccountTokenRetry(app, explicitEmail, refreshTokenProvider) { _, token ->
            youTubeClient.fetchMyPlaylists(token)
        }
    }

    suspend fun fetchLikedYouTubeMedia(
        forMusicApp: Boolean = false,
        explicitEmail: String? = null,
        refreshTokenProvider: (suspend (String) -> String?)? = null
    ): Result<AccountScopedResult<List<YouTubeMediaItem>>> {
        val app = if (forMusicApp) AriaGoogleApp.YOUTUBE_MUSIC else AriaGoogleApp.YOUTUBE
        return withAccountTokenRetry(app, explicitEmail, refreshTokenProvider) { _, token ->
            youTubeClient.fetchLikedMedia(token, musicOnly = forMusicApp)
        }
    }

    suspend fun searchYouTubeMedia(
        query: String,
        forMusicApp: Boolean = false,
        explicitEmail: String? = null,
        refreshTokenProvider: (suspend (String) -> String?)? = null
    ): Result<AccountScopedResult<List<YouTubeMediaItem>>> {
        val app = if (forMusicApp) AriaGoogleApp.YOUTUBE_MUSIC else AriaGoogleApp.YOUTUBE
        return withAccountTokenRetry(app, explicitEmail, refreshTokenProvider) { _, token ->
            youTubeClient.searchMedia(token, query, musicOnly = forMusicApp)
        }
    }

    // --- Calendar Events (FR-3.1..FR-3.5) ---
    suspend fun addCalendarEvent(
        title: String,
        dateIso: String,
        startTime24h: String,
        durationMinutes: Int,
        notes: String = "",
        syncToDevice: Boolean = false,
        syncToGoogle: Boolean = false,
        refreshTokenProvider: (suspend (String) -> String?)? = null,
        commandText: String = "Created calendar event"
    ): CalendarEventEntity {
        var event = CalendarEventEntity(
            title = title.trim(),
            dateIso = dateIso,
            startTime24h = startTime24h,
            durationMinutes = durationMinutes.coerceIn(15, 720),
            notes = notes
        )
        if (syncToDevice && calendarBridge.hasWritePermission()) {
            val deviceId = calendarBridge.insertDeviceEvent(event)
            if (deviceId != null) {
                event = event.copy(deviceEventId = deviceId)
            }
        }
        if (syncToGoogle) {
            val gcalRes = withAccountTokenRetry(
                app = AriaGoogleApp.CALENDAR,
                refreshTokenProvider = refreshTokenProvider
            ) { _, token ->
                googleCalendarClient.createEvent(
                    accessToken = token,
                    title = event.title,
                    dateIso = event.dateIso,
                    startTime24h = event.startTime24h,
                    durationMinutes = event.durationMinutes,
                    description = event.notes
                )
            }
            gcalRes.getOrNull()?.data?.let { gId ->
                event = event.copy(googleEventId = gId)
                dao.upsertGoogleCalendarEvent(
                    GoogleCalendarEventEntity(
                        googleEventId = gId,
                        title = event.title,
                        dateIso = event.dateIso,
                        startTime24h = event.startTime24h,
                        durationMinutes = event.durationMinutes,
                        notes = event.notes
                    )
                )
            }
        }
        val id = dao.insertCalendarEvent(event)
        val saved = event.copy(id = id)
        dao.insertHistory(
            ActionHistoryEntity(
                actionType = "Created calendar event",
                commandText = commandText,
                outcome = "Success",
                undoKind = UNDO_DELETE_EVENT,
                undoPayloadJson = JSONObject()
                    .put("id", id)
                    .put("deviceEventId", saved.deviceEventId ?: -1L)
                    .put("googleEventId", saved.googleEventId ?: "")
                    .toString()
            )
        )
        return saved
    }

    suspend fun updateCalendarEvent(
        event: CalendarEventEntity,
        syncToGoogle: Boolean = false,
        refreshTokenProvider: (suspend (String) -> String?)? = null
    ) {
        val gId = event.googleEventId
        if (!gId.isNullOrBlank() && syncToGoogle) {
            withAccountTokenRetry(
                app = AriaGoogleApp.CALENDAR,
                refreshTokenProvider = refreshTokenProvider
            ) { _, token ->
                googleCalendarClient.updateEvent(
                    accessToken = token,
                    googleEventId = gId,
                    title = event.title,
                    dateIso = event.dateIso,
                    startTime24h = event.startTime24h,
                    durationMinutes = event.durationMinutes,
                    description = event.notes
                )
            }
            dao.upsertGoogleCalendarEvent(
                GoogleCalendarEventEntity(
                    googleEventId = gId,
                    title = event.title,
                    dateIso = event.dateIso,
                    startTime24h = event.startTime24h,
                    durationMinutes = event.durationMinutes,
                    notes = event.notes,
                    isAllDay = event.isAllDay
                )
            )
        }
        if (event.id > 0L) {
            dao.updateCalendarEvent(event)
        }
        dao.insertHistory(
            ActionHistoryEntity(
                actionType = "Updated calendar event",
                commandText = "${event.title} (${event.dateIso} ${event.startTime24h})",
                outcome = "Success"
            )
        )
    }

    suspend fun deleteCalendarEvent(
        event: CalendarEventEntity,
        commandText: String = "Deleted calendar event",
        refreshTokenProvider: (suspend (String) -> String?)? = null
    ) {
        if (event.deviceEventId != null && calendarBridge.hasWritePermission()) {
            calendarBridge.deleteDeviceEvent(event.deviceEventId)
        }
        val gId = event.googleEventId
        if (!gId.isNullOrBlank()) {
            withAccountTokenRetry(
                app = AriaGoogleApp.CALENDAR,
                refreshTokenProvider = refreshTokenProvider
            ) { _, token ->
                googleCalendarClient.deleteEvent(token, gId)
            }
            dao.deleteGoogleCalendarEventById(gId)
            dao.deleteLocalEventByGoogleId(gId)
        }
        if (event.id > 0L) {
            dao.deleteCalendarEventById(event.id)
        }
        dao.insertHistory(
            ActionHistoryEntity(
                actionType = "Deleted calendar event",
                commandText = "$commandText (${event.title})",
                outcome = "Success",
                undoKind = UNDO_RESTORE_EVENT,
                undoPayloadJson = JSONObject()
                    .put("title", event.title)
                    .put("dateIso", event.dateIso)
                    .put("startTime24h", event.startTime24h)
                    .put("durationMinutes", event.durationMinutes)
                    .put("notes", event.notes)
                    .toString()
            )
        )
    }

    suspend fun getCombinedEventsForDate(
        dateIso: String,
        includeDeviceCalendar: Boolean,
        includeGoogleCalendar: Boolean = false
    ): List<CalendarEventEntity> {
        val local = dao.getEventsForDate(dateIso)
        val combined = local.toMutableList()

        val existingGoogleIds = local.mapNotNull { it.googleEventId }.toMutableSet()
        val existingSignatures = local.map { "${it.title.trim().lowercase()}|${it.startTime24h}" }.toMutableSet()

        if (includeGoogleCalendar) {
            val googleItems = dao.getGoogleEventsForDate(dateIso)
            for (g in googleItems) {
                if (g.googleEventId !in existingGoogleIds) {
                    val entity = g.toCalendarEventEntity()
                    combined += entity
                    existingGoogleIds += g.googleEventId
                    existingSignatures += "${entity.title.trim().lowercase()}|${entity.startTime24h}"
                }
            }
        }

        if (includeDeviceCalendar && calendarBridge.hasReadPermission()) {
            val device = calendarBridge.readEventsForRange(dateIso, dateIso)
            val existingDeviceIds = local.mapNotNull { it.deviceEventId }.toSet()
            for (d in device) {
                val sig = "${d.title.trim().lowercase()}|${d.startTime24h}"
                if (d.deviceEventId !in existingDeviceIds && sig !in existingSignatures) {
                    combined += d
                    existingSignatures += sig
                }
            }
        }

        return combined.sortedWith(
            compareBy<CalendarEventEntity> { if (it.isAllDay) 0 else 1 }
                .thenBy { it.startTime24h }
        )
    }

    suspend fun getFreeSlotsForDate(
        dateIso: String,
        includeDeviceCalendar: Boolean,
        minMinutes: Int = 30,
        includeGoogleCalendar: Boolean = false
    ): List<TimeSlot> {
        val events = getCombinedEventsForDate(dateIso, includeDeviceCalendar, includeGoogleCalendar)
        val busy = events
            .filter { !it.isAllDay }
            .mapNotNull { ev ->
                val startMin = DateTimeUtils.time24hToMinutes(ev.startTime24h) ?: return@mapNotNull null
                startMin to (startMin + ev.durationMinutes)
            }
        return DateTimeUtils.findFreeSlots(dateIso, busy, minMinutes)
    }

    suspend fun getPendingTasks(): List<TaskEntity> = dao.getPendingTasks()

    // --- Canvas LMS Integration ---
    fun getSavedCanvasBaseUrl(): String = vault.getDecrypted(VAULT_CANVAS_BASE_URL).orEmpty()

    suspend fun connectCanvas(rawBaseUrl: String, accessToken: String): Result<CanvasUserProfile> {
        val profileRes = canvasClient.verifyConnection(rawBaseUrl, accessToken)
        if (profileRes.isFailure) {
            val err = profileRes.exceptionOrNull()!!
            logAction("Canvas connection failed", rawBaseUrl, "Failed", err.localizedMessage)
            return Result.failure(err)
        }
        val profile = profileRes.getOrThrow()
        vault.putEncrypted(VAULT_CANVAS_BASE_URL, rawBaseUrl.trim().trimEnd('/'))
        vault.putEncrypted(VAULT_CANVAS_TOKEN, accessToken.trim())
        prefsRepo.setCanvasConnectionState(connected = true, userName = profile.name, syncMillis = 0L)
        logAction("Connected Canvas LMS", profile.name, "Success")
        syncCanvasAssignments()
        return Result.success(profile)
    }

    suspend fun syncCanvasAssignments(): Result<List<CanvasAssignmentEntity>> {
        val baseUrl = vault.getDecrypted(VAULT_CANVAS_BASE_URL).orEmpty()
        val token = vault.getDecrypted(VAULT_CANVAS_TOKEN).orEmpty()
        if (baseUrl.isBlank() || token.isBlank()) {
            return Result.failure(IllegalStateException("Canvas LMS is not connected."))
        }
        val res = canvasClient.fetchAssignments(baseUrl, token)
        return res.onSuccess { list ->
            dao.replaceAllCanvasAssignments(list)
            prefsRepo.setCanvasLastSyncMillis(System.currentTimeMillis())
        }
    }

    suspend fun getCanvasAssignmentsSnapshot(): List<CanvasAssignmentEntity> =
        dao.getCanvasAssignmentsSnapshot()

    suspend fun disconnectCanvas() {
        vault.remove(VAULT_CANVAS_BASE_URL)
        vault.remove(VAULT_CANVAS_TOKEN)
        dao.clearCanvasAssignments()
        prefsRepo.setCanvasConnectionState(connected = false, userName = "", syncMillis = 0L)
        prefsRepo.setCanvasBgSyncEnabled(false)
        logAction("Disconnected Canvas LMS", "Cleared encrypted token & cached assignments", "Success")
    }

    // --- Action History & Undo (FR-9.2..FR-9.4) ---
    suspend fun logAction(
        actionType: String,
        commandText: String,
        outcome: String,
        errorDetail: String? = null
    ) {
        dao.insertHistory(
            ActionHistoryEntity(
                actionType = actionType,
                commandText = commandText,
                outcome = outcome,
                errorDetail = errorDetail
            )
        )
    }

    suspend fun undoLastReversibleAction(): String {
        val entry = dao.getLatestUndoableAction()
            ?: return "No recent reversible action is available to undo."
        val payload = runCatching { JSONObject(entry.undoPayloadJson ?: "{}") }.getOrNull()
            ?: return "Undo metadata is unavailable for the latest action."

        val message = when (entry.undoKind) {
            UNDO_DELETE_TASK -> {
                val id = payload.optLong("id", -1L)
                if (id > 0) dao.deleteTaskById(id)
                "Undid '${entry.actionType}' (removed task)."
            }
            UNDO_RESTORE_TASK -> {
                dao.insertTask(
                    TaskEntity(
                        title = payload.optString("title", "Restored Task"),
                        dueDateIso = payload.optString("dueDateIso", DateTimeUtils.todayIso()),
                        priority = payload.optString("priority", "Medium"),
                        isCompleted = payload.optBoolean("isCompleted", false)
                    )
                )
                "Undid '${entry.actionType}' (restored task)."
            }
            UNDO_TOGGLE_TASK -> {
                val id = payload.optLong("id", -1L)
                val prev = payload.optBoolean("prevCompleted", false)
                if (id > 0) dao.setTaskCompleted(id, prev)
                "Undid '${entry.actionType}' (restored task status)."
            }
            UNDO_DELETE_REMINDER -> {
                val id = payload.optLong("id", -1L)
                if (id > 0) dao.deleteReminderById(id)
                "Undid '${entry.actionType}' (removed reminder)."
            }
            UNDO_RESTORE_REMINDER -> {
                val offsetVal = payload.optInt("offsetMinutes", -1)
                dao.insertReminder(
                    ReminderEntity(
                        description = payload.optString("description", "Restored Reminder"),
                        dateIso = payload.optString("dateIso", DateTimeUtils.todayIso()),
                        time24h = payload.optString("time24h", "09:00"),
                        relatedEventTitle = payload.optString("relatedEventTitle").ifBlank { null },
                        offsetMinutes = if (offsetVal >= 0) offsetVal else null
                    )
                )
                "Undid '${entry.actionType}' (restored reminder)."
            }
            UNDO_DELETE_EVENT -> {
                val id = payload.optLong("id", -1L)
                val deviceId = payload.optLong("deviceEventId", -1L)
                val googleId = payload.optString("googleEventId", "")
                if (deviceId > 0 && calendarBridge.hasWritePermission()) {
                    calendarBridge.deleteDeviceEvent(deviceId)
                }
                if (googleId.isNotBlank()) {
                    val calEmail = resolveAccountEmail(AriaGoogleApp.CALENDAR)
                    val token = calEmail?.let { vault.getDecrypted(oauthTokenKey(it)) }
                        ?: vault.getDecrypted(VAULT_GCAL_TOKEN)
                    if (!token.isNullOrBlank()) {
                        googleCalendarClient.deleteEvent(token, googleId)
                    }
                    dao.deleteGoogleCalendarEventById(googleId)
                }
                if (id > 0) dao.deleteCalendarEventById(id)
                "Undid '${entry.actionType}' (removed event)."
            }
            UNDO_RESTORE_EVENT -> {
                dao.insertCalendarEvent(
                    CalendarEventEntity(
                        title = payload.optString("title", "Restored Event"),
                        dateIso = payload.optString("dateIso", DateTimeUtils.todayIso()),
                        startTime24h = payload.optString("startTime24h", "10:00"),
                        durationMinutes = payload.optInt("durationMinutes", 60),
                        notes = payload.optString("notes", "")
                    )
                )
                "Undid '${entry.actionType}' (restored event)."
            }
            else -> return "Last action cannot be reversed."
        }

        dao.markUndoConsumed(entry.id)
        dao.insertHistory(
            ActionHistoryEntity(
                actionType = "Undo action",
                commandText = entry.actionType,
                outcome = "Success"
            )
        )
        return message
    }

    suspend fun clearHistory() = dao.clearHistory()

    // --- Preferences & Secure Vault ---
    suspend fun setThemeMode(mode: AppThemeMode) = prefsRepo.setThemeMode(mode)
    suspend fun setSpeakVoiceResponses(enabled: Boolean) = prefsRepo.setSpeakVoiceResponses(enabled)
    suspend fun setVisualNotifications(enabled: Boolean) = prefsRepo.setVisualNotifications(enabled)
    suspend fun setAudibleAlerts(enabled: Boolean) = prefsRepo.setAudibleAlerts(enabled)
    suspend fun setMorningDailySummary(enabled: Boolean) = prefsRepo.setMorningDailySummary(enabled)
    suspend fun setDeviceCalendarConnected(connected: Boolean) {
        prefsRepo.setDeviceCalendarConnected(connected)
        if (connected) {
            vault.putEncrypted(VAULT_CALENDAR_CONNECTED_TS, System.currentTimeMillis().toString())
        } else {
            vault.remove(VAULT_CALENDAR_CONNECTED_TS)
        }
    }

    suspend fun setSelfHostedLlmUrl(url: String) = prefsRepo.setSelfHostedLlmUrl(url)
    suspend fun setUseHostedFallback(enabled: Boolean) = prefsRepo.setUseHostedFallback(enabled)
    suspend fun setNotifyOnFallback(enabled: Boolean) = prefsRepo.setNotifyOnFallback(enabled)
    suspend fun setOverlayBubbleEnabled(enabled: Boolean) = prefsRepo.setOverlayBubbleEnabled(enabled)
    suspend fun setCanvasBgSyncEnabled(enabled: Boolean) = prefsRepo.setCanvasBgSyncEnabled(enabled)

    // --- Multi-Provider AI Keys (Hardware-backed Android Keystore AES-256-GCM) ---
    suspend fun buildAiRuntimeConfig(): AiRuntimeConfig {
        val prefs = prefsRepo.preferencesFlow.first()
        return AiRuntimeConfig(
            provider = prefs.aiProvider,
            geminiApiKey = vault.getDecrypted(VAULT_AI_KEY_GEMINI).orEmpty(),
            geminiApiModel = prefs.geminiApiModel,
            openAiApiKey = vault.getDecrypted(VAULT_AI_KEY_OPENAI).orEmpty(),
            openAiBaseUrl = prefs.openAiBaseUrl,
            openAiModel = prefs.openAiModel,
            ollamaBaseUrl = prefs.ollamaBaseUrl,
            ollamaModel = prefs.ollamaModel,
            ollamaApiKey = vault.getDecrypted(VAULT_AI_KEY_OLLAMA).orEmpty(),
            selfHostedLlmUrl = prefs.selfHostedLlmUrl,
            useHostedFallback = prefs.useHostedFallback
        )
    }

    fun hasSavedAiKey(provider: AiProvider): Boolean = when (provider) {
        AiProvider.GEMINI_API_KEY -> !vault.getDecrypted(VAULT_AI_KEY_GEMINI).isNullOrBlank()
        AiProvider.OPENAI -> !vault.getDecrypted(VAULT_AI_KEY_OPENAI).isNullOrBlank()
        AiProvider.OLLAMA -> !vault.getDecrypted(VAULT_AI_KEY_OLLAMA).isNullOrBlank()
        else -> false
    }

    fun saveAiApiKey(provider: AiProvider, rawKey: String) {
        val keyAlias = vaultAliasForAiProvider(provider) ?: return
        val clean = rawKey.trim()
        if (clean.isBlank()) {
            vault.remove(keyAlias)
        } else {
            vault.putEncrypted(keyAlias, clean)
        }
    }

    fun clearAiApiKey(provider: AiProvider) {
        val keyAlias = vaultAliasForAiProvider(provider) ?: return
        vault.remove(keyAlias)
    }

    private fun vaultAliasForAiProvider(provider: AiProvider): String? = when (provider) {
        AiProvider.GEMINI_API_KEY -> VAULT_AI_KEY_GEMINI
        AiProvider.OPENAI -> VAULT_AI_KEY_OPENAI
        AiProvider.OLLAMA -> VAULT_AI_KEY_OLLAMA
        else -> null
    }

    suspend fun setAiProvider(provider: AiProvider) = prefsRepo.setAiProvider(provider)
    suspend fun setGeminiApiModel(model: String) = prefsRepo.setGeminiApiModel(model)
    suspend fun setOpenAiConfig(baseUrl: String, model: String) = prefsRepo.setOpenAiConfig(baseUrl, model)
    suspend fun setOllamaConfig(baseUrl: String, model: String) = prefsRepo.setOllamaConfig(baseUrl, model)

    // --- Voice Engine & Cloning (Encrypted Key + Tuning) ---
    fun hasElevenLabsApiKey(): Boolean = !vault.getDecrypted(VAULT_ELEVENLABS_KEY).isNullOrBlank()

    fun getElevenLabsApiKey(): String = vault.getDecrypted(VAULT_ELEVENLABS_KEY).orEmpty()

    fun saveElevenLabsApiKey(rawKey: String) {
        val clean = rawKey.trim()
        if (clean.isBlank()) vault.remove(VAULT_ELEVENLABS_KEY)
        else vault.putEncrypted(VAULT_ELEVENLABS_KEY, clean)
    }

    fun clearElevenLabsApiKey() {
        vault.remove(VAULT_ELEVENLABS_KEY)
    }

    fun buildVoiceConfigFromPrefs(prefs: AriaPreferences): com.example.voice.VoiceConfig =
        com.example.voice.VoiceConfig(
            engine = prefs.ttsEngine,
            deviceVoiceId = prefs.deviceVoiceId,
            speechRate = prefs.speechRate,
            speechPitch = prefs.speechPitch,
            naturalTextCleanup = prefs.naturalSpeechCleanup,
            fallbackToDevice = prefs.ttsFallbackToDevice,
            openAiVoice = prefs.openAiTtsVoice,
            openAiApiKey = vault.getDecrypted(VAULT_AI_KEY_OPENAI).orEmpty(),
            geminiVoice = prefs.geminiTtsVoice,
            geminiApiKey = vault.getDecrypted(VAULT_AI_KEY_GEMINI).orEmpty(),
            elevenLabsVoiceId = prefs.elevenLabsVoiceId,
            elevenLabsVoiceName = prefs.elevenLabsVoiceName,
            elevenLabsModel = prefs.elevenLabsModel,
            elevenLabsStability = prefs.elevenLabsStability,
            elevenLabsSimilarity = prefs.elevenLabsSimilarity,
            elevenLabsStyle = prefs.elevenLabsStyle,
            elevenLabsSpeakerBoost = prefs.elevenLabsSpeakerBoost,
            elevenLabsApiKey = vault.getDecrypted(VAULT_ELEVENLABS_KEY).orEmpty()
        )

    suspend fun setTtsEngine(engine: com.example.voice.TtsEngine) = prefsRepo.setTtsEngine(engine)
    suspend fun setDeviceVoiceId(voiceId: String) = prefsRepo.setDeviceVoiceId(voiceId)
    suspend fun setSpeechRate(rate: Float) = prefsRepo.setSpeechRate(rate)
    suspend fun setSpeechPitch(pitch: Float) = prefsRepo.setSpeechPitch(pitch)
    suspend fun setNaturalSpeechCleanup(enabled: Boolean) = prefsRepo.setNaturalSpeechCleanup(enabled)
    suspend fun setTtsFallbackToDevice(enabled: Boolean) = prefsRepo.setTtsFallbackToDevice(enabled)
    suspend fun setOpenAiTtsVoice(voice: String) = prefsRepo.setOpenAiTtsVoice(voice)
    suspend fun setGeminiTtsVoice(voice: String) = prefsRepo.setGeminiTtsVoice(voice)
    suspend fun setElevenLabsVoice(voiceId: String, voiceName: String) = prefsRepo.setElevenLabsVoice(voiceId, voiceName)
    suspend fun setElevenLabsModel(modelId: String) = prefsRepo.setElevenLabsModel(modelId)
    suspend fun setElevenLabsTuning(stability: Float, similarity: Float, style: Float, speakerBoost: Boolean) =
        prefsRepo.setElevenLabsTuning(stability, similarity, style, speakerBoost)

    // --- App Update Preferences ---
    suspend fun setAutoCheckUpdates(enabled: Boolean) = prefsRepo.setAutoCheckUpdates(enabled)
    suspend fun setUpdateFeedUrl(url: String) = prefsRepo.setUpdateFeedUrl(url)
    suspend fun setDismissedUpdateVersion(versionKey: String) = prefsRepo.setDismissedUpdateVersion(versionKey)

    // --- Briefing Schedule Preferences ---
    suspend fun setMorningBriefingTime(time24h: String) = prefsRepo.setMorningBriefingTime(time24h)
    suspend fun setEveningDailySummary(enabled: Boolean) = prefsRepo.setEveningDailySummary(enabled)
    suspend fun setEveningBriefingTime(time24h: String) = prefsRepo.setEveningBriefingTime(time24h)
    suspend fun setSpeakBriefings(enabled: Boolean) = prefsRepo.setSpeakBriefings(enabled)

    // --- Multi-Account Switcher ---
    suspend fun updateAccountLabel(email: String, label: String) =
        dao.updateAccountLabel(email.trim().lowercase(), label.trim().take(24))

    suspend fun switchActiveGoogleAccount(email: String, applyToAllApps: Boolean = true) {
        val clean = email.trim().lowercase()
        prefsRepo.setActiveGoogleAccount(clean, applyToAllApps = applyToAllApps)
        dao.updateAccountLastUsed(clean, System.currentTimeMillis())
        logAction("Switched Google account", clean, "Success")
    }

    // --- Follow-Up Tracker ---
    suspend fun getPendingFollowUps(): List<FollowUpEntity> = dao.getPendingFollowUps()

    suspend fun addFollowUp(
        recipientName: String,
        recipientEmail: String = "",
        subject: String = "",
        threadId: String = "",
        accountEmail: String = "",
        checkAfterMillis: Long,
        notes: String = ""
    ): Long {
        val id = dao.insertFollowUp(
            FollowUpEntity(
                recipientName = recipientName.trim(),
                recipientEmail = recipientEmail.trim().lowercase(),
                subject = subject.trim(),
                threadId = threadId.trim(),
                accountEmail = accountEmail.trim().lowercase(),
                checkAfterMillis = checkAfterMillis,
                notes = notes.trim()
            )
        )
        logAction("Tracking follow-up", "$recipientName${if (subject.isNotBlank()) " · $subject" else ""}", "Success")
        return id
    }

    suspend fun updateFollowUpStatus(item: FollowUpEntity, status: String) {
        dao.updateFollowUp(item.copy(status = status))
    }

    suspend fun deleteFollowUp(id: Long) = dao.deleteFollowUpById(id)

    // --- Custom Routines & Shortcuts ---
    suspend fun getAllRoutines(): List<RoutineEntity> = dao.getAllRoutines()

    suspend fun findRoutineByPhrase(phrase: String): RoutineEntity? {
        val clean = phrase.trim().lowercase()
        if (clean.isBlank()) return null
        val all = dao.getAllRoutines()
        return all.firstOrNull {
            val trigger = it.triggerPhrase.trim().lowercase()
            val name = it.name.trim().lowercase()
            clean == trigger || clean == name ||
                (trigger.isNotBlank() && clean.contains(trigger)) ||
                (name.isNotBlank() && clean.contains(name))
        }
    }

    suspend fun saveRoutine(
        id: Long = 0L,
        name: String,
        triggerPhrase: String,
        commands: List<String>,
        description: String = ""
    ): Long {
        val csv = commands.map { it.trim() }.filter { it.isNotBlank() }.joinToString("\n")
        return dao.upsertRoutine(
            RoutineEntity(
                id = id,
                name = name.trim(),
                triggerPhrase = triggerPhrase.trim().lowercase(),
                commandsCsv = csv,
                description = description.trim()
            )
        )
    }

    suspend fun markRoutineRun(id: Long) = dao.markRoutineRun(id, System.currentTimeMillis())
    suspend fun deleteRoutine(id: Long) = dao.deleteRoutineById(id)

    // --- Conversation Memory & Pinned Notes ---
    suspend fun getPinnedMemoryTexts(): List<String> =
        dao.getPinnedMemoryNotes().map { "[${it.category}] ${it.content}" }

    suspend fun saveMemoryNote(
        content: String,
        category: String = "PREFERENCE",
        isPinned: Boolean = true
    ): Long {
        val clean = content.trim()
        if (clean.isBlank()) return -1L
        val id = dao.upsertMemoryNote(
            MemoryNoteEntity(
                category = category.trim().uppercase().ifBlank { "PREFERENCE" },
                content = clean,
                isPinned = isPinned
            )
        )
        logAction("Saved memory note", clean.take(80), "Success")
        return id
    }

    suspend fun toggleMemoryPin(note: MemoryNoteEntity) =
        dao.setMemoryNotePinned(note.id, !note.isPinned)

    suspend fun deleteMemoryNote(id: Long) = dao.deleteMemoryNoteById(id)

    fun hasDeviceCalendarPermissions(): Boolean =
        calendarBridge.hasReadPermission() && calendarBridge.hasWritePermission()

    fun getAvailableDeviceCalendarCount(): Int = calendarBridge.getAvailableCalendarCount()

    private fun oauthTokenKey(email: String): String = "oauth_token_${email.trim().lowercase()}"

    companion object {
        private const val VAULT_CALENDAR_CONNECTED_TS = "device_calendar_sync_ts"
        private const val VAULT_GCAL_TOKEN = "gcal_oauth_access_token"
        private const val VAULT_CANVAS_BASE_URL = "canvas_lms_base_url"
        private const val VAULT_CANVAS_TOKEN = "canvas_lms_access_token"
        private const val VAULT_AI_KEY_GEMINI = "ai_api_key_gemini"
        private const val VAULT_AI_KEY_OPENAI = "ai_api_key_openai"
        private const val VAULT_AI_KEY_OLLAMA = "ai_api_key_ollama"
        private const val VAULT_ELEVENLABS_KEY = "voice_api_key_elevenlabs"
        private const val UNDO_DELETE_TASK = "DELETE_TASK"
        private const val UNDO_RESTORE_TASK = "RESTORE_TASK"
        private const val UNDO_TOGGLE_TASK = "TOGGLE_TASK"
        private const val UNDO_DELETE_REMINDER = "DELETE_REMINDER"
        private const val UNDO_RESTORE_REMINDER = "RESTORE_REMINDER"
        private const val UNDO_DELETE_EVENT = "DELETE_EVENT"
        private const val UNDO_RESTORE_EVENT = "RESTORE_EVENT"
    }
}
