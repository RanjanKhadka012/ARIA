package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.ai.AiProvider
import com.example.ai.AiRuntimeConfig
import com.example.data.preferences.AriaPreferences
import com.example.ui.icons.CloudQueue
import com.example.ui.icons.OpenInNew
import com.example.ui.icons.Psychology
import com.example.ui.icons.Sync
import com.example.ui.icons.Visibility
import com.example.ui.icons.VisibilityOff
import com.example.ui.theme.AriaSuccess
import com.example.ui.theme.AriaSuccessContainer

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsAiModelCard(
    preferences: AriaPreferences,
    savedAiKeys: Map<AiProvider, Boolean>,
    testStatus: String?,
    onSelectProvider: (AiProvider) -> Unit,
    onSaveProviderConfig: (provider: AiProvider, apiKey: String?, baseUrl: String?, model: String?) -> Unit,
    onClearApiKey: (AiProvider) -> Unit,
    onTestProvider: (provider: AiProvider, draftKey: String, draftBaseUrl: String, draftModel: String) -> Unit,
    onSetUseHostedFallback: (Boolean) -> Unit,
    onSetNotifyOnFallback: (Boolean) -> Unit
) {
    val active = preferences.aiProvider

    var keyDraft by remember(active) { mutableStateOf("") }
    var keyVisible by remember(active) { mutableStateOf(false) }

    var baseUrlDraft by remember(active) {
        mutableStateOf(
            when (active) {
                AiProvider.OPENAI -> preferences.openAiBaseUrl
                AiProvider.OLLAMA -> preferences.ollamaBaseUrl
                AiProvider.CUSTOM_SERVER -> preferences.selfHostedLlmUrl
                else -> ""
            }
        )
    }
    var modelDraft by remember(active) {
        mutableStateOf(
            when (active) {
                AiProvider.GEMINI_API_KEY -> preferences.geminiApiModel
                AiProvider.OPENAI -> preferences.openAiModel
                AiProvider.OLLAMA -> preferences.ollamaModel
                else -> ""
            }
        )
    }

    LaunchedEffect(preferences.openAiBaseUrl, preferences.ollamaBaseUrl, preferences.selfHostedLlmUrl, active) {
        baseUrlDraft = when (active) {
            AiProvider.OPENAI -> preferences.openAiBaseUrl
            AiProvider.OLLAMA -> preferences.ollamaBaseUrl
            AiProvider.CUSTOM_SERVER -> preferences.selfHostedLlmUrl
            else -> ""
        }
    }
    LaunchedEffect(preferences.geminiApiModel, preferences.openAiModel, preferences.ollamaModel, active) {
        modelDraft = when (active) {
            AiProvider.GEMINI_API_KEY -> preferences.geminiApiModel
            AiProvider.OPENAI -> preferences.openAiModel
            AiProvider.OLLAMA -> preferences.ollamaModel
            else -> ""
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Psychology, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("AI Model & API Keys", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }

            Text(
                text = "Choose built-in Gemini (no key needed), or bring your own Gemini API key, ChatGPT / OpenAI-compatible key, or locally hosted Ollama.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                AiProvider.entries.forEach { provider ->
                    FilterChip(
                        selected = active == provider,
                        onClick = { onSelectProvider(provider) },
                        label = { Text(provider.shortLabel) },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("ai_provider_chip_${provider.name.lowercase()}")
                    )
                }
            }

            when (active) {
                AiProvider.HOSTED_GEMINI -> {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.CloudQueue, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text("Hosted Gemini via Firebase AI Logic", style = MaterialTheme.typography.labelLarge)
                                Text(
                                    text = "Primary: gemini-4-hydrogen · Failover: gemini-3.5-flash-lite · No API key required.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                AiProvider.GEMINI_API_KEY,
                AiProvider.OPENAI,
                AiProvider.OLLAMA -> {
                    val hasSavedKey = savedAiKeys[active] == true
                    val keyLabel = when (active) {
                        AiProvider.GEMINI_API_KEY -> "Gemini API Key"
                        AiProvider.OPENAI -> "OpenAI / Compatible API Key"
                        AiProvider.OLLAMA -> "Ollama Bearer Token (optional)"
                        else -> "API Key"
                    }
                    val keyPlaceholder = when (active) {
                        AiProvider.GEMINI_API_KEY -> "AIza..."
                        AiProvider.OPENAI -> "sk-..."
                        AiProvider.OLLAMA -> "Leave blank for local Ollama"
                        else -> ""
                    }

                    if (hasSavedKey) {
                        Surface(
                            color = AriaSuccessContainer,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Lock, contentDescription = null, tint = AriaSuccess, modifier = Modifier.size(16.dp))
                                    Text(
                                        text = "Key encrypted in Android Keystore",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = AriaSuccess
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        keyDraft = ""
                                        onClearApiKey(active)
                                    },
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("ai_clear_key_button")
                                ) {
                                    Text("Clear", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }

                    if (active == AiProvider.OPENAI || active == AiProvider.OLLAMA) {
                        OutlinedTextField(
                            value = baseUrlDraft,
                            onValueChange = { baseUrlDraft = it },
                            label = {
                                Text(if (active == AiProvider.OPENAI) "API Base URL" else "Ollama Server URL")
                            },
                            placeholder = {
                                Text(
                                    if (active == AiProvider.OPENAI) AiRuntimeConfig.DEFAULT_OPENAI_BASE_URL
                                    else "http://10.0.2.2:11434 or https://ollama.yourdomain.com"
                                )
                            },
                            supportingText = {
                                if (active == AiProvider.OLLAMA) {
                                    Text("Local http:// works for localhost, 127.0.0.1, or 10.0.2.2. Use https:// for remote servers.")
                                } else {
                                    Text("Works with OpenAI, OpenRouter, Groq, DeepSeek, or LM Studio endpoints.")
                                }
                            },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ai_base_url_input")
                        )
                    }

                    OutlinedTextField(
                        value = modelDraft,
                        onValueChange = { modelDraft = it },
                        label = { Text("Model Name") },
                        placeholder = {
                            Text(
                                when (active) {
                                    AiProvider.GEMINI_API_KEY -> AiRuntimeConfig.DEFAULT_GEMINI_API_MODEL
                                    AiProvider.OPENAI -> AiRuntimeConfig.DEFAULT_OPENAI_MODEL
                                    AiProvider.OLLAMA -> AiRuntimeConfig.DEFAULT_OLLAMA_MODEL
                                    else -> ""
                                }
                            )
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_model_input")
                    )

                    OutlinedTextField(
                        value = keyDraft,
                        onValueChange = { keyDraft = it },
                        label = { Text(keyLabel) },
                        placeholder = {
                            Text(if (hasSavedKey) "Enter new key to replace saved key" else keyPlaceholder)
                        },
                        singleLine = true,
                        visualTransformation = if (keyVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(
                                onClick = { keyVisible = !keyVisible },
                                modifier = Modifier.testTag("ai_key_visibility_toggle")
                            ) {
                                Icon(
                                    imageVector = if (keyVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (keyVisible) "Hide API key" else "Show API key"
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_api_key_input")
                    )
                }

                AiProvider.CUSTOM_SERVER -> {
                    OutlinedTextField(
                        value = baseUrlDraft,
                        onValueChange = { baseUrlDraft = it },
                        label = { Text("Self-Hosted ARIA Server URL") },
                        placeholder = { Text("https://llm.yourdomain.com") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("self_hosted_url_input")
                    )
                }
            }

            if (active != AiProvider.HOSTED_GEMINI) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            onSaveProviderConfig(
                                active,
                                keyDraft.takeIf { it.isNotBlank() },
                                baseUrlDraft,
                                modelDraft
                            )
                            keyDraft = ""
                        },
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("save_ai_config_button")
                    ) {
                        Text("Save")
                    }
                    Button(
                        onClick = {
                            onSaveProviderConfig(
                                active,
                                keyDraft.takeIf { it.isNotBlank() },
                                baseUrlDraft,
                                modelDraft
                            )
                            onTestProvider(active, keyDraft, baseUrlDraft, modelDraft)
                            keyDraft = ""
                        },
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("test_ai_provider_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Test")
                    }
                }
            }

            if (!testStatus.isNullOrBlank()) {
                Text(
                    text = testStatus,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (testStatus.startsWith("✕")) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
            }

            HorizontalDivider()

            ToggleRowCompact(
                title = "Use hosted AI fallback",
                subtitle = "Fall back to built-in Gemini if your selected provider or local server fails.",
                checked = preferences.useHostedFallback,
                onCheckedChange = onSetUseHostedFallback,
                testTag = "switch_hosted_fallback"
            )
            ToggleRowCompact(
                title = "Notify when fallback is used",
                subtitle = "Show a banner in Chat when ARIA switches to built-in Gemini.",
                checked = preferences.notifyOnFallback,
                onCheckedChange = onSetNotifyOnFallback,
                testTag = "switch_notify_fallback"
            )
        }
    }
}

@Composable
fun SettingsContactsDirectoryCard(
    savedContactsCount: Int,
    isSyncingContacts: Boolean,
    onSyncContactsNow: () -> Unit
) {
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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Email Contacts & Directory", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            Text(
                text = "When you say \"email Alina\", ARIA checks your sent-mail history, Google Contacts, and organization directory. Unique prior recipients match automatically (even with typos); new or ambiguous names ask you to clarify.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$savedContactsCount remembered contact${if (savedContactsCount == 1) "" else "s"}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                OutlinedButton(
                    onClick = onSyncContactsNow,
                    enabled = !isSyncingContacts,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("settings_sync_contacts_button")
                ) {
                    if (isSyncingContacts) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(if (isSyncingContacts) "Syncing..." else "Sync now")
                }
            }
        }
    }
}

@Composable
fun SettingsUpdatesCard(
    currentVersionLabel: String,
    preferences: AriaPreferences,
    isCheckingUpdate: Boolean,
    updateStatus: String?,
    onSetAutoCheckUpdates: (Boolean) -> Unit,
    onSaveUpdateFeedUrl: (String) -> Unit,
    onCheckForUpdatesNow: (String) -> Unit
) {
    var feedUrlDraft by remember { mutableStateOf(preferences.updateFeedUrl) }
    LaunchedEffect(preferences.updateFeedUrl) {
        feedUrlDraft = preferences.updateFeedUrl
    }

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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("App Updates", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Installed version", style = MaterialTheme.typography.bodyMedium)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = AriaSuccess, modifier = Modifier.size(16.dp))
                    Text(currentVersionLabel, style = MaterialTheme.typography.labelLarge, color = AriaSuccess)
                }
            }

            ToggleRowCompact(
                title = "Prompt when an update is available",
                subtitle = "Automatically check Google Play (and your release feed if set) on startup.",
                checked = preferences.autoCheckUpdates,
                onCheckedChange = onSetAutoCheckUpdates,
                testTag = "switch_auto_check_updates"
            )

            OutlinedTextField(
                value = feedUrlDraft,
                onValueChange = { feedUrlDraft = it },
                label = { Text("Release Feed URL (optional)") },
                placeholder = { Text("https://api.github.com/repos/you/aria/releases/latest") },
                supportingText = {
                    Text("Supports GitHub Releases API or any HTTPS JSON with versionCode / tag_name & url.")
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_update_feed_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { onSaveUpdateFeedUrl(feedUrlDraft) },
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("settings_save_update_feed_button")
                ) {
                    Text("Save URL")
                }
                Button(
                    onClick = { onCheckForUpdatesNow(feedUrlDraft) },
                    enabled = !isCheckingUpdate,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("settings_check_updates_button")
                ) {
                    if (isCheckingUpdate) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(if (isCheckingUpdate) "Checking..." else "Check now")
                }
            }

            if (!updateStatus.isNullOrBlank()) {
                Text(
                    text = updateStatus,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun ToggleRowCompact(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
