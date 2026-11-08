package com.flumine.hush.domain

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.flumine.hush.data.dnd.DndController
import com.flumine.hush.data.dnd.DndState
import com.flumine.hush.data.history.HistoryDatabase
import com.flumine.hush.data.history.SessionEntity
import com.flumine.hush.data.prefs.SessionStore
import com.flumine.hush.domain.model.DndSession
import com.flumine.hush.domain.model.SessionDuration
import com.flumine.hush.domain.model.StopReason
import com.flumine.hush.platform.Surfaces
import com.flumine.hush.service.HushForegroundService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/**
 * Single entry point for the whole session lifecycle.
 *
 * Every surface (main screen, quick settings tile, widget, notification action)
 * must go through this class so the state never diverges.
 */
class SessionManager private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val store = SessionStore(appContext)
    private val dnd = DndController(appContext)
    private val scheduler = SessionScheduler(appContext)
    private val historyDao = HistoryDatabase.get(appContext).sessionDao()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val activeSession: Flow<DndSession?> = store.activeSession
    val settings: Flow<com.flumine.hush.domain.model.UserSettings> = store.settings

    fun hasPolicyAccess(): Boolean = dnd.hasPolicyAccess()

    /** Intent that opens the system screen where DND policy access is granted. */
    fun policyAccessIntent(): Intent = dnd.policyAccessIntent()

    /**
     * Start a new session.
     *
     * @return true when the session was started, false when one is already running.
     */
    suspend fun start(duration: SessionDuration): Boolean {
        if (store.getActiveSession() != null) {
            Log.d(TAG, "start ignored: session already active")
            return false
        }

        val userSettings = store.getSettings()
        val captured: DndState = dnd.captureState()
        val usedPolicy = dnd.enableDnd(userSettings)

        val session = DndSession(
            startTime = System.currentTimeMillis(),
            durationMinutes = duration.minutes,
            savedRingerMode = captured.ringerMode,
            savedInterruptionFilter = captured.interruptionFilter,
            usedPolicyAccess = usedPolicy
        )
        store.saveSession(session)
        scheduler.schedule(session.endTime)
        startForegroundServiceSafely()
        refreshSurfaces()
        return true
    }

    /**
     * Stop the active session and restore the captured sound state.
     */
    suspend fun stop(reason: StopReason) {
        val session = store.getActiveSession() ?: return
        scheduler.cancel()
        restore(session)
        if (store.getSettings().restoreSoundOnStop) {
            playRestoreCue()
        }
        recordHistory(session, reason)
        store.clearSession()
        HushForegroundService.stop(appContext)
        refreshSurfaces()
    }

    /**
     * Called on boot: resume a still valid session or finish an expired one.
     */
    suspend fun restoreAfterBoot() {
        val session = store.getActiveSession() ?: return
        if (session.isExpired()) {
            scheduler.cancel()
            restore(session)
            recordHistory(session, StopReason.BOOT_RESTORED)
            store.clearSession()
            HushForegroundService.stop(appContext)
        } else {
            dnd.enableDnd(store.getSettings())
            scheduler.schedule(session.endTime)
            startForegroundServiceSafely()
        }
        refreshSurfaces()
    }

    /**
     * Safety net: if the alarm was missed but the session has expired, finish it now.
     */
    suspend fun reconcileIfExpired() {
        val session = store.getActiveSession() ?: return
        if (session.isExpired()) {
            stop(StopReason.COMPLETED)
        }
    }

    private fun restore(session: DndSession) {
        if (session.savedRingerMode == -1 && session.savedInterruptionFilter == -1) {
            dnd.restoreToNormal()
        } else {
            dnd.restoreState(
                DndState(
                    ringerMode = session.savedRingerMode,
                    interruptionFilter = session.savedInterruptionFilter
                )
            )
        }
    }

    /**
     * Push the new state to the quick settings tile and the home screen widget.
     */
    private fun refreshSurfaces() {
        Surfaces.refreshTile(appContext)
        scope.launch { Surfaces.refreshWidgets(appContext) }
    }

    /**
     * The countdown notification is a nicety, not the source of truth: the alarm still
     * ends the session. Starting a foreground service from the background (widget action,
     * reboot) can be rejected by Android 12+, and that must not break the session.
     */
    private fun startForegroundServiceSafely() {
        runCatching { HushForegroundService.start(appContext) }
            .onFailure { Log.w(TAG, "Foreground service was not started", it) }
    }

    /** Short beep when the user asked for an audible confirmation on stop. */
    private fun playRestoreCue() {
        runCatching {
            val tone = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 60)
            tone.startTone(ToneGenerator.TONE_PROP_BEEP, 150)
            Handler(Looper.getMainLooper()).postDelayed({ tone.release() }, 300)
        }.onFailure { Log.w(TAG, "Could not play the restore cue", it) }
    }

    private suspend fun recordHistory(session: DndSession, reason: StopReason) {
        runCatching {
            historyDao.insert(
                SessionEntity(
                    startTime = session.startTime,
                    endTime = System.currentTimeMillis(),
                    plannedMinutes = session.durationMinutes,
                    stopReason = reason.name
                )
            )
        }.onFailure { Log.w(TAG, "Failed to write history", it) }
    }

    companion object {
        private const val TAG = "SessionManager"

        @Volatile
        private var instance: SessionManager? = null

        fun get(context: Context): SessionManager =
            instance ?: synchronized(this) {
                instance ?: SessionManager(context).also { instance = it }
            }
    }
}
