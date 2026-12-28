package com.example.data.lms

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
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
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
import java.util.concurrent.TimeUnit

/**
 * Periodic WorkManager worker that syncs Canvas LMS assignments in the background
 * and posts a local alert if an unsubmitted assignment is due today or tomorrow.
 */
class CanvasSyncWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val prefsRepo = UserPreferencesRepository(applicationContext)
        val prefs = prefsRepo.preferencesFlow.first()
        if (!prefs.canvasConnected || !prefs.canvasBgSyncEnabled) {
            return Result.success()
        }

        val repo = AriaRepository(
            dao = AriaDatabase.getInstance(applicationContext).ariaDao(),
            calendarBridge = DeviceCalendarBridge(applicationContext),
            prefsRepo = prefsRepo,
            vault = KeystoreCryptoVault(applicationContext)
        )

        val res = repo.syncCanvasAssignments()
        val assignments = res.getOrNull() ?: return Result.retry()

        val today = DateTimeUtils.todayIso()
        val tomorrow = DateTimeUtils.tomorrowIso()
        val dueSoon = assignments.filter {
            !it.submitted && (it.dueDateIso == today || it.dueDateIso == tomorrow)
        }

        if (dueSoon.isNotEmpty() && prefs.visualNotifications) {
            postDueNotification(dueSoon.size, dueSoon.first().title, dueSoon.first().dueDisplay, prefs.audibleAlerts)
        }
        return Result.success()
    }

    private fun postDueNotification(count: Int, firstTitle: String, dueDisplay: String, audible: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = if (audible) CHANNEL_AUDIBLE else CHANNEL_SILENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Canvas Assignment Alerts",
                if (audible) NotificationManager.IMPORTANCE_DEFAULT else NotificationManager.IMPORTANCE_LOW
            ).apply {
                if (!audible) setSound(null, null)
            }
            manager.createNotificationChannel(channel)
        }

        val tapIntent = Intent(applicationContext, MainActivity::class.java).apply {
            action = AriaOverlayService.ACTION_CHECK_ASSIGNMENTS
            putExtra(AriaOverlayService.EXTRA_LAUNCH_ACTION, AriaOverlayService.LAUNCH_ACTION_CANVAS)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            applicationContext,
            6104,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val summary = if (count == 1) {
            "$firstTitle ($dueDisplay)"
        } else {
            "$count Canvas assignments due soon — next: $firstTitle"
        }

        val notif = NotificationCompat.Builder(applicationContext, channelId)
            .setSmallIcon(android.R.drawable.ic_menu_agenda)
            .setContentTitle("Upcoming Canvas Assignments")
            .setContentText(summary)
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()

        manager.notify(6104, notif)
    }

    companion object {
        private const val WORK_NAME = "aria_canvas_periodic_sync"
        private const val CHANNEL_AUDIBLE = "aria_canvas_audible"
        private const val CHANNEL_SILENT = "aria_canvas_silent"

        fun schedulePeriodic(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<CanvasSyncWorker>(6, TimeUnit.HOURS)
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }

        fun cancelPeriodic(context: Context) {
            WorkManager.getInstance(context.applicationContext).cancelUniqueWork(WORK_NAME)
        }
    }
}
