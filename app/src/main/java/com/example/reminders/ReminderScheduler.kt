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
import androidx.work.Data
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.example.util.DateTimeUtils
import java.util.UUID
import java.util.concurrent.TimeUnit

class ReminderWorker(
    context: Context,
    params: WorkerParameters
) : Worker(context, params) {

    override fun doWork(): Result {
        val visualEnabled = inputData.getBoolean(KEY_VISUAL_ENABLED, true)
        if (!visualEnabled) return Result.success()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return Result.success()
        }

        val description = inputData.getString(KEY_DESCRIPTION) ?: "Reminder due"
        val audibleEnabled = inputData.getBoolean(KEY_AUDIBLE_ENABLED, true)
        val reminderId = inputData.getLong(KEY_REMINDER_ID, System.currentTimeMillis())

        val channelId = if (audibleEnabled) CHANNEL_AUDIBLE else CHANNEL_SILENT
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                if (audibleEnabled) "ARIA Reminders (Audible)" else "ARIA Reminders (Silent)",
                if (audibleEnabled) NotificationManager.IMPORTANCE_HIGH else NotificationManager.IMPORTANCE_LOW
            ).apply {
                if (!audibleEnabled) setSound(null, null)
            }
            manager.createNotificationChannel(channel)
        }

        val tapIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            applicationContext,
            reminderId.toInt(),
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(applicationContext, channelId)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("ARIA Reminder")
            .setContentText(description)
            .setPriority(
                if (audibleEnabled) NotificationCompat.PRIORITY_HIGH
                else NotificationCompat.PRIORITY_LOW
            )
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        manager.notify(reminderId.toInt(), notification)
        return Result.success()
    }

    companion object {
        const val KEY_REMINDER_ID = "reminder_id"
        const val KEY_DESCRIPTION = "description"
        const val KEY_VISUAL_ENABLED = "visual_enabled"
        const val KEY_AUDIBLE_ENABLED = "audible_enabled"
        private const val CHANNEL_AUDIBLE = "aria_reminders_audible"
        private const val CHANNEL_SILENT = "aria_reminders_silent"
    }
}

object ReminderScheduler {
    fun schedule(
        context: Context,
        reminderId: Long,
        description: String,
        dateIso: String,
        time24h: String,
        visualEnabled: Boolean,
        audibleEnabled: Boolean
    ): String {
        val targetMillis = DateTimeUtils.toEpochMillis(dateIso, time24h)
        val delayMillis = (targetMillis - System.currentTimeMillis()).coerceAtLeast(1_000L)

        val input = Data.Builder()
            .putLong(ReminderWorker.KEY_REMINDER_ID, reminderId)
            .putString(ReminderWorker.KEY_DESCRIPTION, description)
            .putBoolean(ReminderWorker.KEY_VISUAL_ENABLED, visualEnabled)
            .putBoolean(ReminderWorker.KEY_AUDIBLE_ENABLED, audibleEnabled)
            .build()

        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
            .setInputData(input)
            .addTag("aria_reminder_$reminderId")
            .build()

        WorkManager.getInstance(context.applicationContext).enqueue(request)
        return request.id.toString()
    }

    fun cancel(context: Context, workRequestId: String?) {
        if (workRequestId.isNullOrBlank()) return
        runCatching {
            WorkManager.getInstance(context.applicationContext)
                .cancelWorkById(UUID.fromString(workRequestId))
        }
    }
}
