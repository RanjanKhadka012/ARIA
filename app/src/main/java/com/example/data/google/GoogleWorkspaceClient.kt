package com.example.data.google

import com.example.data.calendar.GoogleAuthUnauthorizedException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

data class WorkspaceFileSummary(
    val id: String,
    val name: String,
    val modifiedTime: String,
    val webViewLink: String,
    val isSheet: Boolean
)

/**
 * Direct REST client for Google Drive (listing Docs/Sheets), Google Docs API v1,
 * and Google Sheets API v4 using OAuth 2.0 Bearer tokens.
 */
class GoogleWorkspaceClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()
) {
    suspend fun listGoogleDocs(accessToken: String, query: String? = null): Result<List<WorkspaceFileSummary>> =
        listDriveFiles(accessToken, DOC_MIME, isSheet = false, nameQuery = query)

    suspend fun listGoogleSheets(accessToken: String, query: String? = null): Result<List<WorkspaceFileSummary>> =
        listDriveFiles(accessToken, SHEET_MIME, isSheet = true, nameQuery = query)

    private suspend fun listDriveFiles(
        accessToken: String,
        mimeType: String,
        isSheet: Boolean,
        nameQuery: String?
    ): Result<List<WorkspaceFileSummary>> = withContext(Dispatchers.IO) {
        runCatching {
            val safeQuery = nameQuery?.trim()?.replace("'", "\\'")
            val q = buildString {
                append("mimeType = '$mimeType' and trashed = false")
                if (!safeQuery.isNullOrBlank()) {
                    append(" and name contains '$safeQuery'")
                }
            }
            val url = "https://www.googleapis.com/drive/v3/files".toHttpUrl().newBuilder()
                .addQueryParameter("q", q)
                .addQueryParameter("pageSize", "15")
                .addQueryParameter("orderBy", "modifiedTime desc")
                .addQueryParameter("fields", "files(id,name,modifiedTime,webViewLink)")
                .build()

            val req = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $accessToken")
                .header("Accept", "application/json")
                .get()
                .build()

            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (resp.code == 401) throw GoogleAuthUnauthorizedException("Google authorization expired.")
                if (!resp.isSuccessful) throw IOException(extractError("Drive", body, resp.code))
                val files = JSONObject(body).optJSONArray("files") ?: JSONArray()
                (0 until files.length()).mapNotNull { idx ->
                    val obj = files.optJSONObject(idx) ?: return@mapNotNull null
                    val id = obj.optString("id")
                    if (id.isBlank()) return@mapNotNull null
                    val fallbackLink = if (isSheet) {
                        "https://docs.google.com/spreadsheets/d/$id/edit"
                    } else {
                        "https://docs.google.com/document/d/$id/edit"
                    }
                    WorkspaceFileSummary(
                        id = id,
                        name = obj.optString("name", "Untitled"),
                        modifiedTime = obj.optString("modifiedTime", ""),
                        webViewLink = obj.optString("webViewLink", fallbackLink).ifBlank { fallbackLink },
                        isSheet = isSheet
                    )
                }
            }
        }
    }

    // --- Google Docs API v1 ---
    suspend fun createDocument(
        accessToken: String,
        title: String,
        initialText: String = ""
    ): Result<WorkspaceFileSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().put("title", title.trim().ifBlank { "ARIA Document" })
            val req = Request.Builder()
                .url("https://docs.googleapis.com/v1/documents")
                .header("Authorization", "Bearer $accessToken")
                .header("Accept", "application/json")
                .post(payload.toString().toRequestBody(JSON_MEDIA))
                .build()

            val docId: String
            val docTitle: String
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (resp.code == 401) throw GoogleAuthUnauthorizedException("Google Docs authorization expired.")
                if (!resp.isSuccessful) throw IOException(extractError("Google Docs", body, resp.code))
                val json = JSONObject(body)
                docId = json.optString("documentId")
                docTitle = json.optString("title", title)
            }

            if (initialText.isNotBlank() && docId.isNotBlank()) {
                appendTextToDocumentInternal(accessToken, docId, initialText)
            }

            WorkspaceFileSummary(
                id = docId,
                name = docTitle,
                modifiedTime = "",
                webViewLink = "https://docs.google.com/document/d/$docId/edit",
                isSheet = false
            )
        }
    }

    suspend fun appendTextToDocument(
        accessToken: String,
        documentId: String,
        textToAppend: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            appendTextToDocumentInternal(accessToken, documentId, textToAppend)
        }
    }

    private fun appendTextToDocumentInternal(
        accessToken: String,
        documentId: String,
        textToAppend: String
    ) {
        val textNormalized = if (textToAppend.endsWith("\n")) textToAppend else "$textToAppend\n"
        val bodyJson = JSONObject().put(
            "requests",
            JSONArray().put(
                JSONObject().put(
                    "insertText",
                    JSONObject()
                        .put("text", textNormalized)
                        .put("endOfSegmentLocation", JSONObject().put("segmentId", ""))
                )
            )
        )
        val req = Request.Builder()
            .url("https://docs.googleapis.com/v1/documents/$documentId:batchUpdate")
            .header("Authorization", "Bearer $accessToken")
            .header("Accept", "application/json")
            .post(bodyJson.toString().toRequestBody(JSON_MEDIA))
            .build()

        httpClient.newCall(req).execute().use { resp ->
            val respBody = resp.body?.string().orEmpty()
            if (resp.code == 401) throw GoogleAuthUnauthorizedException("Google Docs authorization expired.")
            if (!resp.isSuccessful) throw IOException(extractError("Google Docs", respBody, resp.code))
        }
    }

    suspend fun readDocumentPreview(accessToken: String, documentId: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder()
                    .url("https://docs.googleapis.com/v1/documents/$documentId")
                    .header("Authorization", "Bearer $accessToken")
                    .header("Accept", "application/json")
                    .get()
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (resp.code == 401) throw GoogleAuthUnauthorizedException("Google Docs authorization expired.")
                    if (!resp.isSuccessful) throw IOException(extractError("Google Docs", body, resp.code))
                    extractDocPlainText(JSONObject(body))
                }
            }
        }

    internal fun extractDocPlainText(docJson: JSONObject): String {
        val sb = StringBuilder()
        val contentArr = docJson.optJSONObject("body")?.optJSONArray("content") ?: return ""
        for (i in 0 until contentArr.length()) {
            val elem = contentArr.optJSONObject(i) ?: continue
            val para = elem.optJSONObject("paragraph") ?: continue
            val elements = para.optJSONArray("elements") ?: continue
            for (j in 0 until elements.length()) {
                val runText = elements.optJSONObject(j)
                    ?.optJSONObject("textRun")
                    ?.optString("content")
                    .orEmpty()
                sb.append(runText)
                if (sb.length > 2000) break
            }
            if (sb.length > 2000) break
        }
        return sb.toString().trim()
    }

    // --- Google Sheets API v4 ---
    suspend fun createSpreadsheet(
        accessToken: String,
        title: String,
        initialRows: List<List<String>> = emptyList()
    ): Result<WorkspaceFileSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().put(
                "properties",
                JSONObject().put("title", title.trim().ifBlank { "ARIA Spreadsheet" })
            )
            val req = Request.Builder()
                .url("https://sheets.googleapis.com/v4/spreadsheets")
                .header("Authorization", "Bearer $accessToken")
                .header("Accept", "application/json")
                .post(payload.toString().toRequestBody(JSON_MEDIA))
                .build()

            val sheetId: String
            val sheetTitle: String
            val url: String
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (resp.code == 401) throw GoogleAuthUnauthorizedException("Google Sheets authorization expired.")
                if (!resp.isSuccessful) throw IOException(extractError("Google Sheets", body, resp.code))
                val json = JSONObject(body)
                sheetId = json.optString("spreadsheetId")
                sheetTitle = json.optJSONObject("properties")?.optString("title", title) ?: title
                url = json.optString("spreadsheetUrl", "https://docs.google.com/spreadsheets/d/$sheetId/edit")
            }

            if (initialRows.isNotEmpty() && sheetId.isNotBlank()) {
                appendRowsInternal(accessToken, sheetId, "A1", initialRows)
            }

            WorkspaceFileSummary(
                id = sheetId,
                name = sheetTitle,
                modifiedTime = "",
                webViewLink = url,
                isSheet = true
            )
        }
    }

    suspend fun readSpreadsheetValues(
        accessToken: String,
        spreadsheetId: String,
        range: String = "A1:F20"
    ): Result<List<List<String>>> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("https://sheets.googleapis.com/v4/spreadsheets/$spreadsheetId/values/$range")
                .header("Authorization", "Bearer $accessToken")
                .header("Accept", "application/json")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (resp.code == 401) throw GoogleAuthUnauthorizedException("Google Sheets authorization expired.")
                if (!resp.isSuccessful) throw IOException(extractError("Google Sheets", body, resp.code))
                val rows = JSONObject(body).optJSONArray("values") ?: JSONArray()
                (0 until rows.length()).map { r ->
                    val rowArr = rows.optJSONArray(r) ?: JSONArray()
                    (0 until rowArr.length()).map { c -> rowArr.optString(c) }
                }
            }
        }
    }

    suspend fun appendSpreadsheetRow(
        accessToken: String,
        spreadsheetId: String,
        values: List<String>,
        range: String = "A1"
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            appendRowsInternal(accessToken, spreadsheetId, range, listOf(values))
        }
    }

    private fun appendRowsInternal(
        accessToken: String,
        spreadsheetId: String,
        range: String,
        rows: List<List<String>>
    ) {
        val valuesJson = JSONArray().apply {
            rows.forEach { r -> put(JSONArray(r)) }
        }
        val payload = JSONObject().put("values", valuesJson)
        val url = "https://sheets.googleapis.com/v4/spreadsheets/$spreadsheetId/values/$range:append"
            .toHttpUrl().newBuilder()
            .addQueryParameter("valueInputOption", "USER_ENTERED")
            .build()
        val req = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $accessToken")
            .header("Accept", "application/json")
            .post(payload.toString().toRequestBody(JSON_MEDIA))
            .build()

        httpClient.newCall(req).execute().use { resp ->
            val respBody = resp.body?.string().orEmpty()
            if (resp.code == 401) throw GoogleAuthUnauthorizedException("Google Sheets authorization expired.")
            if (!resp.isSuccessful) throw IOException(extractError("Google Sheets", respBody, resp.code))
        }
    }

    private fun extractError(service: String, body: String, code: Int): String {
        val msg = runCatching {
            JSONObject(body).optJSONObject("error")?.optString("message")
        }.getOrNull()
        return if (!msg.isNullOrBlank()) "$service error ($code): $msg" else "$service request failed (HTTP $code)."
    }

    companion object {
        private const val DOC_MIME = "application/vnd.google-apps.document"
        private const val SHEET_MIME = "application/vnd.google-apps.spreadsheet"
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    }
}
