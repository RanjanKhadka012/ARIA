package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import com.example.ui.icons.AutoAwesome
import com.example.ui.icons.DeleteOutline
import com.example.ui.icons.GraphicEq
import com.example.ui.icons.Mic
import com.example.ui.icons.PlayCircle
import com.example.ui.icons.RecordVoiceOver
import com.example.ui.icons.Stop
import com.example.ui.icons.Sync
import com.example.ui.icons.Visibility
import com.example.ui.icons.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.ai.AiProvider
import com.example.data.preferences.AriaPreferences
import com.example.ui.theme.AriaSuccess
import com.example.ui.theme.AriaSuccessContainer
import com.example.voice.DeviceVoiceOption
import com.example.voice.ElevenLabsVoice
import com.example.voice.TtsEngine
import com.example.voice.VoiceConfig
import com.example.voice.VoiceSampleTake
import kotlin.math.roundToInt

@Composable
fun SettingsVoiceCard(
    preferences: AriaPreferences,
    savedAiKeys: Map<AiProvider, Boolean>,
    deviceVoices: List<DeviceVoiceOption>,
    isSpeaking: Boolean,
    hasElevenLabsKey: Boolean,
    elevenLabsVoices: List<ElevenLabsVoice>,
    isLoadingElevenLabsVoices: Boolean,
    isCloningVoice: Boolean,
    voiceCloneStatus: String?,
    cloneSamples: List<VoiceSampleTake>,
    isRecordingSample: Boolean,
    recordingTakeIndex: Int,
    liveSampleLevel: Float,
    recordingElapsedMs: Long,
    playingSampleIndex: Int,
    onSetSpeakVoiceResponses: (Boolean) -> Unit,
    onSetNaturalSpeechCleanup: (Boolean) -> Unit,
    onSetFallbackToDevice: (Boolean) -> Unit,
    onSelectTtsEngine: (TtsEngine) -> Unit,
    onSelectDeviceVoice: (String) -> Unit,
    onRefreshDeviceVoices: () -> Unit,
    onOpenAndroidTtsSettings: () -> Unit,
    onSetSpeechRate: (Float) -> Unit,
    onSetSpeechPitch: (Float) -> Unit,
    onSelectOpenAiVoice: (String) -> Unit,
    onSelectGeminiVoice: (String) -> Unit,
    onSaveElevenLabsKey: (String) -> Unit,
    onClearElevenLabsKey: () -> Unit,
    onRefreshElevenLabsVoices: () -> Unit,
    onSelectElevenLabsVoice: (ElevenLabsVoice) -> Unit,
    onSetElevenLabsModel: (String) -> Unit,
    onSetElevenLabsTuning: (Float, Float, Float, Boolean) -> Unit,
    onStartRecordTake: (Int) -> Unit,
    onStopRecordTake: () -> Unit,
    onPlayTake: (VoiceSampleTake) -> Unit,
    onStopTakePlayback: () -> Unit,
    onDeleteTake: (Int) -> Unit,
    onClearAllTakes: () -> Unit,
    onCloneMyVoice: (String, Boolean) -> Unit,
    onTestVoice: () -> Unit,
    onStopSpeaking: () -> Unit
) {
    var apiKeyDraft by remember { mutableStateOf("") }
    var showApiKey by remember { mutableStateOf(false) }
    var cloneName by remember { mutableStateOf("My ARIA Voice") }
    var removeBgNoise by remember { mutableStateOf(true) }
    var showCloneStudio by remember { mutableStateOf(true) }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.RecordVoiceOver, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column {
                    Text("Voice & Cloning Studio", style = MaterialTheme.typography.titleMedium)
                    Text(
                        preferences.ttsEngine.displayName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Master toggle
            VoiceSwitchRow(
                title = "Speak voice responses",
                subtitle = "ARIA reads responses aloud after voice commands.",
                checked = preferences.speakVoiceResponses,
                onCheckedChange = onSetSpeakVoiceResponses,
                testTag = "switch_speak_voice"
            )

            // Engine selector
            Text("Voice Engine", style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TtsEngine.entries.forEach { engine ->
                    FilterChip(
                        selected = preferences.ttsEngine == engine,
                        onClick = { onSelectTtsEngine(engine) },
                        label = { Text(engine.shortLabel) },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("voice_engine_${engine.name.lowercase()}")
                    )
                }
            }
            Text(
                preferences.ttsEngine.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HorizontalDivider()

            // Engine-specific panel
            when (preferences.ttsEngine) {
                TtsEngine.DEVICE_ENHANCED -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Installed HD / HQ Voices", style = MaterialTheme.typography.labelLarge)
                        TextButton(onClick = onRefreshDeviceVoices) {
                            Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Refresh")
                        }
                    }
                    if (deviceVoices.isEmpty()) {
                        Text(
                            "Auto-selecting your device's best English voice.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = preferences.deviceVoiceId.isBlank(),
                                onClick = { onSelectDeviceVoice("") },
                                label = { Text("Auto (Best HQ)") },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            )
                            deviceVoices.forEach { v ->
                                FilterChip(
                                    selected = preferences.deviceVoiceId == v.id,
                                    onClick = { onSelectDeviceVoice(v.id) },
                                    label = { Text("${v.displayName} · ${v.badge}") },
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                )
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = onOpenAndroidTtsSettings,
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("Install Higher-Quality Android Voices")
                    }
                }

                TtsEngine.OPENAI_TTS -> {
                    val hasKey = savedAiKeys[AiProvider.OPENAI] == true
                    KeyStatusPill(
                        ok = hasKey,
                        okText = "Using your saved OpenAI API key",
                        missingText = "Add your OpenAI API key in AI Model & API Keys below"
                    )
                    Text("Studio Voice (gpt-4o-mini-tts / HD)", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VoiceConfig.OPENAI_VOICES.forEach { voice ->
                            FilterChip(
                                selected = preferences.openAiTtsVoice.equals(voice, ignoreCase = true),
                                onClick = { onSelectOpenAiVoice(voice) },
                                label = { Text(voice.replaceFirstChar { it.uppercase() }) },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            )
                        }
                    }
                }

                TtsEngine.GEMINI_TTS -> {
                    val hasKey = savedAiKeys[AiProvider.GEMINI_API_KEY] == true
                    KeyStatusPill(
                        ok = hasKey,
                        okText = "Using your saved Gemini API key",
                        missingText = "Add your Gemini API key in AI Model & API Keys below"
                    )
                    Text("Neural Voice (Gemini 2.5 Flash TTS)", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VoiceConfig.GEMINI_VOICES.forEach { voice ->
                            FilterChip(
                                selected = preferences.geminiTtsVoice.equals(voice, ignoreCase = true),
                                onClick = { onSelectGeminiVoice(voice) },
                                label = { Text(voice) },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            )
                        }
                    }
                }

                TtsEngine.ELEVENLABS -> {
                    KeyStatusPill(
                        ok = hasElevenLabsKey,
                        okText = "ElevenLabs API key saved (encrypted)",
                        missingText = "Enter your ElevenLabs API key to unlock studio voices & voice cloning"
                    )

                    OutlinedTextField(
                        value = apiKeyDraft,
                        onValueChange = { apiKeyDraft = it },
                        label = { Text(if (hasElevenLabsKey) "Replace ElevenLabs API key" else "ElevenLabs API key") },
                        singleLine = true,
                        visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showApiKey = !showApiKey }) {
                                Icon(
                                    if (showApiKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = "Toggle key visibility"
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("elevenlabs_key_input")
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = {
                                if (apiKeyDraft.isNotBlank()) {
                                    onSaveElevenLabsKey(apiKeyDraft)
                                    apiKeyDraft = ""
                                }
                            },
                            enabled = apiKeyDraft.isNotBlank(),
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text("Save Key")
                        }
                        if (hasElevenLabsKey) {
                            OutlinedButton(
                                onClick = onRefreshElevenLabsVoices,
                                enabled = !isLoadingElevenLabsVoices,
                                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                            ) {
                                if (isLoadingElevenLabsVoices) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                } else {
                                    Text("Load Voices")
                                }
                            }
                            IconButton(onClick = onClearElevenLabsKey) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Remove key", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }

                    // Active cloned/selected voice pill
                    if (preferences.elevenLabsVoiceName.isNotBlank() || preferences.elevenLabsVoiceId.isNotBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(
                                    "Active voice: ${preferences.elevenLabsVoiceName.ifBlank { preferences.elevenLabsVoiceId }}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }

                    if (elevenLabsVoices.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            elevenLabsVoices.forEach { v ->
                                FilterChip(
                                    selected = preferences.elevenLabsVoiceId == v.voiceId,
                                    onClick = { onSelectElevenLabsVoice(v) },
                                    label = {
                                        Text(if (v.isCloned) "★ ${v.name}" else v.name)
                                    },
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                )
                            }
                        }
                    }

                    // Model selection
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = preferences.elevenLabsModel == VoiceConfig.DEFAULT_ELEVENLABS_MODEL,
                            onClick = { onSetElevenLabsModel(VoiceConfig.DEFAULT_ELEVENLABS_MODEL) },
                            label = { Text("Multilingual v2 (Best Clone)") },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        )
                        FilterChip(
                            selected = preferences.elevenLabsModel == VoiceConfig.FAST_ELEVENLABS_MODEL,
                            onClick = { onSetElevenLabsModel(VoiceConfig.FAST_ELEVENLABS_MODEL) },
                            label = { Text("Flash v2.5 (Fast)") },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        )
                    }

                    // Fine-tuning sliders for clone similarity & expressiveness
                    Text("Clone Likeness & Expression", style = MaterialTheme.typography.labelLarge)
                    VoiceSliderRow(
                        label = "Similarity (how closely it matches your voice)",
                        value = preferences.elevenLabsSimilarity,
                        valueText = "${(preferences.elevenLabsSimilarity * 100).roundToInt()}%",
                        range = 0f..1f,
                        onValueChange = {
                            onSetElevenLabsTuning(
                                preferences.elevenLabsStability,
                                it,
                                preferences.elevenLabsStyle,
                                preferences.elevenLabsSpeakerBoost
                            )
                        }
                    )
                    VoiceSliderRow(
                        label = "Stability (higher = steadier, lower = expressive)",
                        value = preferences.elevenLabsStability,
                        valueText = "${(preferences.elevenLabsStability * 100).roundToInt()}%",
                        range = 0f..1f,
                        onValueChange = {
                            onSetElevenLabsTuning(
                                it,
                                preferences.elevenLabsSimilarity,
                                preferences.elevenLabsStyle,
                                preferences.elevenLabsSpeakerBoost
                            )
                        }
                    )
                    VoiceSliderRow(
                        label = "Style exaggeration (energy & warmth)",
                        value = preferences.elevenLabsStyle,
                        valueText = "${(preferences.elevenLabsStyle * 100).roundToInt()}%",
                        range = 0f..1f,
                        onValueChange = {
                            onSetElevenLabsTuning(
                                preferences.elevenLabsStability,
                                preferences.elevenLabsSimilarity,
                                it,
                                preferences.elevenLabsSpeakerBoost
                            )
                        }
                    )
                    VoiceSwitchRow(
                        title = "Speaker boost",
                        subtitle = "Sharpens clarity & vocal presence for cloned voices.",
                        checked = preferences.elevenLabsSpeakerBoost,
                        onCheckedChange = {
                            onSetElevenLabsTuning(
                                preferences.elevenLabsStability,
                                preferences.elevenLabsSimilarity,
                                preferences.elevenLabsStyle,
                                it
                            )
                        },
                        testTag = "switch_speaker_boost"
                    )

                    HorizontalDivider()

                    // Guided Multi-Take Voice Cloning Studio
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Clone Your Voice (Guided Studio)", style = MaterialTheme.typography.titleSmall)
                        }
                        TextButton(onClick = { showCloneStudio = !showCloneStudio }) {
                            Text(if (showCloneStudio) "Hide" else "Open")
                        }
                    }

                    AnimatedVisibility(visible = showCloneStudio) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    "For the closest voice clone: record 2–3 varied takes in a quiet room (10–20s each, 10–15 cm from mic) at your natural pace. Uncompressed WAV + automatic noise removal gives far better results than one short clip.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }

                            VoiceConfig.CLONE_PROMPTS.forEachIndexed { idx, prompt ->
                                val take = cloneSamples.firstOrNull { it.index == idx }
                                val isThisRecording = isRecordingSample && recordingTakeIndex == idx
                                val isThisPlaying = playingSampleIndex == idx

                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    tonalElevation = 1.dp,
                                    color = if (isThisRecording) {
                                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(prompt, style = MaterialTheme.typography.bodySmall)

                                        if (isThisRecording) {
                                            LinearProgressIndicator(
                                                progress = { liveSampleLevel.coerceIn(0.05f, 1f) },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(8.dp)
                                                    .clip(RoundedCornerShape(4.dp))
                                            )
                                            Text(
                                                "Recording… ${recordingElapsedMs / 1000}s (aim for 12–20s)",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.error
                                            )
                                        } else if (take != null) {
                                            val secs = (take.durationMs / 1000.0)
                                            val badgeColor = if (take.isGoodForCloning) AriaSuccess else MaterialTheme.colorScheme.error
                                            Text(
                                                String.format("Recorded %.1fs · %s", secs, take.qualityLabel),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Medium,
                                                color = badgeColor
                                            )
                                        }

                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            if (isThisRecording) {
                                                Button(
                                                    onClick = onStopRecordTake,
                                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                                ) {
                                                    Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("Stop")
                                                }
                                            } else {
                                                OutlinedButton(
                                                    onClick = { onStartRecordTake(idx) },
                                                    enabled = !isRecordingSample && !isCloningVoice,
                                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                                ) {
                                                    Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text(if (take == null) "Record Take ${idx + 1}" else "Re-record")
                                                }
                                            }

                                            if (take != null && !isThisRecording) {
                                                OutlinedButton(
                                                    onClick = {
                                                        if (isThisPlaying) onStopTakePlayback() else onPlayTake(take)
                                                    },
                                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                                ) {
                                                    Icon(
                                                        if (isThisPlaying) Icons.Default.Stop else Icons.Default.PlayCircle,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(Modifier.width(4.dp))
                                                    Text(if (isThisPlaying) "Stop" else "Play")
                                                }
                                                IconButton(onClick = { onDeleteTake(idx) }) {
                                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete take")
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = cloneName,
                                onValueChange = { cloneName = it },
                                label = { Text("Cloned voice name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            VoiceSwitchRow(
                                title = "Remove background noise",
                                subtitle = "Recommended — strips room hum & fan noise during cloning.",
                                checked = removeBgNoise,
                                onCheckedChange = { removeBgNoise = it },
                                testTag = "switch_clone_denoise"
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = { onCloneMyVoice(cloneName, removeBgNoise) },
                                    enabled = !isCloningVoice && !isRecordingSample && cloneSamples.isNotEmpty() && hasElevenLabsKey,
                                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("clone_voice_button")
                                ) {
                                    if (isCloningVoice) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text("Cloning…")
                                    } else {
                                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Clone My Voice (${cloneSamples.size})")
                                    }
                                }
                                if (cloneSamples.isNotEmpty()) {
                                    OutlinedButton(
                                        onClick = onClearAllTakes,
                                        enabled = !isCloningVoice && !isRecordingSample,
                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                    ) {
                                        Text("Clear")
                                    }
                                }
                            }
                        }
                    }

                    if (!voiceCloneStatus.isNullOrBlank()) {
                        Text(
                            voiceCloneStatus,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            HorizontalDivider()

            // Universal speed & pitch tuning
            VoiceSliderRow(
                label = "Speaking speed",
                value = preferences.speechRate,
                valueText = String.format("%.2fx", preferences.speechRate),
                range = 0.75f..1.35f,
                onValueChange = onSetSpeechRate
            )
            if (preferences.ttsEngine == TtsEngine.DEVICE_ENHANCED) {
                VoiceSliderRow(
                    label = "Voice pitch (on-device)",
                    value = preferences.speechPitch,
                    valueText = String.format("%.2f", preferences.speechPitch),
                    range = 0.80f..1.25f,
                    onValueChange = onSetSpeechPitch
                )
            }

            VoiceSwitchRow(
                title = "Natural speech cleanup",
                subtitle = "Strips markdown, bullets, raw URLs & symbols before speaking.",
                checked = preferences.naturalSpeechCleanup,
                onCheckedChange = onSetNaturalSpeechCleanup,
                testTag = "switch_speech_cleanup"
            )
            if (preferences.ttsEngine != TtsEngine.DEVICE_ENHANCED) {
                VoiceSwitchRow(
                    title = "Fallback to on-device voice",
                    subtitle = "Keeps ARIA talking even if offline or out of API credits.",
                    checked = preferences.ttsFallbackToDevice,
                    onCheckedChange = onSetFallbackToDevice,
                    testTag = "switch_tts_fallback"
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = onTestVoice,
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("test_voice_button")
                ) {
                    Icon(Icons.Default.PlayCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Test Voice")
                }
                if (isSpeaking) {
                    OutlinedButton(
                        onClick = onStopSpeaking,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Stop")
                    }
                }
            }
        }
    }
}

@Composable
private fun KeyStatusPill(ok: Boolean, okText: String, missingText: String) {
    Surface(
        color = if (ok) AriaSuccessContainer else MaterialTheme.colorScheme.secondaryContainer,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(
                if (ok) okText else missingText,
                style = MaterialTheme.typography.bodySmall,
                color = if (ok) AriaSuccess else MaterialTheme.colorScheme.onSecondaryContainer,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun VoiceSliderRow(
    label: String,
    value: Float,
    valueText: String,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
            Text(valueText, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun VoiceSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
