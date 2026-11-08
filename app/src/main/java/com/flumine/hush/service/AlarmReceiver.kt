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
 * Receives the exact alarm that ends a session.
 */
class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_SESSION_EXPIRED) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                SessionManager.get(context).stop(StopReason.COMPLETED)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_SESSION_EXPIRED = "com.flumine.hush.action.SESSION_EXPIRED"
    }
}
