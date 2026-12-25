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
 * Quick Settings Tile shortcut to launch Google Gemini immediately.
 */
class GeminiShortcutTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        val tile = qsTile ?: return
        tile.icon = Icon.createWithResource(this, R.drawable.ic_gemini)
        tile.label = getString(R.string.qs_tile_gemini_label)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = getString(R.string.qs_tile_gemini_subtitle)
        }
        tile.state = Tile.STATE_INACTIVE
        runCatching { tile.updateTile() }
    }

    override fun onClick() {
        super.onClick()
        val launchIntent = packageManager.getLaunchIntentForPackage("com.google.android.apps.bard")
            ?: Intent(Intent.ACTION_VOICE_COMMAND).takeIf { it.resolveActivity(packageManager) != null }
            ?: packageManager.getLaunchIntentForPackage("com.google.android.googlequicksearchbox")

        if (launchIntent == null) {
            GeminiAssistantController.launchGemini(applicationContext)
            return
        }
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val pendingIntent = PendingIntent.getActivity(
                    this,
                    7901,
                    launchIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                startActivityAndCollapse(pendingIntent)
            } else {
                @Suppress("DEPRECATION")
                startActivityAndCollapse(launchIntent)
            }
        }
    }
}
