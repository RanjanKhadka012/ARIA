package com.example.ai

import com.example.actions.PolicyGate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Direct REST client for user-configured AI providers:
 * - ChatGPT / OpenAI (and OpenAI-compatible endpoints)
 * - Direct Gemini API (using x-goog-api-key header, never in URL query params)
 * - Locally hosted or remote Ollama (/api/chat and /api/tags)
 *
 * Security notes: API keys are never logged, never placed in URLs, and URLs are sanitized
 * strictly to http/https.
 */
class ExternalAiClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build(),
    private val localOllamaClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()
) {
    suspend fun generateWithGeminiApi(
        apiKey: String,
        model: String,
        systemPrompt: String,
        userPrompt: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanKey = apiKey.trim()
            if (cleanKey.isBlank()) {
                throw IllegalArgumentException("Enter a Gemini API key in Settings first.")
            }
            val cleanModel = model.trim()
                .ifBlank { AiRuntimeConfig.DEFAULT_GEMINI_API_MODEL }
                .removePrefix("models/")
            if (!SAFE_MODEL_NAME.matches(cleanModel)) {
                throw IllegalArgumentException("Invalid Gemini model name.")
            }

            val payload = JSONObject()
                .put(
                    "system_instruction",
                    JSONObject().put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", systemPrompt))
                    )
                )
                .put(
                    "contents",
                    JSONArray().put(
                        JSONObject()
                            .put("role", "user")
                            .put("parts", JSONArray().put(JSONObject().put("text", userPrompt)))
                    )
                )
                .put(
                    "generationConfig",
                    JSONObject()
                        .put("responseMimeType", "application/json")
                        .put("temperature", 0.2)
                        .put("maxOutputTokens", 2048)
                )
                .toString()

            val url = "https://generativelanguage.googleapis.com/v1beta/models/$cleanModel:generateContent"
            val req = Request.Builder()
                .url(url)
                .header("x-goog-api-key", cleanKey)
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .post(payload.toRequestBody(JSON_MEDIA))
                .build()

            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IOException(extractProviderError("Gemini API", body, resp.code))
                }
                val root = JSONObject(body)
                val text = root.optJSONArray("candidates")
                    ?.optJSONObject(0)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts")
                    ?.optJSONObject(0)
                    ?.optString("text")
                    .orEmpty()
                if (text.isBlank()) {
                    throw IllegalStateException("Gemini API returned an empty response.")
                }
                stripJsonCodeFences(text)
            }
        }
    }

    suspend fun testGeminiApi(apiKey: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanKey = apiKey.trim()
            if (cleanKey.isBlank()) {
                throw IllegalArgumentException("Enter a Gemini API key first.")
            }
            val req = Request.Builder()
                .url("https://generativelanguage.googleapis.com/v1beta/models?pageSize=5")
                .header("x-goog-api-key", cleanKey)
                .header("Accept", "application/json")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IOException(extractProviderError("Gemini API", body, resp.code))
                }
                val count = JSONObject(body).optJSONArray("models")?.length() ?: 0
                "Gemini API key verified ($count+ models accessible)."
            }
        }
    }

    suspend fun generateWithOpenAi(
        apiKey: String,
        baseUrl: String,
        model: String,
        systemPrompt: String,
        userPrompt: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanKey = apiKey.trim()
            val cleanBase = normalizeBaseUrl(
                rawUrl = baseUrl.ifBlank { AiRuntimeConfig.DEFAULT_OPENAI_BASE_URL },
                requireNonEmpty = true
            )
            val isDefaultOpenAi = cleanBase.contains("api.openai.com", ignoreCase = true)
            if (cleanKey.isBlank() && isDefaultOpenAi) {
                throw IllegalArgumentException("Enter your OpenAI / ChatGPT API key in Settings first.")
            }
            val cleanModel = model.trim().ifBlank { AiRuntimeConfig.DEFAULT_OPENAI_MODEL }

            val messages = JSONArray()
                .put(JSONObject().put("role", "system").put("content", systemPrompt))
                .put(JSONObject().put("role", "user").put("content", userPrompt))

            val payload = JSONObject()
                .put("model", cleanModel)
                .put("messages", messages)
                .put("temperature", 0.2)
                .put("response_format", JSONObject().put("type", "json_object"))
                .toString()

            val endpoint = if (cleanBase.endsWith("/chat/completions")) {
                cleanBase
            } else {
                "$cleanBase/chat/completions"
            }

            val builder = Request.Builder()
                .url(endpoint)
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .post(payload.toRequestBody(JSON_MEDIA))
            if (cleanKey.isNotBlank()) {
                builder.header("Authorization", "Bearer $cleanKey")
            }

            httpClient.newCall(builder.build()).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IOException(extractProviderError("OpenAI", body, resp.code))
                }
                val root = JSONObject(body)
                val text = root.optJSONArray("choices")
                    ?.optJSONObject(0)
                    ?.optJSONObject("message")
                    ?.optString("content")
                    .orEmpty()
                if (text.isBlank()) {
                    throw IllegalStateException("OpenAI response was empty.")
                }
                stripJsonCodeFences(text)
            }
        }
    }

    suspend fun testOpenAi(apiKey: String, baseUrl: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val cleanKey = apiKey.trim()
                val cleanBase = normalizeBaseUrl(
                    rawUrl = baseUrl.ifBlank { AiRuntimeConfig.DEFAULT_OPENAI_BASE_URL },
                    requireNonEmpty = true
                )
                val endpoint = cleanBase
                    .removeSuffix("/chat/completions")
                    .trimEnd('/') + "/models"

                val builder = Request.Builder()
                    .url(endpoint)
                    .header("Accept", "application/json")
                    .get()
                if (cleanKey.isNotBlank()) {
                    builder.header("Authorization", "Bearer $cleanKey")
                }

                httpClient.newCall(builder.build()).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        throw IOException(extractProviderError("OpenAI", body, resp.code))
                    }
                    val count = JSONObject(body).optJSONArray("data")?.length() ?: 0
                    "Connected to OpenAI-compatible API ($count models visible)."
                }
            }
        }

    suspend fun generateWithOllama(
        baseUrl: String,
        model: String,
        apiKey: String,
        systemPrompt: String,
        userPrompt: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanBase = normalizeBaseUrl(baseUrl, requireNonEmpty = true)
            val cleanModel = model.trim().ifBlank { AiRuntimeConfig.DEFAULT_OLLAMA_MODEL }

            val messages = JSONArray()
                .put(JSONObject().put("role", "system").put("content", systemPrompt))
                .put(JSONObject().put("role", "user").put("content", userPrompt))

            val payload = JSONObject()
                .put("model", cleanModel)
                .put("stream", false)
                .put("format", "json")
                .put("messages", messages)
                .toString()

            val builder = Request.Builder()
                .url("$cleanBase/api/chat")
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .post(payload.toRequestBody(JSON_MEDIA))
            val cleanKey = apiKey.trim()
            if (cleanKey.isNotBlank()) {
                builder.header("Authorization", "Bearer $cleanKey")
            }

            localOllamaClient.newCall(builder.build()).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IOException(extractProviderError("Ollama", body, resp.code))
                }
                val root = JSONObject(body)
                val text = root.optJSONObject("message")?.optString("content").orEmpty()
                    .ifBlank { root.optString("response") }
                if (text.isBlank()) {
                    throw IllegalStateException("Ollama returned an empty response.")
                }
                stripJsonCodeFences(text)
            }
        }
    }

    suspend fun testOllama(baseUrl: String, apiKey: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val cleanBase = normalizeBaseUrl(baseUrl, requireNonEmpty = true)
                val builder = Request.Builder()
                    .url("$cleanBase/api/tags")
                    .header("Accept", "application/json")
                    .get()
                val cleanKey = apiKey.trim()
                if (cleanKey.isNotBlank()) {
                    builder.header("Authorization", "Bearer $cleanKey")
                }

                localOllamaClient.newCall(builder.build()).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        throw IOException(extractProviderError("Ollama", body, resp.code))
                    }
                    val modelsArr = JSONObject(body).optJSONArray("models")
                    val names = mutableListOf<String>()
                    if (modelsArr != null) {
                        for (i in 0 until minOf(modelsArr.length(), 4)) {
                            val n = modelsArr.optJSONObject(i)?.optString("name").orEmpty()
                            if (n.isNotBlank()) names += n
                        }
                    }
                    val count = modelsArr?.length() ?: 0
                    if (count == 0) {
                        "Ollama online (no models pulled yet)."
                    } else {
                        "Ollama online ($count models: ${names.joinToString(", ")})"
                    }
                }
            }
        }

    suspend fun generatePlainTextWithGeminiApi(
        apiKey: String,
        model: String,
        systemPrompt: String,
        userPrompt: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanKey = apiKey.trim()
            if (cleanKey.isBlank()) throw IllegalArgumentException("Enter a Gemini API key in Settings first.")
            val cleanModel = model.trim().ifBlank { AiRuntimeConfig.DEFAULT_GEMINI_API_MODEL }.removePrefix("models/")
            if (!SAFE_MODEL_NAME.matches(cleanModel)) throw IllegalArgumentException("Invalid Gemini model name.")
            val payload = JSONObject()
                .put("system_instruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt))))
                .put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", JSONArray().put(JSONObject().put("text", userPrompt)))))
                .put("generationConfig", JSONObject().put("temperature", 0.3).put("maxOutputTokens", 1024))
                .toString()
            val req = Request.Builder()
                .url("https://generativelanguage.googleapis.com/v1beta/models/$cleanModel:generateContent")
                .header("x-goog-api-key", cleanKey)
                .header("Content-Type", "application/json")
                .post(payload.toRequestBody(JSON_MEDIA))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) throw IOException(extractProviderError("Gemini API", body, resp.code))
                JSONObject(body).optJSONArray("candidates")?.optJSONObject(0)
                    ?.optJSONObject("content")?.optJSONArray("parts")?.optJSONObject(0)
                    ?.optString("text").orEmpty().trim()
            }
        }
    }

    suspend fun generateWithGeminiApiImage(
        apiKey: String,
        model: String,
        systemPrompt: String,
        userPrompt: String,
        jpegBase64: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanKey = apiKey.trim()
            if (cleanKey.isBlank()) throw IllegalArgumentException("Enter a Gemini API key in Settings first.")
            val cleanModel = model.trim().ifBlank { AiRuntimeConfig.DEFAULT_GEMINI_API_MODEL }.removePrefix("models/")
            if (!SAFE_MODEL_NAME.matches(cleanModel)) throw IllegalArgumentException("Invalid Gemini model name.")
            val parts = JSONArray()
                .put(JSONObject().put("text", userPrompt))
                .put(JSONObject().put("inline_data", JSONObject().put("mime_type", "image/jpeg").put("data", jpegBase64)))
            val payload = JSONObject()
                .put("system_instruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt))))
                .put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", parts)))
                .put("generationConfig", JSONObject().put("responseMimeType", "application/json").put("temperature", 0.2).put("maxOutputTokens", 2048))
                .toString()
            val req = Request.Builder()
                .url("https://generativelanguage.googleapis.com/v1beta/models/$cleanModel:generateContent")
                .header("x-goog-api-key", cleanKey)
                .header("Content-Type", "application/json")
                .post(payload.toRequestBody(JSON_MEDIA))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) throw IOException(extractProviderError("Gemini API", body, resp.code))
                val text = JSONObject(body).optJSONArray("candidates")?.optJSONObject(0)
                    ?.optJSONObject("content")?.optJSONArray("parts")?.optJSONObject(0)
                    ?.optString("text").orEmpty()
                stripJsonCodeFences(text)
            }
        }
    }

    suspend fun generatePlainTextWithOpenAi(
        apiKey: String,
        baseUrl: String,
        model: String,
        systemPrompt: String,
        userPrompt: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanKey = apiKey.trim()
            val cleanBase = normalizeBaseUrl(baseUrl.ifBlank { AiRuntimeConfig.DEFAULT_OPENAI_BASE_URL }, requireNonEmpty = true)
            val cleanModel = model.trim().ifBlank { AiRuntimeConfig.DEFAULT_OPENAI_MODEL }
            val messages = JSONArray()
                .put(JSONObject().put("role", "system").put("content", systemPrompt))
                .put(JSONObject().put("role", "user").put("content", userPrompt))
            val payload = JSONObject()
                .put("model", cleanModel)
                .put("messages", messages)
                .put("temperature", 0.3)
                .toString()
            val endpoint = if (cleanBase.endsWith("/chat/completions")) cleanBase else "$cleanBase/chat/completions"
            val builder = Request.Builder()
                .url(endpoint)
                .header("Content-Type", "application/json")
                .post(payload.toRequestBody(JSON_MEDIA))
            if (cleanKey.isNotBlank()) builder.header("Authorization", "Bearer $cleanKey")
            httpClient.newCall(builder.build()).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) throw IOException(extractProviderError("OpenAI", body, resp.code))
                JSONObject(body).optJSONArray("choices")?.optJSONObject(0)
                    ?.optJSONObject("message")?.optString("content").orEmpty().trim()
            }
        }
    }

    private fun normalizeBaseUrl(rawUrl: String, requireNonEmpty: Boolean): String {
        val trimmed = rawUrl.trim().trimEnd('/')
        if (trimmed.isBlank()) {
            if (requireNonEmpty) throw IllegalArgumentException("Enter a server URL first.")
            return ""
        }
        return PolicyGate.sanitizeHttpUrl(trimmed)?.trimEnd('/')
            ?: throw IllegalArgumentException("Enter a valid http:// or https:// URL.")
    }

    private fun extractProviderError(provider: String, body: String, code: Int): String {
        val parsed = runCatching {
            val json = JSONObject(body)
            json.optJSONObject("error")?.optString("message")
                ?.takeIf { it.isNotBlank() }
                ?: json.optString("error").takeIf { it.isNotBlank() }
                ?: json.optString("message").takeIf { it.isNotBlank() }
        }.getOrNull()
        val safeMsg = parsed?.take(220)
        return when {
            code == 401 || code == 403 -> "$provider authentication failed (HTTP $code). Check your API key."
            !safeMsg.isNullOrBlank() -> "$provider error ($code): $safeMsg"
            else -> "$provider request failed (HTTP $code)."
        }
    }

    private fun stripJsonCodeFences(raw: String): String {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("```")) return trimmed
        return trimmed
            .removePrefix("```json")
            .removePrefix("```JSON")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
    }

    companion object {
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
        private val SAFE_MODEL_NAME = Regex("^[A-Za-z0-9._:-]+$")
    }
}
