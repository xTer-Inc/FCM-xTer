package com.xter.fcmxter.service

import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import com.xter.fcmxter.R
import com.xter.fcmxter.data.PreferencesRepository
import com.xter.fcmxter.ui.ScreenCapturePermissionActivity

/**
 * Quick Settings Tile labeled "Dịch phụ đề xTer" to toggle continuous screen subtitle
 * translation in one tap from any app. Strictly blocked when account is banned/deleted.
 */
class SubtitleTranslateTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        updateTileState()
    }

    override fun onClick() {
        super.onClick()
        val appCtx = applicationContext ?: this
        if (PreferencesRepository.isAccessBlockedSync(appCtx)) {
            updateTileState(forceUnavailable = true)
            Toast.makeText(
                appCtx,
                getString(R.string.qs_tile_translate_locked),
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        if (ScreenTranslateService.isRunning || PreferencesRepository.isScreenTranslateEnabledSync(appCtx)) {
            ScreenTranslateService.stop(appCtx)
            updateTileState(overrideActive = false)
        } else {
            val intent = ScreenCapturePermissionActivity.createIntent(
                appCtx,
                ScreenCapturePermissionActivity.MODE_SCREEN_TRANSLATE
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                runCatching {
                    val pi = android.app.PendingIntent.getActivity(
                        appCtx,
                        9105,
                        intent,
                        android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
                    )
                    startActivityAndCollapse(pi)
                }.onFailure {
                    runCatching { startActivity(intent) }
                }
            } else {
                @Suppress("DEPRECATION")
                runCatching { startActivityAndCollapse(intent) }
                    .onFailure { runCatching { startActivity(intent) } }
            }
            updateTileState(overrideActive = true)
        }
    }

    private fun updateTileState(
        overrideActive: Boolean? = null,
        forceUnavailable: Boolean = false
    ) {
        val tile = qsTile ?: return
        val appCtx = applicationContext ?: this
        val isBlocked = forceUnavailable || PreferencesRepository.isAccessBlockedSync(appCtx)
        val isActive = overrideActive
            ?: (ScreenTranslateService.isRunning || PreferencesRepository.isScreenTranslateEnabledSync(appCtx))

        tile.icon = Icon.createWithResource(appCtx, R.drawable.ic_translate)
        tile.label = getString(R.string.qs_tile_translate_label)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = when {
                isBlocked -> getString(R.string.qs_tile_translate_locked)
                isActive -> getString(R.string.qs_tile_status_active)
                else -> getString(R.string.qs_tile_translate_subtitle)
            }
        }
        tile.state = when {
            isBlocked -> Tile.STATE_UNAVAILABLE
            isActive -> Tile.STATE_ACTIVE
            else -> Tile.STATE_INACTIVE
        }
        runCatching { tile.updateTile() }
    }
}
