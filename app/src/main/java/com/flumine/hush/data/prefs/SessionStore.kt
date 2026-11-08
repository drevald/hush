package com.flumine.hush.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.flumine.hush.domain.model.DndSession
import com.flumine.hush.domain.model.SessionDuration
import com.flumine.hush.domain.model.UserSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "hush_prefs")

/**
 * Single source of truth for the active session and user settings.
 */
class SessionStore(private val context: Context) {

    private object Keys {
        val SESSION_ACTIVE = booleanPreferencesKey("session_active")
        val SESSION_START = longPreferencesKey("session_start")
        val SESSION_DURATION = intPreferencesKey("session_duration")
        val SESSION_RINGER = intPreferencesKey("session_ringer")
        val SESSION_FILTER = intPreferencesKey("session_filter")
        val SESSION_USED_POLICY = booleanPreferencesKey("session_used_policy")

        val DEFAULT_DURATION = intPreferencesKey("default_duration")
        val MUTE_ALARMS = booleanPreferencesKey("mute_alarms")
        val MUTE_MEDIA = booleanPreferencesKey("mute_media")
        val RESTORE_SOUND = booleanPreferencesKey("restore_sound")
        val HIDE_POLICY_HINT = booleanPreferencesKey("hide_policy_hint")
    }

    // ---------- Active session ----------

    val activeSession: Flow<DndSession?> = context.dataStore.data.map { prefs ->
        if (prefs[Keys.SESSION_ACTIVE] != true) return@map null
        val start = prefs[Keys.SESSION_START] ?: return@map null
        val duration = prefs[Keys.SESSION_DURATION] ?: return@map null
        DndSession(
            startTime = start,
            durationMinutes = duration,
            savedRingerMode = prefs[Keys.SESSION_RINGER] ?: -1,
            savedInterruptionFilter = prefs[Keys.SESSION_FILTER] ?: -1,
            usedPolicyAccess = prefs[Keys.SESSION_USED_POLICY] ?: false
        )
    }

    suspend fun getActiveSession(): DndSession? = activeSession.first()

    suspend fun saveSession(session: DndSession) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SESSION_ACTIVE] = true
            prefs[Keys.SESSION_START] = session.startTime
            prefs[Keys.SESSION_DURATION] = session.durationMinutes
            prefs[Keys.SESSION_RINGER] = session.savedRingerMode
            prefs[Keys.SESSION_FILTER] = session.savedInterruptionFilter
            prefs[Keys.SESSION_USED_POLICY] = session.usedPolicyAccess
        }
    }

    suspend fun clearSession() {
        context.dataStore.edit { prefs ->
            prefs[Keys.SESSION_ACTIVE] = false
            prefs.remove(Keys.SESSION_START)
            prefs.remove(Keys.SESSION_DURATION)
            prefs.remove(Keys.SESSION_RINGER)
            prefs.remove(Keys.SESSION_FILTER)
            prefs.remove(Keys.SESSION_USED_POLICY)
        }
    }

    // ---------- Settings ----------

    val settings: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        UserSettings(
            defaultDuration = SessionDuration.fromMinutes(
                prefs[Keys.DEFAULT_DURATION] ?: SessionDuration.FIFTEEN.minutes
            ),
            muteAlarms = prefs[Keys.MUTE_ALARMS] ?: false,
            muteMedia = prefs[Keys.MUTE_MEDIA] ?: false,
            restoreSoundOnStop = prefs[Keys.RESTORE_SOUND] ?: false,
            hidePolicyHint = prefs[Keys.HIDE_POLICY_HINT] ?: false
        )
    }

    suspend fun getSettings(): UserSettings = settings.first()

    suspend fun updateSettings(transform: (UserSettings) -> UserSettings) {
        val current = getSettings()
        val updated = transform(current)
        context.dataStore.edit { prefs ->
            prefs[Keys.DEFAULT_DURATION] = updated.defaultDuration.minutes
            prefs[Keys.MUTE_ALARMS] = updated.muteAlarms
            prefs[Keys.MUTE_MEDIA] = updated.muteMedia
            prefs[Keys.RESTORE_SOUND] = updated.restoreSoundOnStop
            prefs[Keys.HIDE_POLICY_HINT] = updated.hidePolicyHint
        }
    }
}
