package com.xter.fcmxter.service

import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.xter.fcmxter.R
import com.xter.fcmxter.system.GeminiAssistantController

/**
 * Quick Settings Tile that triggers Circle to Search overlay immediately.
 */
class CircleToSearchTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        val tile = qsTile ?: return
        tile.icon = Icon.createWithResource(this, R.drawable.ic_search)
        tile.label = getString(R.string.qs_tile_circle_label)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = getString(R.string.qs_tile_circle_subtitle)
        }
        tile.state = Tile.STATE_INACTIVE
        runCatching { tile.updateTile() }
    }

    override fun onClick() {
        super.onClick()
        runCatching {
            val triggered = GeminiAssistantController.triggerCircleToSearch(applicationContext)
            if (!triggered) {
                val fallback = Intent(Intent.ACTION_ASSIST).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    val pi = PendingIntent.getActivity(
                        this,
                        7902,
                        fallback,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    startActivityAndCollapse(pi)
                } else {
                    @Suppress("DEPRECATION")
                    startActivityAndCollapse(fallback)
                }
            } else {
                // Close shade gracefully if needed
                runCatching { sendBroadcast(Intent(Intent.ACTION_CLOSE_SYSTEM_DIALOGS)) }
            }
        }
    }
}
