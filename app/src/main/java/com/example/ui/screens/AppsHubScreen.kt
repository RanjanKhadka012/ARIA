package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Refresh
import com.example.ui.icons.CalendarMonth
import com.example.ui.icons.DeleteOutline
import com.example.ui.icons.Description
import com.example.ui.icons.LibraryMusic
import com.example.ui.icons.OpenInNew
import com.example.ui.icons.PlayCircle
import com.example.ui.icons.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.google.GmailMessageSummary
import com.example.data.google.WorkspaceFileSummary
import com.example.data.google.YouTubeMediaItem
import com.example.data.local.AriaGoogleApp
import com.example.data.local.ConnectedGoogleAccountEntity
import com.example.data.local.MemoryNoteEntity
import com.example.data.local.RoutineEntity
import com.example.data.preferences.AriaPreferences
import com.example.ui.WorkspacePreviewState
import com.example.ui.components.QuickAccountSwitcherRow
import com.example.ui.components.RoutinesAndMemorySection
import com.example.ui.theme.AriaError
import com.example.ui.theme.AriaErrorContainer

@Composable
fun AppsHubScreen(
    preferences: AriaPreferences,
    connectedAccounts: List<ConnectedGoogleAccountEntity>,
    isConnectingAccount: Boolean,
    appsHubBusy: Boolean,
    appsHubError: String?,
    gmailMessages: List<GmailMessageSummary>,
    googleDocs: List<WorkspaceFileSummary>,
    googleSheets: List<WorkspaceFileSummary>,
    workspacePreview: WorkspacePreviewState?,
    youtubeMediaItems: List<YouTubeMediaItem>,
    youtubeMusicMode: Boolean,
    onAddGoogleAccount: () -> Unit,
    onAddGmailOnlyAccount: () -> Unit,
    onDismissError: () -> Unit,
    onRemoveGoogleAccount: (ConnectedGoogleAccountEntity) -> Unit,
    onSetDefaultAccountForApp: (AriaGoogleApp, String) -> Unit,
    onRefreshGmail: () -> Unit,
    onComposeEmail: () -> Unit,
    onOpenGmailApp: () -> Unit,
    onLoadDocs: (String?) -> Unit,
    onCreateDoc: (title: String, body: String) -> Unit,
    onLoadSheets: (String?) -> Unit,
    onCreateSheet: (title: String, headerCsv: String) -> Unit,
    onPreviewWorkspaceFile: (WorkspaceFileSummary) -> Unit,
    onCloseWorkspacePreview: () -> Unit,
    onAppendToDoc: (String) -> Unit,
    onAppendRowToSheet: (String) -> Unit,
    onOpenWorkspaceExternal: (WorkspaceFileSummary) -> Unit,
    onSetYouTubeMusicMode: (Boolean) -> Unit,
    onLoadYouTubeLibrary: (String) -> Unit,
    onOpenYouTubeItem: (YouTubeMediaItem) -> Unit,
    routines: List<RoutineEntity> = emptyList(),
    memoryNotes: List<MemoryNoteEntity> = emptyList(),
    onSwitchActiveAccount: (String) -> Unit = {},
    onOpenEmailThread: (GmailMessageSummary) -> Unit = {},
    onCreateTaskFromEmail: (GmailMessageSummary) -> Unit = {},
    onAddEventFromEmail: (GmailMessageSummary) -> Unit = {},
    onTrackFollowUpFromEmail: (GmailMessageSummary) -> Unit = {},
    onSaveRoutine: (String, String, String) -> Unit = { _, _, _ -> },
    onRunRoutine: (RoutineEntity) -> Unit = {},
    onDeleteRoutine: (Long) -> Unit = {},
    onSaveMemory: (String, String) -> Unit = { _, _ -> },
    onToggleMemoryPin: (MemoryNoteEntity) -> Unit = {},
    onDeleteMemory: (Long) -> Unit = {}
) {
    var selectedSection by remember { mutableIntStateOf(0) }
    var showCreateDocDialog by remember { mutableStateOf(false) }
    var showCreateSheetDialog by remember { mutableStateOf(false) }

    LaunchedEffect(selectedSection, connectedAccounts.size) {
        if (connectedAccounts.isEmpty()) return@LaunchedEffect
        when (selectedSection) {
            1 -> if (gmailMessages.isEmpty()) onRefreshGmail()
            2 -> {
                if (googleDocs.isEmpty()) onLoadDocs(null)
                if (googleSheets.isEmpty()) onLoadSheets(null)
            }
            3 -> if (youtubeMediaItems.isEmpty()) onLoadYouTubeLibrary("liked")
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Section switcher
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf("Accounts", "Gmail", "Docs/Sheets", "YouTube", "Routines").forEachIndexed { idx, label ->
                FilterChip(
                    selected = selectedSection == idx,
                    onClick = { selectedSection = idx },
                    label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("apps_tab_$idx")
                )
            }
        }

        if (appsHubBusy || isConnectingAccount) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        if (!appsHubError.isNullOrBlank()) {
            Surface(
                color = AriaErrorContainer,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = appsHubError,
                        color = AriaError,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = onDismissError,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("Dismiss", color = AriaError)
                    }
                }
            }
        }

        when (selectedSection) {
            0 -> AccountsAndDefaultsSection(
                preferences = preferences,
                connectedAccounts = connectedAccounts,
                isConnectingAccount = isConnectingAccount,
                onAddGoogleAccount = onAddGoogleAccount,
                onRemoveGoogleAccount = onRemoveGoogleAccount,
                onSetDefaultAccountForApp = onSetDefaultAccountForApp,
                onSwitchActiveAccount = onSwitchActiveAccount
            )
            1 -> GmailInboxSection(
                defaultEmail = preferences.defaultEmailFor(AriaGoogleApp.GMAIL)
                    ?: connectedAccounts.firstOrNull()?.email,
                messages = gmailMessages,
                hasAccounts = connectedAccounts.isNotEmpty(),
                onRefresh = onRefreshGmail,
                onCompose = onComposeEmail,
                onOpenGmailApp = onOpenGmailApp,
                onAddAccount = onAddGmailOnlyAccount,
                onOpenThread = onOpenEmailThread,
                onCreateTask = onCreateTaskFromEmail,
                onAddEvent = onAddEventFromEmail,
                onTrackFollowUp = onTrackFollowUpFromEmail
            )
            2 -> WorkspaceDocsSheetsSection(
                docsEmail = preferences.defaultEmailFor(AriaGoogleApp.DOCS)
                    ?: connectedAccounts.firstOrNull()?.email,
                sheetsEmail = preferences.defaultEmailFor(AriaGoogleApp.SHEETS)
                    ?: connectedAccounts.firstOrNull()?.email,
                docs = googleDocs,
                sheets = googleSheets,
                hasAccounts = connectedAccounts.isNotEmpty(),
                onRefreshDocs = { onLoadDocs(it) },
                onRefreshSheets = { onLoadSheets(it) },
                onNewDocClick = { showCreateDocDialog = true },
                onNewSheetClick = { showCreateSheetDialog = true },
                onPreviewFile = onPreviewWorkspaceFile,
                onOpenExternal = onOpenWorkspaceExternal,
                onAddAccount = onAddGoogleAccount
            )
            3 -> YouTubeMediaSection(
                youtubeEmail = preferences.defaultEmailFor(AriaGoogleApp.YOUTUBE)
                    ?: connectedAccounts.firstOrNull()?.email,
                youtubeMusicEmail = preferences.defaultEmailFor(AriaGoogleApp.YOUTUBE_MUSIC)
                    ?: connectedAccounts.firstOrNull()?.email,
                musicMode = youtubeMusicMode,
                items = youtubeMediaItems,
                hasAccounts = connectedAccounts.isNotEmpty(),
                onSetMusicMode = onSetYouTubeMusicMode,
                onLoadLibrary = onLoadYouTubeLibrary,
                onOpenItem = onOpenYouTubeItem,
                onAddAccount = onAddGoogleAccount
            )
            4 -> RoutinesAndMemorySection(
                routines = routines,
                memoryNotes = memoryNotes,
                onSaveRoutine = onSaveRoutine,
                onRunRoutine = onRunRoutine,
                onDeleteRoutine = onDeleteRoutine,
                onSaveMemory = onSaveMemory,
                onToggleMemoryPin = onToggleMemoryPin,
                onDeleteMemory = onDeleteMemory
            )
        }
    }

    if (showCreateDocDialog) {
        CreateDocDialog(
            onCreate = { title, body ->
                showCreateDocDialog = false
                onCreateDoc(title, body)
            },
            onDismiss = { showCreateDocDialog = false }
        )
    }

    if (showCreateSheetDialog) {
        CreateSheetDialog(
            onCreate = { title, csv ->
                showCreateSheetDialog = false
                onCreateSheet(title, csv)
            },
            onDismiss = { showCreateSheetDialog = false }
        )
    }

    if (workspacePreview != null) {
        WorkspacePreviewDialog(
            preview = workspacePreview,
            onAppendDoc = onAppendToDoc,
            onAppendSheetRow = onAppendRowToSheet,
            onOpenExternal = { onOpenWorkspaceExternal(workspacePreview.file) },
            onDismiss = onCloseWorkspacePreview
        )
    }
}

@Composable
private fun AccountsAndDefaultsSection(
    preferences: AriaPreferences,
    connectedAccounts: List<ConnectedGoogleAccountEntity>,
    isConnectingAccount: Boolean,
    onAddGoogleAccount: () -> Unit,
    onRemoveGoogleAccount: (ConnectedGoogleAccountEntity) -> Unit,
    onSetDefaultAccountForApp: (AriaGoogleApp, String) -> Unit,
    onSwitchActiveAccount: (String) -> Unit = {}
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (connectedAccounts.size >= 2) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        QuickAccountSwitcherRow(
                            accounts = connectedAccounts,
                            activeEmail = preferences.activeGoogleAccountEmail
                                .ifBlank { preferences.defaultEmailFor(AriaGoogleApp.GMAIL).orEmpty() },
                            onSwitchAccount = onSwitchActiveAccount
                        )
                    }
                }
            }
        }
        // 1. Connected Gmail / Google Accounts
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Connected Gmail Accounts (${connectedAccounts.size})",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Add multiple Gmail/Google accounts and pick defaults per app below.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Button(
                        onClick = onAddGoogleAccount,
                        enabled = !isConnectingAccount,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("add_google_account_button")
                    ) {
                        if (isConnectingAccount) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Connecting Google Account...")
                        } else {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Add Gmail / Google Account")
                        }
                    }

                    if (connectedAccounts.isEmpty()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "No Google accounts added yet. Tap above to sign in with one or more Gmail accounts for Calendar, Gmail, Docs, Sheets, YouTube, and YouTube Music.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    } else {
                        connectedAccounts.forEach { account ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.AccountCircle,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(32.dp)
                                        )
                                        Column {
                                            Text(
                                                text = account.displayName,
                                                style = MaterialTheme.typography.labelLarge
                                            )
                                            Text(
                                                text = account.email,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { onRemoveGoogleAccount(account) },
                                        modifier = Modifier
                                            .defaultMinSize(48.dp, 48.dp)
                                            .testTag("remove_account_${account.email}")
                                    ) {
                                        Icon(
                                            Icons.Default.DeleteOutline,
                                            contentDescription = "Remove ${account.email}",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Per-App Default Account Selector
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Default Account per App",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Choose which connected Gmail/Google account ARIA uses by default when running actions for each app.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    AriaGoogleApp.entries.forEachIndexed { index, app ->
                        if (index > 0) HorizontalDivider()
                        val currentDefault = preferences.defaultEmailFor(app)
                            ?: preferences.googleCalendarAccount.takeIf { app == AriaGoogleApp.CALENDAR && it.isNotBlank() }
                            ?: connectedAccounts.firstOrNull()?.email
                        DefaultAppAccountRow(
                            app = app,
                            currentDefaultEmail = currentDefault,
                            accounts = connectedAccounts,
                            onSelectEmail = { chosen -> onSetDefaultAccountForApp(app, chosen) }
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun DefaultAppAccountRow(
    app: AriaGoogleApp,
    currentDefaultEmail: String?,
    accounts: List<ConnectedGoogleAccountEntity>,
    onSelectEmail: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f).padding(end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = iconForApp(app),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Column {
                Text(app.label, style = MaterialTheme.typography.titleSmall)
                Text(
                    text = currentDefaultEmail ?: "No account connected",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Box {
            OutlinedButton(
                onClick = { expanded = true },
                enabled = accounts.isNotEmpty(),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("default_picker_${app.name.lowercase()}")
            ) {
                Text(if (accounts.isEmpty()) "Add first" else "Default")
                if (accounts.isNotEmpty()) {
                    Icon(Icons.Default.ArrowDropDown, contentDescription = "Select default account")
                }
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                accounts.forEach { acc ->
                    val isSelected = acc.email.equals(currentDefaultEmail, ignoreCase = true)
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = if (isSelected) "✓ ${acc.email} (Default)" else acc.email,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                            )
                        },
                        onClick = {
                            expanded = false
                            onSelectEmail(acc.email)
                        }
                    )
                }
            }
        }
    }
}

private fun iconForApp(app: AriaGoogleApp): ImageVector = when (app) {
    AriaGoogleApp.GMAIL -> Icons.Default.Email
    AriaGoogleApp.CALENDAR -> Icons.Default.CalendarMonth
    AriaGoogleApp.DOCS -> Icons.Default.Description
    AriaGoogleApp.SHEETS -> Icons.Default.TableChart
    AriaGoogleApp.YOUTUBE -> Icons.Default.PlayCircle
    AriaGoogleApp.YOUTUBE_MUSIC -> Icons.Default.LibraryMusic
}

@Composable
private fun GmailInboxSection(
    defaultEmail: String?,
    messages: List<GmailMessageSummary>,
    hasAccounts: Boolean,
    onRefresh: () -> Unit,
    onCompose: () -> Unit,
    onOpenGmailApp: () -> Unit,
    onAddAccount: () -> Unit,
    onOpenThread: (GmailMessageSummary) -> Unit = {},
    onCreateTask: (GmailMessageSummary) -> Unit = {},
    onAddEvent: (GmailMessageSummary) -> Unit = {},
    onTrackFollowUp: (GmailMessageSummary) -> Unit = {}
) {
    if (!hasAccounts) {
        EmptyConnectAppCard(
            title = "Connect Gmail",
            description = "Add a Gmail account to read your inbox and send emails directly through ARIA using your chosen default account.",
            onConnect = onAddAccount
        )
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Default Gmail: ${defaultEmail ?: "None"}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onCompose,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("gmail_compose_button")
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Compose")
                        }
                        OutlinedButton(
                            onClick = onRefresh,
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("gmail_refresh_button")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh inbox")
                        }
                        OutlinedButton(
                            onClick = onOpenGmailApp,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Open Gmail app")
                        }
                    }
                }
            }
        }

        if (messages.isEmpty()) {
            item {
                Text(
                    text = "No inbox messages loaded yet. Tap refresh to sync your Gmail inbox.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(8.dp)
                )
            }
        } else {
            items(messages, key = { it.id }) { msg ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = msg.subject,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = if (msg.isUnread) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (msg.isUnread) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = MaterialTheme.shapes.extraSmall
                                ) {
                                    Text(
                                        text = "Unread",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = msg.from,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (msg.snippet.isNotBlank()) {
                            Text(
                                text = msg.snippet,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onOpenThread(msg) },
                                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                            ) { Text("Reply / AI", maxLines = 1) }
                            TextButton(
                                onClick = { onCreateTask(msg) },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) { Text("Task") }
                            TextButton(
                                onClick = { onAddEvent(msg) },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) { Text("Event") }
                            TextButton(
                                onClick = { onTrackFollowUp(msg) },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) { Text("Follow") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CreateDocDialog(
    onCreate: (title: String, body: String) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Google Doc") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Document Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it },
                    label = { Text("Initial Content (optional)") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(title, body) },
                enabled = title.isNotBlank(),
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun CreateSheetDialog(
    onCreate: (title: String, headerCsv: String) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf("") }
    var headers by remember { mutableStateOf("Date, Item, Notes") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Google Sheet") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Spreadsheet Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = headers,
                    onValueChange = { headers = it },
                    label = { Text("Header Columns (comma-separated)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(title, headers) },
                enabled = title.isNotBlank(),
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun WorkspacePreviewDialog(
    preview: WorkspacePreviewState,
    onAppendDoc: (String) -> Unit,
    onAppendSheetRow: (String) -> Unit,
    onOpenExternal: () -> Unit,
    onDismiss: () -> Unit
) {
    var appendInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(preview.file.name, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Account: ${preview.activeAccountEmail}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                if (preview.file.isSheet) {
                    val rows = preview.sheetRows.orEmpty()
                    if (rows.isEmpty()) {
                        Text("This sheet has no values in A1:F20 yet.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                rows.take(12).forEachIndexed { idx, row ->
                                    Text(
                                        text = "${idx + 1}. ${row.joinToString("  |  ")}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = if (idx == 0) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                }
                            }
                        }
                    }
                    OutlinedTextField(
                        value = appendInput,
                        onValueChange = { appendInput = it },
                        label = { Text("Add row (comma-separated)") },
                        placeholder = { Text("Today, Study math, 2h") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = preview.docText.orEmpty().ifBlank { "(Empty document)" },
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    OutlinedTextField(
                        value = appendInput,
                        onValueChange = { appendInput = it },
                        label = { Text("Append paragraph to document") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (appendInput.isNotBlank()) {
                    Button(
                        onClick = {
                            val txt = appendInput
                            appendInput = ""
                            if (preview.file.isSheet) onAppendSheetRow(txt) else onAppendDoc(txt)
                        },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text(if (preview.file.isSheet) "Add Row" else "Append")
                    }
                }
                OutlinedButton(
                    onClick = onOpenExternal,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Open App")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                Text("Close")
            }
        }
    )
}
