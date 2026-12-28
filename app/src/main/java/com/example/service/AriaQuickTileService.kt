package com.example.service

import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.example.MainActivity

/**
 * Quick Settings Tile allowing 1-swipe activation of ARIA Voice Command from anywhere on Android.
 */
class AriaQuickTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        qsTile?.apply {
            label = "ARIA"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                subtitle = "Voice command"
            }
            contentDescription = "Launch ARIA voice assistant"
            state = Tile.STATE_INACTIVE
            icon = Icon.createWithResource(this@AriaQuickTileService, android.R.drawable.ic_btn_speak_now)
            updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        val intent = Intent(this, MainActivity::class.java).apply {
            action = AriaOverlayService.ACTION_VOICE_COMMAND
            putExtra(AriaOverlayService.EXTRA_LAUNCH_ACTION, AriaOverlayService.LAUNCH_ACTION_VOICE)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pendingIntent = PendingIntent.getActivity(
                this,
                REQ_TILE_LAUNCH,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            startActivityAndCollapse(pendingIntent)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    companion object {
        private const val REQ_TILE_LAUNCH = 7201
    }
}
