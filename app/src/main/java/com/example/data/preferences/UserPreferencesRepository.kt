package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ai.AiProvider
import com.example.ai.AiRuntimeConfig
import com.example.data.local.AriaGoogleApp
import com.example.ui.theme.AppThemeMode
import com.example.voice.TtsEngine
import com.example.voice.VoiceConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.ariaDataStore: DataStore<Preferences> by preferencesDataStore(name = "aria_preferences")

data class AriaPreferences(
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val speakVoiceResponses: Boolean = true,
    val visualNotifications: Boolean = true,
    val audibleAlerts: Boolean = true,
    val morningDailySummary: Boolean = false,
    val morningBriefingTime24h: String = "08:00",
    val eveningDailySummary: Boolean = false,
    val eveningBriefingTime24h: String = "20:00",
    val speakBriefings: Boolean = true,
    val activeGoogleAccountEmail: String = "",
    val deviceCalendarConnected: Boolean = false,
    val googleCalendarConnected: Boolean = false,
    val googleCalendarAccount: String = "",
    val googleCalendarLastSyncMillis: Long = 0L,
    val defaultAccountsByApp: Map<AriaGoogleApp, String> = emptyMap(),
    val aiProvider: AiProvider = AiProvider.HOSTED_GEMINI,
    val geminiApiModel: String = AiRuntimeConfig.DEFAULT_GEMINI_API_MODEL,
    val openAiBaseUrl: String = AiRuntimeConfig.DEFAULT_OPENAI_BASE_URL,
    val openAiModel: String = AiRuntimeConfig.DEFAULT_OPENAI_MODEL,
    val ollamaBaseUrl: String = "",
    val ollamaModel: String = AiRuntimeConfig.DEFAULT_OLLAMA_MODEL,
    val selfHostedLlmUrl: String = "",
    val useHostedFallback: Boolean = true,
    val notifyOnFallback: Boolean = true,
    val overlayBubbleEnabled: Boolean = false,
    val canvasConnected: Boolean = false,
    val canvasUserName: String = "",
    val canvasLastSyncMillis: Long = 0L,
    val canvasBgSyncEnabled: Boolean = false,
    val autoCheckUpdates: Boolean = true,
    val updateFeedUrl: String = "",
    val dismissedUpdateVersion: String = "",
    val ttsEngine: TtsEngine = TtsEngine.DEVICE_ENHANCED,
    val deviceVoiceId: String = "",
    val speechRate: Float = 1.0f,
    val speechPitch: Float = 0.98f,
    val naturalSpeechCleanup: Boolean = true,
    val ttsFallbackToDevice: Boolean = true,
    val openAiTtsVoice: String = VoiceConfig.DEFAULT_OPENAI_VOICE,
    val geminiTtsVoice: String = VoiceConfig.DEFAULT_GEMINI_VOICE,
    val elevenLabsVoiceId: String = "",
    val elevenLabsVoiceName: String = "",
    val elevenLabsModel: String = VoiceConfig.DEFAULT_ELEVENLABS_MODEL,
    val elevenLabsStability: Float = 0.45f,
    val elevenLabsSimilarity: Float = 0.85f,
    val elevenLabsStyle: Float = 0.20f,
    val elevenLabsSpeakerBoost: Boolean = true
) {
    fun defaultEmailFor(app: AriaGoogleApp): String? =
        defaultAccountsByApp[app]?.takeIf { it.isNotBlank() }
}

class UserPreferencesRepository(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val SPEAK_VOICE_RESPONSES = booleanPreferencesKey("speak_voice_responses")
        val VISUAL_NOTIFICATIONS = booleanPreferencesKey("visual_notifications")
        val AUDIBLE_ALERTS = booleanPreferencesKey("audible_alerts")
        val MORNING_DAILY_SUMMARY = booleanPreferencesKey("morning_daily_summary")
        val MORNING_BRIEFING_TIME = stringPreferencesKey("morning_briefing_time_24h")
        val EVENING_DAILY_SUMMARY = booleanPreferencesKey("evening_daily_summary")
        val EVENING_BRIEFING_TIME = stringPreferencesKey("evening_briefing_time_24h")
        val SPEAK_BRIEFINGS = booleanPreferencesKey("speak_briefings")
        val ACTIVE_GOOGLE_ACCOUNT_EMAIL = stringPreferencesKey("active_google_account_email")
        val DEVICE_CALENDAR_CONNECTED = booleanPreferencesKey("device_calendar_connected")
        val GOOGLE_CALENDAR_CONNECTED = booleanPreferencesKey("google_calendar_connected")
        val GOOGLE_CALENDAR_ACCOUNT = stringPreferencesKey("google_calendar_account")
        val GOOGLE_CALENDAR_LAST_SYNC_MILLIS = longPreferencesKey("google_calendar_last_sync_millis")
        val AI_PROVIDER = stringPreferencesKey("ai_provider")
        val GEMINI_API_MODEL = stringPreferencesKey("gemini_api_model")
        val OPENAI_BASE_URL = stringPreferencesKey("openai_base_url")
        val OPENAI_MODEL = stringPreferencesKey("openai_model")
        val OLLAMA_BASE_URL = stringPreferencesKey("ollama_base_url")
        val OLLAMA_MODEL = stringPreferencesKey("ollama_model")
        val SELF_HOSTED_LLM_URL = stringPreferencesKey("self_hosted_llm_url")
        val USE_HOSTED_FALLBACK = booleanPreferencesKey("use_hosted_fallback")
        val NOTIFY_ON_FALLBACK = booleanPreferencesKey("notify_on_fallback")
        val OVERLAY_BUBBLE_ENABLED = booleanPreferencesKey("overlay_bubble_enabled")
        val CANVAS_CONNECTED = booleanPreferencesKey("canvas_connected")
        val CANVAS_USER_NAME = stringPreferencesKey("canvas_user_name")
        val CANVAS_LAST_SYNC_MILLIS = longPreferencesKey("canvas_last_sync_millis")
        val CANVAS_BG_SYNC_ENABLED = booleanPreferencesKey("canvas_bg_sync_enabled")
        val AUTO_CHECK_UPDATES = booleanPreferencesKey("auto_check_updates")
        val UPDATE_FEED_URL = stringPreferencesKey("update_feed_url")
        val DISMISSED_UPDATE_VERSION = stringPreferencesKey("dismissed_update_version")
        val TTS_ENGINE = stringPreferencesKey("tts_engine")
        val DEVICE_VOICE_ID = stringPreferencesKey("device_voice_id")
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
        val SPEECH_PITCH = floatPreferencesKey("speech_pitch")
        val NATURAL_SPEECH_CLEANUP = booleanPreferencesKey("natural_speech_cleanup")
        val TTS_FALLBACK_TO_DEVICE = booleanPreferencesKey("tts_fallback_to_device")
        val OPENAI_TTS_VOICE = stringPreferencesKey("openai_tts_voice")
        val GEMINI_TTS_VOICE = stringPreferencesKey("gemini_tts_voice")
        val ELEVENLABS_VOICE_ID = stringPreferencesKey("elevenlabs_voice_id")
        val ELEVENLABS_VOICE_NAME = stringPreferencesKey("elevenlabs_voice_name")
        val ELEVENLABS_MODEL = stringPreferencesKey("elevenlabs_model")
        val ELEVENLABS_STABILITY = floatPreferencesKey("elevenlabs_stability")
        val ELEVENLABS_SIMILARITY = floatPreferencesKey("elevenlabs_similarity")
        val ELEVENLABS_STYLE = floatPreferencesKey("elevenlabs_style")
        val ELEVENLABS_SPEAKER_BOOST = booleanPreferencesKey("elevenlabs_speaker_boost")

        fun defaultAccountKey(app: AriaGoogleApp) =
            stringPreferencesKey("default_account_${app.name.lowercase()}")
    }

    val preferencesFlow: Flow<AriaPreferences> = context.ariaDataStore.data.map { prefs ->
        val themeStr = prefs[Keys.THEME_MODE] ?: AppThemeMode.SYSTEM.name
        val themeMode = runCatching { AppThemeMode.valueOf(themeStr) }.getOrDefault(AppThemeMode.SYSTEM)
        val defaultsMap = AriaGoogleApp.entries.associateWith { app ->
            prefs[Keys.defaultAccountKey(app)].orEmpty()
        }.filterValues { it.isNotBlank() }

        AriaPreferences(
            themeMode = themeMode,
            speakVoiceResponses = prefs[Keys.SPEAK_VOICE_RESPONSES] ?: true,
            visualNotifications = prefs[Keys.VISUAL_NOTIFICATIONS] ?: true,
            audibleAlerts = prefs[Keys.AUDIBLE_ALERTS] ?: true,
            morningDailySummary = prefs[Keys.MORNING_DAILY_SUMMARY] ?: false,
            morningBriefingTime24h = prefs[Keys.MORNING_BRIEFING_TIME]?.ifBlank { "08:00" } ?: "08:00",
            eveningDailySummary = prefs[Keys.EVENING_DAILY_SUMMARY] ?: false,
            eveningBriefingTime24h = prefs[Keys.EVENING_BRIEFING_TIME]?.ifBlank { "20:00" } ?: "20:00",
            speakBriefings = prefs[Keys.SPEAK_BRIEFINGS] ?: true,
            activeGoogleAccountEmail = prefs[Keys.ACTIVE_GOOGLE_ACCOUNT_EMAIL].orEmpty(),
            deviceCalendarConnected = prefs[Keys.DEVICE_CALENDAR_CONNECTED] ?: false,
            googleCalendarConnected = prefs[Keys.GOOGLE_CALENDAR_CONNECTED] ?: false,
            googleCalendarAccount = prefs[Keys.GOOGLE_CALENDAR_ACCOUNT] ?: "",
            googleCalendarLastSyncMillis = prefs[Keys.GOOGLE_CALENDAR_LAST_SYNC_MILLIS] ?: 0L,
            defaultAccountsByApp = defaultsMap,
            aiProvider = AiProvider.fromName(prefs[Keys.AI_PROVIDER]),
            geminiApiModel = prefs[Keys.GEMINI_API_MODEL]?.ifBlank { AiRuntimeConfig.DEFAULT_GEMINI_API_MODEL }
                ?: AiRuntimeConfig.DEFAULT_GEMINI_API_MODEL,
            openAiBaseUrl = prefs[Keys.OPENAI_BASE_URL]?.ifBlank { AiRuntimeConfig.DEFAULT_OPENAI_BASE_URL }
                ?: AiRuntimeConfig.DEFAULT_OPENAI_BASE_URL,
            openAiModel = prefs[Keys.OPENAI_MODEL]?.ifBlank { AiRuntimeConfig.DEFAULT_OPENAI_MODEL }
                ?: AiRuntimeConfig.DEFAULT_OPENAI_MODEL,
            ollamaBaseUrl = prefs[Keys.OLLAMA_BASE_URL] ?: "",
            ollamaModel = prefs[Keys.OLLAMA_MODEL]?.ifBlank { AiRuntimeConfig.DEFAULT_OLLAMA_MODEL }
                ?: AiRuntimeConfig.DEFAULT_OLLAMA_MODEL,
            selfHostedLlmUrl = prefs[Keys.SELF_HOSTED_LLM_URL] ?: "",
            useHostedFallback = prefs[Keys.USE_HOSTED_FALLBACK] ?: true,
            notifyOnFallback = prefs[Keys.NOTIFY_ON_FALLBACK] ?: true,
            overlayBubbleEnabled = prefs[Keys.OVERLAY_BUBBLE_ENABLED] ?: false,
            canvasConnected = prefs[Keys.CANVAS_CONNECTED] ?: false,
            canvasUserName = prefs[Keys.CANVAS_USER_NAME] ?: "",
            canvasLastSyncMillis = prefs[Keys.CANVAS_LAST_SYNC_MILLIS] ?: 0L,
            canvasBgSyncEnabled = prefs[Keys.CANVAS_BG_SYNC_ENABLED] ?: false,
            autoCheckUpdates = prefs[Keys.AUTO_CHECK_UPDATES] ?: true,
            updateFeedUrl = prefs[Keys.UPDATE_FEED_URL] ?: "",
            dismissedUpdateVersion = prefs[Keys.DISMISSED_UPDATE_VERSION] ?: "",
            ttsEngine = TtsEngine.fromName(prefs[Keys.TTS_ENGINE]),
            deviceVoiceId = prefs[Keys.DEVICE_VOICE_ID].orEmpty(),
            speechRate = (prefs[Keys.SPEECH_RATE] ?: 1.0f).coerceIn(0.75f, 1.35f),
            speechPitch = (prefs[Keys.SPEECH_PITCH] ?: 0.98f).coerceIn(0.80f, 1.25f),
            naturalSpeechCleanup = prefs[Keys.NATURAL_SPEECH_CLEANUP] ?: true,
            ttsFallbackToDevice = prefs[Keys.TTS_FALLBACK_TO_DEVICE] ?: true,
            openAiTtsVoice = prefs[Keys.OPENAI_TTS_VOICE]?.ifBlank { VoiceConfig.DEFAULT_OPENAI_VOICE }
                ?: VoiceConfig.DEFAULT_OPENAI_VOICE,
            geminiTtsVoice = prefs[Keys.GEMINI_TTS_VOICE]?.ifBlank { VoiceConfig.DEFAULT_GEMINI_VOICE }
                ?: VoiceConfig.DEFAULT_GEMINI_VOICE,
            elevenLabsVoiceId = prefs[Keys.ELEVENLABS_VOICE_ID].orEmpty(),
            elevenLabsVoiceName = prefs[Keys.ELEVENLABS_VOICE_NAME].orEmpty(),
            elevenLabsModel = prefs[Keys.ELEVENLABS_MODEL]?.ifBlank { VoiceConfig.DEFAULT_ELEVENLABS_MODEL }
                ?: VoiceConfig.DEFAULT_ELEVENLABS_MODEL,
            elevenLabsStability = (prefs[Keys.ELEVENLABS_STABILITY] ?: 0.45f).coerceIn(0f, 1f),
            elevenLabsSimilarity = (prefs[Keys.ELEVENLABS_SIMILARITY] ?: 0.85f).coerceIn(0f, 1f),
            elevenLabsStyle = (prefs[Keys.ELEVENLABS_STYLE] ?: 0.20f).coerceIn(0f, 1f),
            elevenLabsSpeakerBoost = prefs[Keys.ELEVENLABS_SPEAKER_BOOST] ?: true
        )
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.ariaDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setSpeakVoiceResponses(enabled: Boolean) {
        context.ariaDataStore.edit { it[Keys.SPEAK_VOICE_RESPONSES] = enabled }
    }

    suspend fun setVisualNotifications(enabled: Boolean) {
        context.ariaDataStore.edit { it[Keys.VISUAL_NOTIFICATIONS] = enabled }
    }

    suspend fun setAudibleAlerts(enabled: Boolean) {
        context.ariaDataStore.edit { it[Keys.AUDIBLE_ALERTS] = enabled }
    }

    suspend fun setMorningDailySummary(enabled: Boolean) {
        context.ariaDataStore.edit { it[Keys.MORNING_DAILY_SUMMARY] = enabled }
    }

    suspend fun setDeviceCalendarConnected(connected: Boolean) {
        context.ariaDataStore.edit { it[Keys.DEVICE_CALENDAR_CONNECTED] = connected }
    }

    suspend fun setGoogleCalendarConnectionState(
        connected: Boolean,
        account: String = "",
        syncMillis: Long = 0L
    ) {
        context.ariaDataStore.edit {
            it[Keys.GOOGLE_CALENDAR_CONNECTED] = connected
            it[Keys.GOOGLE_CALENDAR_ACCOUNT] = account
            it[Keys.GOOGLE_CALENDAR_LAST_SYNC_MILLIS] = syncMillis
        }
    }

    suspend fun setGoogleCalendarLastSyncMillis(syncMillis: Long) {
        context.ariaDataStore.edit { it[Keys.GOOGLE_CALENDAR_LAST_SYNC_MILLIS] = syncMillis }
    }

    suspend fun setDefaultAccountForApp(app: AriaGoogleApp, email: String) {
        context.ariaDataStore.edit {
            val clean = email.trim().lowercase()
            if (clean.isBlank()) {
                it.remove(Keys.defaultAccountKey(app))
            } else {
                it[Keys.defaultAccountKey(app)] = clean
            }
            if (app == AriaGoogleApp.CALENDAR) {
                it[Keys.GOOGLE_CALENDAR_CONNECTED] = clean.isNotBlank()
                it[Keys.GOOGLE_CALENDAR_ACCOUNT] = clean
            }
        }
    }

    suspend fun assignDefaultsIfMissing(email: String, apps: Iterable<AriaGoogleApp>) {
        val clean = email.trim().lowercase()
        if (clean.isBlank()) return
        context.ariaDataStore.edit { prefs ->
            for (app in apps) {
                val key = Keys.defaultAccountKey(app)
                if (prefs[key].isNullOrBlank()) {
                    prefs[key] = clean
                }
            }
            if (prefs[Keys.GOOGLE_CALENDAR_ACCOUNT].isNullOrBlank() && AriaGoogleApp.CALENDAR in apps) {
                prefs[Keys.GOOGLE_CALENDAR_CONNECTED] = true
                prefs[Keys.GOOGLE_CALENDAR_ACCOUNT] = clean
            }
        }
    }

    suspend fun replaceRemovedAccountDefaults(removedEmail: String, fallbackEmail: String?) {
        val cleanRemoved = removedEmail.trim().lowercase()
        val cleanFallback = fallbackEmail?.trim()?.lowercase().orEmpty()
        context.ariaDataStore.edit { prefs ->
            for (app in AriaGoogleApp.entries) {
                val key = Keys.defaultAccountKey(app)
                if (prefs[key].equals(cleanRemoved, ignoreCase = true)) {
                    if (cleanFallback.isNotBlank()) {
                        prefs[key] = cleanFallback
                    } else {
                        prefs.remove(key)
                    }
                }
            }
            if (prefs[Keys.GOOGLE_CALENDAR_ACCOUNT].equals(cleanRemoved, ignoreCase = true)) {
                if (cleanFallback.isNotBlank()) {
                    prefs[Keys.GOOGLE_CALENDAR_CONNECTED] = true
                    prefs[Keys.GOOGLE_CALENDAR_ACCOUNT] = cleanFallback
                } else {
                    prefs[Keys.GOOGLE_CALENDAR_CONNECTED] = false
                    prefs[Keys.GOOGLE_CALENDAR_ACCOUNT] = ""
                    prefs[Keys.GOOGLE_CALENDAR_LAST_SYNC_MILLIS] = 0L
                }
            }
        }
    }

    suspend fun setSelfHostedLlmUrl(url: String) {
        context.ariaDataStore.edit { it[Keys.SELF_HOSTED_LLM_URL] = url.trim() }
    }

    suspend fun setUseHostedFallback(enabled: Boolean) {
        context.ariaDataStore.edit { it[Keys.USE_HOSTED_FALLBACK] = enabled }
    }

    suspend fun setNotifyOnFallback(enabled: Boolean) {
        context.ariaDataStore.edit { it[Keys.NOTIFY_ON_FALLBACK] = enabled }
    }

    suspend fun setOverlayBubbleEnabled(enabled: Boolean) {
        context.ariaDataStore.edit { it[Keys.OVERLAY_BUBBLE_ENABLED] = enabled }
    }

    suspend fun setCanvasConnectionState(connected: Boolean, userName: String = "", syncMillis: Long = 0L) {
        context.ariaDataStore.edit {
            it[Keys.CANVAS_CONNECTED] = connected
            it[Keys.CANVAS_USER_NAME] = userName
            it[Keys.CANVAS_LAST_SYNC_MILLIS] = syncMillis
        }
    }

    suspend fun setCanvasLastSyncMillis(syncMillis: Long) {
        context.ariaDataStore.edit { it[Keys.CANVAS_LAST_SYNC_MILLIS] = syncMillis }
    }

    suspend fun setCanvasBgSyncEnabled(enabled: Boolean) {
        context.ariaDataStore.edit { it[Keys.CANVAS_BG_SYNC_ENABLED] = enabled }
    }

    suspend fun setAiProvider(provider: AiProvider) {
        context.ariaDataStore.edit { it[Keys.AI_PROVIDER] = provider.name }
    }

    suspend fun setGeminiApiModel(model: String) {
        val clean = model.trim().ifBlank { AiRuntimeConfig.DEFAULT_GEMINI_API_MODEL }
        context.ariaDataStore.edit { it[Keys.GEMINI_API_MODEL] = clean }
    }

    suspend fun setOpenAiConfig(baseUrl: String, model: String) {
        val cleanUrl = baseUrl.trim().ifBlank { AiRuntimeConfig.DEFAULT_OPENAI_BASE_URL }
        val cleanModel = model.trim().ifBlank { AiRuntimeConfig.DEFAULT_OPENAI_MODEL }
        context.ariaDataStore.edit {
            it[Keys.OPENAI_BASE_URL] = cleanUrl
            it[Keys.OPENAI_MODEL] = cleanModel
        }
    }

    suspend fun setOllamaConfig(baseUrl: String, model: String) {
        val cleanModel = model.trim().ifBlank { AiRuntimeConfig.DEFAULT_OLLAMA_MODEL }
        context.ariaDataStore.edit {
            it[Keys.OLLAMA_BASE_URL] = baseUrl.trim()
            it[Keys.OLLAMA_MODEL] = cleanModel
        }
    }

    suspend fun setAutoCheckUpdates(enabled: Boolean) {
        context.ariaDataStore.edit { it[Keys.AUTO_CHECK_UPDATES] = enabled }
    }

    suspend fun setUpdateFeedUrl(url: String) {
        context.ariaDataStore.edit { it[Keys.UPDATE_FEED_URL] = url.trim() }
    }

    suspend fun setDismissedUpdateVersion(versionKey: String) {
        context.ariaDataStore.edit { it[Keys.DISMISSED_UPDATE_VERSION] = versionKey.trim() }
    }

    suspend fun setMorningBriefingTime(time24h: String) {
        context.ariaDataStore.edit { it[Keys.MORNING_BRIEFING_TIME] = time24h.trim().ifBlank { "08:00" } }
    }

    suspend fun setEveningDailySummary(enabled: Boolean) {
        context.ariaDataStore.edit { it[Keys.EVENING_DAILY_SUMMARY] = enabled }
    }

    suspend fun setEveningBriefingTime(time24h: String) {
        context.ariaDataStore.edit { it[Keys.EVENING_BRIEFING_TIME] = time24h.trim().ifBlank { "20:00" } }
    }

    suspend fun setSpeakBriefings(enabled: Boolean) {
        context.ariaDataStore.edit { it[Keys.SPEAK_BRIEFINGS] = enabled }
    }

    suspend fun setActiveGoogleAccount(email: String, applyToAllApps: Boolean = false) {
        val clean = email.trim().lowercase()
        context.ariaDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_GOOGLE_ACCOUNT_EMAIL] = clean
            if (applyToAllApps && clean.isNotBlank()) {
                for (app in AriaGoogleApp.entries) {
                    prefs[Keys.defaultAccountKey(app)] = clean
                }
                prefs[Keys.GOOGLE_CALENDAR_CONNECTED] = true
                prefs[Keys.GOOGLE_CALENDAR_ACCOUNT] = clean
            }
        }
    }

    suspend fun setTtsEngine(engine: TtsEngine) {
        context.ariaDataStore.edit { it[Keys.TTS_ENGINE] = engine.name }
    }

    suspend fun setDeviceVoiceId(voiceId: String) {
        context.ariaDataStore.edit { it[Keys.DEVICE_VOICE_ID] = voiceId.trim() }
    }

    suspend fun setSpeechRate(rate: Float) {
        context.ariaDataStore.edit { it[Keys.SPEECH_RATE] = rate.coerceIn(0.75f, 1.35f) }
    }

    suspend fun setSpeechPitch(pitch: Float) {
        context.ariaDataStore.edit { it[Keys.SPEECH_PITCH] = pitch.coerceIn(0.80f, 1.25f) }
    }

    suspend fun setNaturalSpeechCleanup(enabled: Boolean) {
        context.ariaDataStore.edit { it[Keys.NATURAL_SPEECH_CLEANUP] = enabled }
    }

    suspend fun setTtsFallbackToDevice(enabled: Boolean) {
        context.ariaDataStore.edit { it[Keys.TTS_FALLBACK_TO_DEVICE] = enabled }
    }

    suspend fun setOpenAiTtsVoice(voice: String) {
        context.ariaDataStore.edit { it[Keys.OPENAI_TTS_VOICE] = voice.trim().ifBlank { VoiceConfig.DEFAULT_OPENAI_VOICE } }
    }

    suspend fun setGeminiTtsVoice(voice: String) {
        context.ariaDataStore.edit { it[Keys.GEMINI_TTS_VOICE] = voice.trim().ifBlank { VoiceConfig.DEFAULT_GEMINI_VOICE } }
    }

    suspend fun setElevenLabsVoice(voiceId: String, voiceName: String) {
        context.ariaDataStore.edit {
            it[Keys.ELEVENLABS_VOICE_ID] = voiceId.trim()
            it[Keys.ELEVENLABS_VOICE_NAME] = voiceName.trim()
        }
    }

    suspend fun setElevenLabsModel(modelId: String) {
        context.ariaDataStore.edit { it[Keys.ELEVENLABS_MODEL] = modelId.trim().ifBlank { VoiceConfig.DEFAULT_ELEVENLABS_MODEL } }
    }

    suspend fun setElevenLabsTuning(stability: Float, similarity: Float, style: Float, speakerBoost: Boolean) {
        context.ariaDataStore.edit {
            it[Keys.ELEVENLABS_STABILITY] = stability.coerceIn(0f, 1f)
            it[Keys.ELEVENLABS_SIMILARITY] = similarity.coerceIn(0f, 1f)
            it[Keys.ELEVENLABS_STYLE] = style.coerceIn(0f, 1f)
            it[Keys.ELEVENLABS_SPEAKER_BOOST] = speakerBoost
        }
    }
}
