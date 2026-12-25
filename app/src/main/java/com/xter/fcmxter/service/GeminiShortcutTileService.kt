package com.xter.fcmxter.service

import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.xter.fcmxter.R

/**
 * Optional Quick Settings Tile shortcut to launch Google Gemini or fall back to voice assistant.
 */
class GeminiShortcutTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        val tile = qsTile ?: return
        tile.icon = Icon.createWithResource(this, R.drawable.ic_qs_gemini)
        tile.label = getString(R.string.qs_tile_gemini_label)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = getString(R.string.qs_tile_gemini_subtitle)
        }
        tile.state = Tile.STATE_INACTIVE
        runCatching { tile.updateTile() }
    }

    override fun onClick() {
        super.onClick()
        val launchIntent = resolveAssistantIntent() ?: return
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

    private fun resolveAssistantIntent(): Intent? {
        val pm = packageManager
        val geminiLaunch = pm.getLaunchIntentForPackage("com.google.android.apps.bard")
        if (geminiLaunch != null) return geminiLaunch

        val googleSearchLaunch = pm.getLaunchIntentForPackage("com.google.android.googlequicksearchbox")
        val voiceIntent = Intent(Intent.ACTION_VOICE_COMMAND)
        if (voiceIntent.resolveActivity(pm) != null) return voiceIntent
        return googleSearchLaunch
    }
}
