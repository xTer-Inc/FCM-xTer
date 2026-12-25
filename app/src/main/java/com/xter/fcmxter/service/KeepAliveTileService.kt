package com.xter.fcmxter.service

import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.xter.fcmxter.R
import com.xter.fcmxter.data.PreferencesRepository
import com.xter.fcmxter.system.SystemProtectionHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Quick Settings Tile providing a one-tap toggle to start/stop FCM xTer Keep-Alive
 * and immediately refresh the FCM mtalk heartbeat.
 */
class KeepAliveTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        updateTileState()
    }

    override fun onClick() {
        super.onClick()
        val appCtx = applicationContext ?: this
        if (PreferencesRepository.isAccessBlockedSync(appCtx)) {
            updateTileState(forceUnavailable = true)
            return
        }
        val active = FcmKeepAliveService.isRunning || PreferencesRepository.isKeepAliveEnabledSync(appCtx)
        if (active) {
            FcmKeepAliveService.stop(appCtx)
            WatchdogJobService.cancel(appCtx)
            updateTileState(overrideActive = false)
        } else {
            FcmKeepAliveService.start(appCtx)
            WatchdogJobService.schedule(appCtx)
            updateTileState(overrideActive = true)
            CoroutineScope(Dispatchers.IO).launch {
                runCatching { SystemProtectionHelper.wakeFcmAndProbeMtalk(appCtx) }
            }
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
            ?: (FcmKeepAliveService.isRunning || PreferencesRepository.isKeepAliveEnabledSync(appCtx))

        tile.icon = Icon.createWithResource(appCtx, R.drawable.ic_stat_bell)
        tile.label = getString(R.string.qs_tile_keepalive_label)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = when {
                isBlocked -> getString(R.string.qs_tile_status_locked)
                isActive -> getString(R.string.qs_tile_status_active)
                else -> getString(R.string.qs_tile_status_off)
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
