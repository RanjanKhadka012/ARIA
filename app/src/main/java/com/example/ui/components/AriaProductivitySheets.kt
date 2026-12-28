package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Refresh
import com.example.ui.icons.AutoAwesome
import com.example.ui.icons.Bolt
import com.example.ui.icons.CalendarMonth
import com.example.ui.icons.DeleteOutline
import com.example.ui.icons.NotificationsActive
import com.example.ui.icons.PlayCircle
import com.example.ui.icons.Psychology
import com.example.ui.icons.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ConnectedGoogleAccountEntity
import com.example.data.local.FollowUpEntity
import com.example.data.local.MemoryNoteEntity
import com.example.data.local.RoutineEntity
import com.example.ui.EmailThreadDialogState
import com.example.ui.theme.AriaError
import com.example.ui.theme.AriaErrorContainer
import com.example.ui.theme.AriaSuccess
import com.example.ui.theme.AriaSuccessContainer
import com.example.ui.theme.AriaWarning
import com.example.ui.theme.AriaWarningContainer
import com.example.util.DateTimeUtils

@Composable
fun EmailThreadDialog(
    state: EmailThreadDialogState,
    onSummarize: () -> Unit,
    onDraftReply: () -> Unit,
    onDraftChange: (String) -> Unit,
    onSendReply: () -> Unit,
    onCreateTask: () -> Unit,
    onAddEvent: () -> Unit,
    onTrackFollowUp: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = state.message.subject,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = state.message.from,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (state.isLoading || state.isBusyAi) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                if (!state.error.isNullOrBlank()) {
                    Surface(color = AriaErrorContainer, shape = MaterialTheme.shapes.small) {
                        Text(
                            text = state.error,
                            color = AriaError,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }

                // Quick extract actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = onCreateTask,
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("email_extract_task")
                    ) {
                        Icon(Icons.Default.TaskAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Task", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onAddEvent,
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("email_extract_event")
                    ) {
                        Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Event", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onTrackFollowUp,
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("email_track_followup")
                    ) {
                        Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Follow", maxLines = 1)
                    }
                }

                // AI summary & draft row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onSummarize,
                        enabled = !state.isBusyAi,
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("email_summarize_btn")
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Summarize")
                    }
                    OutlinedButton(
                        onClick = onDraftReply,
                        enabled = !state.isBusyAi,
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("email_draft_reply_btn")
                    ) {
                        Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("AI Reply")
                    }
                }

                if (!state.summary.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Thread summary", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            Text(state.summary, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }

                // Conversation messages
                val previewMessages = state.threadMessages.takeLast(3)
                if (previewMessages.isNotEmpty()) {
                    previewMessages.forEach { msg ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "${msg.from.substringBefore("<").trim()} · ${msg.date.take(16)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = msg.bodyText.take(450),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                } else if (!state.isLoading) {
                    Text(
                        text = state.message.snippet.ifBlank { "No message preview available." },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                HorizontalDivider()

                OutlinedTextField(
                    value = state.draftReply,
                    onValueChange = onDraftChange,
                    label = { Text("Reply in thread") },
                    placeholder = { Text("Write a reply or tap AI Reply...") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth().testTag("email_reply_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onSendReply,
                enabled = !state.isBusyAi && state.draftReply.isNotBlank(),
                modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("email_send_reply_btn")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Send reply")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                Text("Close")
            }
        }
    )
}

@Composable
fun FollowUpsSection(
    followUps: List<FollowUpEntity>,
    onAddManual: (recipientName: String, recipientEmail: String, subject: String, days: Int) -> Unit,
    onCheckNow: () -> Unit,
    onDismissItem: (FollowUpEntity) -> Unit,
    onDeleteItem: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var showAddDialog by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onCheckNow,
                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("followups_check_now")
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Check replies")
            }
            Button(
                onClick = { showAddDialog = true },
                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("followups_add_btn")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Add follow-up")
            }
        }

        if (followUps.isEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
                    Text("No follow-ups tracked", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Say \"Remind me if Alina hasn't replied in 2 days\" or tap Add follow-up.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(followUps, key = { it.id }) { item ->
                    val badgeColors = when (item.status) {
                        "REPLIED" -> AriaSuccessContainer to AriaSuccess
                        "NOTIFIED" -> AriaWarningContainer to AriaWarning
                        else -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
                    }
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(item.recipientName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Surface(color = badgeColors.first, shape = MaterialTheme.shapes.extraSmall) {
                                        Text(
                                            text = item.status.lowercase().replaceFirstChar { it.uppercase() },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = badgeColors.second,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                if (item.subject.isNotBlank()) {
                                    Text(item.subject, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Text(
                                    text = "Check: ${DateTimeUtils.formatTimestamp(item.checkAfterMillis)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (item.status == "PENDING" || item.status == "NOTIFIED") {
                                IconButton(onClick = { onDismissItem(item) }) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = "Mark done", tint = AriaSuccess)
                                }
                            }
                            IconButton(onClick = { onDeleteItem(item.id) }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete follow-up", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var name by remember { mutableStateOf("") }
        var email by remember { mutableStateOf("") }
        var subject by remember { mutableStateOf("") }
        var days by remember { mutableIntStateOf(2) }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Track email follow-up") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Contact name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("Topic / subject") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(1, 2, 3, 7).forEach { d ->
                            FilterChip(
                                selected = days == d,
                                onClick = { days = d },
                                label = { Text("${d}d") },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddManual(name, email, subject, days)
                        showAddDialog = false
                    },
                    enabled = name.isNotBlank(),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) { Text("Track") }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun RoutinesAndMemorySection(
    routines: List<RoutineEntity>,
    memoryNotes: List<MemoryNoteEntity>,
    onSaveRoutine: (name: String, trigger: String, commandsText: String) -> Unit,
    onRunRoutine: (RoutineEntity) -> Unit,
    onDeleteRoutine: (Long) -> Unit,
    onSaveMemory: (content: String, category: String) -> Unit,
    onToggleMemoryPin: (MemoryNoteEntity) -> Unit,
    onDeleteMemory: (Long) -> Unit
) {
    var showAddRoutine by remember { mutableStateOf(false) }
    var showAddMemory by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Custom Routines
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Bolt, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Custom Routines", style = MaterialTheme.typography.titleMedium)
                        }
                        Button(
                            onClick = { showAddRoutine = true },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("add_routine_btn")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("New")
                        }
                    }
                    Text(
                        "Chain multiple actions under one voice phrase like \"Start study mode\".",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (routines.isEmpty()) {
                        Text(
                            "No routines yet. Tap New to create one.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        routines.forEach { routine ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(routine.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            text = "Say: \"${routine.triggerPhrase}\"",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = routine.commandsCsv.lines().filter { it.isNotBlank() }.joinToString(" → "),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(onClick = { onRunRoutine(routine) }) {
                                        Icon(Icons.Default.PlayCircle, contentDescription = "Run routine", tint = MaterialTheme.colorScheme.primary)
                                    }
                                    IconButton(onClick = { onDeleteRoutine(routine.id) }) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete routine")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Memory & Pinned Notes
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Psychology, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Memory & Pinned Notes", style = MaterialTheme.typography.titleMedium)
                        }
                        Button(
                            onClick = { showAddMemory = true },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("add_memory_btn")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add")
                        }
                    }
                    Text(
                        "Pinned notes personalize AI scheduling, free-slot picks, and email drafts.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (memoryNotes.isEmpty()) {
                        Text(
                            "No memories saved yet. Try saying \"Remember that my focus hours are 9–11 AM\".",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        memoryNotes.forEach { note ->
                            Surface(
                                color = if (note.isPinned) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(note.content, style = MaterialTheme.typography.bodyMedium)
                                        Text(
                                            text = "${note.category.lowercase().replaceFirstChar { it.uppercase() }}${if (note.isPinned) " · Pinned" else ""}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    TextButton(
                                        onClick = { onToggleMemoryPin(note) },
                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                    ) {
                                        Text(if (note.isPinned) "Unpin" else "Pin")
                                    }
                                    IconButton(onClick = { onDeleteMemory(note.id) }) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete note")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showAddRoutine) {
        var name by remember { mutableStateOf("") }
        var trigger by remember { mutableStateOf("") }
        var commands by remember { mutableStateOf("Check my Canvas assignments\nPlay focus music on YouTube Music\nRemind me in 45 minutes to take a break") }
        AlertDialog(
            onDismissRequest = { showAddRoutine = false },
            title = { Text("Create routine") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Routine name (e.g. Study mode)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = trigger, onValueChange = { trigger = it }, label = { Text("Voice trigger phrase") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = commands,
                        onValueChange = { commands = it },
                        label = { Text("Steps (one command per line)") },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveRoutine(name, trigger, commands)
                        showAddRoutine = false
                    },
                    enabled = name.isNotBlank() && commands.isNotBlank(),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showAddRoutine = false }, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) { Text("Cancel") }
            }
        )
    }

    if (showAddMemory) {
        var content by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("PREFERENCE") }
        AlertDialog(
            onDismissRequest = { showAddMemory = false },
            title = { Text("Add memory note") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = content,
                        onValueChange = { content = it },
                        label = { Text("Preference or note") },
                        placeholder = { Text("e.g. My focus hours are 9–11 AM") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("PREFERENCE", "NOTE", "CONTEXT").forEach { cat ->
                            FilterChip(
                                selected = category == cat,
                                onClick = { category = cat },
                                label = { Text(cat.lowercase().replaceFirstChar { it.uppercase() }) },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveMemory(content, category)
                        showAddMemory = false
                    },
                    enabled = content.isNotBlank(),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showAddMemory = false }, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun QuickAccountSwitcherRow(
    accounts: List<ConnectedGoogleAccountEntity>,
    activeEmail: String,
    onSwitchAccount: (String) -> Unit
) {
    if (accounts.size < 2) return
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Quick switch active account", style = MaterialTheme.typography.labelLarge)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            accounts.take(3).forEach { acct ->
                val isSelected = activeEmail.equals(acct.email, ignoreCase = true)
                val shortLabel = acct.label.ifBlank { acct.email.substringBefore("@") }
                FilterChip(
                    selected = isSelected,
                    onClick = { onSwitchAccount(acct.email) },
                    leadingIcon = { Icon(Icons.Default.AccountCircle, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text(shortLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("quick_switch_${acct.email}")
                )
            }
        }
    }
}
