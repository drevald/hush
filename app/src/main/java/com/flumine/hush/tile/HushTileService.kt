package com.flumine.hush.tile

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.flumine.hush.R
import com.flumine.hush.domain.SessionManager
import com.flumine.hush.domain.model.StopReason
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Quick settings tile: starts a session with the default duration or stops the active one.
 *
 * Like every other surface it talks only to [SessionManager], so the tile, the
 * notification and the main screen never disagree about the current state.
 */
class HushTileService : TileService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onStartListening() {
        super.onStartListening()
        refreshTileState()
    }

    override fun onClick() {
        super.onClick()
        scope.launch {
            val manager = SessionManager.get(this@HushTileService)
            if (manager.activeSession.first() != null) {
                manager.stop(StopReason.CANCELLED)
            } else {
                manager.start(manager.settings.first().defaultDuration)
            }
            refreshTileState()
        }
    }

    private fun refreshTileState() {
        scope.launch {
            val manager = SessionManager.get(this@HushTileService)
            val active = manager.activeSession.first() != null
            qsTile?.apply {
                state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
                label = getString(if (active) R.string.tile_active else R.string.tile_inactive)
                updateTile()
            }
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
