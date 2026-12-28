package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.actions.PolicyGate
import com.example.ai.AriaActionType
import com.example.ai.CommandPlan
import com.example.ai.PlannedStep
import com.example.data.calendar.GoogleAuthUnauthorizedException
import com.example.data.google.GmailClient
import com.example.data.google.GoogleWorkspaceClient
import com.example.data.google.YouTubeClient
import com.example.data.google.YouTubeMediaItem
import com.example.data.local.AriaGoogleApp
import com.example.data.preferences.UserPreferencesRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MultiAccountAndWorkspaceTest {

    private fun mockHttpClient(handler: (okhttp3.Request) -> Pair<Int, String>): OkHttpClient {
        val interceptor = Interceptor { chain ->
            val req = chain.request()
            val (code, body) = handler(req)
            Response.Builder()
                .request(req)
                .protocol(Protocol.HTTP_1_1)
                .code(code)
                .message("OK")
                .body(body.toResponseBody("application/json; charset=utf-8".toMediaType()))
                .build()
        }
        return OkHttpClient.Builder().addInterceptor(interceptor).build()
    }

    @Test
    fun `GmailClient fetches profile, parses inbox messages, and raises 401 on expired token`() = runBlocking {
        val client = GmailClient(
            mockHttpClient { req ->
                val url = req.url.toString()
                when {
                    url.endsWith("/users/me/profile") -> 200 to """{"emailAddress":"Work@Gmail.com"}"""
                    url.contains("/users/me/messages/m1") -> 200 to """
                        {
                          "id":"m1","threadId":"t1","labelIds":["INBOX","UNREAD"],
                          "snippet":"Assignment 4 posted",
                          "payload":{"headers":[
                            {"name":"Subject","value":"CS4500 Update"},
                            {"name":"From","value":"Prof <prof@uni.edu>"}
                          ]}
                        }
                    """.trimIndent()
                    url.contains("/users/me/messages") -> 200 to """{"messages":[{"id":"m1"}]}"""
                    else -> 404 to "{}"
                }
            }
        )

        val email = client.fetchProfileEmail("tok").getOrThrow()
        assertEquals("work@gmail.com", email)

        val msgs = client.fetchRecentMessages("tok").getOrThrow()
        assertEquals(1, msgs.size)
        assertTrue(msgs[0].isUnread)
        assertEquals("CS4500 Update", msgs[0].subject)

        val unauthorizedClient = GmailClient(mockHttpClient { 401 to """{"error":{"message":"Expired"}}""" })
        val err = unauthorizedClient.fetchProfileEmail("bad").exceptionOrNull()
        assertTrue(err is GoogleAuthUnauthorizedException)
    }

    @Test
    fun `GoogleWorkspaceClient extracts doc plain text and parses Drive list and Sheets values`() = runBlocking {
        val client = GoogleWorkspaceClient(
            mockHttpClient { req ->
                val url = req.url.toString()
                when {
                    url.contains("/drive/v3/files") -> 200 to """
                        {"files":[{"id":"d1","name":"Project Notes","modifiedTime":"2026-12-05T10:00:00Z","webViewLink":"https://docs.google.com/document/d/d1/edit"}]}
                    """.trimIndent()
                    url.contains("/values/") -> 200 to """{"values":[["Date","Item"],["Dec 5","Demo"]]}"""
                    else -> 200 to "{}"
                }
            }
        )

        val docs = client.listGoogleDocs("tok").getOrThrow()
        assertEquals(1, docs.size)
        assertEquals("Project Notes", docs[0].name)
        assertFalse(docs[0].isSheet)

        val rows = client.readSpreadsheetValues("tok", "s1").getOrThrow()
        assertEquals(2, rows.size)
        assertEquals(listOf("Dec 5", "Demo"), rows[1])

        val docJson = JSONObject(
            """
            {
              "body": {
                "content": [
                  {"paragraph":{"elements":[{"textRun":{"content":"Hello ARIA\n"}}]}},
                  {"paragraph":{"elements":[{"textRun":{"content":"Second line"}}]}}
                ]
              }
            }
            """.trimIndent()
        )
        assertEquals("Hello ARIA\nSecond line", client.extractDocPlainText(docJson))
    }

    @Test
    fun `YouTubeClient filters liked songs in musicOnly mode and builds app URLs`() = runBlocking {
        val client = YouTubeClient(
            mockHttpClient { req ->
                val url = req.url.toString()
                when {
                    url.contains("/videos") -> 200 to """
                        {"items":[
                          {"id":"vid1","snippet":{"title":"Podcast","channelTitle":"Talks","categoryId":"22"}},
                          {"id":"mus1","snippet":{"title":"Lo-Fi Beats","channelTitle":"Chill","categoryId":"10"}}
                        ]}
                    """.trimIndent()
                    url.contains("/playlists") -> 200 to """
                        {"items":[{"id":"pl1","snippet":{"title":"Focus Mix"},"contentDetails":{"itemCount":24}}]}
                    """.trimIndent()
                    else -> 200 to "{}"
                }
            }
        )

        val musicLiked = client.fetchLikedMedia("tok", musicOnly = true).getOrThrow()
        assertEquals(1, musicLiked.size)
        assertEquals("mus1", musicLiked[0].id)
        assertTrue(musicLiked[0].launchUrl(forMusicApp = true).startsWith("https://music.youtube.com/watch?v="))

        val playlists = client.fetchMyPlaylists("tok").getOrThrow()
        assertEquals(1, playlists.size)
        assertEquals(
            "https://www.youtube.com/playlist?list=pl1",
            YouTubeMediaItem("pl1", "Focus Mix", "24 items", isPlaylist = true).launchUrl(forMusicApp = false)
        )
    }

    @Test
    fun `UserPreferencesRepository manages multiple accounts and per-app defaults`() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val repo = UserPreferencesRepository(ctx)

        repo.assignDefaultsIfMissing("personal@gmail.com", AriaGoogleApp.entries)
        repo.setDefaultAccountForApp(AriaGoogleApp.GMAIL, "work@gmail.com")
        repo.setDefaultAccountForApp(AriaGoogleApp.DOCS, "work@gmail.com")
        repo.setDefaultAccountForApp(AriaGoogleApp.YOUTUBE_MUSIC, "music@gmail.com")

        val prefs = repo.preferencesFlow.first()
        assertEquals("work@gmail.com", prefs.defaultEmailFor(AriaGoogleApp.GMAIL))
        assertEquals("work@gmail.com", prefs.defaultEmailFor(AriaGoogleApp.DOCS))
        assertEquals("personal@gmail.com", prefs.defaultEmailFor(AriaGoogleApp.CALENDAR))
        assertEquals("music@gmail.com", prefs.defaultEmailFor(AriaGoogleApp.YOUTUBE_MUSIC))

        repo.replaceRemovedAccountDefaults("work@gmail.com", "personal@gmail.com")
        val afterRemove = repo.preferencesFlow.first()
        assertEquals("personal@gmail.com", afterRemove.defaultEmailFor(AriaGoogleApp.GMAIL))
        assertEquals("personal@gmail.com", afterRemove.defaultEmailFor(AriaGoogleApp.DOCS))
        assertEquals("music@gmail.com", afterRemove.defaultEmailFor(AriaGoogleApp.YOUTUBE_MUSIC))
    }

    @Test
    fun `PolicyGate allows YouTube Music Docs Sheets and enforces confirmation on Gmail send`() {
        val plan = CommandPlan(
            assistantReply = "Opening YouTube Music and preparing email",
            steps = listOf(
                PlannedStep(1, AriaActionType.OPEN_APP, targetNameOrUrl = "YouTube Music"),
                PlannedStep(2, AriaActionType.OPEN_APP, targetNameOrUrl = "Google Docs"),
                PlannedStep(3, AriaActionType.SEND_EMAIL, recipient = "a@b.com", requiresConfirmation = false)
            )
        )
        val eval = PolicyGate.evaluate(plan)
        assertTrue(eval.blockedReasons.isEmpty())
        assertEquals(3, eval.safePlan.steps.size)
        assertTrue(eval.safePlan.steps[2].requiresConfirmation)
    }
}
