package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Info
import com.example.ui.icons.Apps
import com.example.ui.icons.AutoAwesome
import com.example.ui.icons.CalendarMonth
import com.example.ui.icons.Cancel
import com.example.ui.icons.ErrorOutline
import com.example.ui.icons.GraphicEq
import com.example.ui.icons.Mic
import com.example.ui.icons.PauseCircle
import com.example.ui.icons.School
import com.example.ui.icons.Stop
import com.example.ui.icons.VolumeOff
import com.example.ui.icons.VolumeUp
import com.example.ui.icons.WarningAmber
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.actions.StepExecutionReport
import com.example.actions.StepOutcomeStatus
import com.example.ui.AiProcessingState
import com.example.ui.ChatMessage
import com.example.ui.theme.AriaError
import com.example.ui.theme.AriaErrorContainer
import com.example.ui.theme.AriaSuccess
import com.example.ui.theme.AriaSuccessContainer
import com.example.ui.theme.AriaWarning
import com.example.ui.theme.AriaWarningContainer
import com.example.util.DateTimeUtils

@Composable
fun ChatScreen(
    messages: List<ChatMessage>,
    aiState: AiProcessingState,
    isListening: Boolean,
    partialTranscript: String,
    audioLevel: Float,
    fallbackNotice: String?,
    speakResponses: Boolean,
    onSendCommand: (String) -> Unit,
    onToggleListening: () -> Unit,
    onToggleSpeakResponses: (Boolean) -> Unit,
    onOpenGmail: () -> Unit,
    onOpenCanvasConnect: () -> Unit,
    onConnectGoogleCalendar: () -> Unit,
    onOpenAppsHub: () -> Unit,
    onPickPhoto: () -> Unit = {}
) {
    var inputText by remember { mutableStateOf("") }
    var preferVoiceMode by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        // Fallback Model Banner (FR-2.7 / Prototype Fig. 23)
        AnimatedVisibility(visible = !fallbackNotice.isNullOrBlank()) {
            Surface(
                color = AriaWarningContainer,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.WarningAmber,
                        contentDescription = "Fallback active",
                        tint = AriaWarning
                    )
                    Text(
                        text = fallbackNotice.orEmpty(),
                        style = MaterialTheme.typography.labelLarge,
                        color = AriaWarning
                    )
                }
            }
        }

        // Real-time Listening & Transcript Banner (FR-1.5, FR-1.7)
        AnimatedVisibility(visible = isListening) {
            ListeningIndicatorCard(
                partialTranscript = partialTranscript,
                audioLevel = audioLevel,
                onStop = onToggleListening
            )
        }

        // Visible processing indicator within 1s (NFR-2.2)
        AnimatedVisibility(visible = aiState is AiProcessingState.Processing) {
            Column(modifier = Modifier.padding(bottom = 8.dp)) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.chat_processing_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        // Conversation List
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (messages.size <= 1) {
                item {
                    WelcomeHeroCard(onQuickPrompt = onSendCommand)
                }
            }

            items(messages, key = { it.id }) { msg ->
                ChatMessageBubble(
                    message = msg,
                    onOpenGmail = onOpenGmail,
                    onOpenCanvasConnect = onOpenCanvasConnect,
                    onConnectGoogleCalendar = onConnectGoogleCalendar,
                    onOpenAppsHub = onOpenAppsHub
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        // Input Mode & Voice/Text Bar (FR-1.1, FR-1.2, FR-1.6, NFR-2.3)
        Surface(
            tonalElevation = 3.dp,
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !preferVoiceMode,
                            onClick = { preferVoiceMode = false },
                            label = { Text(stringResource(R.string.chat_mode_text)) },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 40.dp)
                                .testTag("mode_text_chip")
                        )
                        FilterChip(
                            selected = preferVoiceMode,
                            onClick = {
                                preferVoiceMode = true
                                if (!isListening) onToggleListening()
                            },
                            label = { Text(stringResource(R.string.chat_mode_voice)) },
                            leadingIcon = {
                                Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("mode_voice_chip")
                        )
                        FilterChip(
                            selected = false,
                            onClick = onPickPhoto,
                            label = { Text("Photo") },
                            leadingIcon = {
                                Icon(Icons.Default.AutoAwesome, contentDescription = stringResource(R.string.cd_pick_photo), modifier = Modifier.size(16.dp))
                            },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("pick_photo_chip")
                        )
                    }

                    IconButton(
                        onClick = { onToggleSpeakResponses(!speakResponses) },
                        modifier = Modifier
                            .defaultMinSize(48.dp, 48.dp)
                            .testTag("toggle_tts_button")
                            .semantics {
                                contentDescription = if (speakResponses) {
                                    "Spoken voice responses enabled"
                                } else {
                                    "Spoken voice responses muted"
                                }
                            }
                    ) {
                        Icon(
                            imageVector = if (speakResponses) {
                                Icons.AutoMirrored.Filled.VolumeUp
                            } else {
                                Icons.AutoMirrored.Filled.VolumeOff
                            },
                            contentDescription = stringResource(R.string.cd_speak_toggle),
                            tint = if (speakResponses) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = { Text(stringResource(R.string.chat_input_placeholder)) },
                        singleLine = false,
                        maxLines = 3,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (inputText.isNotBlank()) {
                                    onSendCommand(inputText)
                                    inputText = ""
                                }
                            }
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_command_input")
                    )

                    FilledTonalIconButton(
                        onClick = onToggleListening,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = if (isListening) MaterialTheme.colorScheme.errorContainer
                            else MaterialTheme.colorScheme.secondaryContainer
                        ),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("chat_mic_button")
                    ) {
                        Icon(
                            imageVector = if (isListening) Icons.Default.Stop else Icons.Default.Mic,
                            contentDescription = if (isListening) {
                                stringResource(R.string.cd_mic_stop)
                            } else {
                                stringResource(R.string.cd_mic_start)
                            },
                            tint = if (isListening) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }

                    FilledIconButton(
                        onClick = {
                            if (inputText.isNotBlank()) {
                                onSendCommand(inputText)
                                inputText = ""
                            }
                        },
                        enabled = inputText.isNotBlank() && aiState !is AiProcessingState.Processing,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("chat_send_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = stringResource(R.string.cd_send_command)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WelcomeHeroCard(onQuickPrompt: (String) -> Unit) {
    val suggestions = listOf(
        "Check my Gmail inbox",
        "List my recent Google Docs",
        "Play lo-fi focus music on YouTube Music",
        "Check my Canvas assignments due this week",
        "Schedule study session tomorrow at 3 PM and remind me 30 minutes before",
        "What is my daily summary?"
    )

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Image(
                painter = painterResource(id = R.drawable.img_aria_banner),
                contentDescription = "ARIA intelligence waveform banner",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
                    .clip(MaterialTheme.shapes.medium)
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = stringResource(R.string.chat_welcome_title),
                    style = MaterialTheme.typography.titleLarge
                )
            }
            Text(
                text = stringResource(R.string.chat_welcome_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                suggestions.forEachIndexed { idx, prompt ->
                    AssistChip(
                        onClick = { onQuickPrompt(prompt) },
                        label = {
                            Text(
                                text = prompt,
                                maxLines = 1,
                                modifier = Modifier.widthIn(max = 220.dp)
                            )
                        },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("quick_prompt_chip_$idx")
                    )
                }
            }
        }
    }
}

@Composable
private fun ListeningIndicatorCard(
    partialTranscript: String,
    audioLevel: Float,
    onStop: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "micPulse")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.6f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
        label = "pulseAlpha"
    )

    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.GraphicEq,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = pulse)
                    )
                    Text(
                        text = stringResource(R.string.chat_listening_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                OutlinedButton(
                    onClick = onStop,
                    modifier = Modifier.defaultMinSize(minHeight = 40.dp)
                ) {
                    Text("Stop")
                }
            }
            LinearProgressIndicator(
                progress = { audioLevel.coerceIn(0.12f, 1f) },
                modifier = Modifier.fillMaxWidth()
            )
            if (partialTranscript.isNotBlank()) {
                Text(
                    text = "\"$partialTranscript\"",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    }
}

@Composable
private fun ChatMessageBubble(
    message: ChatMessage,
    onOpenGmail: () -> Unit,
    onOpenCanvasConnect: () -> Unit,
    onConnectGoogleCalendar: () -> Unit,
    onOpenAppsHub: () -> Unit
) {
    val alignment = if (message.isUser) Alignment.End else Alignment.Start
    val containerColor = when {
        message.isError -> AriaErrorContainer
        message.isUser -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.surface
    }
    val contentColor = when {
        message.isError -> AriaError
        message.isUser -> MaterialTheme.colorScheme.onPrimary
        else -> MaterialTheme.colorScheme.onSurface
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = alignment
    ) {
        Surface(
            color = containerColor,
            tonalElevation = if (message.isUser) 0.dp else 1.dp,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.widthIn(max = 520.dp)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (message.isError) {
                        Icon(
                            Icons.Default.ErrorOutline,
                            contentDescription = "Error",
                            tint = contentColor,
                            modifier = Modifier.size(16.dp)
                        )
                    } else if (!message.isUser) {
                        Icon(
                            Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    val senderLabel = when {
                        message.isUser && message.viaVoice -> "You (Voice transcript)"
                        message.isUser -> "You"
                        else -> "ARIA"
                    }
                    Text(
                        text = "$senderLabel · ${DateTimeUtils.formatTimestamp(message.timestampMillis)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = contentColor.copy(alpha = 0.8f)
                    )
                }

                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = contentColor
                )

                if (message.stepReports.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        message.stepReports.forEach { report ->
                            StepReportRow(report)
                        }
                    }
                }

                if (message.showOpenGmailButton) {
                    Button(
                        onClick = onOpenGmail,
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("open_gmail_button")
                    ) {
                        Icon(Icons.Default.Email, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Open Gmail")
                    }
                }

                if (message.showConnectCanvasButton) {
                    Button(
                        onClick = onOpenCanvasConnect,
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("chat_connect_canvas_button")
                    ) {
                        Icon(Icons.Default.School, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Connect Canvas LMS")
                    }
                }

                if (message.showConnectCalendarButton) {
                    Button(
                        onClick = onConnectGoogleCalendar,
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("chat_connect_calendar_button")
                    ) {
                        Icon(Icons.Default.CalendarMonth, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.calendar_connect_google))
                    }
                }

                if (message.showOpenAppsButton) {
                    OutlinedButton(
                        onClick = onOpenAppsHub,
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("chat_open_apps_button")
                    ) {
                        Icon(Icons.Default.Apps, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Open Connected Apps & Accounts")
                    }
                }

                if (!message.modelBadge.isNullOrBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Default.Info,
                            contentDescription = null,
                            modifier = Modifier.size(12.dp),
                            tint = contentColor.copy(alpha = 0.6f)
                        )
                        Text(
                            text = "Model: ${message.modelBadge}",
                            style = MaterialTheme.typography.labelSmall,
                            color = contentColor.copy(alpha = 0.65f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StepReportRow(report: StepExecutionReport) {
    val (bg, fg, icon, statusText) = when (report.status) {
        StepOutcomeStatus.DONE -> Quad(AriaSuccessContainer, AriaSuccess, Icons.Default.CheckCircle, "Done")
        StepOutcomeStatus.FAILED -> Quad(AriaErrorContainer, AriaError, Icons.Default.Cancel, "Failed")
        StepOutcomeStatus.PENDING_CONFIRMATION -> Quad(AriaWarningContainer, AriaWarning, Icons.Default.PauseCircle, "Confirm")
        StepOutcomeStatus.NOT_RUN -> Quad(
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant,
            Icons.Default.PauseCircle,
            "Not run"
        )
    }

    Surface(
        color = bg.copy(alpha = 0.7f),
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                    text = "${report.stepNumber}. ${report.label}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = report.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(color = bg, shape = MaterialTheme.shapes.extraSmall) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(icon, contentDescription = statusText, tint = fg, modifier = Modifier.size(14.dp))
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = fg
                    )
                }
            }
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
