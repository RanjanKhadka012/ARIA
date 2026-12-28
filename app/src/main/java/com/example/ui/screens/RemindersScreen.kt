package com.example.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import com.example.ui.icons.DeleteOutline
import com.example.ui.icons.Event
import com.example.ui.icons.NotificationsActive
import com.example.ui.icons.NotificationsNone
import com.example.ui.icons.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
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
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.CalendarEventEntity
import com.example.data.local.ReminderEntity
import com.example.util.DateTimeUtils

@Composable
fun RemindersScreen(
    reminders: List<ReminderEntity>,
    calendarEvents: List<CalendarEventEntity>,
    onAddReminder: (description: String, dateIso: String, time24h: String, relatedEventTitle: String?, offsetMinutes: Int?) -> Unit,
    onRescheduleReminder: (ReminderEntity, String, String) -> Unit,
    onDismissReminder: (ReminderEntity) -> Unit,
    onDeleteReminder: (ReminderEntity) -> Unit
) {
    var showNewDialog by remember { mutableStateOf(false) }
    var rescheduleTarget by remember { mutableStateOf<ReminderEntity?>(null) }

    val activeReminders = remember(reminders) { reminders.filter { !it.isDismissed } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.reminders_title), style = MaterialTheme.typography.headlineSmall)
                Text(
                    stringResource(R.string.reminders_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Button(
                onClick = { showNewDialog = true },
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag("new_reminder_open_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.reminders_add))
            }
        }

        if (activeReminders.isEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.NotificationsNone,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(40.dp)
                    )
                    Text(
                        stringResource(R.string.reminders_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(activeReminders, key = { it.id }) { reminder ->
                    ReminderCard(
                        reminder = reminder,
                        onReschedule = { rescheduleTarget = reminder },
                        onDismiss = { onDismissReminder(reminder) },
                        onDelete = { onDeleteReminder(reminder) }
                    )
                }
            }
        }
    }

    if (showNewDialog) {
        NewReminderDialog(
            calendarEvents = calendarEvents,
            onSave = { desc, date, time, related, offset ->
                onAddReminder(desc, date, time, related, offset)
                showNewDialog = false
            },
            onDismiss = { showNewDialog = false }
        )
    }

    rescheduleTarget?.let { target ->
        RescheduleReminderDialog(
            reminder = target,
            onSave = { newDate, newTime ->
                onRescheduleReminder(target, newDate, newTime)
                rescheduleTarget = null
            },
            onDismiss = { rescheduleTarget = null }
        )
    }
}

@Composable
private fun ReminderCard(
    reminder: ReminderEntity,
    onReschedule: () -> Unit,
    onDismiss: () -> Unit,
    onDelete: () -> Unit
) {
    val isDueNow = remember(reminder.dateIso, reminder.time24h) {
        DateTimeUtils.toEpochMillis(reminder.dateIso, reminder.time24h) <= System.currentTimeMillis()
    }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (isDueNow) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("reminder_card_${reminder.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = if (isDueNow) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = if (isDueNow) Icons.Default.NotificationsActive else Icons.Default.Schedule,
                        contentDescription = null,
                        tint = if (isDueNow) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(8.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(reminder.description, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "${DateTimeUtils.formatReadableDate(reminder.dateIso)} · ${DateTimeUtils.formatTime12h(reminder.time24h)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!reminder.relatedEventTitle.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(top = 2.dp)
                        ) {
                            Icon(Icons.Default.Event, contentDescription = null, modifier = Modifier.size(13.dp))
                            val offsetText = reminder.offsetMinutes?.let { " ($it min before)" }.orEmpty()
                            Text(
                                text = "Related: ${reminder.relatedEventTitle}$offsetText",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isDueNow) {
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text(stringResource(R.string.reminders_dismiss))
                    }
                }
                OutlinedButton(
                    onClick = onReschedule,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("reminder_reschedule_button_${reminder.id}")
                ) {
                    Text(stringResource(R.string.reminders_reschedule))
                }
                OutlinedButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("reminder_delete_button_${reminder.id}")
                ) {
                    Icon(
                        Icons.Default.DeleteOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.reminders_delete), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NewReminderDialog(
    calendarEvents: List<CalendarEventEntity>,
    onSave: (String, String, String, String?, Int?) -> Unit,
    onDismiss: () -> Unit
) {
    var description by remember { mutableStateOf("") }
    var dateIso by remember { mutableStateOf(DateTimeUtils.todayIso()) }
    var time24h by remember { mutableStateOf("14:30") }
    var selectedEvent by remember { mutableStateOf<CalendarEventEntity?>(null) }
    var offsetMinutes by remember { mutableStateOf<Int?>(null) }
    var eventMenuExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.reminders_add)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description") },
                    placeholder = { Text("e.g., Review lecture notes") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_reminder_desc_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = dateIso,
                        onValueChange = { dateIso = it },
                        label = { Text("Date") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = time24h,
                        onValueChange = { time24h = it },
                        label = { Text("Time (HH:MM)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (calendarEvents.isNotEmpty()) {
                    ExposedDropdownMenuBox(
                        expanded = eventMenuExpanded,
                        onExpandedChange = { eventMenuExpanded = !eventMenuExpanded }
                    ) {
                        OutlinedTextField(
                            value = selectedEvent?.let { "${it.title} (${DateTimeUtils.formatTime12h(it.startTime24h)})" }
                                ?: "None (standalone reminder)",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Related calendar event (optional)") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = eventMenuExpanded) },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = eventMenuExpanded,
                            onDismissRequest = { eventMenuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("None (standalone reminder)") },
                                onClick = {
                                    selectedEvent = null
                                    offsetMinutes = null
                                    eventMenuExpanded = false
                                }
                            )
                            calendarEvents.forEach { ev ->
                                DropdownMenuItem(
                                    text = { Text("${ev.title} · ${DateTimeUtils.formatTime12h(ev.startTime24h)}") },
                                    onClick = {
                                        selectedEvent = ev
                                        dateIso = ev.dateIso
                                        time24h = ev.startTime24h
                                        if (offsetMinutes == null) offsetMinutes = 30
                                        eventMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    if (selectedEvent != null) {
                        Text("Remind me:", style = MaterialTheme.typography.labelMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(15 to "15m before", 30 to "30m before", 60 to "1h before").forEach { (mins, lbl) ->
                                FilterChip(
                                    selected = offsetMinutes == mins,
                                    onClick = { offsetMinutes = mins },
                                    label = { Text(lbl) }
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        description,
                        dateIso,
                        time24h,
                        selectedEvent?.title,
                        offsetMinutes
                    )
                },
                enabled = description.isNotBlank(),
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag("save_new_reminder_button")
            ) {
                Text("Save reminder")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
private fun RescheduleReminderDialog(
    reminder: ReminderEntity,
    onSave: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var newDate by remember(reminder) { mutableStateOf(reminder.dateIso) }
    var newTime by remember(reminder) { mutableStateOf(reminder.time24h) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Reschedule reminder") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(reminder.description, style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(
                    value = newDate,
                    onValueChange = { newDate = it },
                    label = { Text("New date (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = newTime,
                    onValueChange = { newTime = it },
                    label = { Text("New time (HH:MM)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (reminder.offsetMinutes != null) {
                    Text(
                        text = "Event-relative offset: ${reminder.offsetMinutes} minutes before.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(newDate, newTime) },
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            ) {
                Text("Save changes")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
