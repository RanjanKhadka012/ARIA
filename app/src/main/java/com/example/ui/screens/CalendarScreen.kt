package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import com.example.ui.icons.CalendarMonth
import com.example.ui.icons.CalendarToday
import com.example.ui.icons.DeleteOutline
import com.example.ui.icons.EventAvailable
import com.example.ui.icons.OpenInNew
import com.example.ui.icons.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.util.DateTimeUtils
import com.example.util.TimeSlot

@Composable
fun CalendarScreen(
    selectedDateIso: String,
    events: List<CalendarEventEntity>,
    freeSlots: List<TimeSlot>,
    deviceCalendarConnected: Boolean,
    googleCalendarConnected: Boolean,
    googleCalendarAccount: String,
    googleCalendarLastSyncMillis: Long,
    isSyncingGoogleCalendar: Boolean,
    onStepDate: (Int) -> Unit,
    onSelectToday: () -> Unit,
    onSaveEvent: (existing: CalendarEventEntity?, title: String, dateIso: String, startTime24h: String, durationMinutes: Int, notes: String) -> Unit,
    onDeleteEvent: (CalendarEventEntity) -> Unit,
    onConnectGoogleCalendar: () -> Unit,
    onSyncGoogleCalendar: () -> Unit,
    onDisconnectGoogleCalendar: () -> Unit,
    onRequestDeviceSync: () -> Unit,
    onOpenGoogleCalendar: () -> Unit
) {
    var editingEvent by remember { mutableStateOf<CalendarEventEntity?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var prefillStartTime by remember { mutableStateOf("09:00") }
    var prefillDuration by remember { mutableIntStateOf(60) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.calendar_title), style = MaterialTheme.typography.headlineSmall)
                    Text(
                        stringResource(R.string.calendar_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = {
                        editingEvent = null
                        prefillStartTime = "09:00"
                        prefillDuration = 60
                        showCreateDialog = true
                    },
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("new_event_open_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.calendar_new_event))
                }
            }
        }

        // Date Stepper Card
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = { onStepDate(-1) },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous day")
                    }
                    TextButton(
                        onClick = onSelectToday,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = DateTimeUtils.formatHeaderDate(selectedDateIso),
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    IconButton(
                        onClick = { onStepDate(1) },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next day")
                    }
                }
            }
        }

        // Google Calendar & Device Calendar Sync Card
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (googleCalendarConnected) Icons.Default.CheckCircle else Icons.Default.CalendarMonth,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column {
                                Text(
                                    text = if (googleCalendarConnected) "Google Calendar Connected" else "Google Calendar",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                val subtitle = if (googleCalendarConnected) {
                                    val syncPart = if (googleCalendarLastSyncMillis > 0L) {
                                        " · Synced ${DateTimeUtils.formatTimestamp(googleCalendarLastSyncMillis)}"
                                    } else ""
                                    "${googleCalendarAccount.ifBlank { "Primary calendar" }}$syncPart"
                                } else {
                                    "Connect via Google OAuth to view, create, and sync your events."
                                }
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (!googleCalendarConnected) {
                            Button(
                                onClick = onConnectGoogleCalendar,
                                enabled = !isSyncingGoogleCalendar,
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("connect_google_calendar_button")
                            ) {
                                if (isSyncingGoogleCalendar) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Connecting...")
                                } else {
                                    Text("Connect")
                                }
                            }
                        }
                    }

                    if (googleCalendarConnected) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onSyncGoogleCalendar,
                                enabled = !isSyncingGoogleCalendar,
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("sync_google_calendar_button")
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (isSyncingGoogleCalendar) "Syncing..." else "Sync Google")
                            }
                            OutlinedButton(
                                onClick = onDisconnectGoogleCalendar,
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("disconnect_google_calendar_button")
                            ) {
                                Text("Disconnect", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = onRequestDeviceSync,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("sync_device_calendar_button")
                        ) {
                            Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (deviceCalendarConnected) "Device: Synced"
                                else stringResource(R.string.calendar_connect_device)
                            )
                        }
                        OutlinedButton(
                            onClick = onOpenGoogleCalendar,
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("open_google_calendar_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("App")
                        }
                    }
                }
            }
        }

        // Events Section
        item {
            Text(
                text = "Schedule (${events.size})",
                style = MaterialTheme.typography.titleMedium
            )
        }

        if (events.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.calendar_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        } else {
            items(events, key = { "${it.id}_${it.googleEventId}_${it.deviceEventId}_${it.startTime24h}_${it.title}" }) { ev ->
                CalendarEventCard(
                    event = ev,
                    onEdit = {
                        editingEvent = ev
                        showCreateDialog = true
                    },
                    onDelete = { onDeleteEvent(ev) }
                )
            }
        }

        // Available Time Slots Section (FR-3.3 / Fig. 17)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.calendar_available_slots),
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "Open gaps in today's schedule (8:00 AM – 8:00 PM)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        items(freeSlots, key = { "${it.dateIso}_${it.startTime24h}" }) { slot ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            Icons.Default.EventAvailable,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = "${DateTimeUtils.formatTime12h(slot.startTime24h)} – ${DateTimeUtils.formatTime12h(slot.endTime24h)}",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "${slot.durationMinutes / 60}h ${slot.durationMinutes % 60}m open",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            editingEvent = null
                            prefillStartTime = slot.startTime24h
                            prefillDuration = slot.durationMinutes.coerceAtMost(60)
                            showCreateDialog = true
                        },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("use_slot_button_${slot.startTime24h}")
                    ) {
                        Text(stringResource(R.string.calendar_use_slot))
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        EventEditorDialog(
            existing = editingEvent,
            defaultDateIso = editingEvent?.dateIso ?: selectedDateIso,
            defaultStartTime24h = editingEvent?.startTime24h ?: prefillStartTime,
            defaultDurationMinutes = editingEvent?.durationMinutes ?: prefillDuration,
            onSave = { title, date, start, duration, notes ->
                onSaveEvent(editingEvent, title, date, start, duration, notes)
                showCreateDialog = false
                editingEvent = null
            },
            onDismiss = {
                showCreateDialog = false
                editingEvent = null
            }
        )
    }
}

@Composable
private fun CalendarEventCard(
    event: CalendarEventEntity,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val isReadOnlyDeviceOnly = event.id == 0L && event.googleEventId.isNullOrBlank() && event.deviceEventId != null
    val sourceLabel = when {
        !event.googleEventId.isNullOrBlank() && event.id == 0L -> "Google Calendar"
        !event.googleEventId.isNullOrBlank() -> "Synced with Google Calendar"
        isReadOnlyDeviceOnly -> "Synced from Device Calendar"
        else -> null
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(event.title, style = MaterialTheme.typography.titleMedium)
                val timeLabel = if (event.isAllDay) {
                    "All day"
                } else {
                    "${DateTimeUtils.formatTime12h(event.startTime24h)} · ${event.durationMinutes} min"
                }
                Text(
                    text = timeLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
                if (event.notes.isNotBlank()) {
                    Text(
                        text = event.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2
                    )
                }
                if (sourceLabel != null) {
                    Text(
                        text = sourceLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!isReadOnlyDeviceOnly) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (!event.isAllDay) {
                        IconButton(
                            onClick = onEdit,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit ${event.title}")
                        }
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            Icons.Default.DeleteOutline,
                            contentDescription = "Delete ${event.title}",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EventEditorDialog(
    existing: CalendarEventEntity?,
    defaultDateIso: String,
    defaultStartTime24h: String,
    defaultDurationMinutes: Int,
    onSave: (String, String, String, Int, String) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember(existing) { mutableStateOf(existing?.title.orEmpty()) }
    var dateIso by remember(existing, defaultDateIso) { mutableStateOf(defaultDateIso) }
    var startTime by remember(existing, defaultStartTime24h) { mutableStateOf(defaultStartTime24h) }
    var duration by remember(existing, defaultDurationMinutes) { mutableIntStateOf(defaultDurationMinutes) }
    var notes by remember(existing) { mutableStateOf(existing?.notes.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "New event" else "Edit event") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    placeholder = { Text("e.g., Study session") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("event_title_input")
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
                        value = startTime,
                        onValueChange = { startTime = it },
                        label = { Text("Start (HH:MM)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Text("Duration:", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(30 to "30m", 60 to "1h", 90 to "1.5h", 120 to "2h").forEach { (mins, label) ->
                        FilterChip(
                            selected = duration == mins,
                            onClick = { duration = mins },
                            label = { Text(label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title, dateIso, startTime, duration, notes) },
                enabled = title.isNotBlank(),
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag("save_event_button")
            ) {
                Text(if (existing == null) "Create event" else "Save changes")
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
