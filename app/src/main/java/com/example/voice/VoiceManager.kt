package com.example.voice

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

/**
 * Enhanced Speech-to-Text (SpeechRecognizer) and multi-engine Text-to-Speech
 * supporting best-quality on-device voices, OpenAI Neural TTS, Gemini Neural TTS,
 * and ElevenLabs studio + cloned voices with graceful offline fallback.
 */
class VoiceManager(private val context: Context) : TextToSpeech.OnInitListener {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val cloudTts = CloudTtsClient()
    private val ttsCacheDir = File(context.cacheDir, "aria_tts_cache").apply { mkdirs() }
    private val memoryAudioCache = object : LinkedHashMap<String, SynthesizedAudio>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, SynthesizedAudio>?): Boolean =
            size > 8
    }

    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = TextToSpeech(context.applicationContext, this)
    private var ttsReady = false
    private var mediaPlayer: MediaPlayer? = null
    private var speakJob: Job? = null
    private var activeVoiceConfig: VoiceConfig = VoiceConfig()

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _audioLevel = MutableStateFlow(0f)
    val audioLevel: StateFlow<Float> = _audioLevel.asStateFlow()

    private val _deviceVoices = MutableStateFlow<List<DeviceVoiceOption>>(emptyList())
    val deviceVoices: StateFlow<List<DeviceVoiceOption>> = _deviceVoices.asStateFlow()

    private val _lastTtsNotice = MutableStateFlow<String?>(null)
    val lastTtsNotice: StateFlow<String?> = _lastTtsNotice.asStateFlow()

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val engine = tts ?: return
            engine.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            val res = engine.setLanguage(Locale.US)
            ttsReady = res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED
            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    _isSpeaking.value = true
                }

                override fun onDone(utteranceId: String?) {
                    _isSpeaking.value = false
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    _isSpeaking.value = false
                }
            })
            refreshDeviceVoices()
            applyDeviceVoiceSettings(activeVoiceConfig)
        } else {
            Log.w(TAG, "TextToSpeech init failed with status=$status")
        }
    }

    fun updateVoiceConfig(config: VoiceConfig) {
        activeVoiceConfig = config
        if (ttsReady) {
            applyDeviceVoiceSettings(config)
        }
    }

    fun clearTtsNotice() {
        _lastTtsNotice.value = null
    }

    fun refreshDeviceVoices() {
        val engine = tts ?: return
        val options = runCatching {
            engine.voices.orEmpty()
                .filter { v ->
                    v.locale.language.equals("en", ignoreCase = true) &&
                        !(v.features?.contains("notInstalled") == true)
                }
                .sortedWith(
                    compareByDescending<Voice> { it.quality }
                        .thenByDescending { it.locale.country.equals("US", ignoreCase = true) }
                        .thenBy { it.isNetworkConnectionRequired }
                        .thenBy { it.name }
                )
                .take(18)
                .map { v ->
                    DeviceVoiceOption(
                        id = v.name,
                        displayName = prettifyAndroidVoiceName(v),
                        localeTag = v.locale.displayName,
                        qualityScore = v.quality,
                        isNetworkVoice = v.isNetworkConnectionRequired
                    )
                }
        }.getOrDefault(emptyList())
        _deviceVoices.value = options
    }

    private fun applyDeviceVoiceSettings(config: VoiceConfig) {
        val engine = tts ?: return
        runCatching {
            engine.setSpeechRate(config.speechRate.coerceIn(0.75f, 1.35f))
            engine.setPitch(config.speechPitch.coerceIn(0.80f, 1.25f))
            val available = engine.voices.orEmpty()
            val chosen = if (config.deviceVoiceId.isNotBlank()) {
                available.firstOrNull { it.name == config.deviceVoiceId }
            } else {
                // Automatically pick the highest-quality installed English voice (preferring local HD/HQ)
                available
                    .filter {
                        it.locale.language.equals("en", ignoreCase = true) &&
                            !(it.features?.contains("notInstalled") == true)
                    }
                    .sortedWith(
                        compareByDescending<Voice> { it.quality }
                            .thenByDescending { it.locale.country.equals("US", ignoreCase = true) }
                            .thenBy { it.isNetworkConnectionRequired }
                    )
                    .firstOrNull()
            }
            if (chosen != null) {
                engine.voice = chosen
            }
        }
    }

    private fun prettifyAndroidVoiceName(voice: Voice): String {
        val raw = voice.name
            .replace("en-us-x-", "US ")
            .replace("en-gb-x-", "UK ")
            .replace("en-au-x-", "AU ")
            .replace("en-in-x-", "IN ")
            .replace("-local", "")
            .replace("-network", " (Cloud)")
            .replace("_", " ")
            .replace("-", " ")
        return raw.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
    }

    fun startListening(
        onFinalTranscript: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onError("Speech recognition service is not available on this device. Please type your command.")
            return
        }
        stopSpeaking()
        stopListeningInternal()

        try {
            recognizer = SpeechRecognizer.createSpeechRecognizer(context.applicationContext).apply {
                setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        _isListening.value = true
                        _partialTranscript.value = ""
                    }

                    override fun onBeginningOfSpeech() {}

                    override fun onRmsChanged(rmsdB: Float) {
                        _audioLevel.value = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                    }

                    override fun onBufferReceived(buffer: ByteArray?) {}

                    override fun onEndOfSpeech() {
                        _isListening.value = false
                        _audioLevel.value = 0f
                    }

                    override fun onError(error: Int) {
                        _isListening.value = false
                        _audioLevel.value = 0f
                        _partialTranscript.value = ""
                        onError(mapSpeechError(error))
                    }

                    override fun onResults(results: Bundle?) {
                        _isListening.value = false
                        _audioLevel.value = 0f
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val spoken = matches?.firstOrNull()?.trim().orEmpty()
                        _partialTranscript.value = ""
                        if (spoken.isNotEmpty()) {
                            onFinalTranscript(spoken)
                        } else {
                            onError("No speech detected. Try speaking closer to the microphone or type your command.")
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val partial = partialResults
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()
                            .orEmpty()
                        if (partial.isNotBlank()) {
                            _partialTranscript.value = partial
                        }
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
            }

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            _isListening.value = true
            recognizer?.startListening(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed starting SpeechRecognizer", e)
            _isListening.value = false
            onError("Could not start voice recognition: ${e.localizedMessage ?: "Unknown error"}")
        }
    }

    fun stopListening() {
        stopListeningInternal()
    }

    private fun stopListeningInternal() {
        _isListening.value = false
        _audioLevel.value = 0f
        _partialTranscript.value = ""
        try {
            recognizer?.stopListening()
            recognizer?.destroy()
        } catch (_: Exception) {
        }
        recognizer = null
    }

    fun speak(text: String, overrideConfig: VoiceConfig? = null) {
        val cfg = overrideConfig ?: activeVoiceConfig
        val cleaned = if (cfg.naturalTextCleanup) SpeechTextFormatter.formatForSpeech(text) else text.trim()
        if (cleaned.isBlank()) return

        stopSpeaking()
        if (cfg.engine == TtsEngine.DEVICE_ENHANCED) {
            speakOnDevice(cleaned, cfg)
            return
        }

        speakJob = scope.launch {
            _isSpeaking.value = true
            val cacheKey = "${cfg.engine.name}|${cfg.openAiVoice}|${cfg.geminiVoice}|${cfg.elevenLabsVoiceId}|${cfg.elevenLabsModel}|${cfg.speechRate}|${cfg.elevenLabsStability}|${cfg.elevenLabsSimilarity}|${cfg.elevenLabsStyle}|$cleaned"
            val cached = synchronized(memoryAudioCache) { memoryAudioCache[cacheKey] }

            val audioResult = if (cached != null) {
                Result.success(cached)
            } else {
                when (cfg.engine) {
                    TtsEngine.OPENAI_TTS -> cloudTts.synthesizeOpenAi(
                        apiKey = cfg.openAiApiKey,
                        text = cleaned,
                        voice = cfg.openAiVoice,
                        speed = cfg.speechRate
                    )
                    TtsEngine.GEMINI_TTS -> cloudTts.synthesizeGemini(
                        apiKey = cfg.geminiApiKey,
                        text = cleaned,
                        voiceName = cfg.geminiVoice
                    )
                    TtsEngine.ELEVENLABS -> cloudTts.synthesizeElevenLabs(
                        apiKey = cfg.elevenLabsApiKey,
                        voiceId = cfg.elevenLabsVoiceId,
                        text = cleaned,
                        modelId = cfg.elevenLabsModel,
                        stability = cfg.elevenLabsStability,
                        similarityBoost = cfg.elevenLabsSimilarity,
                        style = cfg.elevenLabsStyle,
                        useSpeakerBoost = cfg.elevenLabsSpeakerBoost,
                        speed = cfg.speechRate
                    )
                    TtsEngine.DEVICE_ENHANCED -> Result.failure(IllegalStateException("Local"))
                }
            }

            audioResult.fold(
                onSuccess = { audio ->
                    synchronized(memoryAudioCache) { memoryAudioCache[cacheKey] = audio }
                    playAudioBytes(audio)
                },
                onFailure = { err ->
                    val reason = err.localizedMessage ?: "Cloud voice unavailable"
                    Log.w(TAG, "Cloud TTS failed (${cfg.engine}): $reason")
                    _lastTtsNotice.value = reason
                    if (cfg.fallbackToDevice) {
                        speakOnDevice(cleaned, cfg)
                    } else {
                        _isSpeaking.value = false
                    }
                }
            )
        }
    }

    private fun speakOnDevice(cleanedText: String, config: VoiceConfig) {
        if (!ttsReady) {
            _isSpeaking.value = false
            return
        }
        try {
            applyDeviceVoiceSettings(config)
            _isSpeaking.value = true
            tts?.speak(cleanedText, TextToSpeech.QUEUE_FLUSH, null, "aria_tts_${System.currentTimeMillis()}")
        } catch (e: Exception) {
            Log.e(TAG, "TTS speak failed", e)
            _isSpeaking.value = false
        }
    }

    private suspend fun playAudioBytes(audio: SynthesizedAudio) {
        try {
            val outFile = withContext(Dispatchers.IO) {
                val f = File(ttsCacheDir, "aria_speak_${System.currentTimeMillis()}.${audio.fileExtension}")
                // Clean old temp files lazily
                ttsCacheDir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(4)?.forEach { it.delete() }
                f.writeBytes(audio.bytes)
                f
            }
            stopMediaPlayerOnly()
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(outFile.absolutePath)
                setOnCompletionListener {
                    stopMediaPlayerOnly()
                    _isSpeaking.value = false
                }
                setOnErrorListener { _, _, _ ->
                    stopMediaPlayerOnly()
                    _isSpeaking.value = false
                    true
                }
                prepare()
                start()
            }
            mediaPlayer = mp
            _isSpeaking.value = true
        } catch (e: Exception) {
            Log.e(TAG, "Failed playing cloud TTS audio", e)
            _isSpeaking.value = false
        }
    }

    private fun stopMediaPlayerOnly() {
        runCatching { mediaPlayer?.stop() }
        runCatching { mediaPlayer?.release() }
        mediaPlayer = null
    }

    fun stopSpeaking() {
        speakJob?.cancel()
        speakJob = null
        stopMediaPlayerOnly()
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
        _isSpeaking.value = false
    }

    fun release() {
        stopListeningInternal()
        stopSpeaking()
        try {
            tts?.shutdown()
        } catch (_: Exception) {
        }
        tts = null
        scope.cancel()
    }

    private fun mapSpeechError(errorCode: Int): String = when (errorCode) {
        SpeechRecognizer.ERROR_AUDIO -> "Audio recording error. Check microphone access."
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required for voice commands."
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
            "Speech recognition network error. You can type your command instead."
        SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that. Please try speaking again or type your command."
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Voice recognizer is busy. Please wait a moment."
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech heard before timeout."
        else -> "Voice recognition unavailable (code $errorCode). Please type your command."
    }

    companion object {
        private const val TAG = "VoiceManager"
    }
}
