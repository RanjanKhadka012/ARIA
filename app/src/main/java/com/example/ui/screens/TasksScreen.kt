package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import com.example.ui.icons.CalendarMonth
import com.example.ui.icons.DeleteOutline
import com.example.ui.icons.Flag
import com.example.ui.icons.NotificationsActive
import com.example.ui.icons.OpenInNew
import com.example.ui.icons.RadioButtonUnchecked
import com.example.ui.icons.Schedule
import com.example.ui.icons.School
import com.example.ui.icons.Sync
import com.example.ui.icons.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.CanvasAssignmentEntity
import com.example.data.local.FollowUpEntity
import com.example.data.local.TaskEntity
import com.example.ui.components.FollowUpsSection
import com.example.ui.theme.AriaError
import com.example.ui.theme.AriaErrorContainer
import com.example.ui.theme.AriaSuccess
import com.example.ui.theme.AriaSuccessContainer
import com.example.ui.theme.AriaWarning
import com.example.ui.theme.AriaWarningContainer
import com.example.util.DateTimeUtils

@Composable
fun TasksScreen(
    tasks: List<TaskEntity>,
    followUps: List<FollowUpEntity> = emptyList(),
    canvasConnected: Boolean,
    canvasAssignments: List<CanvasAssignmentEntity>,
    isSyncingCanvas: Boolean,
    initialFilter: Int = 0,
    onAddTask: (title: String, dueDateIso: String, priority: String, recurrence: String) -> Unit,
    onToggleComplete: (TaskEntity) -> Unit,
    onFindTime: (TaskEntity) -> Unit,
    onDeleteTask: (TaskEntity) -> Unit,
    onOpenDailySummary: () -> Unit,
    onConnectCanvas: () -> Unit,
    onSyncCanvas: () -> Unit,
    onImportCanvasAssignment: (CanvasAssignmentEntity) -> Unit,
    onRemindCanvasAssignment: (CanvasAssignmentEntity) -> Unit,
    onOpenCanvasAssignment: (CanvasAssignmentEntity) -> Unit,
    onAddFollowUp: (String, String, String, Int) -> Unit = { _, _, _, _ -> },
    onCheckFollowUpsNow: () -> Unit = {},
    onDismissFollowUp: (FollowUpEntity) -> Unit = {},
    onDeleteFollowUp: (Long) -> Unit = {}
) {
    var selectedFilter by remember(initialFilter) { mutableIntStateOf(initialFilter) } // 0 = To do, 1 = Completed, 2 = Canvas LMS, 3 = Follow-ups
    var showAddDialog by remember { mutableStateOf(false) }

    val todoTasks = remember(tasks) { tasks.filter { !it.isCompleted } }
    val completedTasks = remember(tasks) { tasks.filter { it.isCompleted } }
    val visibleTasks = if (selectedFilter == 0) todoTasks else completedTasks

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
                Text(stringResource(R.string.tasks_title), style = MaterialTheme.typography.headlineSmall)
                Text(
                    stringResource(R.string.tasks_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onOpenDailySummary,
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("tasks_daily_summary_button")
            ) {
                Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.tasks_daily_summary))
            }
            Button(
                onClick = { showAddDialog = true },
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("add_task_open_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.tasks_add))
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedFilter == 0,
                onClick = { selectedFilter = 0 },
                label = { Text("${stringResource(R.string.tasks_todo_tab)} (${todoTasks.size})") },
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("tasks_todo_chip")
            )
            FilterChip(
                selected = selectedFilter == 1,
                onClick = { selectedFilter = 1 },
                label = { Text("${stringResource(R.string.tasks_completed_tab)} (${completedTasks.size})") },
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("tasks_completed_chip")
            )
            FilterChip(
                selected = selectedFilter == 2,
                onClick = { selectedFilter = 2 },
                leadingIcon = { Icon(Icons.Default.School, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text("Canvas (${canvasAssignments.count { !it.submitted }})") },
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("tasks_canvas_chip")
            )
            FilterChip(
                selected = selectedFilter == 3,
                onClick = { selectedFilter = 3 },
                leadingIcon = { Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text("${stringResource(R.string.tasks_followups_tab)} (${followUps.count { it.status == "PENDING" || it.status == "NOTIFIED" }})") },
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("tasks_followups_chip")
            )
        }

        if (selectedFilter == 3) {
            FollowUpsSection(
                followUps = followUps,
                onAddManual = onAddFollowUp,
                onCheckNow = onCheckFollowUpsNow,
                onDismissItem = onDismissFollowUp,
                onDeleteItem = onDeleteFollowUp,
                modifier = Modifier.weight(1f)
            )
        } else if (selectedFilter == 2) {
            CanvasAssignmentsSection(
                canvasConnected = canvasConnected,
                assignments = canvasAssignments,
                isSyncing = isSyncingCanvas,
                onConnectCanvas = onConnectCanvas,
                onSyncCanvas = onSyncCanvas,
                onImport = onImportCanvasAssignment,
                onRemind = onRemindCanvasAssignment,
                onOpenUrl = onOpenCanvasAssignment,
                modifier = Modifier.weight(1f)
            )
        } else if (visibleTasks.isEmpty()) {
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
                        imageVector = Icons.Default.TaskAlt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(40.dp)
                    )
                    Text(
                        text = if (selectedFilter == 0) {
                            stringResource(R.string.tasks_empty_todo)
                        } else {
                            stringResource(R.string.tasks_empty_completed)
                        },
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
                items(visibleTasks, key = { it.id }) { task ->
                    TaskCard(
                        task = task,
                        onToggleComplete = { onToggleComplete(task) },
                        onFindTime = { onFindTime(task) },
                        onDelete = { onDeleteTask(task) }
                    )
                }
            }
        }
    }

    if (showAddDialog) {
        AddTaskDialog(
            onSave = { title, due, priority, recurrence ->
                onAddTask(title, due, priority, recurrence)
                showAddDialog = false
            },
            onDismiss = { showAddDialog = false }
        )
    }
}

@Composable
private fun TaskCard(
    task: TaskEntity,
    onToggleComplete: () -> Unit,
    onFindTime: () -> Unit,
    onDelete: () -> Unit
) {
    val (badgeBg, badgeFg) = when (task.priority.lowercase()) {
        "high" -> AriaErrorContainer to AriaError
        "low" -> AriaSuccessContainer to AriaSuccess
        else -> AriaWarningContainer to AriaWarning
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("task_card_${task.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                        )
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = buildString {
                            append("Due: ${DateTimeUtils.formatReadableDate(task.dueDateIso)}")
                            if (task.recurrence != "NONE") append(" · Repeats ${task.recurrence.lowercase()}")
                            if (task.streakCount > 0) append(" · Streak ${task.streakCount}")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (task.streakCount > 0) AriaSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(color = badgeBg, shape = MaterialTheme.shapes.extraSmall) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Default.Flag,
                            contentDescription = "Priority ${task.priority}",
                            tint = badgeFg,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = task.priority,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = badgeFg
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onToggleComplete,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("task_toggle_button_${task.id}")
                ) {
                    Icon(
                        imageVector = if (task.isCompleted) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (task.isCompleted) stringResource(R.string.tasks_reopen)
                        else stringResource(R.string.tasks_mark_complete)
                    )
                }

                if (!task.isCompleted) {
                    OutlinedButton(
                        onClick = onFindTime,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("task_find_time_button_${task.id}")
                    ) {
                        Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.tasks_find_time))
                    }
                }

                Spacer(Modifier.weight(1f))

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("task_delete_button_${task.id}")
                ) {
                    Icon(
                        Icons.Default.DeleteOutline,
                        contentDescription = "Delete task ${task.title}",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun AddTaskDialog(
    onSave: (title: String, dueDateIso: String, priority: String, recurrence: String) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf("") }
    var dueDate by remember { mutableStateOf(DateTimeUtils.todayIso()) }
    var priority by remember { mutableStateOf("Medium") }
    var recurrence by remember { mutableStateOf("NONE") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.tasks_add)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Or say \"add a task to finish the report by Friday\".",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    placeholder = { Text("e.g., Finish SDD section 6") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_task_title_input")
                )
                OutlinedTextField(
                    value = dueDate,
                    onValueChange = { dueDate = it },
                    label = { Text("Due date (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Low", "Medium", "High").forEach { option ->
                        FilterChip(
                            selected = priority == option,
                            onClick = { priority = option },
                            label = { Text(option) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        )
                    }
                }
                Text("Repeat", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("NONE" to "Once", "DAILY" to "Daily", "WEEKDAYS" to "Weekdays", "WEEKLY" to "Weekly").forEach { (key, label) ->
                        FilterChip(
                            selected = recurrence == key,
                            onClick = { recurrence = key },
                            label = { Text(label) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title, dueDate, priority, recurrence) },
                enabled = title.isNotBlank(),
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag("save_new_task_button")
            ) {
                Text(stringResource(R.string.tasks_add))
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
private fun CanvasAssignmentsSection(
    canvasConnected: Boolean,
    assignments: List<CanvasAssignmentEntity>,
    isSyncing: Boolean,
    onConnectCanvas: () -> Unit,
    onSyncCanvas: () -> Unit,
    onImport: (CanvasAssignmentEntity) -> Unit,
    onRemind: (CanvasAssignmentEntity) -> Unit,
    onOpenUrl: (CanvasAssignmentEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    if (!canvasConnected) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.School,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(40.dp)
                )
                Text("Connect your Canvas LMS", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "Link your university or school Canvas account using a personal access token to view due assignments, set reminders, and ask ARIA about your coursework.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = onConnectCanvas,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("tasks_connect_canvas_button")
                ) {
                    Icon(Icons.Default.School, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Connect Canvas LMS")
                }
            }
        }
        return
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${assignments.count { !it.submitted }} unsubmitted · ${assignments.size} total",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(
                onClick = onSyncCanvas,
                enabled = !isSyncing,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("tasks_sync_canvas_button")
            ) {
                Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (isSyncing) "Syncing..." else "Sync now")
            }
        }

        if (assignments.isEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "No assignments returned from your active Canvas courses.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(20.dp)
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(assignments, key = { it.assignmentId }) { item ->
                    val (bg, fg, label) = if (item.submitted) {
                        Triple(AriaSuccessContainer, AriaSuccess, "Submitted")
                    } else {
                        Triple(AriaWarningContainer, AriaWarning, "Due")
                    }
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(
                                        text = item.courseName,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(item.title, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = buildString {
                                            append(item.dueDisplay)
                                            if (item.pointsPossible != null) {
                                                append(" · ${item.pointsPossible.toInt()} pts")
                                            }
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Surface(color = bg, shape = MaterialTheme.shapes.extraSmall) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = fg,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onImport(item) },
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("To Tasks")
                                }
                                OutlinedButton(
                                    onClick = { onRemind(item) },
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                ) {
                                    Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Remind")
                                }
                                if (item.htmlUrl.isNotBlank()) {
                                    OutlinedButton(
                                        onClick = { onOpenUrl(item) },
                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Open")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
