package com.example.ui

import android.Manifest
import android.accounts.AccountManager
import android.app.Activity
import android.app.StatusBarManager
import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Settings
import com.example.ui.icons.Apps
import com.example.ui.icons.CalendarMonth
import com.example.ui.icons.Chat
import com.example.ui.icons.History
import com.example.ui.icons.Today
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.service.AriaOverlayService
import com.example.service.AriaQuickTileService
import com.example.ui.components.AriaConfirmationDialogs
import com.example.ui.components.CanvasConnectDialog
import com.example.ui.components.DailySummaryDialog
import com.example.ui.screens.AppsHubScreen
import com.example.ui.screens.CalendarScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.RemindersScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TasksScreen
import kotlinx.coroutines.launch

enum class AriaDestination(
    @StringRes val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    CHAT(R.string.nav_chat, Icons.AutoMirrored.Filled.Chat, Icons.AutoMirrored.Outlined.Chat),
    CALENDAR(R.string.nav_calendar, Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth),
    TASKS(R.string.nav_tasks, Icons.Filled.CheckCircle, Icons.Outlined.CheckCircle),
    REMINDERS(R.string.nav_reminders, Icons.Filled.Notifications, Icons.Outlined.Notifications),
    HISTORY(R.string.nav_history, Icons.Filled.History, Icons.Outlined.History),
    APPS(R.string.nav_apps, Icons.Filled.Apps, Icons.Outlined.Apps),
    SETTINGS(R.string.nav_settings, Icons.Filled.Settings, Icons.Outlined.Settings)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AriaAppShell(vm: AriaViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var currentDestination by remember { mutableStateOf(AriaDestination.CHAT) }
    var tasksInitialFilter by remember { mutableIntStateOf(0) }

    val preferences by vm.preferences.collectAsStateWithLifecycle()
    val connectedAccounts by vm.connectedGoogleAccounts.collectAsStateWithLifecycle()
    val isConnectingAccount by vm.isConnectingGoogleAccount.collectAsStateWithLifecycle()
    val appsHubBusy by vm.appsHubBusy.collectAsStateWithLifecycle()
    val appsHubError by vm.appsHubError.collectAsStateWithLifecycle()
    val gmailMessages by vm.gmailMessages.collectAsStateWithLifecycle()
    val googleDocs by vm.googleDocs.collectAsStateWithLifecycle()
    val googleSheets by vm.googleSheets.collectAsStateWithLifecycle()
    val workspacePreview by vm.workspacePreview.collectAsStateWithLifecycle()
    val youtubeMediaItems by vm.youtubeMediaItems.collectAsStateWithLifecycle()
    val youtubeMusicMode by vm.youtubeMusicMode.collectAsStateWithLifecycle()

    val messages by vm.messages.collectAsStateWithLifecycle()
    val aiState by vm.aiState.collectAsStateWithLifecycle()
    val isListening by vm.voiceManager.isListening.collectAsStateWithLifecycle()
    val partialTranscript by vm.voiceManager.partialTranscript.collectAsStateWithLifecycle()
    val audioLevel by vm.voiceManager.audioLevel.collectAsStateWithLifecycle()
    val fallbackNotice by vm.fallbackNotice.collectAsStateWithLifecycle()
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    val canvasAssignments by vm.canvasAssignments.collectAsStateWithLifecycle()
    val isSyncingCanvas by vm.isSyncingCanvas.collectAsStateWithLifecycle()
    val isSyncingGoogleCalendar by vm.isSyncingGoogleCalendar.collectAsStateWithLifecycle()
    val showCanvasConnectDialog by vm.showCanvasConnectDialog.collectAsStateWithLifecycle()
    val canvasConnectError by vm.canvasConnectError.collectAsStateWithLifecycle()
    val hasOverlayPermission by vm.hasOverlayPermission.collectAsStateWithLifecycle()
    val overlayRunning by vm.overlayRunning.collectAsStateWithLifecycle()
    val pendingLaunchAction by vm.pendingLaunchAction.collectAsStateWithLifecycle()
    val reminders by vm.reminders.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    val selectedCalendarDate by vm.selectedCalendarDate.collectAsStateWithLifecycle()
    val calendarEvents by vm.calendarEventsForSelectedDate.collectAsStateWithLifecycle()
    val freeSlots by vm.freeSlotsForSelectedDate.collectAsStateWithLifecycle()
    val pendingConfirmation by vm.pendingConfirmation.collectAsStateWithLifecycle()
    val dailySummary by vm.dailySummary.collectAsStateWithLifecycle()
    val selfHostedTestStatus by vm.selfHostedTestStatus.collectAsStateWithLifecycle()
    val savedAiKeys by vm.savedAiKeysByProvider.collectAsStateWithLifecycle()
    val emailContacts by vm.emailContacts.collectAsStateWithLifecycle()
    val followUps by vm.followUps.collectAsStateWithLifecycle()
    val routines by vm.routines.collectAsStateWithLifecycle()
    val memoryNotes by vm.memoryNotes.collectAsStateWithLifecycle()
    val emailThreadState by vm.emailThreadState.collectAsStateWithLifecycle()
    val isSyncingContacts by vm.isSyncingContacts.collectAsStateWithLifecycle()
    val availableUpdate by vm.availableUpdate.collectAsStateWithLifecycle()
    val isCheckingUpdate by vm.isCheckingUpdate.collectAsStateWithLifecycle()
    val updateCheckStatus by vm.updateCheckStatus.collectAsStateWithLifecycle()
    val snackbarMessage by vm.snackbarMessage.collectAsStateWithLifecycle()
    val deviceVoices by vm.voiceManager.deviceVoices.collectAsStateWithLifecycle()
    val isSpeaking by vm.voiceManager.isSpeaking.collectAsStateWithLifecycle()
    val hasElevenLabsKey by vm.hasElevenLabsKey.collectAsStateWithLifecycle()
    val elevenLabsVoices by vm.elevenLabsVoices.collectAsStateWithLifecycle()
    val isLoadingElevenLabsVoices by vm.isLoadingElevenLabsVoices.collectAsStateWithLifecycle()
    val isCloningVoice by vm.isCloningVoice.collectAsStateWithLifecycle()
    val voiceCloneStatus by vm.voiceCloneStatus.collectAsStateWithLifecycle()
    val cloneSamples by vm.voiceCloneRecorder.samples.collectAsStateWithLifecycle()
    val isRecordingSample by vm.voiceCloneRecorder.isRecording.collectAsStateWithLifecycle()
    val recordingTakeIndex by vm.voiceCloneRecorder.recordingIndex.collectAsStateWithLifecycle()
    val liveSampleLevel by vm.voiceCloneRecorder.liveLevel.collectAsStateWithLifecycle()
    val recordingElapsedMs by vm.voiceCloneRecorder.elapsedMs.collectAsStateWithLifecycle()
    val playingSampleIndex by vm.voiceCloneRecorder.playingIndex.collectAsStateWithLifecycle()
    var pendingCloneTakeIndex by remember { mutableIntStateOf(-1) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            currentDestination = AriaDestination.CHAT
            vm.analyzePhotoForActions(uri)
        }
    }

    val updateFlowLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { _ ->
        vm.dismissUpdateForSession()
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        vm.refreshSystemStates()
    }

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        vm.consumeSnackbar()
    }

    // Back navigation from Settings, Apps, or secondary tabs returns to Chat
    BackHandler(enabled = currentDestination != AriaDestination.CHAT) {
        currentDestination = AriaDestination.CHAT
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            if (pendingCloneTakeIndex >= 0) {
                val idx = pendingCloneTakeIndex
                pendingCloneTakeIndex = -1
                vm.startCloneTakeRecording(idx)
            } else {
                vm.toggleVoiceListening(onNeedPermission = {}, hasMicPermission = true)
            }
        } else {
            pendingCloneTakeIndex = -1
            scope.launch {
                snackbarHostState.showSnackbar(
                    "Microphone permission denied. You can still type commands."
                )
            }
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            scope.launch {
                snackbarHostState.showSnackbar(
                    "Notification alerts disabled. Reminders remain visible in the Reminders tab."
                )
            }
        }
    }

    val chooseAccountLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val pickedEmail = result.data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)
        val cancelled = result.resultCode != Activity.RESULT_OK
        vm.onGoogleAccountPicked(pickedEmail, cancelled)
    }

    val googleAuthLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { activityResult ->
        val cancelled = activityResult.resultCode != Activity.RESULT_OK
        vm.onGoogleAuthActivityResult(activityResult.data, cancelled = cancelled)
    }

    LaunchedEffect(vm) {
        vm.chooseAccountEvents.collect { intent ->
            runCatching { chooseAccountLauncher.launch(intent) }
                .onFailure { vm.onGoogleAccountPicked(null, cancelled = false) }
        }
    }

    LaunchedEffect(vm) {
        vm.googleAuthIntentEvents.collect { request ->
            runCatching { googleAuthLauncher.launch(request) }
                .onFailure { vm.onGoogleAuthLaunchFailed(it) }
        }
    }

    val calendarPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val allGranted = grants[Manifest.permission.READ_CALENDAR] == true &&
            grants[Manifest.permission.WRITE_CALENDAR] == true
        vm.onDeviceCalendarPermissionsResult(allGranted)
    }

    fun requestDeviceCalendarSync() {
        if (vm.hasDeviceCalendarPermissions()) {
            vm.onDeviceCalendarPermissionsResult(true)
        } else {
            calendarPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.READ_CALENDAR,
                    Manifest.permission.WRITE_CALENDAR
                )
            )
        }
    }

    fun ensureNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    fun handleMicToggle() {
        val hasMic = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        vm.toggleVoiceListening(
            onNeedPermission = { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
            hasMicPermission = hasMic
        )
    }

    LaunchedEffect(pendingLaunchAction) {
        val action = pendingLaunchAction ?: return@LaunchedEffect
        when (action) {
            AriaOverlayService.LAUNCH_ACTION_VOICE -> {
                currentDestination = AriaDestination.CHAT
                handleMicToggle()
            }
            AriaOverlayService.LAUNCH_ACTION_CANVAS -> {
                tasksInitialFilter = 2
                currentDestination = AriaDestination.TASKS
            }
            AriaOverlayService.LAUNCH_ACTION_NEW_TASK -> {
                tasksInitialFilter = 0
                currentDestination = AriaDestination.TASKS
            }
            com.example.reminders.BriefingWorker.LAUNCH_ACTION_BRIEFING_MORNING,
            com.example.reminders.BriefingWorker.LAUNCH_ACTION_BRIEFING_EVENING -> {
                vm.openDailySummary()
                if (preferences.speakBriefings) {
                    vm.speakDailySummaryNow()
                }
            }
            com.example.reminders.FollowUpCheckWorker.LAUNCH_ACTION_FOLLOW_UPS -> {
                tasksInitialFilter = 3
                currentDestination = AriaDestination.TASKS
            }
        }
        vm.consumePendingLaunchAction()
    }

    fun requestOverlayPermission() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }.onFailure {
            scope.launch {
                snackbarHostState.showSnackbar("Open Android Settings → Apps → ARIA → Display over other apps.")
            }
        }
    }

    fun requestAddQuickTile() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val statusBarManager = context.getSystemService(StatusBarManager::class.java)
            statusBarManager?.requestAddTileService(
                ComponentName(context, AriaQuickTileService::class.java),
                context.getString(R.string.tile_aria_label),
                Icon.createWithResource(context, android.R.drawable.ic_btn_speak_now),
                ContextCompat.getMainExecutor(context)
            ) { resultCode ->
                scope.launch {
                    val msg = when (resultCode) {
                        StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> "ARIA Voice tile added to Quick Settings."
                        StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> "ARIA Voice tile is already in your Quick Settings."
                        else -> "Swipe down Quick Settings and tap Edit to add ARIA Voice."
                    }
                    snackbarHostState.showSnackbar(msg)
                }
            }
        } else {
            scope.launch {
                snackbarHostState.showSnackbar("Swipe down your Quick Settings panel, tap Edit, and drag ARIA Voice into your tiles.")
            }
        }
    }

    fun openAssistantSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService(RoleManager::class.java)
            if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_ASSISTANT) &&
                !roleManager.isRoleHeld(RoleManager.ROLE_ASSISTANT)
            ) {
                val roleIntent = roleManager.createRequestRoleIntent(RoleManager.ROLE_ASSISTANT)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (runCatching { context.startActivity(roleIntent) }.isSuccess) {
                    return
                }
            }
        }
        val fallbackIntent = Intent(Settings.ACTION_VOICE_INPUT_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(fallbackIntent) }.onFailure {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
    }

    val compactTabs = remember {
        listOf(
            AriaDestination.CHAT,
            AriaDestination.CALENDAR,
            AriaDestination.TASKS,
            AriaDestination.REMINDERS,
            AriaDestination.HISTORY
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    navigationIcon = {
                        if (!isWide && (currentDestination == AriaDestination.SETTINGS || currentDestination == AriaDestination.APPS)) {
                            IconButton(
                                onClick = { currentDestination = AriaDestination.CHAT },
                                modifier = Modifier
                                    .defaultMinSize(48.dp, 48.dp)
                                    .testTag("topbar_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back to Chat"
                                )
                            }
                        }
                    },
                    title = {
                        Text(
                            text = if (currentDestination == AriaDestination.CHAT) {
                                stringResource(R.string.app_name)
                            } else {
                                stringResource(currentDestination.labelRes)
                            },
                            style = MaterialTheme.typography.titleLarge
                        )
                    },
                    actions = {
                        if (!isWide) {
                            IconButton(
                                onClick = { currentDestination = AriaDestination.APPS },
                                modifier = Modifier
                                    .defaultMinSize(48.dp, 48.dp)
                                    .testTag("topbar_apps_button")
                            ) {
                                Icon(
                                    imageVector = if (currentDestination == AriaDestination.APPS) {
                                        Icons.Filled.Apps
                                    } else {
                                        Icons.Outlined.Apps
                                    },
                                    contentDescription = stringResource(R.string.nav_apps),
                                    tint = if (currentDestination == AriaDestination.APPS) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                            }
                        }
                        IconButton(
                            onClick = { vm.openDailySummary() },
                            modifier = Modifier
                                .defaultMinSize(48.dp, 48.dp)
                                .testTag("topbar_daily_summary_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Today,
                                contentDescription = stringResource(R.string.tasks_daily_summary)
                            )
                        }
                        if (!isWide) {
                            IconButton(
                                onClick = { currentDestination = AriaDestination.SETTINGS },
                                modifier = Modifier
                                    .defaultMinSize(48.dp, 48.dp)
                                    .testTag("topbar_settings_button")
                            ) {
                                Icon(
                                    imageVector = if (currentDestination == AriaDestination.SETTINGS) {
                                        Icons.Filled.Settings
                                    } else {
                                        Icons.Outlined.Settings
                                    },
                                    contentDescription = stringResource(R.string.nav_settings),
                                    tint = if (currentDestination == AriaDestination.SETTINGS) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                            }
                        }
                    }
                )
            },
            bottomBar = {
                if (!isWide) {
                    NavigationBar {
                        compactTabs.forEach { dest ->
                            val selected = currentDestination == dest
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentDestination = dest },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag("nav_bar_${dest.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isWide) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight(),
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        AriaDestination.entries.forEach { dest ->
                            val selected = currentDestination == dest
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentDestination = dest },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag("nav_rail_${dest.name.lowercase()}")
                            )
                        }
                        Spacer(Modifier.weight(1f))
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 900.dp)
                    ) {
                        when (currentDestination) {
                            AriaDestination.CHAT -> ChatScreen(
                                messages = messages,
                                aiState = aiState,
                                isListening = isListening,
                                partialTranscript = partialTranscript,
                                audioLevel = audioLevel,
                                fallbackNotice = fallbackNotice,
                                speakResponses = preferences.speakVoiceResponses,
                                onSendCommand = { cmd ->
                                    ensureNotificationPermissionIfNeeded()
                                    vm.sendCommand(cmd, viaVoice = false)
                                },
                                onToggleListening = { handleMicToggle() },
                                onToggleSpeakResponses = { vm.setSpeakVoiceResponses(it) },
                                onOpenGmail = { vm.openGmailApp() },
                                onOpenCanvasConnect = { vm.openCanvasConnectDialog() },
                                onConnectGoogleCalendar = { vm.connectGoogleCalendar() },
                                onOpenAppsHub = { currentDestination = AriaDestination.APPS },
                                onPickPhoto = {
                                    photoPickerLauncher.launch(
                                        androidx.activity.result.PickVisualMediaRequest(
                                            ActivityResultContracts.PickVisualMedia.ImageOnly
                                        )
                                    )
                                }
                            )

                            AriaDestination.CALENDAR -> CalendarScreen(
                                selectedDateIso = selectedCalendarDate,
                                events = calendarEvents,
                                freeSlots = freeSlots,
                                deviceCalendarConnected = preferences.deviceCalendarConnected,
                                googleCalendarConnected = preferences.googleCalendarConnected,
                                googleCalendarAccount = preferences.googleCalendarAccount,
                                googleCalendarLastSyncMillis = preferences.googleCalendarLastSyncMillis,
                                isSyncingGoogleCalendar = isSyncingGoogleCalendar,
                                onStepDate = { vm.stepCalendarDate(it) },
                                onSelectToday = { vm.selectCalendarDate(com.example.util.DateTimeUtils.todayIso()) },
                                onSaveEvent = { existing, title, date, start, duration, notes ->
                                    vm.addOrUpdateCalendarEvent(existing, title, date, start, duration, notes)
                                },
                                onDeleteEvent = { vm.requestDeleteCalendarEvent(it) },
                                onConnectGoogleCalendar = { vm.connectGoogleCalendar() },
                                onSyncGoogleCalendar = { vm.syncGoogleCalendarNow() },
                                onDisconnectGoogleCalendar = { vm.requestDisconnectGoogleCalendar() },
                                onRequestDeviceSync = {
                                    if (preferences.deviceCalendarConnected) {
                                        vm.requestDisconnectDeviceCalendar()
                                    } else {
                                        requestDeviceCalendarSync()
                                    }
                                },
                                onOpenGoogleCalendar = { vm.openGoogleCalendarApp() }
                            )

                            AriaDestination.TASKS -> TasksScreen(
                                tasks = tasks,
                                followUps = followUps,
                                canvasConnected = preferences.canvasConnected,
                                canvasAssignments = canvasAssignments,
                                isSyncingCanvas = isSyncingCanvas,
                                initialFilter = tasksInitialFilter,
                                onAddTask = { title, due, priority, recurrence -> vm.addTask(title, due, priority, recurrence) },
                                onToggleComplete = { vm.toggleTaskComplete(it) },
                                onFindTime = { vm.findTimeForTask(it) },
                                onDeleteTask = { vm.requestDeleteTask(it) },
                                onOpenDailySummary = { vm.openDailySummary() },
                                onConnectCanvas = { vm.openCanvasConnectDialog() },
                                onSyncCanvas = { vm.syncCanvasNow() },
                                onImportCanvasAssignment = { vm.importCanvasAssignmentAsTask(it) },
                                onRemindCanvasAssignment = {
                                    ensureNotificationPermissionIfNeeded()
                                    vm.setReminderForCanvasAssignment(it)
                                },
                                onOpenCanvasAssignment = { vm.openCanvasAssignment(it) },
                                onAddFollowUp = { name, email, subj, days -> vm.addFollowUpManual(name, email, subj, days) },
                                onCheckFollowUpsNow = { vm.checkFollowUpsNow() },
                                onDismissFollowUp = { vm.dismissFollowUp(it) },
                                onDeleteFollowUp = { vm.deleteFollowUp(it) }
                            )

                            AriaDestination.REMINDERS -> RemindersScreen(
                                reminders = reminders,
                                calendarEvents = calendarEvents,
                                onAddReminder = { desc, date, time, related, offset ->
                                    ensureNotificationPermissionIfNeeded()
                                    vm.addReminder(desc, date, time, related, offset)
                                },
                                onRescheduleReminder = { rem, newDate, newTime ->
                                    ensureNotificationPermissionIfNeeded()
                                    vm.rescheduleReminder(rem, newDate, newTime)
                                },
                                onDismissReminder = { vm.dismissReminder(it) },
                                onDeleteReminder = { vm.requestDeleteReminder(it) }
                            )

                            AriaDestination.HISTORY -> HistoryScreen(
                                history = history,
                                onUndoLast = { vm.undoLastAction() },
                                onClearHistory = { vm.requestClearHistory() }
                            )

                            AriaDestination.APPS -> AppsHubScreen(
                                preferences = preferences,
                                connectedAccounts = connectedAccounts,
                                isConnectingAccount = isConnectingAccount,
                                appsHubBusy = appsHubBusy,
                                appsHubError = appsHubError,
                                gmailMessages = gmailMessages,
                                googleDocs = googleDocs,
                                googleSheets = googleSheets,
                                workspacePreview = workspacePreview,
                                youtubeMediaItems = youtubeMediaItems,
                                youtubeMusicMode = youtubeMusicMode,
                                onAddGoogleAccount = { vm.startAddGoogleAccount() },
                                onAddGmailOnlyAccount = { vm.startAddGoogleAccount(com.example.data.local.AriaGoogleApp.GMAIL) },
                                onDismissError = { vm.dismissAppsHubError() },
                                onRemoveGoogleAccount = { vm.requestRemoveGoogleAccount(it) },
                                onSetDefaultAccountForApp = { app, email -> vm.setDefaultAccountForApp(app, email) },
                                onRefreshGmail = { vm.loadGmailInbox() },
                                onComposeEmail = { vm.openComposeEmailConfirmation() },
                                onOpenGmailApp = { vm.openGmailApp() },
                                onLoadDocs = { vm.loadGoogleDocs(it) },
                                onCreateDoc = { title, body -> vm.createGoogleDoc(title, body) },
                                onLoadSheets = { vm.loadGoogleSheets(it) },
                                onCreateSheet = { title, csv -> vm.createGoogleSheet(title, csv) },
                                onPreviewWorkspaceFile = { vm.openWorkspacePreview(it) },
                                onCloseWorkspacePreview = { vm.closeWorkspacePreview() },
                                onAppendToDoc = { vm.appendToPreviewedDoc(it) },
                                onAppendRowToSheet = { vm.appendRowToPreviewedSheet(it) },
                                onOpenWorkspaceExternal = { vm.openWorkspaceFileExternally(it) },
                                onSetYouTubeMusicMode = { vm.setYouTubeMusicMode(it) },
                                onLoadYouTubeLibrary = { vm.loadYouTubeLibrary(it) },
                                onOpenYouTubeItem = { vm.openYouTubeItem(it) },
                                routines = routines,
                                memoryNotes = memoryNotes,
                                onSwitchActiveAccount = { vm.switchActiveGoogleAccount(it) },
                                onOpenEmailThread = { vm.openEmailThread(it) },
                                onCreateTaskFromEmail = { vm.createTaskFromEmail(it) },
                                onAddEventFromEmail = { vm.addCalendarEventFromEmail(it) },
                                onTrackFollowUpFromEmail = { vm.trackFollowUpFromEmail(it) },
                                onSaveRoutine = { name, trigger, cmds -> vm.saveRoutine(name, trigger, cmds) },
                                onRunRoutine = { vm.runRoutine(it) },
                                onDeleteRoutine = { vm.deleteRoutine(it) },
                                onSaveMemory = { content, cat -> vm.saveMemoryNote(content, cat) },
                                onToggleMemoryPin = { vm.toggleMemoryPin(it) },
                                onDeleteMemory = { vm.deleteMemoryNote(it) }
                            )

                            AriaDestination.SETTINGS -> SettingsScreen(
                                preferences = preferences,
                                selfHostedTestStatus = selfHostedTestStatus,
                                savedAiKeys = savedAiKeys,
                                savedEmailContactsCount = emailContacts.size,
                                isSyncingContacts = isSyncingContacts,
                                currentVersionLabel = vm.currentAppVersionLabel,
                                isCheckingUpdate = isCheckingUpdate,
                                updateCheckStatus = updateCheckStatus,
                                hasOverlayPermission = hasOverlayPermission,
                                overlayRunning = overlayRunning,
                                isSyncingCanvas = isSyncingCanvas,
                                isSyncingGoogleCalendar = isSyncingGoogleCalendar,
                                connectedAccountsCount = connectedAccounts.size,
                                onAddGoogleAccount = { vm.startAddGoogleAccount() },
                                onOpenAppsHub = { currentDestination = AriaDestination.APPS },
                                onSetThemeMode = { vm.setThemeMode(it) },
                                onSetSpeakVoiceResponses = { vm.setSpeakVoiceResponses(it) },
                                onTestVoice = { vm.testVoiceOutput() },
                                onSetVisualNotifications = { vm.setVisualNotifications(it) },
                                onSetAudibleAlerts = { vm.setAudibleAlerts(it) },
                                onSetMorningDailySummary = {
                                    if (it) ensureNotificationPermissionIfNeeded()
                                    vm.setMorningDailySummary(it)
                                },
                                onSetMorningBriefingTime = { vm.setMorningBriefingTime(it) },
                                onSetEveningDailySummary = {
                                    if (it) ensureNotificationPermissionIfNeeded()
                                    vm.setEveningDailySummary(it)
                                },
                                onSetEveningBriefingTime = { vm.setEveningBriefingTime(it) },
                                onSetSpeakBriefings = { vm.setSpeakBriefings(it) },
                                onConnectGoogleCalendar = { vm.connectGoogleCalendar() },
                                onSyncGoogleCalendar = { vm.syncGoogleCalendarNow() },
                                onDisconnectGoogleCalendar = { vm.requestDisconnectGoogleCalendar() },
                                onRequestConnectCalendar = { requestDeviceCalendarSync() },
                                onRequestDisconnectCalendar = { vm.requestDisconnectDeviceCalendar() },
                                onOpenGoogleCalendar = { vm.openGoogleCalendarApp() },
                                onOpenGmail = { vm.openGmailApp() },
                                onSyncContactsNow = { vm.syncEmailContactsNow() },
                                onConnectCanvas = { vm.openCanvasConnectDialog() },
                                onSyncCanvas = { vm.syncCanvasNow() },
                                onDisconnectCanvas = { vm.requestDisconnectCanvas() },
                                onSetCanvasBgSync = {
                                    if (it) ensureNotificationPermissionIfNeeded()
                                    vm.setCanvasBgSyncEnabled(it)
                                },
                                onSetOverlayBubbleEnabled = {
                                    ensureNotificationPermissionIfNeeded()
                                    vm.setOverlayBubbleEnabled(it)
                                },
                                onRequestOverlayPermission = { requestOverlayPermission() },
                                onRequestAddQuickTile = { requestAddQuickTile() },
                                onOpenAssistantSettings = { openAssistantSettings() },
                                onSelectAiProvider = { vm.setAiProvider(it) },
                                onSaveAiProviderConfig = { provider, key, url, model ->
                                    vm.saveAiProviderConfig(provider, key, url, model)
                                },
                                onClearAiApiKey = { vm.clearAiApiKey(it) },
                                onTestAiProvider = { provider, key, url, model ->
                                    vm.testActiveAiProvider(provider, key, url, model)
                                },
                                onSetUseHostedFallback = { vm.setUseHostedFallback(it) },
                                onSetNotifyOnFallback = { vm.setNotifyOnFallback(it) },
                                onSetAutoCheckUpdates = { vm.setAutoCheckUpdates(it) },
                                onSaveUpdateFeedUrl = { vm.setUpdateFeedUrl(it) },
                                onCheckForUpdatesNow = { vm.checkForUpdatesNow(it) },
                                onRequestClearHistory = { vm.requestClearHistory() },
                                deviceVoices = deviceVoices,
                                isSpeaking = isSpeaking,
                                hasElevenLabsKey = hasElevenLabsKey,
                                elevenLabsVoices = elevenLabsVoices,
                                isLoadingElevenLabsVoices = isLoadingElevenLabsVoices,
                                isCloningVoice = isCloningVoice,
                                voiceCloneStatus = voiceCloneStatus,
                                cloneSamples = cloneSamples,
                                isRecordingSample = isRecordingSample,
                                recordingTakeIndex = recordingTakeIndex,
                                liveSampleLevel = liveSampleLevel,
                                recordingElapsedMs = recordingElapsedMs,
                                playingSampleIndex = playingSampleIndex,
                                onSetNaturalSpeechCleanup = { vm.setNaturalSpeechCleanup(it) },
                                onSetTtsFallbackToDevice = { vm.setTtsFallbackToDevice(it) },
                                onSelectTtsEngine = { vm.setTtsEngine(it) },
                                onSelectDeviceVoice = { vm.setDeviceVoiceId(it) },
                                onRefreshDeviceVoices = { vm.refreshDeviceVoices() },
                                onOpenAndroidTtsSettings = { vm.openAndroidTtsSettings() },
                                onSetSpeechRate = { vm.setSpeechRate(it) },
                                onSetSpeechPitch = { vm.setSpeechPitch(it) },
                                onSelectOpenAiVoice = { vm.setOpenAiTtsVoice(it) },
                                onSelectGeminiVoice = { vm.setGeminiTtsVoice(it) },
                                onSaveElevenLabsKey = { vm.saveElevenLabsApiKey(it) },
                                onClearElevenLabsKey = { vm.clearElevenLabsApiKey() },
                                onRefreshElevenLabsVoices = { vm.refreshElevenLabsVoices() },
                                onSelectElevenLabsVoice = { vm.selectElevenLabsVoice(it) },
                                onSetElevenLabsModel = { vm.setElevenLabsModel(it) },
                                onSetElevenLabsTuning = { stab, sim, style, boost ->
                                    vm.setElevenLabsTuning(stab, sim, style, boost)
                                },
                                onStartRecordTake = { idx ->
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) {
                                        vm.startCloneTakeRecording(idx)
                                    } else {
                                        pendingCloneTakeIndex = idx
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                },
                                onStopRecordTake = { vm.stopCloneTakeRecording() },
                                onPlayTake = { vm.playCloneTake(it) },
                                onStopTakePlayback = { vm.stopClonePlayback() },
                                onDeleteTake = { vm.deleteCloneTake(it) },
                                onClearAllTakes = { vm.clearCloneSamples() },
                                onCloneMyVoice = { name, denoise -> vm.cloneMyVoice(name, denoise) },
                                onStopSpeaking = { vm.stopVoiceOutput() }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCanvasConnectDialog) {
        CanvasConnectDialog(
            initialUrl = vm.savedCanvasBaseUrl(),
            isConnecting = isSyncingCanvas,
            errorMessage = canvasConnectError,
            onConnect = { url, token -> vm.connectCanvas(url, token) },
            onDismiss = { vm.dismissCanvasConnectDialog() }
        )
    }

    AriaConfirmationDialogs(
        pending = pendingConfirmation,
        connectedAccounts = connectedAccounts,
        onConfirmEmail = { fromEmail, recipient, subject, body ->
            vm.confirmEmailSend(fromEmail, recipient, subject, body)
        },
        onSelectClarifiedRecipient = { email, displayName ->
            vm.resolveClarifiedRecipient(email, displayName)
        },
        onConfirmDeletion = { vm.confirmPendingDeletion() },
        onDismiss = { vm.dismissPendingConfirmation() }
    )

    DailySummaryDialog(
        summary = dailySummary,
        onStepDate = { vm.stepDailySummaryDate(it) },
        onClose = { vm.closeDailySummary() }
    )

    emailThreadState?.let { threadState ->
        com.example.ui.components.EmailThreadDialog(
            state = threadState,
            onSummarize = { vm.summarizeOpenEmailThread() },
            onDraftReply = { vm.draftReplyForOpenEmailThread() },
            onDraftChange = { vm.updateEmailThreadDraft(it) },
            onSendReply = { vm.sendReplyInOpenEmailThread() },
            onCreateTask = { vm.createTaskFromEmail(threadState.message) },
            onAddEvent = { vm.addCalendarEventFromEmail(threadState.message) },
            onTrackFollowUp = { vm.trackFollowUpFromEmail(threadState.message) },
            onDismiss = { vm.closeEmailThread() }
        )
    }

    availableUpdate?.let { update ->
        com.example.ui.components.UpdateAvailableDialog(
            update = update,
            onUpdateNow = {
                val playInfo = update.playUpdateInfo
                if (playInfo != null) {
                    val launched = runCatching {
                        val manager = com.google.android.play.core.appupdate.AppUpdateManagerFactory.create(context)
                        val options = com.google.android.play.core.appupdate.AppUpdateOptions.newBuilder(
                            com.google.android.play.core.install.model.AppUpdateType.FLEXIBLE
                        ).build()
                        manager.startUpdateFlowForResult(playInfo, updateFlowLauncher, options)
                    }.getOrDefault(false)
                    if (!launched) {
                        vm.openAvailableUpdateFallback(update)
                    } else {
                        vm.dismissUpdateForSession()
                    }
                } else {
                    vm.openAvailableUpdateFallback(update)
                }
            },
            onLater = { vm.dismissUpdateForSession() },
            onSkipVersion = { vm.skipAvailableUpdateVersion() }
        )
    }
}
