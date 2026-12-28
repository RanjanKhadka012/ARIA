package com.example.voice

enum class TtsEngine(val displayName: String, val shortLabel: String, val subtitle: String) {
    DEVICE_ENHANCED(
        displayName = "Enhanced On-Device",
        shortLabel = "On-Device",
        subtitle = "Free, offline, picks your phone's highest-quality voice."
    ),
    OPENAI_TTS(
        displayName = "OpenAI Neural",
        shortLabel = "OpenAI",
        subtitle = "Natural studio voices using your saved OpenAI API key."
    ),
    GEMINI_TTS(
        displayName = "Gemini Neural",
        shortLabel = "Gemini",
        subtitle = "Expressive neural voices using your saved Gemini API key."
    ),
    ELEVENLABS(
        displayName = "ElevenLabs & Clone",
        shortLabel = "Clone / EL",
        subtitle = "Lifelike studio speech & custom clones of your own voice."
    );

    companion object {
        fun fromName(name: String?): TtsEngine =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: DEVICE_ENHANCED
    }
}

data class DeviceVoiceOption(
    val id: String,
    val displayName: String,
    val localeTag: String,
    val qualityScore: Int,
    val isNetworkVoice: Boolean
) {
    val badge: String
        get() = when {
            qualityScore >= 400 -> "HD"
            qualityScore >= 300 -> "HQ"
            isNetworkVoice -> "Net"
            else -> "Std"
        }
}

data class ElevenLabsVoice(
    val voiceId: String,
    val name: String,
    val category: String
) {
    val isCloned: Boolean
        get() = category.equals("cloned", ignoreCase = true) ||
            category.equals("generated", ignoreCase = true) ||
            category.equals("professional", ignoreCase = true)
}

data class VoiceSampleTake(
    val index: Int,
    val filePath: String,
    val durationMs: Long,
    val peakLevel: Float,
    val avgLevel: Float,
    val clipped: Boolean
) {
    val qualityLabel: String
        get() = when {
            clipped -> "Too loud (clipped)"
            durationMs < 6_000L -> "Too short (< 6s)"
            avgLevel < 0.04f -> "Too quiet"
            durationMs >= 12_000L && avgLevel >= 0.08f -> "Great quality"
            else -> "Good quality"
        }

    val isGoodForCloning: Boolean
        get() = !clipped && durationMs >= 5_000L && avgLevel >= 0.03f
}

data class VoiceConfig(
    val engine: TtsEngine = TtsEngine.DEVICE_ENHANCED,
    val deviceVoiceId: String = "",
    val speechRate: Float = 1.0f,
    val speechPitch: Float = 0.98f,
    val naturalTextCleanup: Boolean = true,
    val fallbackToDevice: Boolean = true,
    val openAiVoice: String = DEFAULT_OPENAI_VOICE,
    val openAiApiKey: String = "",
    val geminiVoice: String = DEFAULT_GEMINI_VOICE,
    val geminiApiKey: String = "",
    val elevenLabsVoiceId: String = "",
    val elevenLabsVoiceName: String = "",
    val elevenLabsModel: String = DEFAULT_ELEVENLABS_MODEL,
    val elevenLabsStability: Float = 0.45f,
    val elevenLabsSimilarity: Float = 0.85f,
    val elevenLabsStyle: Float = 0.20f,
    val elevenLabsSpeakerBoost: Boolean = true,
    val elevenLabsApiKey: String = ""
) {
    companion object {
        const val DEFAULT_OPENAI_VOICE = "nova"
        const val DEFAULT_GEMINI_VOICE = "Kore"
        const val DEFAULT_ELEVENLABS_MODEL = "eleven_multilingual_v2"
        const val FAST_ELEVENLABS_MODEL = "eleven_flash_v2_5"

        val OPENAI_VOICES = listOf(
            "nova", "sage", "coral", "ash", "ballad",
            "alloy", "echo", "fable", "onyx", "shimmer"
        )

        val GEMINI_VOICES = listOf(
            "Kore", "Zephyr", "Aoede", "Puck",
            "Charon", "Fenrir", "Leda", "Orus"
        )

        val CLONE_PROMPTS = listOf(
            "Take 1 · Warm & natural: \"Hey there, I'm ARIA, your personal assistant. Today you have two meetings this morning and a quiet afternoon to focus on your biggest priority.\"",
            "Take 2 · Questions & rhythm: \"Would you like me to reply to Alina right away, or draft a quick follow-up for tomorrow at nine thirty? Just say the word and I'll handle it!\"",
            "Take 3 · Clear consonants: \"Quick check: your dentist appointment is Thursday, your groceries list has milk, coffee, and apples, and the weather looks crisp and sunny.\""
        )
    }
}
