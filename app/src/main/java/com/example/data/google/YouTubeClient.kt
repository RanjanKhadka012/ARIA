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

data class YouTubeMediaItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val isPlaylist: Boolean = false,
    val isMusic: Boolean = false
) {
    fun launchUrl(forMusicApp: Boolean): String {
        return if (forMusicApp || isMusic) {
            if (isPlaylist) "https://music.youtube.com/playlist?list=$id"
            else "https://music.youtube.com/watch?v=$id"
        } else {
            if (isPlaylist) "https://www.youtube.com/playlist?list=$id"
            else "https://www.youtube.com/watch?v=$id"
        }
    }
}

/**
 * YouTube Data API v3 client supporting both YouTube and YouTube Music libraries,
 * playlists, liked tracks/videos, and media search.
 */
class YouTubeClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()
) {
    suspend fun fetchMyPlaylists(accessToken: String, maxResults: Int = 12): Result<List<YouTubeMediaItem>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = "$BASE_URL/playlists".toHttpUrl().newBuilder()
                    .addQueryParameter("part", "snippet,contentDetails")
                    .addQueryParameter("mine", "true")
                    .addQueryParameter("maxResults", maxResults.coerceIn(1, 25).toString())
                    .build()
                val req = Request.Builder()
                    .url(url)
                    .header("Authorization", "Bearer $accessToken")
                    .header("Accept", "application/json")
                    .get()
                    .build()

                httpClient.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (resp.code == 401) throw GoogleAuthUnauthorizedException("YouTube authorization expired.")
                    if (!resp.isSuccessful) throw IOException(extractError(body, resp.code))
                    val items = JSONObject(body).optJSONArray("items") ?: JSONArray()
                    (0 until items.length()).mapNotNull { idx ->
                        val obj = items.optJSONObject(idx) ?: return@mapNotNull null
                        val id = obj.optString("id")
                        if (id.isBlank()) return@mapNotNull null
                        val snippet = obj.optJSONObject("snippet")
                        val count = obj.optJSONObject("contentDetails")?.optInt("itemCount", 0) ?: 0
                        YouTubeMediaItem(
                            id = id,
                            title = snippet?.optString("title", "Playlist").orEmpty(),
                            subtitle = "$count items · Playlist",
                            isPlaylist = true
                        )
                    }
                }
            }
        }

    suspend fun fetchLikedMedia(
        accessToken: String,
        musicOnly: Boolean = false,
        maxResults: Int = 12
    ): Result<List<YouTubeMediaItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "$BASE_URL/videos".toHttpUrl().newBuilder()
                .addQueryParameter("part", "snippet")
                .addQueryParameter("myRating", "like")
                .addQueryParameter("maxResults", maxResults.coerceIn(1, 25).toString())
                .build()
            val req = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $accessToken")
                .header("Accept", "application/json")
                .get()
                .build()

            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (resp.code == 401) throw GoogleAuthUnauthorizedException("YouTube authorization expired.")
                if (!resp.isSuccessful) throw IOException(extractError(body, resp.code))
                val items = JSONObject(body).optJSONArray("items") ?: JSONArray()
                (0 until items.length()).mapNotNull { idx ->
                    val obj = items.optJSONObject(idx) ?: return@mapNotNull null
                    val id = obj.optString("id")
                    if (id.isBlank()) return@mapNotNull null
                    val snippet = obj.optJSONObject("snippet")
                    val categoryId = snippet?.optString("categoryId").orEmpty()
                    if (musicOnly && categoryId != "10") return@mapNotNull null
                    YouTubeMediaItem(
                        id = id,
                        title = snippet?.optString("title", "Video").orEmpty(),
                        subtitle = snippet?.optString("channelTitle", "YouTube").orEmpty(),
                        isPlaylist = false,
                        isMusic = musicOnly || categoryId == "10"
                    )
                }
            }
        }
    }

    suspend fun searchMedia(
        accessToken: String,
        query: String,
        musicOnly: Boolean = false,
        maxResults: Int = 10
    ): Result<List<YouTubeMediaItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val urlBuilder = "$BASE_URL/search".toHttpUrl().newBuilder()
                .addQueryParameter("part", "snippet")
                .addQueryParameter("type", "video")
                .addQueryParameter("q", query.trim())
                .addQueryParameter("maxResults", maxResults.coerceIn(1, 20).toString())
            if (musicOnly) {
                urlBuilder.addQueryParameter("videoCategoryId", "10")
            }
            val req = Request.Builder()
                .url(urlBuilder.build())
                .header("Authorization", "Bearer $accessToken")
                .header("Accept", "application/json")
                .get()
                .build()

            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (resp.code == 401) throw GoogleAuthUnauthorizedException("YouTube authorization expired.")
                if (!resp.isSuccessful) throw IOException(extractError(body, resp.code))
                val items = JSONObject(body).optJSONArray("items") ?: JSONArray()
                (0 until items.length()).mapNotNull { idx ->
                    val obj = items.optJSONObject(idx) ?: return@mapNotNull null
                    val id = obj.optJSONObject("id")?.optString("videoId").orEmpty()
                    if (id.isBlank()) return@mapNotNull null
                    val snippet = obj.optJSONObject("snippet")
                    YouTubeMediaItem(
                        id = id,
                        title = snippet?.optString("title", "Result").orEmpty(),
                        subtitle = snippet?.optString("channelTitle", "").orEmpty(),
                        isPlaylist = false,
                        isMusic = musicOnly
                    )
                }
            }
        }
    }

    private fun extractError(body: String, code: Int): String {
        val msg = runCatching {
            JSONObject(body).optJSONObject("error")?.optString("message")
        }.getOrNull()
        return if (!msg.isNullOrBlank()) "YouTube error ($code): $msg" else "YouTube request failed (HTTP $code)."
    }

    companion object {
        private const val BASE_URL = "https://www.googleapis.com/youtube/v3"
    }
}
