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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import com.example.ui.icons.Apps
import com.example.ui.icons.Bolt
import com.example.ui.icons.CalendarMonth
import com.example.ui.icons.CloudQueue
import com.example.ui.icons.DeleteForever
import com.example.ui.icons.Layers
import com.example.ui.icons.OpenInNew
import com.example.ui.icons.Palette
import com.example.ui.icons.Psychology
import com.example.ui.icons.RecordVoiceOver
import com.example.ui.icons.School
import com.example.ui.icons.Shield
import com.example.ui.icons.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ai.AiProvider
import com.example.data.preferences.AriaPreferences
import com.example.ui.components.SettingsAiModelCard
import com.example.ui.components.SettingsBriefingsCard
import com.example.ui.components.SettingsContactsDirectoryCard
import com.example.ui.components.SettingsUpdatesCard
import com.example.ui.components.SettingsVoiceCard
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.AriaSuccess
import com.example.ui.theme.AriaSuccessContainer
import com.example.util.DateTimeUtils
import com.example.voice.DeviceVoiceOption
import com.example.voice.ElevenLabsVoice
import com.example.voice.TtsEngine
import com.example.voice.VoiceSampleTake

@Composable
fun SettingsScreen(
    preferences: AriaPreferences,
    selfHostedTestStatus: String?,
    savedAiKeys: Map<AiProvider, Boolean> = emptyMap(),
    savedEmailContactsCount: Int = 0,
    isSyncingContacts: Boolean = false,
    currentVersionLabel: String = "v1.0 (build 1)",
    isCheckingUpdate: Boolean = false,
    updateCheckStatus: String? = null,
    hasOverlayPermission: Boolean,
    overlayRunning: Boolean,
    isSyncingCanvas: Boolean,
    isSyncingGoogleCalendar: Boolean,
    connectedAccountsCount: Int,
    onAddGoogleAccount: () -> Unit,
    onOpenAppsHub: () -> Unit,
    onSetThemeMode: (AppThemeMode) -> Unit,
    onSetSpeakVoiceResponses: (Boolean) -> Unit,
    onTestVoice: () -> Unit,
    onSetVisualNotifications: (Boolean) -> Unit,
    onSetAudibleAlerts: (Boolean) -> Unit,
    onSetMorningDailySummary: (Boolean) -> Unit,
    onSetMorningBriefingTime: (String) -> Unit = {},
    onSetEveningDailySummary: (Boolean) -> Unit = {},
    onSetEveningBriefingTime: (String) -> Unit = {},
    onSetSpeakBriefings: (Boolean) -> Unit = {},
    onConnectGoogleCalendar: () -> Unit,
    onSyncGoogleCalendar: () -> Unit,
    onDisconnectGoogleCalendar: () -> Unit,
    onRequestConnectCalendar: () -> Unit,
    onRequestDisconnectCalendar: () -> Unit,
    onOpenGoogleCalendar: () -> Unit,
    onOpenGmail: () -> Unit,
    onSyncContactsNow: () -> Unit = {},
    onConnectCanvas: () -> Unit,
    onSyncCanvas: () -> Unit,
    onDisconnectCanvas: () -> Unit,
    onSetCanvasBgSync: (Boolean) -> Unit,
    onSetOverlayBubbleEnabled: (Boolean) -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onRequestAddQuickTile: () -> Unit,
    onOpenAssistantSettings: () -> Unit,
    onSelectAiProvider: (AiProvider) -> Unit = {},
    onSaveAiProviderConfig: (AiProvider, String?, String?, String?) -> Unit = { _, _, _, _ -> },
    onClearAiApiKey: (AiProvider) -> Unit = {},
    onTestAiProvider: (AiProvider, String, String, String) -> Unit = { _, _, _, _ -> },
    onSetUseHostedFallback: (Boolean) -> Unit,
    onSetNotifyOnFallback: (Boolean) -> Unit,
    onSetAutoCheckUpdates: (Boolean) -> Unit = {},
    onSaveUpdateFeedUrl: (String) -> Unit = {},
    onCheckForUpdatesNow: (String) -> Unit = {},
    onRequestClearHistory: () -> Unit,
    deviceVoices: List<DeviceVoiceOption> = emptyList(),
    isSpeaking: Boolean = false,
    hasElevenLabsKey: Boolean = false,
    elevenLabsVoices: List<ElevenLabsVoice> = emptyList(),
    isLoadingElevenLabsVoices: Boolean = false,
    isCloningVoice: Boolean = false,
    voiceCloneStatus: String? = null,
    cloneSamples: List<VoiceSampleTake> = emptyList(),
    isRecordingSample: Boolean = false,
    recordingTakeIndex: Int = -1,
    liveSampleLevel: Float = 0f,
    recordingElapsedMs: Long = 0L,
    playingSampleIndex: Int = -1,
    onSetNaturalSpeechCleanup: (Boolean) -> Unit = {},
    onSetTtsFallbackToDevice: (Boolean) -> Unit = {},
    onSelectTtsEngine: (TtsEngine) -> Unit = {},
    onSelectDeviceVoice: (String) -> Unit = {},
    onRefreshDeviceVoices: () -> Unit = {},
    onOpenAndroidTtsSettings: () -> Unit = {},
    onSetSpeechRate: (Float) -> Unit = {},
    onSetSpeechPitch: (Float) -> Unit = {},
    onSelectOpenAiVoice: (String) -> Unit = {},
    onSelectGeminiVoice: (String) -> Unit = {},
    onSaveElevenLabsKey: (String) -> Unit = {},
    onClearElevenLabsKey: () -> Unit = {},
    onRefreshElevenLabsVoices: () -> Unit = {},
    onSelectElevenLabsVoice: (ElevenLabsVoice) -> Unit = {},
    onSetElevenLabsModel: (String) -> Unit = {},
    onSetElevenLabsTuning: (Float, Float, Float, Boolean) -> Unit = { _, _, _, _ -> },
    onStartRecordTake: (Int) -> Unit = {},
    onStopRecordTake: () -> Unit = {},
    onPlayTake: (VoiceSampleTake) -> Unit = {},
    onStopTakePlayback: () -> Unit = {},
    onDeleteTake: (Int) -> Unit = {},
    onClearAllTakes: () -> Unit = {},
    onCloneMyVoice: (String, Boolean) -> Unit = { _, _ -> },
    onStopSpeaking: () -> Unit = {}
) {

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineSmall)
                Text(
                    stringResource(R.string.settings_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 1. General
        item {
            SettingsSectionCard(
                title = "General",
                icon = Icons.Default.Palette
            ) {
                Text("Appearance", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppThemeMode.entries.forEach { mode ->
                        val label = when (mode) {
                            AppThemeMode.SYSTEM -> "System"
                            AppThemeMode.LIGHT -> "Light"
                            AppThemeMode.DARK -> "Dark"
                        }
                        FilterChip(
                            selected = preferences.themeMode == mode,
                            onClick = { onSetThemeMode(mode) },
                            label = { Text(label) },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("theme_chip_${mode.name.lowercase()}")
                        )
                    }
                }

                HorizontalDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "Confirm before sensitive actions",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Always required before sending emails or deleting schedule items.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        color = AriaSuccessContainer,
                        shape = MaterialTheme.shapes.extraSmall
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Default.Lock,
                                contentDescription = "Locked on",
                                tint = AriaSuccess,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Always On",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = AriaSuccess
                            )
                        }
                    }
                }
            }
        }

        // 2. Voice & Cloning Studio
        item {
            SettingsVoiceCard(
                preferences = preferences,
                savedAiKeys = savedAiKeys,
                deviceVoices = deviceVoices,
                isSpeaking = isSpeaking,
                hasElevenLabsKey = hasElevenLabsKey,
                elevenLabsVoices = elevenLabsVoices,
                isLoadingElevenLabsVoices = isLoadingElevenLabsVoices,
                isCloningVoice = isCloningVoice,
                voiceCloneStatus = voiceCloneStatus,
                cloneSamples = cloneSamples,
                isRecordingSample = isRecordingSample,
                recordingTakeIndex = recordingTakeIndex,
                liveSampleLevel = liveSampleLevel,
                recordingElapsedMs = recordingElapsedMs,
                playingSampleIndex = playingSampleIndex,
                onSetSpeakVoiceResponses = onSetSpeakVoiceResponses,
                onSetNaturalSpeechCleanup = onSetNaturalSpeechCleanup,
                onSetFallbackToDevice = onSetTtsFallbackToDevice,
                onSelectTtsEngine = onSelectTtsEngine,
                onSelectDeviceVoice = onSelectDeviceVoice,
                onRefreshDeviceVoices = onRefreshDeviceVoices,
                onOpenAndroidTtsSettings = onOpenAndroidTtsSettings,
                onSetSpeechRate = onSetSpeechRate,
                onSetSpeechPitch = onSetSpeechPitch,
                onSelectOpenAiVoice = onSelectOpenAiVoice,
                onSelectGeminiVoice = onSelectGeminiVoice,
                onSaveElevenLabsKey = onSaveElevenLabsKey,
                onClearElevenLabsKey = onClearElevenLabsKey,
                onRefreshElevenLabsVoices = onRefreshElevenLabsVoices,
                onSelectElevenLabsVoice = onSelectElevenLabsVoice,
                onSetElevenLabsModel = onSetElevenLabsModel,
                onSetElevenLabsTuning = onSetElevenLabsTuning,
                onStartRecordTake = onStartRecordTake,
                onStopRecordTake = onStopRecordTake,
                onPlayTake = onPlayTake,
                onStopTakePlayback = onStopTakePlayback,
                onDeleteTake = onDeleteTake,
                onClearAllTakes = onClearAllTakes,
                onCloneMyVoice = onCloneMyVoice,
                onTestVoice = onTestVoice,
                onStopSpeaking = onStopSpeaking
            )
        }

        // 3. Notifications
        item {
            SettingsSectionCard(
                title = "Notifications",
                icon = Icons.Default.Notifications
            ) {
                SettingsSwitchRow(
                    title = "Visual alerts",
                    subtitle = "Show notification banners when reminders trigger.",
                    checked = preferences.visualNotifications,
                    onCheckedChange = onSetVisualNotifications,
                    testTag = "switch_visual_notifications"
                )
                SettingsSwitchRow(
                    title = "Audible alerts",
                    subtitle = "Play notification sound for scheduled reminders.",
                    checked = preferences.audibleAlerts,
                    onCheckedChange = onSetAudibleAlerts,
                    testTag = "switch_audible_alerts"
                )
                SettingsSwitchRow(
                    title = "Morning daily summary",
                    subtitle = "Highlight your daily schedule & pending tasks.",
                    checked = preferences.morningDailySummary,
                    onCheckedChange = onSetMorningDailySummary,
                    testTag = "switch_morning_summary"
                )
            }
        }

        // 4. Integrations
        item {
            SettingsSectionCard(
                title = "Integrations",
                icon = Icons.Default.Sync
            ) {
                // Multi-Account Google & Per-App Default Selector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Default.AccountCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text("Google Accounts & App Defaults", style = MaterialTheme.typography.titleSmall)
                        }
                        Text(
                            text = if (connectedAccountsCount == 0) {
                                "Connect multiple Gmail accounts and pick defaults for Gmail, Calendar, Docs, Sheets, YouTube & YouTube Music."
                            } else {
                                "$connectedAccountsCount Gmail account(s) connected. Configure per-app defaults & browse workspace apps."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onAddGoogleAccount,
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("settings_add_google_account_button")
                    ) {
                        Text("Add Account")
                    }
                    OutlinedButton(
                        onClick = onOpenAppsHub,
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("settings_open_apps_hub_button")
                    ) {
                        Icon(Icons.Default.Apps, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Manage Apps")
                    }
                }

                HorizontalDivider()

                // Google Calendar OAuth Integration
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Default.CalendarMonth,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text("Google Calendar (OAuth)", style = MaterialTheme.typography.titleSmall)
                        }
                        Text(
                            text = if (preferences.googleCalendarConnected) {
                                val syncLabel = if (preferences.googleCalendarLastSyncMillis > 0L) {
                                    " · Last synced ${DateTimeUtils.formatTimestamp(preferences.googleCalendarLastSyncMillis)}"
                                } else ""
                                "Connected (${preferences.googleCalendarAccount.ifBlank { "Primary" }})$syncLabel"
                            } else {
                                "Connect directly to your Google Calendar account to read, create, and update events."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (!preferences.googleCalendarConnected) {
                        Button(
                            onClick = onConnectGoogleCalendar,
                            enabled = !isSyncingGoogleCalendar,
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("settings_connect_google_calendar_button")
                        ) {
                            Text(if (isSyncingGoogleCalendar) "Connecting..." else "Connect")
                        }
                    }
                }

                if (preferences.googleCalendarConnected) {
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
                                .testTag("settings_sync_google_calendar_button")
                        ) {
                            Text(if (isSyncingGoogleCalendar) "Syncing..." else "Sync now")
                        }
                        OutlinedButton(
                            onClick = onDisconnectGoogleCalendar,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("settings_disconnect_google_calendar_button")
                        ) {
                            Text("Disconnect", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }

                HorizontalDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text("Device Calendar Sync", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = if (preferences.deviceCalendarConnected) {
                                "Connected — reading and syncing events with your device calendar."
                            } else {
                                "Disconnected — using local ARIA schedule only."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (preferences.deviceCalendarConnected) {
                        OutlinedButton(
                            onClick = onRequestDisconnectCalendar,
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("settings_disconnect_calendar_button")
                        ) {
                            Text("Disconnect", color = MaterialTheme.colorScheme.error)
                        }
                    } else {
                        Button(
                            onClick = onRequestConnectCalendar,
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("settings_connect_calendar_button")
                        ) {
                            Text("Connect")
                        }
                    }
                }

                HorizontalDivider()

                // Canvas LMS Integration
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Default.School,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text("Canvas LMS", style = MaterialTheme.typography.titleSmall)
                        }
                        Text(
                            text = if (preferences.canvasConnected) {
                                val syncLabel = if (preferences.canvasLastSyncMillis > 0L) {
                                    " · Last synced ${DateTimeUtils.formatTimestamp(preferences.canvasLastSyncMillis)}"
                                } else ""
                                "Connected as ${preferences.canvasUserName.ifBlank { "Student" }}$syncLabel"
                            } else {
                                "Connect with a Canvas Personal Access Token to check upcoming assignments."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (!preferences.canvasConnected) {
                        Button(
                            onClick = onConnectCanvas,
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("settings_connect_canvas_button")
                        ) {
                            Text("Connect")
                        }
                    }
                }

                if (preferences.canvasConnected) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onSyncCanvas,
                            enabled = !isSyncingCanvas,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("settings_sync_canvas_button")
                        ) {
                            Text(if (isSyncingCanvas) "Syncing..." else "Sync now")
                        }
                        OutlinedButton(
                            onClick = onDisconnectCanvas,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("settings_disconnect_canvas_button")
                        ) {
                            Text("Disconnect", color = MaterialTheme.colorScheme.error)
                        }
                    }

                    SettingsSwitchRow(
                        title = "Background assignment sync",
                        subtitle = "Periodically sync Canvas and alert when assignments are due soon.",
                        checked = preferences.canvasBgSyncEnabled,
                        onCheckedChange = onSetCanvasBgSync,
                        testTag = "switch_canvas_bg_sync"
                    )
                }

                HorizontalDivider()

                Text("Quick App Launchers", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onOpenGoogleCalendar,
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("settings_open_calendar_button")
                    ) {
                        Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Calendar")
                    }
                    OutlinedButton(
                        onClick = onOpenGmail,
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("settings_open_gmail_button")
                    ) {
                        Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Gmail")
                    }
                }
                Text(
                    text = "Supported voice app targets: Chrome, Google Calendar, Gmail, Google Docs, Google Sheets, Google Drive, YouTube, YouTube Music, Maps, Clock, Calculator, Contacts, Settings.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 4B. Background, Overlay & Activation Shortcuts
        item {
            SettingsSectionCard(
                title = "Background, Overlay & Shortcuts",
                icon = Icons.Default.Layers
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text("Display over other apps", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = if (hasOverlayPermission) {
                                "Permission granted — floating ARIA bubble can appear over other apps."
                            } else {
                                "Required to float the quick-launch ARIA orb over other apps."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = onRequestOverlayPermission,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("settings_overlay_permission_button")
                    ) {
                        Text(if (hasOverlayPermission) "Manage" else "Grant")
                    }
                }

                SettingsSwitchRow(
                    title = "Floating ARIA bubble (Background)",
                    subtitle = if (overlayRunning) {
                        "Active — running in background for instant voice & Canvas access."
                    } else {
                        "Run ARIA in the background with a draggable bubble & persistent notification."
                    },
                    checked = preferences.overlayBubbleEnabled || overlayRunning,
                    onCheckedChange = onSetOverlayBubbleEnabled,
                    testTag = "switch_overlay_bubble"
                )

                HorizontalDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onRequestAddQuickTile,
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("settings_add_tile_button")
                    ) {
                        Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Quick Tile")
                    }
                    OutlinedButton(
                        onClick = onOpenAssistantSettings,
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("settings_assistant_role_button")
                    ) {
                        Text("Default Assistant")
                    }
                }

                Text(
                    text = "Shortcut note: Android reserves double-click power button at the OS level (for Camera/Wallet). Setting ARIA as Default Digital Assistant lets you launch ARIA via long-press Power button or corner swipe, alongside the Quick Settings Tile and launcher icon shortcuts.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 4B. Scheduled Briefings & Home-Screen Widget
        item {
            SettingsBriefingsCard(
                preferences = preferences,
                onToggleMorning = onSetMorningDailySummary,
                onSelectMorningTime = onSetMorningBriefingTime,
                onToggleEvening = onSetEveningDailySummary,
                onSelectEveningTime = onSetEveningBriefingTime,
                onToggleSpeakBriefings = onSetSpeakBriefings
            )
        }

        // 4C. Email Contacts & Organization Directory
        item {
            SettingsContactsDirectoryCard(
                savedContactsCount = savedEmailContactsCount,
                isSyncingContacts = isSyncingContacts,
                onSyncContactsNow = onSyncContactsNow
            )
        }

        // 5. AI Model & API Keys (Built-in Gemini, Gemini API, ChatGPT/OpenAI, Ollama, Custom Server)
        item {
            SettingsAiModelCard(
                preferences = preferences,
                savedAiKeys = savedAiKeys,
                testStatus = selfHostedTestStatus,
                onSelectProvider = onSelectAiProvider,
                onSaveProviderConfig = onSaveAiProviderConfig,
                onClearApiKey = onClearAiApiKey,
                onTestProvider = onTestAiProvider,
                onSetUseHostedFallback = onSetUseHostedFallback,
                onSetNotifyOnFallback = onSetNotifyOnFallback
            )
        }

        // 5B. App Updates
        item {
            SettingsUpdatesCard(
                currentVersionLabel = currentVersionLabel,
                preferences = preferences,
                isCheckingUpdate = isCheckingUpdate,
                updateStatus = updateCheckStatus,
                onSetAutoCheckUpdates = onSetAutoCheckUpdates,
                onSaveUpdateFeedUrl = onSaveUpdateFeedUrl,
                onCheckForUpdatesNow = onCheckForUpdatesNow
            )
        }

        // 6. Privacy
        item {
            SettingsSectionCard(
                title = "Privacy",
                icon = Icons.Default.Shield
            ) {
                PrivacyBulletRow("Stored on-device (Room + Keystore):", "Tasks, reminders, local schedule, contact hints, preferences, action history, and encrypted API keys.")
                PrivacyBulletRow("Not stored by ARIA:", "Email message bodies, inbox contents, or unencrypted API keys / OAuth tokens.")

                HorizontalDivider()

                OutlinedButton(
                    onClick = onRequestClearHistory,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("settings_clear_history_button")
                ) {
                    Icon(
                        Icons.Default.DeleteForever,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Clear action history", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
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
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            content()
        }
    }
}

@Composable
private fun SettingsSwitchRow(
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

@Composable
private fun PrivacyBulletRow(label: String, detail: String) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            Icons.Default.CheckCircle,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(16.dp)
        )
        Column {
            Text(label, style = MaterialTheme.typography.labelLarge)
            Text(
                detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
