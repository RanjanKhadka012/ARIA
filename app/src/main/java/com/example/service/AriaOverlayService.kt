package com.example.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.data.preferences.UserPreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Persistent foreground service enabling ARIA quick access over other apps when
 * SYSTEM_ALERT_WINDOW is granted, or via persistent quick-launch notification.
 */
class AriaOverlayService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var windowManager: WindowManager? = null
    private var rootOverlayView: LinearLayout? = null
    private var expandedPanel: LinearLayout? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        _isRunning.value = true
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            serviceScope.launch {
                UserPreferencesRepository(applicationContext).setOverlayBubbleEnabled(false)
                stopSelf()
            }
            return START_NOT_STICKY
        }

        val notification = buildForegroundNotification()
        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)

        if (Settings.canDrawOverlays(this)) {
            if (rootOverlayView == null) {
                attachFloatingBubble()
            }
        } else {
            detachFloatingBubble()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        detachFloatingBubble()
        _isRunning.value = false
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun buildForegroundNotification(): Notification {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "ARIA Background Assistant",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps ARIA quick-launch bubble and shortcuts active."
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }

        val voiceIntent = Intent(this, MainActivity::class.java).apply {
            action = ACTION_VOICE_COMMAND
            putExtra(EXTRA_LAUNCH_ACTION, LAUNCH_ACTION_VOICE)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val voicePending = PendingIntent.getActivity(
            this,
            101,
            voiceIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, AriaOverlayService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            102,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val statusText = if (Settings.canDrawOverlays(this)) {
            "Floating bubble active · Tap to speak to ARIA"
        } else {
            "Background quick-launch active · Tap to ask ARIA"
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("ARIA Assistant Ready")
            .setContentText(statusText)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(voicePending)
            .addAction(android.R.drawable.ic_btn_speak_now, "Speak", voicePending)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop", stopPending)
            .build()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachFloatingBubble() {
        try {
            val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
            windowManager = wm

            val container = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }

            val orbSizePx = dpToPx(54)
            val orbBg = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#4338CA"))
                setStroke(dpToPx(2), Color.parseColor("#E8E7FD"))
            }

            val orbView = ImageView(this).apply {
                setImageResource(android.R.drawable.ic_btn_speak_now)
                setColorFilter(Color.WHITE)
                background = orbBg
                val pad = dpToPx(13)
                setPadding(pad, pad, pad, pad)
                elevation = dpToPx(6).toFloat()
                contentDescription = "ARIA floating assistant bubble"
                layoutParams = LinearLayout.LayoutParams(orbSizePx, orbSizePx)
            }

            val panelBg = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dpToPx(24).toFloat()
                setColor(Color.parseColor("#161927"))
                setStroke(dpToPx(1), Color.parseColor("#363D59"))
            }

            val panel = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = panelBg
                elevation = dpToPx(6).toFloat()
                val padH = dpToPx(10)
                val padV = dpToPx(6)
                setPadding(padH, padV, padH, padV)
                visibility = View.GONE
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    marginStart = dpToPx(8)
                }
            }

            panel.addView(createPillAction("Voice", "#5B4CE6") {
                panel.visibility = View.GONE
                launchMainWithAction(LAUNCH_ACTION_VOICE)
            })
            panel.addView(createPillAction("Tasks", "#2D2A70") {
                panel.visibility = View.GONE
                launchMainWithAction(LAUNCH_ACTION_CANVAS)
            })
            panel.addView(createPillAction("Hide", "#7F1D1D") {
                serviceScope.launch {
                    UserPreferencesRepository(applicationContext).setOverlayBubbleEnabled(false)
                    stopSelf()
                }
            })

            container.addView(orbView)
            container.addView(panel)

            val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            }

            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                overlayType,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = dpToPx(16)
                y = dpToPx(220)
            }

            var initialX = 0
            var initialY = 0
            var initialTouchX = 0f
            var initialTouchY = 0f
            var moved = false

            orbView.setOnTouchListener { _, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        initialX = params.x
                        initialY = params.y
                        initialTouchX = event.rawX
                        initialTouchY = event.rawY
                        moved = false
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = (event.rawX - initialTouchX).toInt()
                        val dy = (event.rawY - initialTouchY).toInt()
                        if (abs(dx) > dpToPx(6) || abs(dy) > dpToPx(6)) {
                            moved = true
                            params.x = initialX + dx
                            params.y = initialY + dy
                            wm.updateViewLayout(container, params)
                        }
                        true
                    }
                    MotionEvent.ACTION_UP -> {
                        if (!moved) {
                            panel.visibility = if (panel.visibility == View.VISIBLE) View.GONE else View.VISIBLE
                            wm.updateViewLayout(container, params)
                        }
                        true
                    }
                    else -> false
                }
            }

            wm.addView(container, params)
            rootOverlayView = container
            expandedPanel = panel
            layoutParams = params
        } catch (e: Exception) {
            Log.e(TAG, "Failed attaching overlay bubble", e)
        }
    }

    private fun createPillAction(label: String, bgHex: String, onClick: () -> Unit): TextView {
        val bg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dpToPx(16).toFloat()
            setColor(Color.parseColor(bgHex))
        }
        return TextView(this).apply {
            text = label
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            background = bg
            val padH = dpToPx(12)
            val padV = dpToPx(8)
            setPadding(padH, padV, padH, padV)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                marginEnd = dpToPx(6)
            }
            setOnClickListener { onClick() }
        }
    }

    private fun launchMainWithAction(launchAction: String) {
        val intent = Intent(this, MainActivity::class.java).apply {
            putExtra(EXTRA_LAUNCH_ACTION, launchAction)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        startActivity(intent)
    }

    private fun detachFloatingBubble() {
        val view = rootOverlayView ?: return
        try {
            windowManager?.removeView(view)
        } catch (_: Exception) {
        }
        rootOverlayView = null
        expandedPanel = null
    }

    private fun dpToPx(dp: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            dp.toFloat(),
            resources.displayMetrics
        ).toInt()

    companion object {
        private const val TAG = "AriaOverlayService"
        private const val CHANNEL_ID = "aria_background_service"
        private const val NOTIFICATION_ID = 4102

        const val ACTION_START = "com.example.action.START_OVERLAY"
        const val ACTION_STOP = "com.example.action.STOP_OVERLAY"
        const val ACTION_VOICE_COMMAND = "com.example.ACTION_VOICE_COMMAND"
        const val ACTION_CHECK_ASSIGNMENTS = "com.example.ACTION_CHECK_ASSIGNMENTS"
        const val ACTION_NEW_TASK = "com.example.ACTION_NEW_TASK"

        const val EXTRA_LAUNCH_ACTION = "aria_launch_action"
        const val LAUNCH_ACTION_VOICE = "voice"
        const val LAUNCH_ACTION_CANVAS = "canvas_assignments"
        const val LAUNCH_ACTION_NEW_TASK = "new_task"

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        fun start(context: Context) {
            val intent = Intent(context, AriaOverlayService::class.java).apply {
                action = ACTION_START
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, AriaOverlayService::class.java))
        }
    }
}
