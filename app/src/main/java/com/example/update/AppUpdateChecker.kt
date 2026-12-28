package com.example.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.BuildConfig
import com.example.actions.PolicyGate
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.UpdateAvailability
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

enum class UpdateSource(val label: String) {
    GOOGLE_PLAY("Google Play"),
    RELEASE_FEED("Release Feed")
}

data class AvailableUpdate(
    val versionKey: String,
    val versionLabel: String,
    val releaseNotes: String,
    val source: UpdateSource,
    val releaseUrl: String? = null,
    val playUpdateInfo: AppUpdateInfo? = null
)

sealed interface UpdateCheckResult {
    data class Available(val update: AvailableUpdate) : UpdateCheckResult
    data class UpToDate(val message: String) : UpdateCheckResult
    data class Unavailable(val message: String) : UpdateCheckResult
}

/**
 * Google Play Policy-compliant update checker:
 * 1. Checks Google Play In-App Updates when installed from Google Play.
 * 2. Optionally checks a user-configured HTTPS release feed (e.g., GitHub Releases API latest endpoint).
 * Never downloads or sideloads APKs directly (no REQUEST_INSTALL_PACKAGES).
 */
class AppUpdateChecker(
    private val context: Context,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()
) {
    val currentVersionName: String = BuildConfig.VERSION_NAME
    val currentVersionCode: Int = BuildConfig.VERSION_CODE

    suspend fun checkForUpdates(feedUrl: String): UpdateCheckResult {
        // 1. Try Google Play In-App Updates first
        val playUpdate = checkGooglePlayUpdate()
        if (playUpdate != null) {
            return UpdateCheckResult.Available(playUpdate)
        }

        // 2. If user configured a release/GitHub JSON feed URL, check it
        val cleanFeed = feedUrl.trim()
        if (cleanFeed.isNotBlank()) {
            return checkReleaseFeed(cleanFeed)
        }

        return UpdateCheckResult.UpToDate(
            "You're on v$currentVersionName (build $currentVersionCode). No Play update is available right now."
        )
    }

    private suspend fun checkGooglePlayUpdate(): AvailableUpdate? = suspendCancellableCoroutine { cont ->
        runCatching {
            val manager = AppUpdateManagerFactory.create(context.applicationContext)
            manager.appUpdateInfo
                .addOnSuccessListener { info ->
                    if (!cont.isActive) return@addOnSuccessListener
                    val isAvailable = info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE &&
                        (info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE) ||
                            info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE))
                    if (isAvailable) {
                        val code = info.availableVersionCode()
                        cont.resume(
                            AvailableUpdate(
                                versionKey = "play:$code",
                                versionLabel = "Version code $code",
                                releaseNotes = "A newer version of ARIA is available on Google Play.",
                                source = UpdateSource.GOOGLE_PLAY,
                                releaseUrl = "https://play.google.com/store/apps/details?id=${context.packageName}",
                                playUpdateInfo = info
                            )
                        )
                    } else {
                        cont.resume(null)
                    }
                }
                .addOnFailureListener {
                    // Expected on sideloaded / debug / AI Studio emulator builds (ERROR_APP_NOT_OWNED)
                    if (cont.isActive) cont.resume(null)
                }
        }.onFailure {
            if (cont.isActive) cont.resume(null)
        }
    }

    private suspend fun checkReleaseFeed(rawUrl: String): UpdateCheckResult = withContext(Dispatchers.IO) {
        val sanitized = PolicyGate.sanitizeHttpUrl(rawUrl)
            ?: return@withContext UpdateCheckResult.Unavailable("Enter a valid https:// update feed URL.")
        if (!sanitized.startsWith("https://", ignoreCase = true)) {
            return@withContext UpdateCheckResult.Unavailable("Update feed URL must use https://.")
        }
        return@withContext runCatching {
            val req = Request.Builder()
                .url(sanitized)
                .header("Accept", "application/json")
                .header("User-Agent", "ARIA-Android/$currentVersionName")
                .get()
                .build()

            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IOException("Update check failed (HTTP ${resp.code}).")
                }
                val json = JSONObject(body)
                // Support both GitHub Releases API schema and custom { versionCode, versionName, notes, url }
                val remoteCode = json.optInt("versionCode", -1)
                val remoteTag = json.optString("tag_name")
                    .ifBlank { json.optString("versionName") }
                    .ifBlank { json.optString("version") }
                    .trim()
                val cleanRemoteName = remoteTag.removePrefix("v").removePrefix("V")
                val notes = json.optString("notes")
                    .ifBlank { json.optString("body") }
                    .ifBlank { "A newer version of ARIA is available." }
                    .take(600)
                val htmlUrl = json.optString("url")
                    .ifBlank { json.optString("html_url") }
                    .let { PolicyGate.sanitizeHttpUrl(it) }
                    ?.takeIf { it.startsWith("https://", ignoreCase = true) }

                val isNewer = when {
                    remoteCode > 0 -> remoteCode > currentVersionCode
                    cleanRemoteName.isNotBlank() -> isSemverNewer(cleanRemoteName, currentVersionName)
                    else -> false
                }

                if (isNewer) {
                    val label = when {
                        cleanRemoteName.isNotBlank() && remoteCode > 0 -> "v$cleanRemoteName (build $remoteCode)"
                        cleanRemoteName.isNotBlank() -> "v$cleanRemoteName"
                        else -> "Build $remoteCode"
                    }
                    UpdateCheckResult.Available(
                        AvailableUpdate(
                            versionKey = "feed:${cleanRemoteName.ifBlank { remoteCode.toString() }}",
                            versionLabel = label,
                            releaseNotes = notes,
                            source = UpdateSource.RELEASE_FEED,
                            releaseUrl = htmlUrl
                        )
                    )
                } else {
                    UpdateCheckResult.UpToDate("You're up to date on v$currentVersionName (build $currentVersionCode).")
                }
            }
        }.getOrElse { err ->
            UpdateCheckResult.Unavailable(err.localizedMessage ?: "Unable to check update feed right now.")
        }
    }

    fun openUpdateDestination(update: AvailableUpdate) {
        val url = update.releaseUrl
        if (update.source == UpdateSource.GOOGLE_PLAY) {
            val marketIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("market://details?id=${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val launchedMarket = runCatching { context.startActivity(marketIntent); true }.getOrDefault(false)
            if (launchedMarket) return
        }
        if (!url.isNullOrBlank()) {
            val safe = PolicyGate.sanitizeHttpUrl(url) ?: return
            runCatching {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse(safe)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
    }

    companion object {
        fun isSemverNewer(remote: String, current: String): Boolean {
            val remoteParts = remote.split(Regex("[^0-9]+")).filter { it.isNotBlank() }.map { it.toIntOrNull() ?: 0 }
            val currentParts = current.split(Regex("[^0-9]+")).filter { it.isNotBlank() }.map { it.toIntOrNull() ?: 0 }
            val maxLen = maxOf(remoteParts.size, currentParts.size)
            for (i in 0 until maxLen) {
                val r = remoteParts.getOrElse(i) { 0 }
                val c = currentParts.getOrElse(i) { 0 }
                if (r != c) return r > c
            }
            return false
        }
    }
}
