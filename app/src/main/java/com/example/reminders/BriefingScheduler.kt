package com.example.reminders

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.example.data.calendar.DeviceCalendarBridge
import com.example.data.local.AriaDatabase
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.AriaRepository
import com.example.data.security.KeystoreCryptoVault
import com.example.service.AriaOverlayService
import com.example.util.DateTimeUtils
import kotlinx.coroutines.flow.first
import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * WorkManager worker that posts scheduled Morning & Evening briefings
 * summarizing today's events, open tasks, and pending follow-ups.
 */
class BriefingWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val kind = inputData.getString(KEY_BRIEFING_KIND) ?: KIND_MORNING
        val prefsRepo = UserPreferencesRepository(applicationContext)
        val prefs = prefsRepo.preferencesFlow.first()

        val enabled = if (kind == KIND_MORNING) prefs.morningDailySummary else prefs.eveningDailySummary
        if (!enabled || !prefs.visualNotifications) return Result.success()

        val repo = AriaRepository(
            dao = AriaDatabase.getInstance(applicationContext).ariaDao(),
            calendarBridge = DeviceCalendarBridge(applicationContext),
            prefsRepo = prefsRepo,
            vault = KeystoreCryptoVault(applicationContext)
        )

        val today = DateTimeUtils.todayIso()
        val events = repo.getCombinedEventsForDate(
            dateIso = today,
            includeDeviceCalendar = prefs.deviceCalendarConnected,
            includeGoogleCalendar = prefs.googleCalendarConnected
        )
        val pendingTasks = repo.getPendingTasks()
        val dueTodayOrOverdue = pendingTasks.count { it.dueDateIso <= today }
        val pendingFollowUps = repo.getPendingFollowUps().count { it.checkAfterMillis <= System.currentTimeMillis() }

        val title = if (kind == KIND_MORNING) "Good morning — ARIA Briefing" else "Evening wrap-up — ARIA"
        val summary = buildString {
            append(if (events.isEmpty()) "No events scheduled" else "${events.size} event(s) today")
            if (events.isNotEmpty()) {
                val first = events.first()
                append(" (first: ${first.title} at ${DateTimeUtils.formatTime12h(first.startTime24h)})")
            }
            append(" · $dueTodayOrOverdue task(s) due")
            if (pendingFollowUps > 0) append(" · $pendingFollowUps follow-up(s) to check")
        }

        postNotification(
            context = applicationContext,
            notificationId = if (kind == KIND_MORNING) NOTIF_MORNING else NOTIF_EVENING,
            title = title,
            body = summary,
            audible = prefs.audibleAlerts,
            launchAction = if (kind == KIND_MORNING) LAUNCH_ACTION_BRIEFING_MORNING else LAUNCH_ACTION_BRIEFING_EVENING
        )
        return Result.success()
    }

    companion object {
        const val KEY_BRIEFING_KIND = "briefing_kind"
        const val KIND_MORNING = "morning"
        const val KIND_EVENING = "evening"
        const val LAUNCH_ACTION_BRIEFING_MORNING = "launch_briefing_morning"
        const val LAUNCH_ACTION_BRIEFING_EVENING = "launch_briefing_evening"
        private const val NOTIF_MORNING = 7101
        private const val NOTIF_EVENING = 7102
        const val CHANNEL_BRIEFINGS = "aria_daily_briefings"
        const val CHANNEL_BRIEFINGS_SILENT = "aria_daily_briefings_silent"

        internal fun postNotification(
            context: Context,
            notificationId: Int,
            title: String,
            body: String,
            audible: Boolean,
            launchAction: String
        ) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) return
            }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channelId = if (audible) CHANNEL_BRIEFINGS else CHANNEL_BRIEFINGS_SILENT
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    channelId,
                    if (audible) "ARIA Daily Briefings" else "ARIA Briefings (Silent)",
                    if (audible) NotificationManager.IMPORTANCE_DEFAULT else NotificationManager.IMPORTANCE_LOW
                ).apply {
                    if (!audible) setSound(null, null)
                }
                manager.createNotificationChannel(channel)
            }
            val tapIntent = Intent(context, MainActivity::class.java).apply {
                putExtra(AriaOverlayService.EXTRA_LAUNCH_ACTION, launchAction)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pi = PendingIntent.getActivity(
                context,
                notificationId,
                tapIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val notification = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(android.R.drawable.ic_menu_today)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setContentIntent(pi)
                .setAutoCancel(true)
                .build()
            manager.notify(notificationId, notification)
        }
    }
}

/**
 * Periodic worker that checks overdue email follow-ups and notifies the user
 * ONLY when no reply has arrived yet.
 */
class FollowUpCheckWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val prefsRepo = UserPreferencesRepository(applicationContext)
        val prefs = prefsRepo.preferencesFlow.first()
        val repo = AriaRepository(
            dao = AriaDatabase.getInstance(applicationContext).ariaDao(),
            calendarBridge = DeviceCalendarBridge(applicationContext),
            prefsRepo = prefsRepo,
            vault = KeystoreCryptoVault(applicationContext)
        )
        val now = System.currentTimeMillis()
        val dueFollowUps = repo.getPendingFollowUps().filter { it.checkAfterMillis <= now }
        if (dueFollowUps.isEmpty()) return Result.success()

        for (item in dueFollowUps) {
            val replied = runCatching {
                repo.checkFollowUpReplied(item).getOrDefault(false)
            }.getOrDefault(false)
            if (replied) {
                repo.updateFollowUpStatus(item, "REPLIED")
            } else {
                repo.updateFollowUpStatus(item, "NOTIFIED")
                if (prefs.visualNotifications) {
                    val subjectNote = if (item.subject.isNotBlank()) " regarding \"${item.subject}\"" else ""
                    BriefingWorker.postNotification(
                        context = applicationContext,
                        notificationId = 7200 + (item.id.toInt() % 50),
                        title = "Follow-up reminder: ${item.recipientName}",
                        body = "No reply detected from ${item.recipientName}$subjectNote yet.",
                        audible = prefs.audibleAlerts,
                        launchAction = LAUNCH_ACTION_FOLLOW_UPS
                    )
                }
            }
        }
        return Result.success()
    }

    companion object {
        const val LAUNCH_ACTION_FOLLOW_UPS = "launch_follow_ups"
    }
}

object BriefingScheduler {
    private const val WORK_MORNING = "aria_morning_briefing"
    private const val WORK_EVENING = "aria_evening_briefing"
    private const val WORK_FOLLOW_UPS = "aria_follow_up_checker"

    fun scheduleBriefing(context: Context, kind: String, time24h: String) {
        val delayMs = computeInitialDelayMillis(time24h)
        val input = Data.Builder().putString(BriefingWorker.KEY_BRIEFING_KIND, kind).build()
        val request = PeriodicWorkRequestBuilder<BriefingWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .setInputData(input)
            .build()
        val workName = if (kind == BriefingWorker.KIND_MORNING) WORK_MORNING else WORK_EVENING
        WorkManager.getInstance(context.applicationContext)
            .enqueueUniquePeriodicWork(workName, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    fun cancelBriefing(context: Context, kind: String) {
        val workName = if (kind == BriefingWorker.KIND_MORNING) WORK_MORNING else WORK_EVENING
        WorkManager.getInstance(context.applicationContext).cancelUniqueWork(workName)
    }

    fun scheduleFollowUpChecker(context: Context) {
        val request = PeriodicWorkRequestBuilder<FollowUpCheckWorker>(4, TimeUnit.HOURS)
            .setInitialDelay(15, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context.applicationContext)
            .enqueueUniquePeriodicWork(WORK_FOLLOW_UPS, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    private fun computeInitialDelayMillis(time24h: String): Long {
        val parts = time24h.trim().split(":")
        val hour = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 8
        val minute = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= now.timeInMillis) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        return (target.timeInMillis - now.timeInMillis).coerceAtLeast(60_000L)
    }
}
