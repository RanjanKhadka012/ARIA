package com.example.voice

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID

data class SynthesizedAudio(
    val bytes: ByteArray,
    val fileExtension: String // "mp3" or "wav"
)

/**
 * Zero-dependency HTTP client for neural TTS (OpenAI, Gemini, ElevenLabs)
 * and ElevenLabs Instant Voice Cloning from recorded WAV samples.
 */
class CloudTtsClient {

    suspend fun synthesizeOpenAi(
        apiKey: String,
        text: String,
        voice: String = VoiceConfig.DEFAULT_OPENAI_VOICE,
        speed: Float = 1.0f
    ): Result<SynthesizedAudio> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) return@withContext Result.failure(IllegalStateException("Add your OpenAI API key in AI Model settings first."))
        // Try gpt-4o-mini-tts first for expressive assistant delivery; fall back to tts-1-hd
        val attemptPrimary = requestOpenAiSpeech(
            apiKey = apiKey,
            model = "gpt-4o-mini-tts",
            text = text,
            voice = voice,
            speed = speed,
            instructions = "Speak warmly, clearly, and naturally like a helpful personal assistant with conversational pacing."
        )
        if (attemptPrimary.isSuccess) return@withContext attemptPrimary

        requestOpenAiSpeech(
            apiKey = apiKey,
            model = "tts-1-hd",
            text = text,
            voice = voice,
            speed = speed,
            instructions = null
        )
    }

    private fun requestOpenAiSpeech(
        apiKey: String,
        model: String,
        text: String,
        voice: String,
        speed: Float,
        instructions: String?
    ): Result<SynthesizedAudio> = runCatching {
        val conn = (URL("https://api.openai.com/v1/audio/speech").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 12_000
            readTimeout = 25_000
            doOutput = true
            setRequestProperty("Authorization", "Bearer ${apiKey.trim()}")
            setRequestProperty("Content-Type", "application/json")
        }
        val body = JSONObject().apply {
            put("model", model)
            put("input", text)
            put("voice", voice.lowercase())
            put("response_format", "mp3")
            put("speed", speed.coerceIn(0.7f, 1.5f).toDouble())
            if (!instructions.isNullOrBlank()) {
                put("instructions", instructions)
            }
        }
        conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
        val code = conn.responseCode
        if (code in 200..299) {
            val bytes = conn.inputStream.use { it.readBytes() }
            if (bytes.isEmpty()) error("OpenAI returned empty audio.")
            SynthesizedAudio(bytes, "mp3")
        } else {
            val err = conn.errorStream?.bufferedReader()?.readText().orEmpty()
            error("OpenAI TTS failed ($code): ${extractErrorMessage(err)}")
        }
    }

    suspend fun synthesizeGemini(
        apiKey: String,
        text: String,
        voiceName: String = VoiceConfig.DEFAULT_GEMINI_VOICE
    ): Result<SynthesizedAudio> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) return@withContext Result.failure(IllegalStateException("Add your Gemini API key in AI Model settings first."))
        runCatching {
            val url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash-preview-tts:generateContent?key=${apiKey.trim()}"
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 12_000
                readTimeout = 30_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
            }
            val payload = JSONObject().apply {
                put(
                    "contents",
                    JSONArray().put(
                        JSONObject().put(
                            "parts",
                            JSONArray().put(
                                JSONObject().put("text", "Say warmly and naturally: $text")
                            )
                        )
                    )
                )
                put(
                    "generationConfig",
                    JSONObject().apply {
                        put("responseModalities", JSONArray().put("AUDIO"))
                        put(
                            "speechConfig",
                            JSONObject().put(
                                "voiceConfig",
                                JSONObject().put(
                                    "prebuiltVoiceConfig",
                                    JSONObject().put("voiceName", voiceName)
                                )
                            )
                        )
                    }
                )
            }
            conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val raw = if (code in 200..299) {
                conn.inputStream.bufferedReader().readText()
            } else {
                val err = conn.errorStream?.bufferedReader()?.readText().orEmpty()
                error("Gemini TTS failed ($code): ${extractErrorMessage(err)}")
            }
            val json = JSONObject(raw)
            val part = json.optJSONArray("candidates")
                ?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
                ?.optJSONObject(0)
                ?.optJSONObject("inlineData")
                ?: error("Gemini did not return audio data.")
            val b64 = part.optString("data")
            if (b64.isBlank()) error("Gemini audio payload was empty.")
            val pcmBytes = Base64.decode(b64, Base64.DEFAULT)
            SynthesizedAudio(wrapPcm16AsWav(pcmBytes, sampleRate = 24_000, channels = 1), "wav")
        }
    }

    suspend fun synthesizeElevenLabs(
        apiKey: String,
        voiceId: String,
        text: String,
        modelId: String = VoiceConfig.DEFAULT_ELEVENLABS_MODEL,
        stability: Float = 0.45f,
        similarityBoost: Float = 0.85f,
        style: Float = 0.20f,
        useSpeakerBoost: Boolean = true,
        speed: Float = 1.0f
    ): Result<SynthesizedAudio> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) return@withContext Result.failure(IllegalStateException("Enter your ElevenLabs API key first."))
        if (voiceId.isBlank()) return@withContext Result.failure(IllegalStateException("Select or clone an ElevenLabs voice first."))
        runCatching {
            val url = "https://api.elevenlabs.io/v1/text-to-speech/${voiceId.trim()}?output_format=mp3_44100_128"
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 12_000
                readTimeout = 25_000
                doOutput = true
                setRequestProperty("xi-api-key", apiKey.trim())
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "audio/mpeg")
            }
            val voiceSettings = JSONObject().apply {
                put("stability", stability.coerceIn(0f, 1f).toDouble())
                put("similarity_boost", similarityBoost.coerceIn(0f, 1f).toDouble())
                put("style", style.coerceIn(0f, 1f).toDouble())
                put("use_speaker_boost", useSpeakerBoost)
                put("speed", speed.coerceIn(0.7f, 1.2f).toDouble())
            }
            val body = JSONObject().apply {
                put("text", text)
                put("model_id", modelId.ifBlank { VoiceConfig.DEFAULT_ELEVENLABS_MODEL })
                put("voice_settings", voiceSettings)
            }
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            if (code in 200..299) {
                val bytes = conn.inputStream.use { it.readBytes() }
                if (bytes.isEmpty()) error("ElevenLabs returned empty audio.")
                SynthesizedAudio(bytes, "mp3")
            } else {
                val err = conn.errorStream?.bufferedReader()?.readText().orEmpty()
                error("ElevenLabs TTS failed ($code): ${extractErrorMessage(err)}")
            }
        }
    }

    suspend fun fetchElevenLabsVoices(apiKey: String): Result<List<ElevenLabsVoice>> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) return@withContext Result.failure(IllegalStateException("Enter your ElevenLabs API key first."))
        runCatching {
            val conn = (URL("https://api.elevenlabs.io/v1/voices").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 15_000
                setRequestProperty("xi-api-key", apiKey.trim())
            }
            val code = conn.responseCode
            val raw = if (code in 200..299) {
                conn.inputStream.bufferedReader().readText()
            } else {
                val err = conn.errorStream?.bufferedReader()?.readText().orEmpty()
                error("Could not load ElevenLabs voices ($code): ${extractErrorMessage(err)}")
            }
            val arr = JSONObject(raw).optJSONArray("voices") ?: JSONArray()
            val list = mutableListOf<ElevenLabsVoice>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("voice_id")
                val name = obj.optString("name")
                val cat = obj.optString("category", "premade")
                if (id.isNotBlank() && name.isNotBlank()) {
                    list.add(ElevenLabsVoice(id, name, cat))
                }
            }
            list.sortedWith(compareByDescending<ElevenLabsVoice> { it.isCloned }.thenBy { it.name.lowercase() })
        }
    }

    /**
     * Uploads one or more uncompressed WAV samples to ElevenLabs Instant Voice Cloning
     * with optional background noise removal enabled for significantly higher clone fidelity.
     */
    suspend fun cloneVoiceWithElevenLabs(
        apiKey: String,
        voiceName: String,
        wavFiles: List<File>,
        removeBackgroundNoise: Boolean = true
    ): Result<ElevenLabsVoice> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) return@withContext Result.failure(IllegalStateException("Enter your ElevenLabs API key first."))
        val cleanName = voiceName.trim().ifBlank { "My ARIA Voice" }
        val validFiles = wavFiles.filter { it.exists() && it.length() > 2048L }
        if (validFiles.isEmpty()) return@withContext Result.failure(IllegalStateException("Record at least one clear voice sample first."))

        runCatching {
            val boundary = "----AriaVoiceBoundary${UUID.randomUUID().toString().replace("-", "")}"
            val conn = (URL("https://api.elevenlabs.io/v1/voices/add").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 20_000
                readTimeout = 60_000
                doOutput = true
                setRequestProperty("xi-api-key", apiKey.trim())
                setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
            }

            DataOutputStream(conn.outputStream).use { out ->
                fun writeField(name: String, value: String) {
                    out.writeBytes("--$boundary\r\n")
                    out.writeBytes("Content-Disposition: form-data; name=\"$name\"\r\n\r\n")
                    out.write(value.toByteArray(Charsets.UTF_8))
                    out.writeBytes("\r\n")
                }

                writeField("name", cleanName)
                writeField("description", "Custom voice clone created in ARIA Android assistant.")
                writeField("remove_background_noise", removeBackgroundNoise.toString())

                validFiles.forEachIndexed { idx, file ->
                    out.writeBytes("--$boundary\r\n")
                    out.writeBytes("Content-Disposition: form-data; name=\"files\"; filename=\"sample_${idx + 1}.wav\"\r\n")
                    out.writeBytes("Content-Type: audio/wav\r\n\r\n")
                    FileInputStream(file).use { fis ->
                        val buf = ByteArray(8192)
                        var len: Int
                        while (fis.read(buf).also { len = it } != -1) {
                            out.write(buf, 0, len)
                        }
                    }
                    out.writeBytes("\r\n")
                }
                out.writeBytes("--$boundary--\r\n")
                out.flush()
            }

            val code = conn.responseCode
            val raw = if (code in 200..299) {
                conn.inputStream.bufferedReader().readText()
            } else {
                val err = conn.errorStream?.bufferedReader()?.readText().orEmpty()
                error("Voice cloning failed ($code): ${extractErrorMessage(err)}")
            }
            val voiceId = JSONObject(raw).optString("voice_id")
            if (voiceId.isBlank()) error("ElevenLabs did not return a cloned voice_id.")
            ElevenLabsVoice(voiceId = voiceId, name = cleanName, category = "cloned")
        }
    }

    private fun wrapPcm16AsWav(pcm: ByteArray, sampleRate: Int, channels: Int): ByteArray {
        val out = ByteArrayOutputStream(44 + pcm.size)
        val byteRate = sampleRate * channels * 2
        out.write("RIFF".toByteArray(Charsets.US_ASCII))
        out.write(intLE(36 + pcm.size))
        out.write("WAVE".toByteArray(Charsets.US_ASCII))
        out.write("fmt ".toByteArray(Charsets.US_ASCII))
        out.write(intLE(16))
        out.write(shortLE(1))
        out.write(shortLE(channels.toShort()))
        out.write(intLE(sampleRate))
        out.write(intLE(byteRate))
        out.write(shortLE((channels * 2).toShort()))
        out.write(shortLE(16))
        out.write("data".toByteArray(Charsets.US_ASCII))
        out.write(intLE(pcm.size))
        out.write(pcm)
        return out.toByteArray()
    }

    private fun intLE(value: Int): ByteArray =
        ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(value).array()

    private fun shortLE(value: Short): ByteArray =
        ByteBuffer.allocate(2).order(ByteOrder.LITTLE_ENDIAN).putShort(value).array()

    private fun extractErrorMessage(raw: String): String {
        if (raw.isBlank()) return "Unknown error"
        return runCatching {
            val obj = JSONObject(raw)
            val detail = obj.opt("detail")
            when (detail) {
                is JSONObject -> detail.optString("message").ifBlank { detail.toString() }
                is String -> detail
                else -> obj.optJSONObject("error")?.optString("message") ?: raw.take(180)
            }
        }.getOrDefault(raw.take(180))
    }
}
