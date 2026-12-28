package com.example.ui

import android.app.Application
import android.content.Intent
import android.provider.Settings
import android.util.Log
import androidx.activity.result.IntentSenderRequest
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.actions.ActionExecutor
import com.example.actions.ExecutionContext
import com.example.actions.PolicyGate
import com.example.actions.StepExecutionReport
import com.example.ai.AiProvider
import com.example.ai.AiRuntimeConfig
import com.example.ai.AriaActionType
import com.example.ai.AriaNluEngine
import com.example.ai.PlannedStep
import com.example.data.calendar.DeviceCalendarBridge
import com.example.data.calendar.GoogleAuthOutcome
import com.example.data.calendar.GoogleCalendarAuthManager
import com.example.data.google.GmailMessageSummary
import com.example.data.google.GmailThreadMessage
import com.example.data.google.RecipientCandidate
import com.example.data.google.RecipientResolution
import com.example.data.google.WorkspaceFileSummary
import com.example.data.google.YouTubeMediaItem
import com.example.data.lms.CanvasSyncWorker
import com.example.data.local.ActionHistoryEntity
import com.example.data.local.AriaDatabase
import com.example.data.local.AriaGoogleApp
import com.example.data.local.CalendarEventEntity
import com.example.data.local.CanvasAssignmentEntity
import com.example.data.local.ConnectedGoogleAccountEntity
import com.example.data.local.EmailContactEntity
import com.example.data.local.FollowUpEntity
import com.example.data.local.MemoryNoteEntity
import com.example.data.local.ReminderEntity
import com.example.data.local.RoutineEntity
import com.example.data.local.TaskEntity
import com.example.data.preferences.AriaPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.AriaRepository
import com.example.data.security.KeystoreCryptoVault
import com.example.reminders.BriefingScheduler
import com.example.reminders.BriefingWorker
import com.example.reminders.ReminderScheduler
import com.example.service.AriaOverlayService
import com.example.ui.theme.AppThemeMode
import com.example.update.AppUpdateChecker
import com.example.update.AvailableUpdate
import com.example.update.UpdateCheckResult
import com.example.util.DateTimeUtils
import com.example.util.TimeSlot
import com.example.widget.AriaWidgetProvider
import com.example.voice.CloudTtsClient
import com.example.voice.DeviceVoiceOption
import com.example.voice.ElevenLabsVoice
import com.example.voice.TtsEngine
import com.example.voice.VoiceCloneRecorder
import com.example.voice.VoiceManager
import com.example.voice.VoiceSampleTake
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ChatMessage(
    val id: Long = System.nanoTime(),
    val isUser: Boolean,
    val text: String,
    val viaVoice: Boolean = false,
    val timestampMillis: Long = System.currentTimeMillis(),
    val stepReports: List<StepExecutionReport> = emptyList(),
    val modelBadge: String? = null,
    val isError: Boolean = false,
    val showOpenGmailButton: Boolean = false,
    val showConnectCanvasButton: Boolean = false,
    val showConnectCalendarButton: Boolean = false,
    val showOpenAppsButton: Boolean = false
)

sealed interface AiProcessingState {
    data object Idle : AiProcessingState
    data object Processing : AiProcessingState
    data class Error(val message: String) : AiProcessingState
}

sealed interface PendingConfirmation {
    data class EmailDraft(
        val step: PlannedStep,
        val remainingSteps: List<PlannedStep>,
        val rawCommand: String,
        val execContext: ExecutionContext,
        val viaVoice: Boolean,
        val fromEmail: String?,
        val recipient: String,
        val subject: String,
        val body: String,
        val recipientMatchHint: String? = null
    ) : PendingConfirmation

    data class RecipientClarification(
        val step: PlannedStep,
        val remainingSteps: List<PlannedStep>,
        val rawCommand: String,
        val execContext: ExecutionContext,
        val viaVoice: Boolean,
        val query: String,
        val question: String,
        val candidates: List<RecipientCandidate>
    ) : PendingConfirmation

    data class DeleteEvent(
        val event: CalendarEventEntity,
        val viaChatStep: PlannedStep? = null,
        val rawCommand: String? = null
    ) : PendingConfirmation

    data class DeleteTask(val task: TaskEntity) : PendingConfirmation
    data class DeleteReminder(val reminder: ReminderEntity) : PendingConfirmation
    data class RemoveGoogleAccount(val account: ConnectedGoogleAccountEntity) : PendingConfirmation
    data object DisconnectCalendar : PendingConfirmation
    data object DisconnectGoogleCalendar : PendingConfirmation
    data object DisconnectCanvas : PendingConfirmation
    data object ClearHistory : PendingConfirmation
}

data class DailySummaryData(
    val dateIso: String,
    val events: List<CalendarEventEntity>,
    val pendingTasks: List<TaskEntity>,
    val freeSlots: List<TimeSlot>
)

data class WorkspacePreviewState(
    val file: WorkspaceFileSummary,
    val docText: String? = null,
    val sheetRows: List<List<String>>? = null,
    val activeAccountEmail: String = ""
)

data class EmailThreadDialogState(
    val message: GmailMessageSummary,
    val threadMessages: List<GmailThreadMessage> = emptyList(),
    val isLoading: Boolean = false,
    val isBusyAi: Boolean = false,
    val summary: String? = null,
    val draftReply: String = "",
    val error: String? = null
)

class AriaViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AriaDatabase.getInstance(application)
    private val repository = AriaRepository(
        dao = db.ariaDao(),
        calendarBridge = DeviceCalendarBridge(application),
        prefsRepo = UserPreferencesRepository(application),
        vault = KeystoreCryptoVault(application)
    )
    private val nluEngine = AriaNluEngine()
    private val updateChecker = AppUpdateChecker(application)
    private val executor = ActionExecutor(
        context = application,
        repository = repository,
        silentGoogleTokenProvider = { email -> acquireSilentGoogleToken(email) }
    )
    val voiceManager = VoiceManager(application)
    val voiceCloneRecorder = VoiceCloneRecorder(application)
    private val cloudTtsClient = CloudTtsClient()

    val preferences: StateFlow<AriaPreferences> = repository.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AriaPreferences())

    val connectedGoogleAccounts: StateFlow<List<ConnectedGoogleAccountEntity>> =
        repository.connectedAccountsFlow
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val emailContacts: StateFlow<List<EmailContactEntity>> =
        repository.emailContactsFlow
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val followUps: StateFlow<List<FollowUpEntity>> =
        repository.followUpsFlow
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val routines: StateFlow<List<RoutineEntity>> =
        repository.routinesFlow
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val memoryNotes: StateFlow<List<MemoryNoteEntity>> =
        repository.memoryNotesFlow
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _emailThreadState = MutableStateFlow<EmailThreadDialogState?>(null)
    val emailThreadState: StateFlow<EmailThreadDialogState?> = _emailThreadState.asStateFlow()

    val tasks: StateFlow<List<TaskEntity>> = repository.tasksFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val reminders: StateFlow<List<ReminderEntity>> = repository.remindersFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val history: StateFlow<List<ActionHistoryEntity>> = repository.historyFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val canvasAssignments: StateFlow<List<CanvasAssignmentEntity>> = repository.canvasAssignmentsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val overlayRunning: StateFlow<Boolean> = AriaOverlayService.isRunning

    private val _hasOverlayPermission = MutableStateFlow(Settings.canDrawOverlays(application))
    val hasOverlayPermission: StateFlow<Boolean> = _hasOverlayPermission.asStateFlow()

    private val _isSyncingCanvas = MutableStateFlow(false)
    val isSyncingCanvas: StateFlow<Boolean> = _isSyncingCanvas.asStateFlow()

    private val _isSyncingGoogleCalendar = MutableStateFlow(false)
    val isSyncingGoogleCalendar: StateFlow<Boolean> = _isSyncingGoogleCalendar.asStateFlow()

    private val _isConnectingGoogleAccount = MutableStateFlow(false)
    val isConnectingGoogleAccount: StateFlow<Boolean> = _isConnectingGoogleAccount.asStateFlow()

    private val _chooseAccountEvents = MutableSharedFlow<Intent>(extraBufferCapacity = 1)
    val chooseAccountEvents: SharedFlow<Intent> = _chooseAccountEvents.asSharedFlow()

    private val _googleAuthIntentEvents = MutableSharedFlow<IntentSenderRequest>(extraBufferCapacity = 1)
    val googleAuthIntentEvents: SharedFlow<IntentSenderRequest> = _googleAuthIntentEvents.asSharedFlow()

    private var pendingAuthEmail: String? = null
    private var pendingAuthTargetApp: AriaGoogleApp? = null

    // Connected Apps Hub State (Gmail, Docs, Sheets, YouTube, YouTube Music)
    private val _gmailMessages = MutableStateFlow<List<GmailMessageSummary>>(emptyList())
    val gmailMessages: StateFlow<List<GmailMessageSummary>> = _gmailMessages.asStateFlow()

    private val _googleDocs = MutableStateFlow<List<WorkspaceFileSummary>>(emptyList())
    val googleDocs: StateFlow<List<WorkspaceFileSummary>> = _googleDocs.asStateFlow()

    private val _googleSheets = MutableStateFlow<List<WorkspaceFileSummary>>(emptyList())
    val googleSheets: StateFlow<List<WorkspaceFileSummary>> = _googleSheets.asStateFlow()

    private val _workspacePreview = MutableStateFlow<WorkspacePreviewState?>(null)
    val workspacePreview: StateFlow<WorkspacePreviewState?> = _workspacePreview.asStateFlow()

    private val _youtubeMediaItems = MutableStateFlow<List<YouTubeMediaItem>>(emptyList())
    val youtubeMediaItems: StateFlow<List<YouTubeMediaItem>> = _youtubeMediaItems.asStateFlow()

    private val _youtubeMusicMode = MutableStateFlow(false)
    val youtubeMusicMode: StateFlow<Boolean> = _youtubeMusicMode.asStateFlow()

    private val _appsHubBusy = MutableStateFlow(false)
    val appsHubBusy: StateFlow<Boolean> = _appsHubBusy.asStateFlow()

    private val _appsHubError = MutableStateFlow<String?>(null)
    val appsHubError: StateFlow<String?> = _appsHubError.asStateFlow()

    private val _showCanvasConnectDialog = MutableStateFlow(false)
    val showCanvasConnectDialog: StateFlow<Boolean> = _showCanvasConnectDialog.asStateFlow()

    private val _canvasConnectError = MutableStateFlow<String?>(null)
    val canvasConnectError: StateFlow<String?> = _canvasConnectError.asStateFlow()

    private val _pendingLaunchAction = MutableStateFlow<String?>(null)
    val pendingLaunchAction: StateFlow<String?> = _pendingLaunchAction.asStateFlow()

    private val _selectedCalendarDate = MutableStateFlow(DateTimeUtils.todayIso())
    val selectedCalendarDate: StateFlow<String> = _selectedCalendarDate.asStateFlow()

    private val _calendarRefreshTrigger = MutableStateFlow(0)

    val calendarEventsForSelectedDate: StateFlow<List<CalendarEventEntity>> = combine(
        _selectedCalendarDate,
        repository.localEventsFlow,
        repository.googleEventsFlow,
        preferences,
        _calendarRefreshTrigger
    ) { dateIso, _, _, prefs, _ ->
        repository.getCombinedEventsForDate(
            dateIso = dateIso,
            includeDeviceCalendar = prefs.deviceCalendarConnected,
            includeGoogleCalendar = prefs.googleCalendarConnected
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val freeSlotsForSelectedDate: StateFlow<List<TimeSlot>> = combine(
        _selectedCalendarDate,
        repository.localEventsFlow,
        repository.googleEventsFlow,
        preferences,
        _calendarRefreshTrigger
    ) { dateIso, _, _, prefs, _ ->
        repository.getFreeSlotsForDate(
            dateIso = dateIso,
            includeDeviceCalendar = prefs.deviceCalendarConnected,
            includeGoogleCalendar = prefs.googleCalendarConnected
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _messages = MutableStateFlow(
        listOf(
            ChatMessage(
                isUser = false,
                text = "Hi, I'm ARIA. Use voice or text to check Gmail, manage Google Docs & Sheets, schedule on Google Calendar, check Canvas assignments, play YouTube or YouTube Music, set reminders, or run multi-step commands."
            )
        )
    )
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _aiState = MutableStateFlow<AiProcessingState>(AiProcessingState.Idle)
    val aiState: StateFlow<AiProcessingState> = _aiState.asStateFlow()

    private val _fallbackNotice = MutableStateFlow<String?>(null)
    val fallbackNotice: StateFlow<String?> = _fallbackNotice.asStateFlow()

    private val _pendingConfirmation = MutableStateFlow<PendingConfirmation?>(null)
    val pendingConfirmation: StateFlow<PendingConfirmation?> = _pendingConfirmation.asStateFlow()

    private val _dailySummary = MutableStateFlow<DailySummaryData?>(null)
    val dailySummary: StateFlow<DailySummaryData?> = _dailySummary.asStateFlow()

    private val _selfHostedTestStatus = MutableStateFlow<String?>(null)
    val selfHostedTestStatus: StateFlow<String?> = _selfHostedTestStatus.asStateFlow()

    private val _savedAiKeysByProvider = MutableStateFlow(refreshSavedAiKeyFlags())
    val savedAiKeysByProvider: StateFlow<Map<AiProvider, Boolean>> = _savedAiKeysByProvider.asStateFlow()

    private val _isSyncingContacts = MutableStateFlow(false)
    val isSyncingContacts: StateFlow<Boolean> = _isSyncingContacts.asStateFlow()

    private val _availableUpdate = MutableStateFlow<AvailableUpdate?>(null)
    val availableUpdate: StateFlow<AvailableUpdate?> = _availableUpdate.asStateFlow()

    private val _isCheckingUpdate = MutableStateFlow(false)
    val isCheckingUpdate: StateFlow<Boolean> = _isCheckingUpdate.asStateFlow()

    private val _updateCheckStatus = MutableStateFlow<String?>(null)
    val updateCheckStatus: StateFlow<String?> = _updateCheckStatus.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _hasElevenLabsKey = MutableStateFlow(repository.hasElevenLabsApiKey())
    val hasElevenLabsKey: StateFlow<Boolean> = _hasElevenLabsKey.asStateFlow()

    private val _elevenLabsVoices = MutableStateFlow<List<ElevenLabsVoice>>(emptyList())
    val elevenLabsVoices: StateFlow<List<ElevenLabsVoice>> = _elevenLabsVoices.asStateFlow()

    private val _isLoadingElevenLabsVoices = MutableStateFlow(false)
    val isLoadingElevenLabsVoices: StateFlow<Boolean> = _isLoadingElevenLabsVoices.asStateFlow()

    private val _isCloningVoice = MutableStateFlow(false)
    val isCloningVoice: StateFlow<Boolean> = _isCloningVoice.asStateFlow()

    private val _voiceCloneStatus = MutableStateFlow<String?>(null)
    val voiceCloneStatus: StateFlow<String?> = _voiceCloneStatus.asStateFlow()

    val currentAppVersionLabel: String =
        "v${updateChecker.currentVersionName} (build ${updateChecker.currentVersionCode})"

    init {
        viewModelScope.launch {
            repository.preferencesFlow.collect { prefs ->
                voiceManager.updateVoiceConfig(repository.buildVoiceConfigFromPrefs(prefs))
            }
        }
        viewModelScope.launch {
            voiceManager.lastTtsNotice.collect { notice ->
                if (!notice.isNullOrBlank()) {
                    _snackbarMessage.value = "Voice fallback: $notice"
                    voiceManager.clearTtsNotice()
                }
            }
        }
        viewModelScope.launch {
            val prefs = repository.preferencesFlow.first()
            if (prefs.autoCheckUpdates) {
                checkForUpdatesInternal(manual = false)
            }
        }
    }

    private fun refreshSavedAiKeyFlags(): Map<AiProvider, Boolean> = mapOf(
        AiProvider.GEMINI_API_KEY to repository.hasSavedAiKey(AiProvider.GEMINI_API_KEY),
        AiProvider.OPENAI to repository.hasSavedAiKey(AiProvider.OPENAI),
        AiProvider.OLLAMA to repository.hasSavedAiKey(AiProvider.OLLAMA)
    )

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }

    private suspend fun acquireSilentGoogleToken(accountEmail: String? = null): String? {
        return when (
            val outcome = GoogleCalendarAuthManager.authorizeCalendar(
                context = getApplication(),
                accountEmail = accountEmail,
                scopes = GoogleCalendarAuthManager.ALL_WORKSPACE_SCOPES
            )
        ) {
            is GoogleAuthOutcome.Authorized -> outcome.accessToken
            else -> null
        }
    }

    fun sendCommand(rawInput: String, viaVoice: Boolean = false) {
        val text = rawInput.trim()
        if (text.isEmpty()) return

        _messages.update {
            it + ChatMessage(isUser = true, text = text, viaVoice = viaVoice)
        }
        _aiState.value = AiProcessingState.Processing

        viewModelScope.launch {
            try {
                val prefs = preferences.value
                val matchedRoutine = repository.findRoutineByPhrase(text)
                if (matchedRoutine != null && text.length <= 60) {
                    val cmds = matchedRoutine.commandsCsv.lines().map { it.trim() }.filter { it.isNotBlank() }
                    if (cmds.isNotEmpty()) {
                        repository.markRoutineRun(matchedRoutine.id)
                        _aiState.value = AiProcessingState.Idle
                        _messages.update {
                            it + ChatMessage(
                                isUser = false,
                                text = "Running routine \"${matchedRoutine.name}\" (${cmds.size} steps): ${cmds.joinToString(" → ")}"
                            )
                        }
                        val execContext = ExecutionContext()
                        val rtCfg = repository.buildAiRuntimeConfig()
                        val mem = repository.getPinnedMemoryTexts()
                        for (cmd in cmds) {
                            val stepNlu = nluEngine.interpret(cmd, emptyList(), rtCfg, mem)
                            val res = executor.executeSteps(stepNlu.plan.steps, cmd, prefs, execContext = execContext)
                            if (res.summaryNotes.isNotEmpty()) {
                                _messages.update {
                                    it + ChatMessage(
                                        isUser = false,
                                        text = res.summaryNotes.joinToString("\n"),
                                        stepReports = res.stepReports,
                                        modelBadge = stepNlu.modelUsed
                                    )
                                }
                            }
                        }
                        AriaWidgetProvider.refreshAll(getApplication())
                        return@launch
                    }
                }
                val recentContext = _messages.value
                    .takeLast(7)
                    .dropLast(1)
                    .map { (if (it.isUser) "User: " else "ARIA: ") + it.text }

                val runtimeConfig = repository.buildAiRuntimeConfig()
                val memoryTexts = repository.getPinnedMemoryTexts()
                val nluResult = nluEngine.interpret(
                    commandText = text,
                    recentSessionContext = recentContext,
                    runtimeConfig = runtimeConfig,
                    memoryNotes = memoryTexts
                )

                _fallbackNotice.value = if (nluResult.fallbackUsed && prefs.notifyOnFallback) {
                    nluResult.fallbackReason ?: "Hosted Gemini fallback active."
                } else {
                    null
                }

                val evaluated = PolicyGate.evaluate(nluResult.plan)
                val safePlan = evaluated.safePlan

                if (safePlan.needsClarification && !safePlan.clarificationQuestion.isNullOrBlank()) {
                    _aiState.value = AiProcessingState.Idle
                    val question = safePlan.clarificationQuestion
                    _messages.update {
                        it + ChatMessage(
                            isUser = false,
                            text = question,
                            modelBadge = nluResult.modelUsed
                        )
                    }
                    if (viaVoice && prefs.speakVoiceResponses) voiceManager.speak(question)
                    return@launch
                }

                val execContext = ExecutionContext()
                val batchResult = executor.executeSteps(
                    steps = safePlan.steps,
                    rawCommand = text,
                    prefs = prefs,
                    execContext = execContext
                )

                val haltedStep = batchResult.haltedAtStep
                if (haltedStep != null) {
                    val haltedIndex = safePlan.steps.indexOfFirst {
                        it.stepNumber == haltedStep.stepNumber && it.actionType == haltedStep.actionType
                    }
                    val remaining = if (haltedIndex >= 0 && haltedIndex + 1 < safePlan.steps.size) {
                        safePlan.steps.subList(haltedIndex + 1, safePlan.steps.size)
                    } else {
                        emptyList()
                    }
                    handleConfirmationGate(
                        step = haltedStep,
                        remaining = remaining,
                        rawCommand = text,
                        execContext = execContext,
                        viaVoice = viaVoice
                    )
                }

                val replyBody = buildString {
                    append(safePlan.assistantReply)
                    if (evaluated.blockedReasons.isNotEmpty() && safePlan.steps.isNotEmpty()) {
                        append("\n\n")
                        append(evaluated.blockedReasons.joinToString(" "))
                    }
                }

                _messages.update {
                    it + ChatMessage(
                        isUser = false,
                        text = replyBody,
                        stepReports = batchResult.stepReports,
                        modelBadge = nluResult.modelUsed,
                        showOpenGmailButton = batchResult.needsEmailAppAction,
                        showConnectCanvasButton = batchResult.needsCanvasSetupAction,
                        showConnectCalendarButton = batchResult.needsCalendarSetupAction,
                        showOpenAppsButton = batchResult.needsAppsHubAction
                    )
                }
                _calendarRefreshTrigger.update { it + 1 }
                _aiState.value = AiProcessingState.Idle

                if (viaVoice && prefs.speakVoiceResponses) {
                    voiceManager.speak(safePlan.assistantReply)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Command interpretation timed out", e)
                val msg = "Request timed out. Please try again."
                _aiState.value = AiProcessingState.Error(msg)
                _messages.update { it + ChatMessage(isUser = false, text = msg, isError = true) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Command interpretation failed", e)
                val msg = e.localizedMessage ?: "Unable to interpret command right now."
                _aiState.value = AiProcessingState.Error(msg)
                _messages.update { it + ChatMessage(isUser = false, text = msg, isError = true) }
                repository.logAction("Command failed", text, "Failed", msg)
            }
        }
    }

    private suspend fun handleConfirmationGate(
        step: PlannedStep,
        remaining: List<PlannedStep>,
        rawCommand: String,
        execContext: ExecutionContext,
        viaVoice: Boolean
    ) {
        when (step.actionType) {
            AriaActionType.SEND_EMAIL -> {
                val fromAccount = repository.resolveAccountEmail(AriaGoogleApp.GMAIL, step.accountEmail)
                val rawRecipient = step.recipient.orEmpty().trim()
                val resolution = repository.resolveEmailRecipient(
                    rawQuery = rawRecipient,
                    explicitAccountEmail = fromAccount,
                    refreshTokenProvider = { email -> acquireSilentGoogleToken(email) }
                )
                when (resolution) {
                    is RecipientResolution.Resolved -> {
                        val target = resolution.candidate
                        _pendingConfirmation.value = PendingConfirmation.EmailDraft(
                            step = step.copy(recipient = target.email),
                            remainingSteps = remaining,
                            rawCommand = rawCommand,
                            execContext = execContext,
                            viaVoice = viaVoice,
                            fromEmail = fromAccount,
                            recipient = target.email,
                            subject = step.titleOrSubject.orEmpty(),
                            body = step.descriptionOrBody.orEmpty(),
                            recipientMatchHint = resolution.reason
                        )
                    }
                    is RecipientResolution.NeedsClarification -> {
                        _messages.update {
                            it + ChatMessage(isUser = false, text = resolution.question)
                        }
                        if (viaVoice && preferences.value.speakVoiceResponses) {
                            voiceManager.speak(resolution.question)
                        }
                        _pendingConfirmation.value = PendingConfirmation.RecipientClarification(
                            step = step,
                            remainingSteps = remaining,
                            rawCommand = rawCommand,
                            execContext = execContext,
                            viaVoice = viaVoice,
                            query = resolution.query,
                            question = resolution.question,
                            candidates = resolution.candidates
                        )
                    }
                    is RecipientResolution.NotFound -> {
                        _messages.update {
                            it + ChatMessage(isUser = false, text = resolution.question)
                        }
                        if (viaVoice && preferences.value.speakVoiceResponses) {
                            voiceManager.speak(resolution.question)
                        }
                        _pendingConfirmation.value = PendingConfirmation.RecipientClarification(
                            step = step,
                            remainingSteps = remaining,
                            rawCommand = rawCommand,
                            execContext = execContext,
                            viaVoice = viaVoice,
                            query = resolution.query,
                            question = resolution.question,
                            candidates = emptyList()
                        )
                    }
                }
            }
            AriaActionType.DELETE_CALENDAR_EVENT -> {
                val dateIso = step.dateIso ?: DateTimeUtils.todayIso()
                val prefs = preferences.value
                val events = repository.getCombinedEventsForDate(
                    dateIso = dateIso,
                    includeDeviceCalendar = prefs.deviceCalendarConnected,
                    includeGoogleCalendar = prefs.googleCalendarConnected
                )
                val target = events.firstOrNull {
                    step.titleOrSubject.isNullOrBlank() || it.title.contains(step.titleOrSubject, ignoreCase = true)
                }
                if (target != null) {
                    _pendingConfirmation.value = PendingConfirmation.DeleteEvent(
                        event = target,
                        viaChatStep = step,
                        rawCommand = rawCommand
                    )
                } else {
                    _messages.update {
                        it + ChatMessage(
                            isUser = false,
                            text = "No matching calendar event found on ${DateTimeUtils.formatReadableDate(dateIso)} to delete.",
                            isError = true
                        )
                    }
                }
            }
            AriaActionType.DELETE_TASK -> {
                val query = step.titleOrSubject.orEmpty()
                val target = repository.getPendingTasks().firstOrNull {
                    query.isBlank() || it.title.contains(query, ignoreCase = true)
                }
                if (target != null) {
                    _pendingConfirmation.value = PendingConfirmation.DeleteTask(target)
                } else {
                    _snackbarMessage.value = "No matching task found to delete."
                }
            }
            else -> {}
        }
    }

    fun openComposeEmailConfirmation(to: String = "", subject: String = "", body: String = "") {
        viewModelScope.launch {
            val fromAccount = repository.resolveAccountEmail(AriaGoogleApp.GMAIL)
            val step = PlannedStep(
                stepNumber = 1,
                actionType = AriaActionType.SEND_EMAIL,
                titleOrSubject = subject,
                descriptionOrBody = body,
                recipient = to,
                accountEmail = fromAccount,
                requiresConfirmation = true
            )
            _pendingConfirmation.value = PendingConfirmation.EmailDraft(
                step = step,
                remainingSteps = emptyList(),
                rawCommand = "Manual Gmail compose",
                execContext = ExecutionContext(),
                viaVoice = false,
                fromEmail = fromAccount,
                recipient = to,
                subject = subject,
                body = body
            )
        }
    }

    fun resolveClarifiedRecipient(chosenEmail: String, chosenName: String = "") {
        val pending = _pendingConfirmation.value as? PendingConfirmation.RecipientClarification ?: return
        val cleanEmail = chosenEmail.trim().lowercase()
        if (cleanEmail.isBlank() || !cleanEmail.contains("@")) {
            _snackbarMessage.value = "Enter a valid email address."
            return
        }
        viewModelScope.launch {
            repository.saveManualEmailContact(cleanEmail, chosenName)
            val fromAccount = repository.resolveAccountEmail(AriaGoogleApp.GMAIL, pending.step.accountEmail)
            _pendingConfirmation.value = PendingConfirmation.EmailDraft(
                step = pending.step.copy(recipient = cleanEmail),
                remainingSteps = pending.remainingSteps,
                rawCommand = pending.rawCommand,
                execContext = pending.execContext,
                viaVoice = pending.viaVoice,
                fromEmail = fromAccount,
                recipient = cleanEmail,
                subject = pending.step.titleOrSubject.orEmpty(),
                body = pending.step.descriptionOrBody.orEmpty(),
                recipientMatchHint = if (chosenName.isNotBlank()) "Selected $chosenName" else "Selected recipient"
            )
        }
    }

    fun confirmEmailSend(fromEmail: String?, recipient: String, subject: String, body: String) {
        val pending = _pendingConfirmation.value as? PendingConfirmation.EmailDraft ?: return
        _pendingConfirmation.value = null
        viewModelScope.launch {
            val updatedStep = pending.step.copy(
                accountEmail = fromEmail?.takeIf { it.isNotBlank() },
                recipient = recipient.trim(),
                titleOrSubject = subject.trim(),
                descriptionOrBody = body.trim(),
                requiresConfirmation = true
            )
            val allSteps = listOf(updatedStep) + pending.remainingSteps
            val result = executor.executeSteps(
                steps = allSteps,
                rawCommand = pending.rawCommand,
                prefs = preferences.value,
                confirmedSensitiveStep = updatedStep,
                execContext = pending.execContext
            )
            val msg = result.summaryNotes.joinToString("\n").ifBlank { "Email action completed." }
            _snackbarMessage.value = msg
            _messages.update {
                it + ChatMessage(isUser = false, text = msg, stepReports = result.stepReports)
            }
            if (pending.viaVoice && preferences.value.speakVoiceResponses) {
                voiceManager.speak(msg)
            }
        }
    }

    fun confirmPendingDeletion() {
        val pending = _pendingConfirmation.value ?: return
        _pendingConfirmation.value = null
        viewModelScope.launch {
            when (pending) {
                is PendingConfirmation.DeleteEvent -> {
                    repository.deleteCalendarEvent(
                        event = pending.event,
                        commandText = pending.rawCommand ?: "Manual event deletion",
                        refreshTokenProvider = { email -> acquireSilentGoogleToken(email) }
                    )
                    _calendarRefreshTrigger.update { it + 1 }
                    val msg = "Deleted calendar event \"${pending.event.title}\"."
                    _snackbarMessage.value = msg
                    if (pending.viaChatStep != null) {
                        _messages.update { it + ChatMessage(isUser = false, text = msg) }
                    }
                }
                is PendingConfirmation.DeleteTask -> {
                    repository.deleteTask(pending.task)
                    _snackbarMessage.value = "Deleted task \"${pending.task.title}\"."
                }
                is PendingConfirmation.DeleteReminder -> {
                    ReminderScheduler.cancel(getApplication(), pending.reminder.workRequestId)
                    repository.deleteReminder(pending.reminder)
                    _snackbarMessage.value = "Deleted reminder."
                }
                is PendingConfirmation.RemoveGoogleAccount -> {
                    repository.removeGoogleAccount(pending.account.email) { acquireSilentGoogleToken(it) }
                    _calendarRefreshTrigger.update { it + 1 }
                    _gmailMessages.value = emptyList()
                    _googleDocs.value = emptyList()
                    _googleSheets.value = emptyList()
                    _youtubeMediaItems.value = emptyList()
                    _workspacePreview.value = null
                    _snackbarMessage.value = "Removed ${pending.account.email} from ARIA."
                }
                PendingConfirmation.DisconnectCalendar -> {
                    repository.setDeviceCalendarConnected(false)
                    _calendarRefreshTrigger.update { it + 1 }
                    _snackbarMessage.value = "Device calendar sync disconnected."
                }
                PendingConfirmation.DisconnectGoogleCalendar -> {
                    repository.disconnectGoogleCalendar()
                    _calendarRefreshTrigger.update { it + 1 }
                    _snackbarMessage.value = "Google Calendar disconnected."
                }
                PendingConfirmation.DisconnectCanvas -> {
                    repository.disconnectCanvas()
                    CanvasSyncWorker.cancelPeriodic(getApplication())
                    _snackbarMessage.value = "Canvas LMS disconnected."
                }
                PendingConfirmation.ClearHistory -> {
                    repository.clearHistory()
                    _snackbarMessage.value = "Action history cleared."
                }
                is PendingConfirmation.EmailDraft,
                is PendingConfirmation.RecipientClarification -> {}
            }
        }
    }

    fun dismissPendingConfirmation() {
        val pending = _pendingConfirmation.value
        _pendingConfirmation.value = null
        if (pending is PendingConfirmation.EmailDraft) {
            viewModelScope.launch {
                repository.logAction("Email cancelled", pending.rawCommand, "Cancelled")
                _messages.update { it + ChatMessage(isUser = false, text = "Email draft cancelled. Nothing was sent.") }
            }
        }
    }

    // --- Voice controls ---
    fun toggleVoiceListening(onNeedPermission: () -> Unit, hasMicPermission: Boolean) {
        if (!hasMicPermission) {
            onNeedPermission()
            return
        }
        if (voiceManager.isListening.value) {
            voiceManager.stopListening()
        } else {
            voiceManager.startListening(
                onFinalTranscript = { transcript ->
                    sendCommand(transcript, viaVoice = true)
                },
                onError = { errMsg ->
                    _snackbarMessage.value = errMsg
                }
            )
        }
    }

    fun testVoiceOutput() {
        val sampleText = when (preferences.value.ttsEngine) {
            TtsEngine.ELEVENLABS -> "Hey! This is how I sound right now. Pretty natural, right?"
            TtsEngine.OPENAI_TTS -> "Hey there, I'm ARIA. Your schedule is clear this afternoon and I'm ready to help."
            TtsEngine.GEMINI_TTS -> "Hi! I'm ARIA, running on Gemini's neural voice. How does this sound to you?"
            TtsEngine.DEVICE_ENHANCED -> "Hello, I am ARIA, your personal assistant. I've tuned my voice to sound warmer and clearer."
        }
        voiceManager.speak(sampleText, repository.buildVoiceConfigFromPrefs(preferences.value))
    }

    fun stopVoiceOutput() {
        voiceManager.stopSpeaking()
    }

    fun setTtsEngine(engine: TtsEngine) {
        viewModelScope.launch {
            repository.setTtsEngine(engine)
            if (engine == TtsEngine.ELEVENLABS && _hasElevenLabsKey.value && _elevenLabsVoices.value.isEmpty()) {
                refreshElevenLabsVoices()
            }
        }
    }

    fun setDeviceVoiceId(voiceId: String) {
        viewModelScope.launch {
            repository.setDeviceVoiceId(voiceId)
        }
    }

    fun refreshDeviceVoices() {
        voiceManager.refreshDeviceVoices()
    }

    fun setSpeechRate(rate: Float) {
        viewModelScope.launch { repository.setSpeechRate(rate) }
    }

    fun setSpeechPitch(pitch: Float) {
        viewModelScope.launch { repository.setSpeechPitch(pitch) }
    }

    fun setNaturalSpeechCleanup(enabled: Boolean) {
        viewModelScope.launch { repository.setNaturalSpeechCleanup(enabled) }
    }

    fun setTtsFallbackToDevice(enabled: Boolean) {
        viewModelScope.launch { repository.setTtsFallbackToDevice(enabled) }
    }

    fun setOpenAiTtsVoice(voice: String) {
        viewModelScope.launch {
            repository.setOpenAiTtsVoice(voice)
            _snackbarMessage.value = "OpenAI voice set to $voice."
        }
    }

    fun setGeminiTtsVoice(voice: String) {
        viewModelScope.launch {
            repository.setGeminiTtsVoice(voice)
            _snackbarMessage.value = "Gemini voice set to $voice."
        }
    }

    fun saveElevenLabsApiKey(rawKey: String) {
        repository.saveElevenLabsApiKey(rawKey)
        val hasKey = repository.hasElevenLabsApiKey()
        _hasElevenLabsKey.value = hasKey
        voiceManager.updateVoiceConfig(repository.buildVoiceConfigFromPrefs(preferences.value))
        if (hasKey) {
            _voiceCloneStatus.value = "ElevenLabs key saved securely."
            refreshElevenLabsVoices()
        } else {
            _voiceCloneStatus.value = "ElevenLabs key cleared."
            _elevenLabsVoices.value = emptyList()
        }
    }

    fun clearElevenLabsApiKey() {
        repository.clearElevenLabsApiKey()
        _hasElevenLabsKey.value = false
        _elevenLabsVoices.value = emptyList()
        voiceManager.updateVoiceConfig(repository.buildVoiceConfigFromPrefs(preferences.value))
        _voiceCloneStatus.value = "ElevenLabs API key removed."
    }

    fun refreshElevenLabsVoices() {
        val key = repository.getElevenLabsApiKey()
        if (key.isBlank()) {
            _voiceCloneStatus.value = "Save your ElevenLabs API key first."
            return
        }
        _isLoadingElevenLabsVoices.value = true
        viewModelScope.launch {
            cloudTtsClient.fetchElevenLabsVoices(key).fold(
                onSuccess = { voices ->
                    _elevenLabsVoices.value = voices
                    _isLoadingElevenLabsVoices.value = false
                    _voiceCloneStatus.value = "Loaded ${voices.size} voice(s)."
                    if (preferences.value.elevenLabsVoiceId.isBlank() && voices.isNotEmpty()) {
                        val preferred = voices.firstOrNull { it.isCloned } ?: voices.first()
                        repository.setElevenLabsVoice(preferred.voiceId, preferred.name)
                    }
                },
                onFailure = { err ->
                    _isLoadingElevenLabsVoices.value = false
                    _voiceCloneStatus.value = err.localizedMessage ?: "Could not load voices."
                }
            )
        }
    }

    fun selectElevenLabsVoice(voice: ElevenLabsVoice) {
        viewModelScope.launch {
            repository.setElevenLabsVoice(voice.voiceId, voice.name)
            _voiceCloneStatus.value = "Selected \"${voice.name}\"."
        }
    }

    fun setElevenLabsModel(modelId: String) {
        viewModelScope.launch { repository.setElevenLabsModel(modelId) }
    }

    fun setElevenLabsTuning(stability: Float, similarity: Float, style: Float, speakerBoost: Boolean) {
        viewModelScope.launch {
            repository.setElevenLabsTuning(stability, similarity, style, speakerBoost)
        }
    }

    fun startCloneTakeRecording(takeIndex: Int) {
        voiceManager.stopSpeaking()
        voiceCloneRecorder.startRecording(takeIndex) { err ->
            _voiceCloneStatus.value = err
            _snackbarMessage.value = err
        }
    }

    fun stopCloneTakeRecording() {
        voiceCloneRecorder.stopRecording()
    }

    fun playCloneTake(take: VoiceSampleTake) {
        voiceManager.stopSpeaking()
        voiceCloneRecorder.playSample(take)
    }

    fun stopClonePlayback() {
        voiceCloneRecorder.stopPlayback()
    }

    fun deleteCloneTake(takeIndex: Int) {
        voiceCloneRecorder.deleteSample(takeIndex)
    }

    fun clearCloneSamples() {
        voiceCloneRecorder.clearAllSamples()
        _voiceCloneStatus.value = "Local voice samples deleted."
    }

    fun cloneMyVoice(cloneName: String, removeBackgroundNoise: Boolean) {
        val key = repository.getElevenLabsApiKey()
        if (key.isBlank()) {
            _voiceCloneStatus.value = "Save your ElevenLabs API key above before cloning."
            return
        }
        viewModelScope.launch {
            val files = voiceCloneRecorder.getSampleFiles()
            if (files.isEmpty()) {
                _voiceCloneStatus.value = "Record at least 1 clear sample first (2–3 takes recommended!)."
                return@launch
            }
            _isCloningVoice.value = true
            _voiceCloneStatus.value = "Uploading ${files.size} clean WAV sample(s) & cloning..."
            cloudTtsClient.cloneVoiceWithElevenLabs(
                apiKey = key,
                voiceName = cloneName.ifBlank { "My ARIA Voice" },
                wavFiles = files,
                removeBackgroundNoise = removeBackgroundNoise
            ).fold(
                onSuccess = { cloned ->
                    _isCloningVoice.value = false
                    repository.setElevenLabsVoice(cloned.voiceId, cloned.name)
                    repository.setTtsEngine(TtsEngine.ELEVENLABS)
                    _elevenLabsVoices.update { listOf(cloned) + it.filterNot { v -> v.voiceId == cloned.voiceId } }
                    _voiceCloneStatus.value = "Cloned \"${cloned.name}\" successfully! Playing preview..."
                    _snackbarMessage.value = "Your cloned voice \"${cloned.name}\" is ready!"
                    val cfg = repository.buildVoiceConfigFromPrefs(preferences.value).copy(
                        engine = TtsEngine.ELEVENLABS,
                        elevenLabsVoiceId = cloned.voiceId,
                        elevenLabsVoiceName = cloned.name,
                        elevenLabsApiKey = key
                    )
                    voiceManager.speak("Hey, it's me! Your custom voice clone is now active in ARIA.", cfg)
                },
                onFailure = { err ->
                    _isCloningVoice.value = false
                    _voiceCloneStatus.value = err.localizedMessage ?: "Voice cloning failed."
                }
            )
        }
    }

    fun openAndroidTtsSettings() {
        runCatching {
            val intent = Intent("com.android.settings.TTS_SETTINGS").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            getApplication<Application>().startActivity(intent)
        }.onFailure {
            _snackbarMessage.value = "Open Android Settings → Accessibility → Text-to-speech output."
        }
    }

    // --- Tasks ---
    fun addTask(title: String, dueDateIso: String, priority: String, recurrence: String = "NONE") {
        if (title.isBlank()) return
        viewModelScope.launch {
            repository.addTask(title, dueDateIso, priority, recurrence = recurrence)
            AriaWidgetProvider.refreshAll(getApplication())
            _snackbarMessage.value = if (recurrence != "NONE") "Recurring task added." else "Task added."
        }
    }

    fun toggleTaskComplete(task: TaskEntity) {
        viewModelScope.launch {
            val streakMsg = repository.toggleTaskCompletion(task)
            AriaWidgetProvider.refreshAll(getApplication())
            if (streakMsg != null) _snackbarMessage.value = streakMsg
        }
    }

    fun requestDeleteTask(task: TaskEntity) {
        _pendingConfirmation.value = PendingConfirmation.DeleteTask(task)
    }

    fun findTimeForTask(task: TaskEntity) {
        viewModelScope.launch {
            val today = DateTimeUtils.todayIso()
            val prefs = preferences.value
            val slots = repository.getFreeSlotsForDate(
                dateIso = today,
                includeDeviceCalendar = prefs.deviceCalendarConnected,
                minMinutes = 60,
                includeGoogleCalendar = prefs.googleCalendarConnected
            )
            val first = slots.firstOrNull()
            if (first != null) {
                repository.addCalendarEvent(
                    title = task.title,
                    dateIso = first.dateIso,
                    startTime24h = first.startTime24h,
                    durationMinutes = 60,
                    notes = "Scheduled from ARIA task (${task.priority} priority)",
                    syncToDevice = prefs.deviceCalendarConnected,
                    syncToGoogle = prefs.googleCalendarConnected,
                    refreshTokenProvider = { email -> acquireSilentGoogleToken(email) },
                    commandText = "Find time for task: ${task.title}"
                )
                _calendarRefreshTrigger.update { it + 1 }
                _snackbarMessage.value =
                    "Scheduled \"${task.title}\" today at ${DateTimeUtils.formatTime12h(first.startTime24h)}."
            } else {
                _snackbarMessage.value = "No 1-hour free slot left today. Try tomorrow on Calendar."
            }
        }
    }

    // --- Reminders ---
    fun addReminder(
        description: String,
        dateIso: String,
        time24h: String,
        relatedEventTitle: String? = null,
        offsetMinutes: Int? = null
    ) {
        if (description.isBlank()) return
        viewModelScope.launch {
            val prefs = preferences.value
            val (finalDate, finalTime) = if (offsetMinutes != null && offsetMinutes > 0) {
                DateTimeUtils.addMinutesToTime(dateIso, time24h, -offsetMinutes)
            } else {
                dateIso to time24h
            }
            val id = repository.addReminder(
                description = description,
                dateIso = finalDate,
                time24h = finalTime,
                relatedEventTitle = relatedEventTitle,
                offsetMinutes = offsetMinutes
            )
            val workId = ReminderScheduler.schedule(
                context = getApplication(),
                reminderId = id,
                description = description,
                dateIso = finalDate,
                time24h = finalTime,
                visualEnabled = prefs.visualNotifications,
                audibleEnabled = prefs.audibleAlerts
            )
            repository.rescheduleReminder(
                reminder = ReminderEntity(
                    id = id,
                    description = description.trim(),
                    dateIso = finalDate,
                    time24h = finalTime,
                    relatedEventTitle = relatedEventTitle,
                    offsetMinutes = offsetMinutes
                ),
                newDateIso = finalDate,
                newTime24h = finalTime,
                newWorkRequestId = workId
            )
            _snackbarMessage.value = "Reminder set for ${DateTimeUtils.formatTime12h(finalTime)}."
        }
    }

    fun rescheduleReminder(reminder: ReminderEntity, newDateIso: String, newTime24h: String) {
        viewModelScope.launch {
            val prefs = preferences.value
            ReminderScheduler.cancel(getApplication(), reminder.workRequestId)
            val newWorkId = ReminderScheduler.schedule(
                context = getApplication(),
                reminderId = reminder.id,
                description = reminder.description,
                dateIso = newDateIso,
                time24h = newTime24h,
                visualEnabled = prefs.visualNotifications,
                audibleEnabled = prefs.audibleAlerts
            )
            repository.rescheduleReminder(reminder, newDateIso, newTime24h, newWorkId)
            _snackbarMessage.value = "Reminder rescheduled."
        }
    }

    fun dismissReminder(reminder: ReminderEntity) {
        viewModelScope.launch {
            ReminderScheduler.cancel(getApplication(), reminder.workRequestId)
            repository.dismissReminder(reminder)
        }
    }

    fun requestDeleteReminder(reminder: ReminderEntity) {
        _pendingConfirmation.value = PendingConfirmation.DeleteReminder(reminder)
    }

    // --- Calendar ---
    fun selectCalendarDate(dateIso: String) {
        _selectedCalendarDate.value = dateIso
    }

    fun stepCalendarDate(deltaDays: Int) {
        _selectedCalendarDate.value = DateTimeUtils.addDays(_selectedCalendarDate.value, deltaDays)
    }

    fun addOrUpdateCalendarEvent(
        existing: CalendarEventEntity?,
        title: String,
        dateIso: String,
        startTime24h: String,
        durationMinutes: Int,
        notes: String
    ) {
        if (title.isBlank()) return
        viewModelScope.launch {
            val prefs = preferences.value
            if (existing == null) {
                repository.addCalendarEvent(
                    title = title,
                    dateIso = dateIso,
                    startTime24h = startTime24h,
                    durationMinutes = durationMinutes,
                    notes = notes,
                    syncToDevice = prefs.deviceCalendarConnected,
                    syncToGoogle = prefs.googleCalendarConnected,
                    refreshTokenProvider = { email -> acquireSilentGoogleToken(email) }
                )
                _snackbarMessage.value = if (prefs.googleCalendarConnected) {
                    "Event created & synced to Google Calendar."
                } else {
                    "Calendar event created."
                }
            } else {
                repository.updateCalendarEvent(
                    event = existing.copy(
                        title = title.trim(),
                        dateIso = dateIso,
                        startTime24h = startTime24h,
                        durationMinutes = durationMinutes,
                        notes = notes
                    ),
                    syncToGoogle = prefs.googleCalendarConnected,
                    refreshTokenProvider = { email -> acquireSilentGoogleToken(email) }
                )
                _snackbarMessage.value = "Calendar event updated."
            }
            _calendarRefreshTrigger.update { it + 1 }
        }
    }

    fun requestDeleteCalendarEvent(event: CalendarEventEntity) {
        val isReadOnlyDeviceOnly = event.id == 0L && event.googleEventId.isNullOrBlank() && event.deviceEventId != null
        if (isReadOnlyDeviceOnly) {
            _snackbarMessage.value = "Read-only external device calendar event. Open Google Calendar to edit it."
            return
        }
        _pendingConfirmation.value = PendingConfirmation.DeleteEvent(event)
    }

    fun openGoogleCalendarApp() {
        if (!executor.openGoogleCalendarApp()) {
            _snackbarMessage.value = "No calendar application found on this device."
        }
    }

    fun openGmailApp() {
        if (!executor.openGmailApp()) {
            _snackbarMessage.value = "No email application found on this device."
        }
    }

    // --- Multi-Account Google OAuth & Per-App Default Account Management ---
    fun startAddGoogleAccount(targetApp: AriaGoogleApp? = null) {
        if (_isConnectingGoogleAccount.value) return
        _appsHubError.value = null
        pendingAuthTargetApp = targetApp
        pendingAuthEmail = null
        _isConnectingGoogleAccount.value = true
        viewModelScope.launch {
            _chooseAccountEvents.emit(GoogleCalendarAuthManager.buildChooseGoogleAccountIntent())
        }
    }

    fun onGoogleAccountPicked(pickedEmail: String?, cancelled: Boolean) {
        if (cancelled) {
            _isConnectingGoogleAccount.value = false
            _isSyncingGoogleCalendar.value = false
            return
        }
        authorizeGoogleAccount(
            accountEmail = pickedEmail,
            targetApp = pendingAuthTargetApp,
            forceSelectAccount = pickedEmail.isNullOrBlank()
        )
    }

    private fun authorizeGoogleAccount(
        accountEmail: String?,
        targetApp: AriaGoogleApp?,
        forceSelectAccount: Boolean = false
    ) {
        pendingAuthEmail = accountEmail
        pendingAuthTargetApp = targetApp
        val requestedScopes = GoogleCalendarAuthManager.scopesForApp(targetApp)
        viewModelScope.launch {
            when (
                val outcome = GoogleCalendarAuthManager.authorizeCalendar(
                    context = getApplication(),
                    accountEmail = accountEmail,
                    scopes = requestedScopes,
                    forceSelectAccount = forceSelectAccount
                )
            ) {
                is GoogleAuthOutcome.Authorized -> {
                    completeGoogleAccountAuthorization(
                        accessToken = outcome.accessToken,
                        grantedScopes = outcome.grantedScopes,
                        hintEmail = outcome.accountEmailHint ?: accountEmail
                    )
                }
                is GoogleAuthOutcome.NeedsResolution -> {
                    _googleAuthIntentEvents.emit(
                        IntentSenderRequest.Builder(outcome.pendingIntent.intentSender).build()
                    )
                }
                is GoogleAuthOutcome.Error -> {
                    _isConnectingGoogleAccount.value = false
                    _isSyncingGoogleCalendar.value = false
                    _appsHubError.value = outcome.message
                    _snackbarMessage.value = outcome.message
                }
            }
        }
    }

    fun onGoogleAuthLaunchFailed(error: Throwable) {
        _isConnectingGoogleAccount.value = false
        _isSyncingGoogleCalendar.value = false
        val msg = error.localizedMessage ?: "Unable to launch Google sign-in prompt."
        _appsHubError.value = msg
        _snackbarMessage.value = msg
    }

    fun onGoogleAuthActivityResult(data: Intent?, cancelled: Boolean = false) {
        viewModelScope.launch {
            if (cancelled && data == null) {
                val blockedHint = buildGoogleAuthBlockedHint(pendingAuthEmail)
                _isConnectingGoogleAccount.value = false
                _isSyncingGoogleCalendar.value = false
                _appsHubError.value = blockedHint
                _snackbarMessage.value = "Google authorization closed before completion."
                pendingAuthEmail = null
                pendingAuthTargetApp = null
                return@launch
            }
            when (
                val outcome = GoogleCalendarAuthManager.parseAuthorizationIntent(
                    context = getApplication(),
                    data = data,
                    accountEmailHint = pendingAuthEmail
                )
            ) {
                is GoogleAuthOutcome.Authorized -> {
                    completeGoogleAccountAuthorization(
                        accessToken = outcome.accessToken,
                        grantedScopes = outcome.grantedScopes,
                        hintEmail = outcome.accountEmailHint ?: pendingAuthEmail
                    )
                }
                is GoogleAuthOutcome.Error -> {
                    _isConnectingGoogleAccount.value = false
                    _isSyncingGoogleCalendar.value = false
                    val msg = if (outcome.message.contains("cancelled", ignoreCase = true)) {
                        buildGoogleAuthBlockedHint(pendingAuthEmail)
                    } else {
                        outcome.message
                    }
                    _appsHubError.value = msg
                    _snackbarMessage.value = outcome.message
                }
                is GoogleAuthOutcome.NeedsResolution -> {
                    _isConnectingGoogleAccount.value = false
                    _isSyncingGoogleCalendar.value = false
                }
            }
        }
    }

    private fun buildGoogleAuthBlockedHint(email: String?): String {
        val accountLabel = email?.takeIf { it.isNotBlank() } ?: "the selected Google account"
        val isOrgOrEdu = email != null &&
            !email.endsWith("@gmail.com", ignoreCase = true) &&
            !email.endsWith("@googlemail.com", ignoreCase = true)
        return if (isOrgOrEdu) {
            "Could not authorize $accountLabel. Google OAuth is in Testing mode (Error 403: access_denied unless the account is listed under Test users in Google Cloud Console), and school/work (.edu) domains often block unverified apps. Add your personal @gmail.com address under OAuth Test users in Google Cloud Console and sign in with that Gmail account."
        } else {
            "Authorization did not complete for $accountLabel. If you saw \"Error 403: access_denied / has not completed the Google verification process\", add $accountLabel under Google Cloud Console → OAuth consent screen (Audience) → Test users, then retry and tap Continue on the unverified-app prompt."
        }
    }

    fun dismissAppsHubError() {
        _appsHubError.value = null
    }

    private suspend fun completeGoogleAccountAuthorization(
        accessToken: String,
        grantedScopes: Set<String>,
        hintEmail: String?
    ) {
        val targetApp = pendingAuthTargetApp
        val res = repository.connectGoogleAccountWithToken(
            accessToken = accessToken,
            grantedScopes = grantedScopes,
            preferredEmail = hintEmail,
            targetAppForDefault = targetApp
        )
        _isConnectingGoogleAccount.value = false
        _isSyncingGoogleCalendar.value = false
        _calendarRefreshTrigger.update { it + 1 }
        res.fold(
            onSuccess = { account ->
                _appsHubError.value = null
                _snackbarMessage.value = "Connected Google account (${account.email})."
                pendingAuthEmail = null
                pendingAuthTargetApp = null
            },
            onFailure = { err ->
                val msg = err.localizedMessage ?: "Google account connection failed."
                _appsHubError.value = msg
                _snackbarMessage.value = msg
            }
        )
    }

    fun setDefaultAccountForApp(app: AriaGoogleApp, email: String) {
        viewModelScope.launch {
            repository.setDefaultAccountForApp(app, email) { acquireSilentGoogleToken(it) }
            _calendarRefreshTrigger.update { it + 1 }
            _snackbarMessage.value = "Default ${app.label} account set to $email."
            when (app) {
                AriaGoogleApp.GMAIL -> loadGmailInbox()
                AriaGoogleApp.DOCS -> loadGoogleDocs()
                AriaGoogleApp.SHEETS -> loadGoogleSheets()
                AriaGoogleApp.YOUTUBE -> {
                    _youtubeMusicMode.value = false
                    loadYouTubeLibrary("liked")
                }
                AriaGoogleApp.YOUTUBE_MUSIC -> {
                    _youtubeMusicMode.value = true
                    loadYouTubeLibrary("liked")
                }
                AriaGoogleApp.CALENDAR -> Unit
            }
        }
    }

    fun requestRemoveGoogleAccount(account: ConnectedGoogleAccountEntity) {
        _pendingConfirmation.value = PendingConfirmation.RemoveGoogleAccount(account)
    }

    // --- Google Calendar OAuth shortcuts ---
    fun connectGoogleCalendar() {
        if (_isSyncingGoogleCalendar.value || _isConnectingGoogleAccount.value) return
        _isSyncingGoogleCalendar.value = true
        startAddGoogleAccount(AriaGoogleApp.CALENDAR)
    }

    fun syncGoogleCalendarNow() {
        if (!preferences.value.googleCalendarConnected) {
            connectGoogleCalendar()
            return
        }
        if (_isSyncingGoogleCalendar.value) return
        _isSyncingGoogleCalendar.value = true
        viewModelScope.launch {
            val res = repository.syncGoogleCalendarEvents(
                refreshTokenProvider = { email -> acquireSilentGoogleToken(email) }
            )
            _isSyncingGoogleCalendar.value = false
            _calendarRefreshTrigger.update { it + 1 }
            res.fold(
                onSuccess = { events ->
                    _snackbarMessage.value = "Synced ${events.size} Google Calendar event(s)."
                },
                onFailure = { err ->
                    _snackbarMessage.value = err.localizedMessage ?: "Google Calendar sync failed."
                }
            )
        }
    }

    fun requestDisconnectGoogleCalendar() {
        _pendingConfirmation.value = PendingConfirmation.DisconnectGoogleCalendar
    }

    // --- Connected Apps Hub Actions: Gmail, Docs, Sheets, YouTube, YouTube Music ---
    fun loadGmailInbox(query: String = "in:inbox") {
        viewModelScope.launch {
            _appsHubBusy.value = true
            _appsHubError.value = null
            val res = repository.fetchGmailInbox(
                query = query,
                maxResults = 12,
                refreshTokenProvider = { email -> acquireSilentGoogleToken(email) }
            )
            _appsHubBusy.value = false
            res.fold(
                onSuccess = { scoped -> _gmailMessages.value = scoped.data },
                onFailure = { err -> _appsHubError.value = err.localizedMessage }
            )
        }
    }

    fun loadGoogleDocs(query: String? = null) {
        viewModelScope.launch {
            _appsHubBusy.value = true
            _appsHubError.value = null
            val res = repository.listGoogleDocs(
                query = query,
                refreshTokenProvider = { email -> acquireSilentGoogleToken(email) }
            )
            _appsHubBusy.value = false
            res.fold(
                onSuccess = { scoped -> _googleDocs.value = scoped.data },
                onFailure = { err -> _appsHubError.value = err.localizedMessage }
            )
        }
    }

    fun createGoogleDoc(title: String, initialText: String) {
        if (title.isBlank()) return
        viewModelScope.launch {
            _appsHubBusy.value = true
            _appsHubError.value = null
            val res = repository.createGoogleDoc(
                title = title,
                initialText = initialText,
                refreshTokenProvider = { email -> acquireSilentGoogleToken(email) }
            )
            _appsHubBusy.value = false
            res.fold(
                onSuccess = { scoped ->
                    _googleDocs.update { listOf(scoped.data) + it }
                    _snackbarMessage.value = "Created \"${scoped.data.name}\" in ${scoped.accountEmail}."
                },
                onFailure = { err -> _appsHubError.value = err.localizedMessage }
            )
        }
    }

    fun openWorkspacePreview(file: WorkspaceFileSummary) {
        viewModelScope.launch {
            _appsHubBusy.value = true
            _appsHubError.value = null
            if (file.isSheet) {
                val res = repository.readGoogleSheet(
                    spreadsheetId = file.id,
                    refreshTokenProvider = { email -> acquireSilentGoogleToken(email) }
                )
                _appsHubBusy.value = false
                res.fold(
                    onSuccess = { scoped ->
                        _workspacePreview.value = WorkspacePreviewState(
                            file = file,
                            sheetRows = scoped.data,
                            activeAccountEmail = scoped.accountEmail
                        )
                    },
                    onFailure = { err -> _appsHubError.value = err.localizedMessage }
                )
            } else {
                val res = repository.readGoogleDoc(
                    documentId = file.id,
                    refreshTokenProvider = { email -> acquireSilentGoogleToken(email) }
                )
                _appsHubBusy.value = false
                res.fold(
                    onSuccess = { scoped ->
                        _workspacePreview.value = WorkspacePreviewState(
                            file = file,
                            docText = scoped.data,
                            activeAccountEmail = scoped.accountEmail
                        )
                    },
                    onFailure = { err -> _appsHubError.value = err.localizedMessage }
                )
            }
        }
    }

    fun closeWorkspacePreview() {
        _workspacePreview.value = null
    }

    fun appendToPreviewedDoc(text: String) {
        val preview = _workspacePreview.value ?: return
        if (preview.file.isSheet || text.isBlank()) return
        viewModelScope.launch {
            _appsHubBusy.value = true
            val res = repository.appendGoogleDoc(
                documentId = preview.file.id,
                titleHint = preview.file.name,
                textToAppend = text,
                refreshTokenProvider = { email -> acquireSilentGoogleToken(email) }
            )
            _appsHubBusy.value = false
            res.fold(
                onSuccess = {
                    _snackbarMessage.value = "Appended text to ${preview.file.name}."
                    openWorkspacePreview(preview.file)
                },
                onFailure = { err -> _appsHubError.value = err.localizedMessage }
            )
        }
    }

    fun loadGoogleSheets(query: String? = null) {
        viewModelScope.launch {
            _appsHubBusy.value = true
            _appsHubError.value = null
            val res = repository.listGoogleSheets(
                query = query,
                refreshTokenProvider = { email -> acquireSilentGoogleToken(email) }
            )
            _appsHubBusy.value = false
            res.fold(
                onSuccess = { scoped -> _googleSheets.value = scoped.data },
                onFailure = { err -> _appsHubError.value = err.localizedMessage }
            )
        }
    }

    fun createGoogleSheet(title: String, headerRowCsv: String) {
        if (title.isBlank()) return
        val cells = headerRowCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        viewModelScope.launch {
            _appsHubBusy.value = true
            _appsHubError.value = null
            val res = repository.createGoogleSheet(
                title = title,
                initialRowValues = cells,
                refreshTokenProvider = { email -> acquireSilentGoogleToken(email) }
            )
            _appsHubBusy.value = false
            res.fold(
                onSuccess = { scoped ->
                    _googleSheets.update { listOf(scoped.data) + it }
                    _snackbarMessage.value = "Created \"${scoped.data.name}\" in ${scoped.accountEmail}."
                },
                onFailure = { err -> _appsHubError.value = err.localizedMessage }
            )
        }
    }

    fun appendRowToPreviewedSheet(rowCsv: String) {
        val preview = _workspacePreview.value ?: return
        if (!preview.file.isSheet) return
        val cells = rowCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        if (cells.isEmpty()) return
        viewModelScope.launch {
            _appsHubBusy.value = true
            val res = repository.appendGoogleSheetRow(
                spreadsheetId = preview.file.id,
                titleHint = preview.file.name,
                values = cells,
                refreshTokenProvider = { email -> acquireSilentGoogleToken(email) }
            )
            _appsHubBusy.value = false
            res.fold(
                onSuccess = {
                    _snackbarMessage.value = "Added row to ${preview.file.name}."
                    openWorkspacePreview(preview.file)
                },
                onFailure = { err -> _appsHubError.value = err.localizedMessage }
            )
        }
    }

    fun openWorkspaceFileExternally(file: WorkspaceFileSummary) {
        val pkg = if (file.isSheet) {
            "com.google.android.apps.docs.editors.sheets"
        } else {
            "com.google.android.apps.docs.editors.docs"
        }
        if (!executor.openExternalUrl(file.webViewLink, preferredPackage = pkg)) {
            _snackbarMessage.value = "Unable to open ${file.name}."
        }
    }

    fun setYouTubeMusicMode(musicOnly: Boolean) {
        if (_youtubeMusicMode.value == musicOnly) return
        _youtubeMusicMode.value = musicOnly
        _youtubeMediaItems.value = emptyList()
        if (connectedGoogleAccounts.value.isNotEmpty()) {
            loadYouTubeLibrary("liked")
        }
    }

    fun loadYouTubeLibrary(modeOrQuery: String) {
        val isMusic = _youtubeMusicMode.value
        viewModelScope.launch {
            _appsHubBusy.value = true
            _appsHubError.value = null
            val res = when (modeOrQuery.trim().lowercase()) {
                "playlists" -> repository.fetchYouTubePlaylists(
                    forMusicApp = isMusic,
                    refreshTokenProvider = { email -> acquireSilentGoogleToken(email) }
                )
                "liked", "" -> repository.fetchLikedYouTubeMedia(
                    forMusicApp = isMusic,
                    refreshTokenProvider = { email -> acquireSilentGoogleToken(email) }
                )
                else -> repository.searchYouTubeMedia(
                    query = modeOrQuery,
                    forMusicApp = isMusic,
                    refreshTokenProvider = { email -> acquireSilentGoogleToken(email) }
                )
            }
            _appsHubBusy.value = false
            res.fold(
                onSuccess = { scoped -> _youtubeMediaItems.value = scoped.data },
                onFailure = { err -> _appsHubError.value = err.localizedMessage }
            )
        }
    }

    fun openYouTubeItem(item: YouTubeMediaItem) {
        val isMusic = _youtubeMusicMode.value
        val pkg = if (isMusic) {
            "com.google.android.apps.youtube.music"
        } else {
            "com.google.android.youtube"
        }
        if (!executor.openExternalUrl(item.launchUrl(isMusic), preferredPackage = pkg)) {
            _snackbarMessage.value = "Unable to open ${item.title}."
        }
    }

    // --- Daily Summary ---
    fun openDailySummary(dateIso: String = DateTimeUtils.todayIso()) {
        viewModelScope.launch {
            val prefs = preferences.value
            val events = repository.getCombinedEventsForDate(
                dateIso = dateIso,
                includeDeviceCalendar = prefs.deviceCalendarConnected,
                includeGoogleCalendar = prefs.googleCalendarConnected
            )
            val pending = repository.getPendingTasks()
            val free = repository.getFreeSlotsForDate(
                dateIso = dateIso,
                includeDeviceCalendar = prefs.deviceCalendarConnected,
                includeGoogleCalendar = prefs.googleCalendarConnected
            )
            _dailySummary.value = DailySummaryData(dateIso, events, pending, free)
        }
    }

    fun stepDailySummaryDate(deltaDays: Int) {
        val current = _dailySummary.value?.dateIso ?: DateTimeUtils.todayIso()
        openDailySummary(DateTimeUtils.addDays(current, deltaDays))
    }

    fun closeDailySummary() {
        _dailySummary.value = null
    }

    // --- History ---
    fun undoLastAction() {
        viewModelScope.launch {
            val msg = repository.undoLastReversibleAction()
            _calendarRefreshTrigger.update { it + 1 }
            _snackbarMessage.value = msg
        }
    }

    fun requestClearHistory() {
        _pendingConfirmation.value = PendingConfirmation.ClearHistory
    }

    // --- Settings & Integrations ---
    fun setThemeMode(mode: AppThemeMode) = viewModelScope.launch { repository.setThemeMode(mode) }
    fun setSpeakVoiceResponses(enabled: Boolean) = viewModelScope.launch { repository.setSpeakVoiceResponses(enabled) }
    fun setVisualNotifications(enabled: Boolean) = viewModelScope.launch { repository.setVisualNotifications(enabled) }
    fun setAudibleAlerts(enabled: Boolean) = viewModelScope.launch { repository.setAudibleAlerts(enabled) }
    fun setMorningDailySummary(enabled: Boolean) = viewModelScope.launch {
        repository.setMorningDailySummary(enabled)
        if (enabled) {
            BriefingScheduler.scheduleBriefing(getApplication(), BriefingWorker.KIND_MORNING, preferences.value.morningBriefingTime24h)
            _snackbarMessage.value = "Morning briefing scheduled for ${DateTimeUtils.formatTime12h(preferences.value.morningBriefingTime24h)}."
        } else {
            BriefingScheduler.cancelBriefing(getApplication(), BriefingWorker.KIND_MORNING)
        }
    }

    fun setMorningBriefingTime(time24h: String) = viewModelScope.launch {
        repository.setMorningBriefingTime(time24h)
        if (preferences.value.morningDailySummary) {
            BriefingScheduler.scheduleBriefing(getApplication(), BriefingWorker.KIND_MORNING, time24h)
        }
    }

    fun setEveningDailySummary(enabled: Boolean) = viewModelScope.launch {
        repository.setEveningDailySummary(enabled)
        if (enabled) {
            BriefingScheduler.scheduleBriefing(getApplication(), BriefingWorker.KIND_EVENING, preferences.value.eveningBriefingTime24h)
            _snackbarMessage.value = "Evening wrap-up scheduled for ${DateTimeUtils.formatTime12h(preferences.value.eveningBriefingTime24h)}."
        } else {
            BriefingScheduler.cancelBriefing(getApplication(), BriefingWorker.KIND_EVENING)
        }
    }

    fun setEveningBriefingTime(time24h: String) = viewModelScope.launch {
        repository.setEveningBriefingTime(time24h)
        if (preferences.value.eveningDailySummary) {
            BriefingScheduler.scheduleBriefing(getApplication(), BriefingWorker.KIND_EVENING, time24h)
        }
    }

    fun setSpeakBriefings(enabled: Boolean) = viewModelScope.launch { repository.setSpeakBriefings(enabled) }

    fun speakDailySummaryNow() {
        val summary = dailySummary.value ?: return
        val spoken = buildString {
            append("Here is your summary for ${DateTimeUtils.formatReadableDate(summary.dateIso)}. ")
            append(
                if (summary.events.isEmpty()) "You have no events scheduled. "
                else "You have ${summary.events.size} events, starting with ${summary.events.first().title} at ${DateTimeUtils.formatTime12h(summary.events.first().startTime24h)}. "
            )
            append("You have ${summary.pendingTasks.size} pending tasks.")
        }
        voiceManager.speak(spoken)
    }
    fun setSelfHostedLlmUrl(url: String) = viewModelScope.launch { repository.setSelfHostedLlmUrl(url) }
    fun setUseHostedFallback(enabled: Boolean) = viewModelScope.launch { repository.setUseHostedFallback(enabled) }
    fun setNotifyOnFallback(enabled: Boolean) = viewModelScope.launch { repository.setNotifyOnFallback(enabled) }

    fun onDeviceCalendarPermissionsResult(granted: Boolean) {
        viewModelScope.launch {
            repository.setDeviceCalendarConnected(granted)
            _calendarRefreshTrigger.update { it + 1 }
            if (granted) {
                val count = repository.getAvailableDeviceCalendarCount()
                _snackbarMessage.value = if (count > 0) {
                    "Device calendar synced ($count calendar${if (count == 1) "" else "s"} found)."
                } else {
                    "Device calendar permission granted, but no local calendar accounts exist on this device. Connect Google Calendar for direct cloud sync."
                }
            } else {
                _snackbarMessage.value = "Calendar permission denied. You can connect Google Calendar or use local ARIA schedule."
            }
        }
    }

    fun requestDisconnectDeviceCalendar() {
        _pendingConfirmation.value = PendingConfirmation.DisconnectCalendar
    }

    fun hasDeviceCalendarPermissions(): Boolean = repository.hasDeviceCalendarPermissions()

    fun testSelfHostedLlm(url: String) {
        _selfHostedTestStatus.value = "Testing connection..."
        viewModelScope.launch {
            val res = nluEngine.testSelfHostedConnection(url)
            _selfHostedTestStatus.value = res.fold(
                onSuccess = { "Online: $it" },
                onFailure = { "Unreachable: ${it.localizedMessage ?: "Connection failed"}" }
            )
        }
    }

    // --- Multi-Provider AI Keys & Settings ---
    fun setAiProvider(provider: AiProvider) {
        _selfHostedTestStatus.value = null
        viewModelScope.launch { repository.setAiProvider(provider) }
    }

    fun saveAiProviderConfig(
        provider: AiProvider,
        apiKey: String?,
        baseUrl: String? = null,
        model: String? = null
    ) {
        viewModelScope.launch {
            repository.setAiProvider(provider)
            when (provider) {
                AiProvider.GEMINI_API_KEY -> {
                    if (!model.isNullOrBlank()) repository.setGeminiApiModel(model)
                    if (apiKey != null && apiKey.isNotBlank()) repository.saveAiApiKey(provider, apiKey)
                }
                AiProvider.OPENAI -> {
                    repository.setOpenAiConfig(
                        baseUrl = baseUrl.orEmpty().ifBlank { AiRuntimeConfig.DEFAULT_OPENAI_BASE_URL },
                        model = model.orEmpty().ifBlank { AiRuntimeConfig.DEFAULT_OPENAI_MODEL }
                    )
                    if (apiKey != null && apiKey.isNotBlank()) repository.saveAiApiKey(provider, apiKey)
                }
                AiProvider.OLLAMA -> {
                    repository.setOllamaConfig(
                        baseUrl = baseUrl.orEmpty(),
                        model = model.orEmpty().ifBlank { AiRuntimeConfig.DEFAULT_OLLAMA_MODEL }
                    )
                    if (apiKey != null && apiKey.isNotBlank()) repository.saveAiApiKey(provider, apiKey)
                }
                AiProvider.CUSTOM_SERVER -> {
                    if (baseUrl != null) repository.setSelfHostedLlmUrl(baseUrl)
                }
                AiProvider.HOSTED_GEMINI -> Unit
            }
            _savedAiKeysByProvider.value = refreshSavedAiKeyFlags()
            _snackbarMessage.value = "Saved ${provider.shortLabel} settings securely."
        }
    }

    fun clearAiApiKey(provider: AiProvider) {
        repository.clearAiApiKey(provider)
        _savedAiKeysByProvider.value = refreshSavedAiKeyFlags()
        _selfHostedTestStatus.value = "Cleared saved ${provider.shortLabel} key from device Keystore."
    }

    fun testActiveAiProvider(
        provider: AiProvider,
        draftKey: String = "",
        draftBaseUrl: String = "",
        draftModel: String = ""
    ) {
        _selfHostedTestStatus.value = "Testing ${provider.shortLabel}..."
        viewModelScope.launch {
            val saved = repository.buildAiRuntimeConfig()
            val candidateConfig = saved.copy(
                provider = provider,
                geminiApiKey = if (provider == AiProvider.GEMINI_API_KEY && draftKey.isNotBlank()) draftKey.trim() else saved.geminiApiKey,
                geminiApiModel = if (provider == AiProvider.GEMINI_API_KEY && draftModel.isNotBlank()) draftModel.trim() else saved.geminiApiModel,
                openAiApiKey = if (provider == AiProvider.OPENAI && draftKey.isNotBlank()) draftKey.trim() else saved.openAiApiKey,
                openAiBaseUrl = if (provider == AiProvider.OPENAI && draftBaseUrl.isNotBlank()) draftBaseUrl.trim() else saved.openAiBaseUrl,
                openAiModel = if (provider == AiProvider.OPENAI && draftModel.isNotBlank()) draftModel.trim() else saved.openAiModel,
                ollamaBaseUrl = if (provider == AiProvider.OLLAMA && draftBaseUrl.isNotBlank()) draftBaseUrl.trim() else saved.ollamaBaseUrl,
                ollamaModel = if (provider == AiProvider.OLLAMA && draftModel.isNotBlank()) draftModel.trim() else saved.ollamaModel,
                ollamaApiKey = if (provider == AiProvider.OLLAMA && draftKey.isNotBlank()) draftKey.trim() else saved.ollamaApiKey,
                selfHostedLlmUrl = if (provider == AiProvider.CUSTOM_SERVER && draftBaseUrl.isNotBlank()) draftBaseUrl.trim() else saved.selfHostedLlmUrl
            )
            val res = nluEngine.testProviderConnection(candidateConfig)
            _selfHostedTestStatus.value = res.fold(
                onSuccess = { "✓ $it" },
                onFailure = { "✕ ${it.localizedMessage ?: "Connection failed"}" }
            )
        }
    }

    // --- Smart Email Contacts & Organization Directory Sync ---
    fun syncEmailContactsNow() {
        if (_isSyncingContacts.value) return
        _isSyncingContacts.value = true
        viewModelScope.launch {
            val count = repository.syncEmailContactsFromSentAndDirectory(
                refreshTokenProvider = { email -> acquireSilentGoogleToken(email) }
            )
            _isSyncingContacts.value = false
            _snackbarMessage.value = if (count > 0) {
                "Synced $count email contact${if (count == 1) "" else "s"} from sent mail & directory."
            } else {
                "No contacts found yet. Connect Gmail in Apps or authorize directory access."
            }
        }
    }

    // --- App Updates ---
    fun setAutoCheckUpdates(enabled: Boolean) {
        viewModelScope.launch { repository.setAutoCheckUpdates(enabled) }
    }

    fun setUpdateFeedUrl(url: String) {
        viewModelScope.launch {
            repository.setUpdateFeedUrl(url)
            _snackbarMessage.value = "Saved update feed URL."
        }
    }

    fun checkForUpdatesNow(overrideFeedUrl: String? = null) {
        viewModelScope.launch {
            if (overrideFeedUrl != null) {
                repository.setUpdateFeedUrl(overrideFeedUrl)
            }
            checkForUpdatesInternal(manual = true)
        }
    }

    private suspend fun checkForUpdatesInternal(manual: Boolean) {
        if (_isCheckingUpdate.value) return
        _isCheckingUpdate.value = true
        if (manual) _updateCheckStatus.value = "Checking for updates..."
        val prefs = repository.preferencesFlow.first()
        val res = updateChecker.checkForUpdates(prefs.updateFeedUrl)
        _isCheckingUpdate.value = false
        when (res) {
            is UpdateCheckResult.Available -> {
                _updateCheckStatus.value = "Update available: ${res.update.versionLabel} (${res.update.source.label})."
                if (manual || prefs.dismissedUpdateVersion != res.update.versionKey) {
                    _availableUpdate.value = res.update
                }
            }
            is UpdateCheckResult.UpToDate -> {
                _updateCheckStatus.value = res.message
                if (manual) _snackbarMessage.value = res.message
            }
            is UpdateCheckResult.Unavailable -> {
                _updateCheckStatus.value = res.message
                if (manual) _snackbarMessage.value = res.message
            }
        }
    }

    fun dismissUpdateForSession() {
        _availableUpdate.value = null
    }

    fun skipAvailableUpdateVersion() {
        val update = _availableUpdate.value ?: return
        _availableUpdate.value = null
        viewModelScope.launch {
            repository.setDismissedUpdateVersion(update.versionKey)
            _snackbarMessage.value = "Skipped ${update.versionLabel}."
        }
    }

    fun openAvailableUpdateFallback(update: AvailableUpdate) {
        updateChecker.openUpdateDestination(update)
        _availableUpdate.value = null
    }

    // --- Canvas LMS ---
    fun savedCanvasBaseUrl(): String = repository.getSavedCanvasBaseUrl()

    fun openCanvasConnectDialog() {
        _canvasConnectError.value = null
        _showCanvasConnectDialog.value = true
    }

    fun dismissCanvasConnectDialog() {
        _showCanvasConnectDialog.value = false
        _canvasConnectError.value = null
    }

    fun connectCanvas(rawBaseUrl: String, accessToken: String) {
        _isSyncingCanvas.value = true
        _canvasConnectError.value = null
        viewModelScope.launch {
            val res = repository.connectCanvas(rawBaseUrl, accessToken)
            _isSyncingCanvas.value = false
            res.fold(
                onSuccess = { profile ->
                    _showCanvasConnectDialog.value = false
                    _snackbarMessage.value = "Connected to Canvas as ${profile.name}."
                },
                onFailure = { err ->
                    _canvasConnectError.value = err.localizedMessage ?: "Unable to connect to Canvas."
                }
            )
        }
    }

    fun syncCanvasNow() {
        if (!preferences.value.canvasConnected) {
            openCanvasConnectDialog()
            return
        }
        _isSyncingCanvas.value = true
        viewModelScope.launch {
            val res = repository.syncCanvasAssignments()
            _isSyncingCanvas.value = false
            res.fold(
                onSuccess = { items ->
                    val openCount = items.count { !it.submitted }
                    _snackbarMessage.value = "Synced ${items.size} Canvas assignments ($openCount unsubmitted)."
                },
                onFailure = { err ->
                    _snackbarMessage.value = err.localizedMessage ?: "Canvas sync failed."
                }
            )
        }
    }

    fun requestDisconnectCanvas() {
        _pendingConfirmation.value = PendingConfirmation.DisconnectCanvas
    }

    fun importCanvasAssignmentAsTask(assignment: CanvasAssignmentEntity) {
        viewModelScope.launch {
            val due = assignment.dueDateIso ?: DateTimeUtils.todayIso()
            repository.addTask(
                title = "${assignment.courseName}: ${assignment.title}",
                dueDateIso = due,
                priority = "High",
                commandText = "Imported from Canvas LMS"
            )
            _snackbarMessage.value = "Added \"${assignment.title}\" to ARIA Tasks."
        }
    }

    fun setReminderForCanvasAssignment(assignment: CanvasAssignmentEntity) {
        val dueDate = assignment.dueDateIso ?: DateTimeUtils.todayIso()
        val dueTime = assignment.dueTime24h ?: "18:00"
        addReminder(
            description = "${assignment.courseName}: ${assignment.title} due",
            dateIso = dueDate,
            time24h = dueTime,
            relatedEventTitle = assignment.title,
            offsetMinutes = 60
        )
    }

    fun openCanvasAssignment(assignment: CanvasAssignmentEntity) {
        if (!executor.openCanvasUrl(assignment.htmlUrl)) {
            _snackbarMessage.value = "No browser available to open Canvas assignment link."
        }
    }

    fun setCanvasBgSyncEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setCanvasBgSyncEnabled(enabled)
            if (enabled && preferences.value.canvasConnected) {
                CanvasSyncWorker.schedulePeriodic(getApplication())
                _snackbarMessage.value = "Background Canvas assignment sync enabled (every 6 hours)."
            } else {
                CanvasSyncWorker.cancelPeriodic(getApplication())
            }
        }
    }

    // --- Overlay & Background Quick Launch ---
    fun refreshSystemStates() {
        val overlayAllowed = Settings.canDrawOverlays(getApplication())
        _hasOverlayPermission.value = overlayAllowed
        if (preferences.value.overlayBubbleEnabled && !AriaOverlayService.isRunning.value) {
            AriaOverlayService.start(getApplication())
        }
        val prefs = preferences.value
        if (prefs.googleCalendarConnected &&
            System.currentTimeMillis() - prefs.googleCalendarLastSyncMillis > 5 * 60_000L
        ) {
            viewModelScope.launch {
                repository.syncGoogleCalendarEvents(
                    refreshTokenProvider = { email -> acquireSilentGoogleToken(email) }
                )
                _calendarRefreshTrigger.update { it + 1 }
            }
        }
    }

    fun setOverlayBubbleEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setOverlayBubbleEnabled(enabled)
            if (enabled) {
                AriaOverlayService.start(getApplication())
                _snackbarMessage.value = if (Settings.canDrawOverlays(getApplication())) {
                    "ARIA floating bubble active over other apps."
                } else {
                    "Background assistant started. Grant 'Display over other apps' to show the floating bubble."
                }
            } else {
                AriaOverlayService.stop(getApplication())
                _snackbarMessage.value = "ARIA floating bubble stopped."
            }
        }
    }

    fun onExternalLaunchIntent(launchAction: String?) {
        if (!launchAction.isNullOrBlank()) {
            _pendingLaunchAction.value = launchAction
        }
    }

    // --- Share-to-ARIA & Photo-to-Action ---
    fun onIncomingShare(text: String?, imageUri: android.net.Uri?) {
        if (imageUri != null) {
            analyzePhotoForActions(imageUri, text.orEmpty())
        } else if (!text.isNullOrBlank()) {
            val trimmed = text.trim().take(1400)
            sendCommand(
                "Extract any tasks, reminders, or calendar events from this shared item and act on them:\n$trimmed",
                viaVoice = false
            )
        }
    }

    fun analyzePhotoForActions(uri: android.net.Uri, userHint: String = "") {
        _messages.update {
            it + ChatMessage(
                isUser = true,
                text = if (userHint.isNotBlank()) "📷 $userHint" else "📷 Analyze this photo/screenshot for events or tasks"
            )
        }
        _aiState.value = AiProcessingState.Processing
        viewModelScope.launch {
            try {
                val (bitmap, jpegBase64) = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    val resolver = getApplication<Application>().contentResolver
                    val rawBytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: throw IllegalStateException("Could not open selected image.")
                    val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    android.graphics.BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
                    val maxDim = 1024
                    var sample = 1
                    while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
                        sample *= 2
                    }
                    val opts = android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }
                    val bmp = android.graphics.BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, opts)
                        ?: throw IllegalStateException("Unsupported image format.")
                    val baos = java.io.ByteArrayOutputStream()
                    bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 82, baos)
                    val b64 = android.util.Base64.encodeToString(baos.toByteArray(), android.util.Base64.NO_WRAP)
                    bmp to b64
                }
                val runtimeConfig = repository.buildAiRuntimeConfig()
                val nluResult = nluEngine.interpretImage(bitmap, jpegBase64, userHint, runtimeConfig)
                val safePlan = PolicyGate.evaluate(nluResult.plan).safePlan
                val execContext = ExecutionContext()
                val batchResult = executor.executeSteps(
                    steps = safePlan.steps,
                    rawCommand = "Photo import",
                    prefs = preferences.value,
                    execContext = execContext
                )
                AriaWidgetProvider.refreshAll(getApplication())
                val reply = buildString {
                    append(safePlan.assistantReply)
                    if (batchResult.summaryNotes.isNotEmpty()) {
                        append("\n")
                        append(batchResult.summaryNotes.joinToString("\n") { "• $it" })
                    }
                }
                _messages.update {
                    it + ChatMessage(
                        isUser = false,
                        text = reply,
                        stepReports = batchResult.stepReports,
                        modelBadge = nluResult.modelUsed
                    )
                }
                _aiState.value = AiProcessingState.Idle
            } catch (e: Exception) {
                _aiState.value = AiProcessingState.Error(e.localizedMessage ?: "Failed to analyze photo.")
                _messages.update {
                    it + ChatMessage(isUser = false, text = e.localizedMessage ?: "Could not analyze that photo.", isError = true)
                }
            }
        }
    }

    // --- Gmail Thread Viewer, Summary, Draft & Reply ---
    fun openEmailThread(message: GmailMessageSummary) {
        _emailThreadState.value = EmailThreadDialogState(message = message, isLoading = true)
        viewModelScope.launch {
            val res = repository.fetchGmailThread(
                threadId = message.threadId,
                refreshTokenProvider = { email -> acquireSilentGoogleToken(email) }
            )
            res.fold(
                onSuccess = { scoped ->
                    _emailThreadState.update { cur ->
                        if (cur?.message?.id == message.id) {
                            cur.copy(threadMessages = scoped.data, isLoading = false, error = null)
                        } else cur
                    }
                },
                onFailure = { err ->
                    _emailThreadState.update { cur ->
                        if (cur?.message?.id == message.id) {
                            cur.copy(isLoading = false, error = err.localizedMessage ?: "Could not load thread.")
                        } else cur
                    }
                }
            )
        }
    }

    fun closeEmailThread() {
        _emailThreadState.value = null
    }

    fun updateEmailThreadDraft(text: String) {
        _emailThreadState.update { it?.copy(draftReply = text) }
    }

    fun summarizeOpenEmailThread() {
        val state = _emailThreadState.value ?: return
        _emailThreadState.update { it?.copy(isBusyAi = true, error = null) }
        viewModelScope.launch {
            runCatching {
                val transcript = if (state.threadMessages.isNotEmpty()) {
                    state.threadMessages.joinToString("\n---\n") {
                        "From: ${it.from}\nDate: ${it.date}\n${it.bodyText.take(1200)}"
                    }
                } else {
                    "From: ${state.message.from}\nSubject: ${state.message.subject}\n${state.message.snippet}"
                }
                nluEngine.generatePlainText(
                    systemPrompt = "Summarize this email conversation in 2-4 crisp bullet points highlighting key decisions, questions, and deadlines.",
                    userPrompt = transcript,
                    runtimeConfig = repository.buildAiRuntimeConfig()
                )
            }.onSuccess { summary ->
                _emailThreadState.update { it?.copy(isBusyAi = false, summary = summary) }
            }.onFailure { err ->
                _emailThreadState.update { it?.copy(isBusyAi = false, error = err.localizedMessage ?: "Summary failed.") }
            }
        }
    }

    fun draftReplyForOpenEmailThread() {
        val state = _emailThreadState.value ?: return
        _emailThreadState.update { it?.copy(isBusyAi = true, error = null) }
        viewModelScope.launch {
            runCatching {
                val lastMsg = state.threadMessages.lastOrNull()
                val prompt = buildString {
                    appendLine("Subject: ${state.message.subject}")
                    appendLine("From: ${lastMsg?.from ?: state.message.from}")
                    appendLine("Body:")
                    appendLine((lastMsg?.bodyText ?: state.message.snippet).take(1600))
                    val mem = repository.getPinnedMemoryTexts()
                    if (mem.isNotEmpty()) {
                        appendLine("\nUser preferences: ${mem.joinToString("; ")}")
                    }
                }
                nluEngine.generatePlainText(
                    systemPrompt = "Draft a polite, concise, natural email reply body only (no subject line, no quotes around the whole email).",
                    userPrompt = prompt,
                    runtimeConfig = repository.buildAiRuntimeConfig()
                )
            }.onSuccess { draft ->
                _emailThreadState.update { it?.copy(isBusyAi = false, draftReply = draft) }
            }.onFailure { err ->
                _emailThreadState.update { it?.copy(isBusyAi = false, error = err.localizedMessage ?: "Draft failed.") }
            }
        }
    }

    fun sendReplyInOpenEmailThread() {
        val state = _emailThreadState.value ?: return
        val replyBody = state.draftReply.trim()
        if (replyBody.isBlank()) {
            _emailThreadState.update { it?.copy(error = "Enter a reply message first.") }
            return
        }
        val lastMsg = state.threadMessages.lastOrNull()
        val toEmail = com.example.data.google.GmailClient.parseEmailAddressHeader(lastMsg?.from ?: state.message.from)
            .firstOrNull()?.first ?: state.message.from
        _emailThreadState.update { it?.copy(isBusyAi = true, error = null) }
        viewModelScope.launch {
            val res = repository.sendGmailReplyViaApi(
                to = toEmail,
                subject = state.message.subject,
                body = replyBody,
                threadId = state.message.threadId,
                inReplyToMessageId = lastMsg?.messageIdHeader,
                refreshTokenProvider = { email -> acquireSilentGoogleToken(email) }
            )
            res.fold(
                onSuccess = {
                    _emailThreadState.value = null
                    _snackbarMessage.value = "Reply sent to $toEmail."
                },
                onFailure = { err ->
                    _emailThreadState.update { it?.copy(isBusyAi = false, error = err.localizedMessage ?: "Failed to send reply.") }
                }
            )
        }
    }

    fun createTaskFromEmail(message: GmailMessageSummary) {
        viewModelScope.launch {
            repository.addTask(
                title = "Email: ${message.subject}",
                dueDateIso = DateTimeUtils.todayIso(),
                priority = "Medium",
                commandText = "Extracted from Gmail (${message.from})"
            )
            AriaWidgetProvider.refreshAll(getApplication())
            _snackbarMessage.value = "Task created from email."
        }
    }

    fun addCalendarEventFromEmail(message: GmailMessageSummary) {
        viewModelScope.launch {
            val today = DateTimeUtils.todayIso()
            repository.addCalendarEvent(
                title = message.subject.take(60),
                dateIso = today,
                startTime24h = "10:00",
                durationMinutes = 30,
                notes = "From: ${message.from}\n${message.snippet}",
                syncToDevice = preferences.value.deviceCalendarConnected,
                syncToGoogle = preferences.value.googleCalendarConnected,
                refreshTokenProvider = { email -> acquireSilentGoogleToken(email) }
            )
            _calendarRefreshTrigger.update { it + 1 }
            AriaWidgetProvider.refreshAll(getApplication())
            _snackbarMessage.value = "Added \"${message.subject.take(30)}\" to Calendar."
        }
    }

    fun trackFollowUpFromEmail(message: GmailMessageSummary, days: Int = 2) {
        viewModelScope.launch {
            val parsed = com.example.data.google.GmailClient.parseEmailAddressHeader(message.from).firstOrNull()
            val email = parsed?.first.orEmpty()
            val name = parsed?.second?.ifBlank { email } ?: message.from
            repository.addFollowUp(
                recipientName = name,
                recipientEmail = email,
                subject = message.subject,
                threadId = message.threadId,
                checkAfterMillis = System.currentTimeMillis() + days * 24 * 60 * 60_000L
            )
            BriefingScheduler.scheduleFollowUpChecker(getApplication())
            _snackbarMessage.value = "Tracking follow-up for $name ($days day check)."
        }
    }

    // --- Follow-Up Tracker ---
    fun addFollowUpManual(recipientName: String, recipientEmail: String, subject: String, daysUntilCheck: Int) {
        if (recipientName.isBlank()) return
        viewModelScope.launch {
            repository.addFollowUp(
                recipientName = recipientName,
                recipientEmail = recipientEmail,
                subject = subject,
                checkAfterMillis = System.currentTimeMillis() + daysUntilCheck.coerceIn(1, 30) * 24 * 60 * 60_000L
            )
            BriefingScheduler.scheduleFollowUpChecker(getApplication())
            _snackbarMessage.value = "Follow-up added for $recipientName."
        }
    }

    fun checkFollowUpsNow() {
        viewModelScope.launch {
            val pending = repository.getPendingFollowUps()
            if (pending.isEmpty()) {
                _snackbarMessage.value = "No pending follow-ups to check."
                return@launch
            }
            var repliedCount = 0
            for (item in pending) {
                val replied = runCatching {
                    repository.checkFollowUpReplied(item) { email -> acquireSilentGoogleToken(email) }.getOrDefault(false)
                }.getOrDefault(false)
                if (replied) {
                    repository.updateFollowUpStatus(item, "REPLIED")
                    repliedCount++
                }
            }
            _snackbarMessage.value = if (repliedCount > 0) {
                "$repliedCount follow-up(s) already got a reply!"
            } else {
                "Checked ${pending.size} follow-up(s) — no new replies yet."
            }
        }
    }

    fun dismissFollowUp(item: FollowUpEntity) {
        viewModelScope.launch { repository.updateFollowUpStatus(item, "DISMISSED") }
    }

    fun deleteFollowUp(id: Long) {
        viewModelScope.launch { repository.deleteFollowUp(id) }
    }

    // --- Custom Routines & Shortcuts ---
    fun saveRoutine(name: String, triggerPhrase: String, commandsText: String, description: String = "") {
        val cmds = commandsText.lines().map { it.trim() }.filter { it.isNotBlank() }
        if (name.isBlank() || cmds.isEmpty()) {
            _snackbarMessage.value = "Enter a routine name and at least one command."
            return
        }
        viewModelScope.launch {
            repository.saveRoutine(
                name = name,
                triggerPhrase = triggerPhrase.ifBlank { name },
                commands = cmds,
                description = description
            )
            _snackbarMessage.value = "Routine \"$name\" saved."
        }
    }

    fun deleteRoutine(id: Long) {
        viewModelScope.launch { repository.deleteRoutine(id) }
    }

    fun runRoutine(routine: RoutineEntity) {
        val cmds = routine.commandsCsv.lines().map { it.trim() }.filter { it.isNotBlank() }
        if (cmds.isEmpty()) return
        viewModelScope.launch {
            repository.markRoutineRun(routine.id)
            _snackbarMessage.value = "Running routine: ${routine.name}"
            for (cmd in cmds) {
                sendCommand(cmd, viaVoice = false)
                kotlinx.coroutines.delay(500L)
            }
        }
    }

    // --- Memory & Pinned Notes ---
    fun saveMemoryNote(content: String, category: String = "PREFERENCE") {
        if (content.isBlank()) return
        viewModelScope.launch {
            repository.saveMemoryNote(content, category, isPinned = true)
            _snackbarMessage.value = "Saved to ARIA memory."
        }
    }

    fun toggleMemoryPin(note: MemoryNoteEntity) {
        viewModelScope.launch { repository.toggleMemoryPin(note) }
    }

    fun deleteMemoryNote(id: Long) {
        viewModelScope.launch { repository.deleteMemoryNote(id) }
    }

    // --- Multi-Account Switcher ---
    fun switchActiveGoogleAccount(email: String) {
        viewModelScope.launch {
            repository.switchActiveGoogleAccount(email, applyToAllApps = true)
            _calendarRefreshTrigger.update { it + 1 }
            _snackbarMessage.value = "Switched active account to $email."
        }
    }

    fun updateGoogleAccountLabel(email: String, label: String) {
        viewModelScope.launch {
            repository.updateAccountLabel(email, label)
            _snackbarMessage.value = "Updated label for $email."
        }
    }

    fun consumePendingLaunchAction() {
        _pendingLaunchAction.value = null
    }

    override fun onCleared() {
        voiceCloneRecorder.release()
        voiceManager.release()
        super.onCleared()
    }

    companion object {
        private const val TAG = "AriaViewModel"
    }
}
