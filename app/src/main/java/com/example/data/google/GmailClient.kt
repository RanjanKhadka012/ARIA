package com.example.data.google

import android.util.Base64
import com.example.data.calendar.GoogleAuthUnauthorizedException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit

data class GmailMessageSummary(
    val id: String,
    val threadId: String,
    val subject: String,
    val from: String,
    val date: String,
    val snippet: String,
    val isUnread: Boolean
)

/**
 * Gmail REST API v1 client for reading recent inbox messages and sending
 * confirmation-approved emails from the chosen default Gmail account.
 */
class GmailClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()
) {
    suspend fun fetchProfileEmail(accessToken: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("$BASE_URL/users/me/profile")
                .header("Authorization", "Bearer $accessToken")
                .header("Accept", "application/json")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (resp.code == 401) throw GoogleAuthUnauthorizedException("Gmail authorization expired.")
                if (!resp.isSuccessful) throw IOException(extractError(body, resp.code))
                JSONObject(body).optString("emailAddress").trim().lowercase()
            }
        }
    }

    suspend fun fetchRecentMessages(
        accessToken: String,
        query: String = "in:inbox",
        maxResults: Int = 8
    ): Result<List<GmailMessageSummary>> = withContext(Dispatchers.IO) {
        runCatching {
            val listUrl = "$BASE_URL/users/me/messages".toHttpUrl().newBuilder()
                .addQueryParameter("maxResults", maxResults.coerceIn(1, 20).toString())
                .addQueryParameter("q", query.ifBlank { "in:inbox" })
                .build()

            val listReq = Request.Builder()
                .url(listUrl)
                .header("Authorization", "Bearer $accessToken")
                .header("Accept", "application/json")
                .get()
                .build()

            val ids = mutableListOf<String>()
            httpClient.newCall(listReq).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (resp.code == 401) throw GoogleAuthUnauthorizedException("Gmail authorization expired.")
                if (!resp.isSuccessful) throw IOException(extractError(body, resp.code))
                val arr = JSONObject(body).optJSONArray("messages")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val id = arr.optJSONObject(i)?.optString("id").orEmpty()
                        if (id.isNotBlank()) ids += id
                    }
                }
            }

            ids.mapNotNull { msgId ->
                fetchMessageMetadata(accessToken, msgId)
            }
        }
    }

    private fun fetchMessageMetadata(accessToken: String, messageId: String): GmailMessageSummary? {
        val url = "$BASE_URL/users/me/messages/$messageId".toHttpUrl().newBuilder()
            .addQueryParameter("format", "metadata")
            .addQueryParameter("metadataHeaders", "Subject")
            .addQueryParameter("metadataHeaders", "From")
            .addQueryParameter("metadataHeaders", "Date")
            .build()

        val req = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $accessToken")
            .header("Accept", "application/json")
            .get()
            .build()

        httpClient.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (resp.code == 401) throw GoogleAuthUnauthorizedException("Gmail authorization expired.")
            if (!resp.isSuccessful) return null

            val json = JSONObject(body)
            val snippet = json.optString("snippet", "").trim()
            val threadId = json.optString("threadId", "")
            val labelsArr = json.optJSONArray("labelIds")
            var isUnread = false
            if (labelsArr != null) {
                for (i in 0 until labelsArr.length()) {
                    if (labelsArr.optString(i) == "UNREAD") isUnread = true
                }
            }

            var subject = "(No subject)"
            var from = "Unknown sender"
            var date = ""
            val headers = json.optJSONObject("payload")?.optJSONArray("headers")
            if (headers != null) {
                for (i in 0 until headers.length()) {
                    val h = headers.optJSONObject(i) ?: continue
                    when (h.optString("name")) {
                        "Subject" -> subject = h.optString("value").ifBlank { "(No subject)" }
                        "From" -> from = h.optString("value").ifBlank { "Unknown sender" }
                        "Date" -> date = h.optString("value")
                    }
                }
            }
            return GmailMessageSummary(
                id = messageId,
                threadId = threadId,
                subject = subject,
                from = from,
                date = date,
                snippet = snippet,
                isUnread = isUnread
            )
        }
    }

    suspend fun sendMessage(
        accessToken: String,
        to: String,
        subject: String,
        body: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanTo = to.trim().replace("\r", "").replace("\n", "")
            val cleanSubject = subject.trim().replace("\r", "").replace("\n", "")
            val rawMime = buildString {
                append("To: ").append(cleanTo).append("\r\n")
                append("Subject: ").append(cleanSubject).append("\r\n")
                append("Content-Type: text/plain; charset=utf-8\r\n")
                append("\r\n")
                append(body)
            }
            val encodedRaw = Base64.encodeToString(
                rawMime.toByteArray(StandardCharsets.UTF_8),
                Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
            )
            val payload = JSONObject().put("raw", encodedRaw).toString()

            val req = Request.Builder()
                .url("$BASE_URL/users/me/messages/send")
                .header("Authorization", "Bearer $accessToken")
                .header("Accept", "application/json")
                .post(payload.toRequestBody(JSON_MEDIA))
                .build()

            httpClient.newCall(req).execute().use { resp ->
                val respBody = resp.body?.string().orEmpty()
                if (resp.code == 401) throw GoogleAuthUnauthorizedException("Gmail authorization expired.")
                if (!resp.isSuccessful) throw IOException(extractError(respBody, resp.code))
                JSONObject(respBody).optString("id")
            }
        }
    }

    suspend fun sendReplyMessage(
        accessToken: String,
        to: String,
        subject: String,
        body: String,
        threadId: String,
        inReplyToMessageId: String? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanTo = to.trim().replace("\r", "").replace("\n", "")
            val rawSub = subject.trim().replace("\r", "").replace("\n", "")
            val cleanSubject = if (rawSub.startsWith("Re:", ignoreCase = true)) rawSub else "Re: $rawSub"
            val cleanReplyId = inReplyToMessageId?.trim()?.replace("\r", "")?.replace("\n", "").orEmpty()
            val rawMime = buildString {
                append("To: ").append(cleanTo).append("\r\n")
                append("Subject: ").append(cleanSubject).append("\r\n")
                if (cleanReplyId.isNotBlank()) {
                    append("In-Reply-To: ").append(cleanReplyId).append("\r\n")
                    append("References: ").append(cleanReplyId).append("\r\n")
                }
                append("Content-Type: text/plain; charset=utf-8\r\n")
                append("\r\n")
                append(body)
            }
            val encodedRaw = Base64.encodeToString(
                rawMime.toByteArray(StandardCharsets.UTF_8),
                Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
            )
            val payload = JSONObject()
                .put("raw", encodedRaw)
                .apply {
                    if (threadId.isNotBlank()) put("threadId", threadId.trim())
                }
                .toString()

            val req = Request.Builder()
                .url("$BASE_URL/users/me/messages/send")
                .header("Authorization", "Bearer $accessToken")
                .header("Accept", "application/json")
                .post(payload.toRequestBody(JSON_MEDIA))
                .build()

            httpClient.newCall(req).execute().use { resp ->
                val respBody = resp.body?.string().orEmpty()
                if (resp.code == 401) throw GoogleAuthUnauthorizedException("Gmail authorization expired.")
                if (!resp.isSuccessful) throw IOException(extractError(respBody, resp.code))
                JSONObject(respBody).optString("id")
            }
        }
    }

    suspend fun fetchThreadMessages(
        accessToken: String,
        threadId: String
    ): Result<List<GmailThreadMessage>> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanId = threadId.trim()
            if (cleanId.isBlank()) throw IllegalArgumentException("Missing thread ID.")
            val url = "$BASE_URL/users/me/threads/$cleanId".toHttpUrl().newBuilder()
                .addQueryParameter("format", "full")
                .build()
            val req = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $accessToken")
                .header("Accept", "application/json")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (resp.code == 401) throw GoogleAuthUnauthorizedException("Gmail authorization expired.")
                if (!resp.isSuccessful) throw IOException(extractError(body, resp.code))
                val arr = JSONObject(body).optJSONArray("messages") ?: return@use emptyList()
                val out = mutableListOf<GmailThreadMessage>()
                for (i in 0 until arr.length()) {
                    val msg = arr.optJSONObject(i) ?: continue
                    val id = msg.optString("id")
                    val snippet = msg.optString("snippet").trim()
                    val internalDate = msg.optString("internalDate").toLongOrNull() ?: 0L
                    val payloadObj = msg.optJSONObject("payload")
                    var subject = ""
                    var from = ""
                    var date = ""
                    var messageIdHeader = ""
                    val headers = payloadObj?.optJSONArray("headers")
                    if (headers != null) {
                        for (j in 0 until headers.length()) {
                            val h = headers.optJSONObject(j) ?: continue
                            when (h.optString("name").lowercase()) {
                                "subject" -> subject = h.optString("value")
                                "from" -> from = h.optString("value")
                                "date" -> date = h.optString("value")
                                "message-id" -> messageIdHeader = h.optString("value")
                            }
                        }
                    }
                    val bodyText = extractPlainTextFromPayload(payloadObj).ifBlank { snippet }
                    out += GmailThreadMessage(
                        id = id,
                        threadId = cleanId,
                        subject = subject,
                        from = from,
                        date = date,
                        bodyText = bodyText.take(2500),
                        messageIdHeader = messageIdHeader,
                        internalDateMillis = internalDate
                    )
                }
                out
            }
        }
    }

    suspend fun hasReplySince(
        accessToken: String,
        threadId: String,
        recipientEmail: String,
        afterMillis: Long,
        myEmail: String
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            if (threadId.isNotBlank()) {
                val thread = fetchThreadMessages(accessToken, threadId).getOrThrow()
                return@runCatching thread.any { msg ->
                    val fromLower = msg.from.lowercase()
                    msg.internalDateMillis > afterMillis &&
                        (myEmail.isBlank() || !fromLower.contains(myEmail.lowercase()))
                }
            }
            val cleanRecipient = recipientEmail.trim().lowercase()
            if (cleanRecipient.isBlank()) return@runCatching false
            val msgs = fetchRecentMessages(accessToken, query = "from:$cleanRecipient", maxResults = 5).getOrThrow()
            msgs.any { it.date.isNotBlank() } && msgs.isNotEmpty()
        }
    }

    private fun extractPlainTextFromPayload(payload: JSONObject?): String {
        if (payload == null) return ""
        val mime = payload.optString("mimeType")
        val bodyData = payload.optJSONObject("body")?.optString("data").orEmpty()
        if (mime.startsWith("text/plain") && bodyData.isNotBlank()) {
            return decodeBase64Url(bodyData)
        }
        val parts = payload.optJSONArray("parts")
        if (parts != null) {
            for (i in 0 until parts.length()) {
                val part = parts.optJSONObject(i) ?: continue
                val text = extractPlainTextFromPayload(part)
                if (text.isNotBlank()) return text
            }
        }
        if (bodyData.isNotBlank() && mime.startsWith("text/")) {
            return decodeBase64Url(bodyData)
                .replace(Regex("<[^>]+>"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
        }
        return ""
    }

    private fun decodeBase64Url(data: String): String = runCatching {
        val bytes = Base64.decode(data, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        String(bytes, StandardCharsets.UTF_8).trim()
    }.getOrDefault("")

    suspend fun fetchSentRecipients(
        accessToken: String,
        query: String = "in:sent",
        maxResults: Int = 25
    ): Result<List<SentRecipientHit>> = withContext(Dispatchers.IO) {
        runCatching {
            val listUrl = "$BASE_URL/users/me/messages".toHttpUrl().newBuilder()
                .addQueryParameter("maxResults", maxResults.coerceIn(1, 50).toString())
                .addQueryParameter("q", query.ifBlank { "in:sent" })
                .build()

            val listReq = Request.Builder()
                .url(listUrl)
                .header("Authorization", "Bearer $accessToken")
                .header("Accept", "application/json")
                .get()
                .build()

            val ids = mutableListOf<String>()
            httpClient.newCall(listReq).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (resp.code == 401) throw GoogleAuthUnauthorizedException("Gmail authorization expired.")
                if (!resp.isSuccessful) throw IOException(extractError(body, resp.code))
                val arr = JSONObject(body).optJSONArray("messages")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val id = arr.optJSONObject(i)?.optString("id").orEmpty()
                        if (id.isNotBlank()) ids += id
                    }
                }
            }

            val aggregated = mutableMapOf<String, SentRecipientHit>()
            for (msgId in ids) {
                val url = "$BASE_URL/users/me/messages/$msgId".toHttpUrl().newBuilder()
                    .addQueryParameter("format", "metadata")
                    .addQueryParameter("metadataHeaders", "To")
                    .addQueryParameter("metadataHeaders", "Cc")
                    .build()
                val req = Request.Builder()
                    .url(url)
                    .header("Authorization", "Bearer $accessToken")
                    .header("Accept", "application/json")
                    .get()
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (resp.code == 401) throw GoogleAuthUnauthorizedException("Gmail authorization expired.")
                    if (!resp.isSuccessful) return@use
                    val json = JSONObject(body)
                    val internalDate = json.optString("internalDate").toLongOrNull() ?: 0L
                    val headers = json.optJSONObject("payload")?.optJSONArray("headers") ?: return@use
                    for (i in 0 until headers.length()) {
                        val h = headers.optJSONObject(i) ?: continue
                        val name = h.optString("name")
                        if (!name.equals("To", ignoreCase = true) && !name.equals("Cc", ignoreCase = true)) continue
                        val addresses = parseEmailAddressHeader(h.optString("value"))
                        for ((email, displayName) in addresses) {
                            val existing = aggregated[email]
                            if (existing == null) {
                                aggregated[email] = SentRecipientHit(
                                    email = email,
                                    displayName = displayName,
                                    sentCount = 1,
                                    lastSentMillis = internalDate
                                )
                            } else {
                                aggregated[email] = existing.copy(
                                    displayName = existing.displayName.ifBlank { displayName },
                                    sentCount = existing.sentCount + 1,
                                    lastSentMillis = maxOf(existing.lastSentMillis, internalDate)
                                )
                            }
                        }
                    }
                }
            }
            aggregated.values.toList()
        }
    }

    private fun extractError(body: String, code: Int): String {
        val msg = runCatching {
            JSONObject(body).optJSONObject("error")?.optString("message")
        }.getOrNull()
        return if (!msg.isNullOrBlank()) "Gmail error ($code): $msg" else "Gmail request failed (HTTP $code)."
    }

    companion object {
        private const val BASE_URL = "https://gmail.googleapis.com/gmail/v1"
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
        private val EMAIL_EXTRACT_REGEX = Regex("([A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,})")

        fun parseEmailAddressHeader(headerValue: String): List<Pair<String, String>> {
            if (headerValue.isBlank()) return emptyList()
            val results = mutableListOf<Pair<String, String>>()
            val parts = headerValue.split(Regex(",(?=(?:[^\"]*\"[^\"]*\")*[^\"]*$)"))
            for (part in parts) {
                val trimmed = part.trim()
                if (trimmed.isBlank()) continue
                val emailMatch = EMAIL_EXTRACT_REGEX.find(trimmed) ?: continue
                val email = emailMatch.groupValues[1].trim().lowercase()
                val rawName = trimmed.substringBefore("<")
                    .replace("\"", "")
                    .trim()
                val displayName = if (rawName.contains("@") || rawName.isBlank()) "" else rawName
                results += email to displayName
            }
            return results
        }
    }
}

data class SentRecipientHit(
    val email: String,
    val displayName: String,
    val sentCount: Int,
    val lastSentMillis: Long
)

data class GmailThreadMessage(
    val id: String,
    val threadId: String,
    val subject: String,
    val from: String,
    val date: String,
    val bodyText: String,
    val messageIdHeader: String = "",
    val internalDateMillis: Long = 0L
)
