package com.example.ai

enum class AiProvider(val label: String, val shortLabel: String) {
    HOSTED_GEMINI("Hosted Gemini (Built-in)", "Built-in"),
    GEMINI_API_KEY("Gemini API Key", "Gemini API"),
    OPENAI("ChatGPT / OpenAI", "OpenAI"),
    OLLAMA("Local Ollama", "Ollama"),
    CUSTOM_SERVER("Self-Hosted ARIA Server", "Custom");

    companion object {
        fun fromName(raw: String?): AiProvider =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) }
                ?: HOSTED_GEMINI
    }
}

data class AiRuntimeConfig(
    val provider: AiProvider = AiProvider.HOSTED_GEMINI,
    val geminiApiKey: String = "",
    val geminiApiModel: String = DEFAULT_GEMINI_API_MODEL,
    val openAiApiKey: String = "",
    val openAiBaseUrl: String = DEFAULT_OPENAI_BASE_URL,
    val openAiModel: String = DEFAULT_OPENAI_MODEL,
    val ollamaBaseUrl: String = "",
    val ollamaModel: String = DEFAULT_OLLAMA_MODEL,
    val ollamaApiKey: String = "",
    val selfHostedLlmUrl: String = "",
    val useHostedFallback: Boolean = true
) {
    companion object {
        const val DEFAULT_GEMINI_API_MODEL = "gemini-2.5-flash"
        const val DEFAULT_OPENAI_BASE_URL = "https://api.openai.com/v1"
        const val DEFAULT_OPENAI_MODEL = "gpt-4o-mini"
        const val DEFAULT_OLLAMA_MODEL = "llama3.2"
    }
}
