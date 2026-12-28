package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import com.example.ui.icons.CalendarMonth
import com.example.ui.icons.DeleteOutline
import com.example.ui.icons.Schedule
import com.example.ui.icons.School
import com.example.ui.icons.Visibility
import com.example.ui.icons.VisibilityOff
import com.example.ui.icons.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.DailySummaryData
import com.example.ui.PendingConfirmation
import com.example.util.DateTimeUtils

@Composable
fun AriaConfirmationDialogs(
    pending: PendingConfirmation?,
    connectedAccounts: List<com.example.data.local.ConnectedGoogleAccountEntity> = emptyList(),
    onConfirmEmail: (fromEmail: String?, recipient: String, subject: String, body: String) -> Unit,
    onSelectClarifiedRecipient: (email: String, displayName: String) -> Unit = { _, _ -> },
    onConfirmDeletion: () -> Unit,
    onDismiss: () -> Unit
) {
    when (pending) {
        null -> Unit
        is PendingConfirmation.EmailDraft -> {
            var isEditing by remember(pending) { mutableStateOf(false) }
            var selectedFrom by remember(pending) { mutableStateOf(pending.fromEmail) }
            var recipient by remember(pending) { mutableStateOf(pending.recipient) }
            var subject by remember(pending) { mutableStateOf(pending.subject) }
            var body by remember(pending) { mutableStateOf(pending.body) }

            AlertDialog(
                onDismissRequest = onDismiss,
                icon = {
                    Icon(
                        imageVector = Icons.Default.Email,
                        contentDescription = "Email confirmation required",
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                title = { Text(stringResource(R.string.confirm_email_title)) },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.confirm_email_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (!pending.recipientMatchHint.isNullOrBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = pending.recipientMatchHint,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                        if (connectedAccounts.isNotEmpty()) {
                            Text(
                                text = "From account:",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                connectedAccounts.forEach { acc ->
                                    val chosen = acc.email.equals(selectedFrom, ignoreCase = true)
                                    androidx.compose.material3.FilterChip(
                                        selected = chosen,
                                        onClick = { selectedFrom = acc.email },
                                        label = { Text(acc.email) }
                                    )
                                }
                            }
                        }
                        if (isEditing) {
                            OutlinedTextField(
                                value = recipient,
                                onValueChange = { recipient = it },
                                label = { Text("To") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = subject,
                                onValueChange = { subject = it },
                                label = { Text("Subject") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = body,
                                onValueChange = { body = it },
                                label = { Text("Message") },
                                minLines = 3,
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (!selectedFrom.isNullOrBlank()) {
                                        Text(
                                            text = "From: $selectedFrom",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Text(
                                        text = "To: ${recipient.ifBlank { "(Specify recipient)" }}",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                    Text(
                                        text = "Subject: ${subject.ifBlank { "(No subject)" }}",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                    HorizontalDivider(Modifier.padding(vertical = 4.dp))
                                    Text(
                                        text = body.ifBlank { "(Empty body)" },
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (isEditing) {
                                isEditing = false
                            } else {
                                onConfirmEmail(selectedFrom, recipient, subject, body)
                            }
                        },
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("confirm_email_send_button")
                    ) {
                        Text(if (isEditing) "Review draft" else stringResource(R.string.action_send_email))
                    }
                },
                dismissButton = {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("cancel_email_button")
                        ) {
                            Text(stringResource(R.string.action_cancel))
                        }
                        if (!isEditing) {
                            OutlinedButton(
                                onClick = { isEditing = true },
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    .testTag("edit_email_draft_button")
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(R.string.action_edit_draft))
                            }
                        }
                    }
                }
            )
        }

        is PendingConfirmation.RecipientClarification -> {
            var manualEmail by remember(pending) { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = onDismiss,
                icon = {
                    Icon(
                        imageVector = Icons.Default.Email,
                        contentDescription = "Choose email recipient",
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                title = { Text("Which recipient?") },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = pending.question,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        pending.candidates.forEach { candidate ->
                            Surface(
                                onClick = { onSelectClarifiedRecipient(candidate.email, candidate.displayName) },
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("clarify_recipient_option")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = candidate.displayName,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = candidate.badgeText,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Text(
                                        text = candidate.email,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (candidate.organization.isNotBlank()) {
                                        Text(
                                            text = candidate.organization,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                        HorizontalDivider()
                        OutlinedTextField(
                            value = manualEmail,
                            onValueChange = { manualEmail = it },
                            label = { Text("Or enter an email address") },
                            placeholder = { Text("name@example.com") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("clarify_recipient_manual_input")
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = { onSelectClarifiedRecipient(manualEmail.trim(), pending.query) },
                        enabled = manualEmail.contains("@") && manualEmail.contains("."),
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("clarify_recipient_continue_button")
                    ) {
                        Text("Use email")
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("clarify_recipient_cancel_button")
                    ) {
                        Text(stringResource(R.string.action_cancel))
                    }
                }
            )
        }

        is PendingConfirmation.DeleteEvent -> {
            DeleteConfirmDialog(
                title = "Delete this calendar event?",
                message = "\"${pending.event.title}\" on ${DateTimeUtils.formatReadableDate(pending.event.dateIso)} at ${DateTimeUtils.formatTime12h(pending.event.startTime24h)} will be removed.",
                confirmLabel = "Delete event",
                keepLabel = "Keep event",
                onConfirm = onConfirmDeletion,
                onDismiss = onDismiss
            )
        }

        is PendingConfirmation.DeleteTask -> {
            DeleteConfirmDialog(
                title = "Delete this task?",
                message = "\"${pending.task.title}\" will be removed from your local task board.",
                confirmLabel = "Delete task",
                keepLabel = "Keep task",
                onConfirm = onConfirmDeletion,
                onDismiss = onDismiss
            )
        }

        is PendingConfirmation.DeleteReminder -> {
            DeleteConfirmDialog(
                title = "Delete this reminder?",
                message = "\"${pending.reminder.description}\" scheduled for ${DateTimeUtils.formatTime12h(pending.reminder.time24h)} will be cancelled.",
                confirmLabel = "Delete reminder",
                keepLabel = "Keep reminder",
                onConfirm = onConfirmDeletion,
                onDismiss = onDismiss
            )
        }

        is PendingConfirmation.RemoveGoogleAccount -> {
            DeleteConfirmDialog(
                title = "Remove ${pending.account.email}?",
                message = "ARIA will clear this account's encrypted OAuth token on this device and reassign any default apps using it.",
                confirmLabel = "Remove account",
                keepLabel = "Keep account",
                onConfirm = onConfirmDeletion,
                onDismiss = onDismiss
            )
        }

        PendingConfirmation.DisconnectCalendar -> {
            DeleteConfirmDialog(
                title = "Disconnect device calendar?",
                message = "ARIA will stop syncing with your device calendar until you reconnect. Local ARIA schedule items stay private on this device.",
                confirmLabel = "Disconnect",
                keepLabel = "Keep connected",
                onConfirm = onConfirmDeletion,
                onDismiss = onDismiss
            )
        }

        PendingConfirmation.DisconnectGoogleCalendar -> {
            DeleteConfirmDialog(
                title = "Disconnect Google Calendar?",
                message = "Your encrypted Google Calendar token and cached Google events will be removed from this device. Events already on Google Calendar will not be deleted.",
                confirmLabel = "Disconnect",
                keepLabel = "Keep connected",
                onConfirm = onConfirmDeletion,
                onDismiss = onDismiss
            )
        }

        PendingConfirmation.DisconnectCanvas -> {
            DeleteConfirmDialog(
                title = "Disconnect Canvas LMS?",
                message = "Your encrypted Canvas access token and cached assignments will be removed from this device.",
                confirmLabel = "Disconnect",
                keepLabel = "Keep connected",
                onConfirm = onConfirmDeletion,
                onDismiss = onDismiss
            )
        }

        PendingConfirmation.ClearHistory -> {
            DeleteConfirmDialog(
                title = "Clear action history?",
                message = "All locally recorded action history entries on this device will be permanently erased.",
                confirmLabel = "Clear history",
                keepLabel = stringResource(R.string.action_cancel),
                onConfirm = onConfirmDeletion,
                onDismiss = onDismiss
            )
        }
    }
}

@Composable
private fun DeleteConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    keepLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.WarningAmber,
                contentDescription = "Confirmation required",
                tint = MaterialTheme.colorScheme.error
            )
        },
        title = { Text(title) },
        text = { Text(message, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag("confirm_delete_button")
            ) {
                Icon(Icons.Default.DeleteOutline, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text(confirmLabel)
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag("cancel_delete_button")
            ) {
                Text(keepLabel)
            }
        }
    )
}

@Composable
fun DailySummaryDialog(
    summary: DailySummaryData?,
    onStepDate: (Int) -> Unit,
    onClose: () -> Unit
) {
    if (summary == null) return

    AlertDialog(
        onDismissRequest = onClose,
        icon = {
            Icon(
                imageVector = Icons.Default.CalendarMonth,
                contentDescription = "Daily summary",
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Daily summary", style = MaterialTheme.typography.titleLarge)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { onStepDate(-1) },
                        modifier = Modifier.defaultMinSize(48.dp, 48.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Previous day"
                        )
                    }
                    Text(
                        text = DateTimeUtils.formatReadableDate(summary.dateIso),
                        style = MaterialTheme.typography.labelLarge
                    )
                    IconButton(
                        onClick = { onStepDate(1) },
                        modifier = Modifier.defaultMinSize(48.dp, 48.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Next day"
                        )
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "SCHEDULE (${summary.events.size})",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                if (summary.events.isEmpty()) {
                    Text(
                        "No scheduled events for this day.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    summary.events.forEach { ev ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = DateTimeUtils.formatTime12h(ev.startTime24h),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "${ev.title} (${ev.durationMinutes}m)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                Text(
                    text = "OUTSTANDING TASKS (${summary.pendingTasks.size})",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                if (summary.pendingTasks.isEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("All tasks completed!", style = MaterialTheme.typography.bodyMedium)
                    }
                } else {
                    summary.pendingTasks.take(5).forEach { t ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "• ${t.title}",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = t.priority,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (summary.freeSlots.isNotEmpty()) {
                    Spacer(Modifier.height(2.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Default.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            val slotsText = summary.freeSlots.take(2).joinToString(", ") {
                                "${DateTimeUtils.formatTime12h(it.startTime24h)}–${DateTimeUtils.formatTime12h(it.endTime24h)}"
                            }
                            Text(
                                text = "Free time: $slotsText",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onClose,
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag("close_daily_summary_button")
            ) {
                Text(stringResource(R.string.action_close))
            }
        }
    )
}

@Composable
fun CanvasConnectDialog(
    initialUrl: String,
    isConnecting: Boolean,
    errorMessage: String?,
    onConnect: (baseUrl: String, accessToken: String) -> Unit,
    onDismiss: () -> Unit
) {
    var baseUrl by remember(initialUrl) {
        mutableStateOf(initialUrl.ifBlank { "https://canvas.instructure.com" })
    }
    var accessToken by remember { mutableStateOf("") }
    var showToken by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!isConnecting) onDismiss() },
        icon = {
            Icon(
                imageVector = Icons.Default.School,
                contentDescription = "Canvas LMS connection",
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text("Connect Canvas LMS") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Generate a Personal Access Token in Canvas (Account → Settings → + New Access Token). ARIA stores it encrypted inside Android Keystore on this device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = baseUrl,
                    onValueChange = { baseUrl = it },
                    label = { Text("Canvas Instance URL") },
                    placeholder = { Text("https://school.instructure.com") },
                    singleLine = true,
                    enabled = !isConnecting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("canvas_url_input")
                )
                OutlinedTextField(
                    value = accessToken,
                    onValueChange = { accessToken = it },
                    label = { Text("Access Token") },
                    placeholder = { Text("Paste Canvas API token") },
                    singleLine = true,
                    enabled = !isConnecting,
                    visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showToken = !showToken }) {
                            Icon(
                                imageVector = if (showToken) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (showToken) "Hide token" else "Show token"
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("canvas_token_input")
                )
                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConnect(baseUrl, accessToken) },
                enabled = !isConnecting && baseUrl.isNotBlank() && accessToken.isNotBlank(),
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag("canvas_connect_submit_button")
            ) {
                if (isConnecting) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.height(18.dp).width(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Connecting...")
                } else {
                    Text("Connect & Sync")
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isConnecting,
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
fun UpdateAvailableDialog(
    update: com.example.update.AvailableUpdate,
    onUpdateNow: () -> Unit,
    onLater: () -> Unit,
    onSkipVersion: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onLater,
        icon = {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = "Update available",
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text("Update available: ${update.versionLabel}") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Source: ${update.source.label}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = update.releaseNotes,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onUpdateNow,
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag("update_dialog_confirm_button")
            ) {
                Text("Update now")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(
                    onClick = onSkipVersion,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("update_dialog_skip_button")
                ) {
                    Text("Skip")
                }
                TextButton(
                    onClick = onLater,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("update_dialog_later_button")
                ) {
                    Text("Later")
                }
            }
        }
    )
}
