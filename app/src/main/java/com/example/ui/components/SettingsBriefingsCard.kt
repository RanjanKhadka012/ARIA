package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import com.example.ui.icons.RecordVoiceOver
import com.example.ui.icons.Schedule
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.preferences.AriaPreferences
import com.example.util.DateTimeUtils

@Composable
fun SettingsBriefingsCard(
    preferences: AriaPreferences,
    onToggleMorning: (Boolean) -> Unit,
    onSelectMorningTime: (String) -> Unit,
    onToggleEvening: (Boolean) -> Unit,
    onSelectEveningTime: (String) -> Unit,
    onToggleSpeakBriefings: (Boolean) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Scheduled Briefings & Widget", style = MaterialTheme.typography.titleMedium)
            }

            // Morning briefing
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text("Morning briefing", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Daily summary notification at ${DateTimeUtils.formatTime12h(preferences.morningBriefingTime24h)}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = preferences.morningDailySummary,
                    onCheckedChange = onToggleMorning,
                    modifier = Modifier.testTag("switch_morning_briefing")
                )
            }
            if (preferences.morningDailySummary) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("07:00", "08:00", "09:00", "10:00").forEach { t ->
                        FilterChip(
                            selected = preferences.morningBriefingTime24h == t,
                            onClick = { onSelectMorningTime(t) },
                            label = { Text(DateTimeUtils.formatTime12h(t)) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        )
                    }
                }
            }

            HorizontalDivider()

            // Evening briefing
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text("Evening wrap-up", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Recap pending tasks and follow-ups at ${DateTimeUtils.formatTime12h(preferences.eveningBriefingTime24h)}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = preferences.eveningDailySummary,
                    onCheckedChange = onToggleEvening,
                    modifier = Modifier.testTag("switch_evening_briefing")
                )
            }
            if (preferences.eveningDailySummary) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("18:00", "19:30", "20:00", "21:30").forEach { t ->
                        FilterChip(
                            selected = preferences.eveningBriefingTime24h == t,
                            onClick = { onSelectEveningTime(t) },
                            label = { Text(DateTimeUtils.formatTime12h(t)) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        )
                    }
                }
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.RecordVoiceOver, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Column {
                        Text("Spoken briefing readout", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Offer automatic voice readout when opening a briefing.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = preferences.speakBriefings,
                    onCheckedChange = onToggleSpeakBriefings,
                    modifier = Modifier.testTag("switch_speak_briefings")
                )
            }

            Text(
                "Tip: Long-press your home screen → Widgets → ARIA to add the next-event & tasks widget with one-tap voice launch.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
