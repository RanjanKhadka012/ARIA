package com.example.voice

/**
 * Cleans markdown, bullets, URLs, and raw formatting tokens so both
 * on-device and cloud TTS engines sound natural and conversational.
 */
object SpeechTextFormatter {
    private val URL_REGEX = Regex("""https?://\S+""")
    private val MARKDOWN_LINK_REGEX = Regex("""\[([^\]]+)]\([^)]+\)""")
    private val EMAIL_ANGLE_REGEX = Regex("""<[^>]+@[^>]+>""")
    private val MULTI_SPACE_REGEX = Regex("""\s+""")
    private val EMOJI_SYMBOLS_REGEX = Regex("""[\u2600-\u27BF\uD83C-\uDBFF\uDC00-\uDFFF]+""")

    fun formatForSpeech(raw: String, maxChars: Int = 900): String {
        if (raw.isBlank()) return ""
        var text = raw
            .replace(MARKDOWN_LINK_REGEX, "$1")
            .replace(URL_REGEX, "link")
            .replace(EMAIL_ANGLE_REGEX, "")
            .replace(EMOJI_SYMBOLS_REGEX, "")
            .replace("**", "")
            .replace("__", "")
            .replace("`", "")
            .replace("###", "")
            .replace("##", "")
            .replace("#", "")
            .replace("•", ". ")
            .replace("·", ", ")
            .replace("—", ", ")
            .replace("–", " to ")
            .replace("\n", ". ")
            .replace("\\n", ". ")
            .replace("e.g.", "for example")
            .replace("i.e.", "that is")
            .replace("mins", "minutes")
            .replace("min.", "minutes")
            .replace("hrs", "hours")
            .replace("hr.", "hour")
            .replace("...", ". ")

        text = text.replace(Regex("""\.{2,}"""), ".")
            .replace(Regex("""\s*\.\s*\."""), ".")
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()

        if (text.length > maxChars) {
            val cut = text.lastIndexOf('.', maxChars)
            text = if (cut > maxChars / 2) text.substring(0, cut + 1) else text.take(maxChars)
        }
        return text
    }
}
