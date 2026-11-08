package com.flumine.hush

import android.app.Application
import com.flumine.hush.domain.SessionManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class HushApp : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        // Safety net: if the process was killed and the alarm was missed,
        // finish an already expired session on next launch.
        appScope.launch {
            SessionManager.get(this@HushApp).reconcileIfExpired()
        }
    }
}
