package com.flumine.hush.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.flumine.hush.domain.SessionManager
import com.flumine.hush.domain.model.StopReason
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Handles "stop" actions coming from notifications and widgets.
 */
class NotificationActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_STOP_SESSION) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                SessionManager.get(context).stop(StopReason.CANCELLED)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_STOP_SESSION = "com.flumine.hush.action.STOP_FROM_NOTIFICATION"
    }
}
