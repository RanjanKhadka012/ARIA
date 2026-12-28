package com.example.data.calendar

import android.accounts.Account
import android.accounts.AccountManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.example.data.local.AriaGoogleApp
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

data class GoogleUserInfo(
    val email: String,
    val displayName: String
)

sealed interface GoogleAuthOutcome {
    data class Authorized(
        val accessToken: String,
        val grantedScopes: Set<String> = emptySet(),
        val accountEmailHint: String? = null
    ) : GoogleAuthOutcome
    data class NeedsResolution(
        val pendingIntent: PendingIntent,
        val accountEmailHint: String? = null
    ) : GoogleAuthOutcome
    data class Error(val message: String) : GoogleAuthOutcome
}

/**
 * Multi-account Google OAuth 2.0 manager built on Android AccountManager chooser +
 * Google Identity Services AuthorizationClient.
 */
object GoogleCalendarAuthManager {
    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    const val SCOPE_CALENDAR_EVENTS = "https://www.googleapis.com/auth/calendar.events"
    const val SCOPE_CALENDAR_READONLY = "https://www.googleapis.com/auth/calendar.readonly"
    const val SCOPE_GMAIL_READONLY = "https://www.googleapis.com/auth/gmail.readonly"
    const val SCOPE_GMAIL_SEND = "https://www.googleapis.com/auth/gmail.send"
    const val SCOPE_DOCS = "https://www.googleapis.com/auth/documents"
    const val SCOPE_SHEETS = "https://www.googleapis.com/auth/spreadsheets"
    const val SCOPE_DRIVE_READONLY = "https://www.googleapis.com/auth/drive.readonly"
    const val SCOPE_YOUTUBE_READONLY = "https://www.googleapis.com/auth/youtube.readonly"
    const val SCOPE_CONTACTS_READONLY = "https://www.googleapis.com/auth/contacts.readonly"
    const val SCOPE_DIRECTORY_READONLY = "https://www.googleapis.com/auth/directory.readonly"
    const val SCOPE_USERINFO_EMAIL = "https://www.googleapis.com/auth/userinfo.email"
    const val SCOPE_USERINFO_PROFILE = "https://www.googleapis.com/auth/userinfo.profile"

    val DIRECTORY_SCOPES: List<Scope> = listOf(
        Scope(SCOPE_CONTACTS_READONLY),
        Scope(SCOPE_DIRECTORY_READONLY),
        Scope(SCOPE_USERINFO_EMAIL),
        Scope(SCOPE_USERINFO_PROFILE)
    )

    val CALENDAR_SCOPES: List<Scope> = listOf(
        Scope(SCOPE_CALENDAR_EVENTS),
        Scope(SCOPE_CALENDAR_READONLY)
    )

    val ALL_WORKSPACE_SCOPES: List<Scope> = listOf(
        Scope(SCOPE_CALENDAR_EVENTS),
        Scope(SCOPE_CALENDAR_READONLY),
        Scope(SCOPE_GMAIL_READONLY),
        Scope(SCOPE_GMAIL_SEND),
        Scope(SCOPE_DOCS),
        Scope(SCOPE_SHEETS),
        Scope(SCOPE_DRIVE_READONLY),
        Scope(SCOPE_YOUTUBE_READONLY),
        Scope(SCOPE_USERINFO_EMAIL),
        Scope(SCOPE_USERINFO_PROFILE)
    )

    fun scopesForApp(app: AriaGoogleApp?): List<Scope> = when (app) {
        null -> ALL_WORKSPACE_SCOPES
        AriaGoogleApp.CALENDAR -> listOf(
            Scope(SCOPE_CALENDAR_EVENTS),
            Scope(SCOPE_CALENDAR_READONLY),
            Scope(SCOPE_USERINFO_EMAIL),
            Scope(SCOPE_USERINFO_PROFILE)
        )
        AriaGoogleApp.GMAIL -> listOf(
            Scope(SCOPE_GMAIL_READONLY),
            Scope(SCOPE_GMAIL_SEND),
            Scope(SCOPE_USERINFO_EMAIL),
            Scope(SCOPE_USERINFO_PROFILE)
        )
        AriaGoogleApp.DOCS -> listOf(
            Scope(SCOPE_DOCS),
            Scope(SCOPE_DRIVE_READONLY),
            Scope(SCOPE_USERINFO_EMAIL),
            Scope(SCOPE_USERINFO_PROFILE)
        )
        AriaGoogleApp.SHEETS -> listOf(
            Scope(SCOPE_SHEETS),
            Scope(SCOPE_DRIVE_READONLY),
            Scope(SCOPE_USERINFO_EMAIL),
            Scope(SCOPE_USERINFO_PROFILE)
        )
        AriaGoogleApp.YOUTUBE,
        AriaGoogleApp.YOUTUBE_MUSIC -> listOf(
            Scope(SCOPE_YOUTUBE_READONLY),
            Scope(SCOPE_USERINFO_EMAIL),
            Scope(SCOPE_USERINFO_PROFILE)
        )
    }

    fun buildChooseGoogleAccountIntent(): Intent =
        AccountManager.newChooseAccountIntent(
            null,
            null,
            arrayOf("com.google"),
            null,
            null,
            null,
            null
        )

    suspend fun authorizeCalendar(
        context: Context,
        accountEmail: String? = null,
        scopes: List<Scope> = ALL_WORKSPACE_SCOPES,
        forceSelectAccount: Boolean = false
    ): GoogleAuthOutcome = suspendCancellableCoroutine { cont ->
        val builder = AuthorizationRequest.builder()
            .setRequestedScopes(scopes)

        val cleanEmail = accountEmail?.trim()?.takeIf { it.isNotBlank() }
        if (cleanEmail != null) {
            builder.setAccount(Account(cleanEmail, "com.google"))
        } else if (forceSelectAccount) {
            builder.setPrompt(AuthorizationRequest.Prompt.SELECT_ACCOUNT)
        }

        Identity.getAuthorizationClient(context)
            .authorize(builder.build())
            .addOnSuccessListener { result ->
                if (!cont.isActive) return@addOnSuccessListener
                val token = result.accessToken
                val granted = result.grantedScopes.toSet()
                if (result.hasResolution() && result.pendingIntent != null) {
                    cont.resume(GoogleAuthOutcome.NeedsResolution(result.pendingIntent!!, cleanEmail))
                } else if (!token.isNullOrBlank()) {
                    cont.resume(GoogleAuthOutcome.Authorized(token, granted, cleanEmail))
                } else {
                    cont.resume(
                        GoogleAuthOutcome.Error(
                            "Google authorization completed without an access token."
                        )
                    )
                }
            }
            .addOnFailureListener { e ->
                if (!cont.isActive) return@addOnFailureListener
                cont.resume(GoogleAuthOutcome.Error(formatAuthException(e)))
            }
    }

    fun parseAuthorizationIntent(
        context: Context,
        data: Intent?,
        accountEmailHint: String? = null
    ): GoogleAuthOutcome {
        if (data == null) {
            return GoogleAuthOutcome.Error("Google authorization was cancelled.")
        }
        return try {
            val result = Identity.getAuthorizationClient(context)
                .getAuthorizationResultFromIntent(data)
            val token = result.accessToken
            val granted = result.grantedScopes.toSet()
            if (!token.isNullOrBlank()) {
                GoogleAuthOutcome.Authorized(token, granted, accountEmailHint)
            } else {
                GoogleAuthOutcome.Error("No Google access token returned.")
            }
        } catch (e: ApiException) {
            GoogleAuthOutcome.Error(formatAuthException(e))
        } catch (e: Exception) {
            GoogleAuthOutcome.Error(e.localizedMessage ?: "Google authorization failed.")
        }
    }

    suspend fun fetchUserInfo(accessToken: String): Result<GoogleUserInfo> =
        withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder()
                    .url("https://www.googleapis.com/oauth2/v2/userinfo")
                    .header("Authorization", "Bearer $accessToken")
                    .header("Accept", "application/json")
                    .get()
                    .build()

                httpClient.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        throw IllegalStateException("Unable to read Google profile (HTTP ${resp.code}).")
                    }
                    val json = JSONObject(body)
                    val email = json.optString("email").trim().lowercase()
                    if (email.isBlank()) {
                        throw IllegalStateException("Google profile did not include an email address.")
                    }
                    val name = json.optString("name").trim().ifBlank { email.substringBefore("@") }
                    GoogleUserInfo(email = email, displayName = name)
                }
            }
        }

    private fun formatAuthException(e: Exception): String {
        if (e is ApiException) {
            return when (e.statusCode) {
                CommonStatusCodes.CANCELED -> "Google authorization cancelled."
                CommonStatusCodes.SIGN_IN_REQUIRED ->
                    "No Google account is signed in on this device. Add a Google account in Android Settings first."
                CommonStatusCodes.NETWORK_ERROR ->
                    "Network error while contacting Google authorization services."
                CommonStatusCodes.DEVELOPER_ERROR ->
                    "Google OAuth client is not configured for this app signature yet."
                else -> "Google authorization failed (code ${e.statusCode}): ${e.localizedMessage ?: "Unavailable"}"
            }
        }
        return e.localizedMessage ?: "Unable to authorize Google account."
    }
}
