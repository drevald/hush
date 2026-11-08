package com.flumine.hush.platform

import android.content.ComponentName
import android.content.Context
import android.service.quicksettings.TileService
import com.flumine.hush.tile.HushTileService
import com.flumine.hush.widget.HushWidget
import androidx.glance.appwidget.updateAll

/**
 * Keeps the app surfaces (quick settings tile, home screen widget) in sync with the
 * session state. All calls are best effort: a broken surface must never break the
 * session itself.
 */
object Surfaces {

    /** Ask the system to re-read the tile state (cheap, no session change). */
    fun refreshTile(context: Context) {
        runCatching {
            TileService.requestListeningState(
                context,
                ComponentName(context, HushTileService::class.java)
            )
        }
    }

    /** Redraw every widget instance. */
    suspend fun refreshWidgets(context: Context) {
        runCatching { HushWidget().updateAll(context) }
    }
}
