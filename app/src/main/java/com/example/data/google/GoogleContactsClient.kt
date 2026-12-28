package com.example.data.google

import com.example.data.calendar.GoogleAuthUnauthorizedException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

data class GoogleDirectoryContact(
    val email: String,
    val displayName: String,
    val organization: String = "",
    val source: String = "CONTACT" // "CONTACT" or "DIRECTORY"
)

/**
 * Google People API client for personal Google Contacts and Workspace Organization Directory lookup.
 * Fails gracefully when the account does not hold contacts.readonly or directory.readonly scopes.
 */
class GoogleContactsClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
) {
    suspend fun fetchConnections(
        accessToken: String,
        pageSize: Int = 100
    ): Result<List<GoogleDirectoryContact>> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "$BASE_URL/people/me/connections".toHttpUrl().newBuilder()
                .addQueryParameter("personFields", "names,emailAddresses,organizations")
                .addQueryParameter("pageSize", pageSize.coerceIn(1, 200).toString())
                .build()
            val req = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $accessToken")
                .header("Accept", "application/json")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (resp.code == 401) throw GoogleAuthUnauthorizedException("Google Contacts authorization expired.")
                if (!resp.isSuccessful) throw IOException(extractError(body, resp.code))
                parsePeopleArray(JSONObject(body).optJSONArray("connections"), source = "CONTACT")
            }
        }
    }

    suspend fun searchContacts(
        accessToken: String,
        query: String,
        pageSize: Int = 15
    ): Result<List<GoogleDirectoryContact>> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanQuery = query.trim()
            if (cleanQuery.isBlank()) return@runCatching emptyList()
            val url = "$BASE_URL/people:searchContacts".toHttpUrl().newBuilder()
                .addQueryParameter("query", cleanQuery)
                .addQueryParameter("readMask", "names,emailAddresses,organizations")
                .addQueryParameter("pageSize", pageSize.coerceIn(1, 30).toString())
                .build()
            val req = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $accessToken")
                .header("Accept", "application/json")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (resp.code == 401) throw GoogleAuthUnauthorizedException("Google Contacts authorization expired.")
                if (!resp.isSuccessful) throw IOException(extractError(body, resp.code))
                val results = JSONObject(body).optJSONArray("results") ?: return@use emptyList()
                val people = JSONArray()
                for (i in 0 until results.length()) {
                    results.optJSONObject(i)?.optJSONObject("person")?.let { people.put(it) }
                }
                parsePeopleArray(people, source = "CONTACT")
            }
        }
    }

    suspend fun searchOrganizationDirectory(
        accessToken: String,
        query: String,
        pageSize: Int = 15
    ): Result<List<GoogleDirectoryContact>> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanQuery = query.trim()
            if (cleanQuery.isBlank()) return@runCatching emptyList()
            val url = "$BASE_URL/people:searchDirectoryPeople".toHttpUrl().newBuilder()
                .addQueryParameter("query", cleanQuery)
                .addQueryParameter("readMask", "names,emailAddresses,organizations")
                .addQueryParameter("sources", "DIRECTORY_SOURCE_TYPE_DOMAIN_PROFILE")
                .addQueryParameter("sources", "DIRECTORY_SOURCE_TYPE_DOMAIN_CONTACT")
                .addQueryParameter("pageSize", pageSize.coerceIn(1, 30).toString())
                .build()
            val req = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $accessToken")
                .header("Accept", "application/json")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (resp.code == 401) throw GoogleAuthUnauthorizedException("Directory authorization expired.")
                if (!resp.isSuccessful) throw IOException(extractError(body, resp.code))
                parsePeopleArray(JSONObject(body).optJSONArray("people"), source = "DIRECTORY")
            }
        }
    }

    private fun parsePeopleArray(
        array: JSONArray?,
        source: String
    ): List<GoogleDirectoryContact> {
        if (array == null) return emptyList()
        val out = mutableListOf<GoogleDirectoryContact>()
        for (i in 0 until array.length()) {
            val person = array.optJSONObject(i) ?: continue
            val emails = person.optJSONArray("emailAddresses") ?: continue
            val displayName = person.optJSONArray("names")
                ?.optJSONObject(0)
                ?.optString("displayName")
                ?.trim()
                .orEmpty()
            val org = person.optJSONArray("organizations")
                ?.optJSONObject(0)
                ?.let { orgObj ->
                    val name = orgObj.optString("name").trim()
                    val title = orgObj.optString("title").trim()
                    listOf(title, name).filter { it.isNotBlank() }.joinToString(" · ")
                }
                .orEmpty()

            for (j in 0 until emails.length()) {
                val email = emails.optJSONObject(j)
                    ?.optString("value")
                    ?.trim()
                    ?.lowercase()
                    .orEmpty()
                if (email.contains("@")) {
                    out += GoogleDirectoryContact(
                        email = email,
                        displayName = displayName.ifBlank { email.substringBefore("@") },
                        organization = org,
                        source = source
                    )
                }
            }
        }
        return out
    }

    private fun extractError(body: String, code: Int): String {
        val msg = runCatching {
            JSONObject(body).optJSONObject("error")?.optString("message")
        }.getOrNull()
        return if (!msg.isNullOrBlank()) "People API error ($code): $msg" else "People API failed (HTTP $code)."
    }

    companion object {
        private const val BASE_URL = "https://people.googleapis.com/v1"
    }
}
