package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Search
import com.example.ui.icons.Cancel
import com.example.ui.icons.DeleteSweep
import com.example.ui.icons.ErrorOutline
import com.example.ui.icons.History
import com.example.ui.icons.Undo
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ActionHistoryEntity
import com.example.ui.theme.AriaError
import com.example.ui.theme.AriaErrorContainer
import com.example.ui.theme.AriaSuccess
import com.example.ui.theme.AriaSuccessContainer
import com.example.ui.theme.AriaWarning
import com.example.ui.theme.AriaWarningContainer
import com.example.util.DateTimeUtils

@Composable
fun HistoryScreen(
    history: List<ActionHistoryEntity>,
    onUndoLast: () -> Unit,
    onClearHistory: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var outcomeFilter by remember { mutableStateOf("All") }

    val hasReversible = remember(history) {
        history.any { it.undoKind != null && !it.undoConsumed }
    }

    val filteredHistory = remember(history, searchQuery, outcomeFilter) {
        history.filter { item ->
            val matchesFilter = outcomeFilter == "All" ||
                item.outcome.equals(outcomeFilter, ignoreCase = true)
            val query = searchQuery.trim()
            val matchesQuery = query.isEmpty() ||
                item.actionType.contains(query, ignoreCase = true) ||
                item.commandText.contains(query, ignoreCase = true) ||
                (item.errorDetail?.contains(query, ignoreCase = true) == true)
            matchesFilter && matchesQuery
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.history_title), style = MaterialTheme.typography.headlineSmall)
            Text(
                stringResource(R.string.history_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onUndoLast,
                enabled = hasReversible,
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("undo_last_action_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Undo,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.history_undo))
            }

            if (history.isNotEmpty()) {
                OutlinedButton(
                    onClick = onClearHistory,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("history_clear_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteSweep,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Clear", color = MaterialTheme.colorScheme.error)
                }
            }
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text(stringResource(R.string.history_search_hint)) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("history_search_input")
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("All", "Success", "Failed", "Cancelled").forEach { filter ->
                FilterChip(
                    selected = outcomeFilter == filter,
                    onClick = { outcomeFilter = filter },
                    label = { Text(filter) },
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("history_filter_${filter.lowercase()}")
                )
            }
        }

        if (filteredHistory.isEmpty()) {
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
                        imageVector = Icons.Default.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(40.dp)
                    )
                    Text(
                        text = if (history.isEmpty()) stringResource(R.string.history_empty)
                        else "No matching action history entries.",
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
                items(filteredHistory, key = { it.id }) { entry ->
                    HistoryEntryCard(entry)
                }
            }
        }
    }
}

@Composable
private fun HistoryEntryCard(entry: ActionHistoryEntity) {
    val (bg, fg, icon) = when (entry.outcome.lowercase()) {
        "success" -> Triple(AriaSuccessContainer, AriaSuccess, Icons.Default.CheckCircle)
        "failed" -> Triple(AriaErrorContainer, AriaError, Icons.Default.ErrorOutline)
        else -> Triple(AriaWarningContainer, AriaWarning, Icons.Default.Cancel)
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("history_card_${entry.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = entry.actionType,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = DateTimeUtils.formatTimestamp(entry.timestampMillis),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(color = bg, shape = MaterialTheme.shapes.extraSmall) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = "Outcome ${entry.outcome}",
                            tint = fg,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = entry.outcome,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = fg
                        )
                    }
                }
            }

            if (entry.commandText.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = entry.commandText,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }
            }

            if (!entry.errorDetail.isNullOrBlank()) {
                Text(
                    text = entry.errorDetail,
                    style = MaterialTheme.typography.bodySmall,
                    color = AriaError
                )
            }

            if (entry.undoKind != null && !entry.undoConsumed) {
                Text(
                    text = "Reversible via Undo",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
