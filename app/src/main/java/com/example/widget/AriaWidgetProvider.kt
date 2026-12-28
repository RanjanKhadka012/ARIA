package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.calendar.DeviceCalendarBridge
import com.example.data.local.AriaDatabase
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.AriaRepository
import com.example.data.security.KeystoreCryptoVault
import com.example.service.AriaOverlayService
import com.example.util.DateTimeUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Lightweight, Play-friendly Home-Screen Widget showing the next event,
 * top 3 pending tasks, and one-tap Voice/Chat launch actions.
 * Uses standard AppWidgetProvider + RemoteViews (zero extra dependencies).
 */
class AriaWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val (nextEventText, tasksText) = loadWidgetSummary(context)
                for (widgetId in appWidgetIds) {
                    val views = buildRemoteViews(context, nextEventText, tasksText)
                    appWidgetManager.updateAppWidget(widgetId, views)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun loadWidgetSummary(context: Context): Pair<String, String> {
        return runCatching {
            val prefsRepo = UserPreferencesRepository(context)
            val prefs = prefsRepo.preferencesFlow.first()
            val repo = AriaRepository(
                dao = AriaDatabase.getInstance(context).ariaDao(),
                calendarBridge = DeviceCalendarBridge(context),
                prefsRepo = prefsRepo,
                vault = KeystoreCryptoVault(context)
            )
            val today = DateTimeUtils.todayIso()
            val events = repo.getCombinedEventsForDate(
                dateIso = today,
                includeDeviceCalendar = prefs.deviceCalendarConnected,
                includeGoogleCalendar = prefs.googleCalendarConnected
            )
            val nextEvent = if (events.isEmpty()) {
                "No events left today"
            } else {
                val e = events.first()
                "${DateTimeUtils.formatTime12h(e.startTime24h)} · ${e.title}"
            }
            val topTasks = repo.getPendingTasks().take(3)
            val tasksLine = if (topTasks.isEmpty()) {
                "All caught up — no pending tasks"
            } else {
                topTasks.joinToString("\n") { "• ${it.title}" }
            }
            nextEvent to tasksLine
        }.getOrElse {
            "Tap to open schedule" to "Open ARIA to view tasks"
        }
    }

    companion object {
        fun refreshAll(context: Context) {
            runCatching {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(ComponentName(context, AriaWidgetProvider::class.java))
                if (ids.isNotEmpty()) {
                    val intent = Intent(context, AriaWidgetProvider::class.java).apply {
                        action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                    }
                    context.sendBroadcast(intent)
                }
            }
        }

        private fun buildRemoteViews(
            context: Context,
            nextEventText: String,
            tasksText: String
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_aria)
            views.setTextViewText(R.id.widget_next_event, nextEventText)
            views.setTextViewText(R.id.widget_tasks_list, tasksText)

            val chatIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val chatPi = PendingIntent.getActivity(
                context,
                8101,
                chatIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, chatPi)
            views.setOnClickPendingIntent(R.id.widget_chat_button, chatPi)

            val voiceIntent = Intent(context, MainActivity::class.java).apply {
                action = AriaOverlayService.ACTION_VOICE_COMMAND
                putExtra(AriaOverlayService.EXTRA_LAUNCH_ACTION, AriaOverlayService.LAUNCH_ACTION_VOICE)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val voicePi = PendingIntent.getActivity(
                context,
                8102,
                voiceIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_voice_button, voicePi)
            return views
        }
    }
}
