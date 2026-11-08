package com.flumine.hush.ui.main

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.flumine.hush.data.prefs.SessionStore
import com.flumine.hush.domain.SessionManager
import com.flumine.hush.domain.model.DndSession
import com.flumine.hush.domain.model.SessionDuration
import com.flumine.hush.domain.model.StopReason
import com.flumine.hush.domain.model.UserSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * UI state for the main screen.
 *
 * @param session currently active session, if any
 * @param settings current user settings
 * @param hasPolicyAccess whether DND policy access is granted
 * @param message transient message to show as a snackbar
 */
data class MainUiState(
    val session: DndSession? = null,
    val settings: UserSettings = UserSettings(),
    val hasPolicyAccess: Boolean = false,
    val message: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val manager = SessionManager.get(application)
    private val store = SessionStore(application)

    private val _message = MutableStateFlow<String?>(null)

    private val _hasPolicyAccess = MutableStateFlow(manager.hasPolicyAccess())

    /** DND policy access, re-read whenever the screen resumes. */
    val hasPolicyAccess: StateFlow<Boolean> = _hasPolicyAccess.asStateFlow()

    val session: StateFlow<DndSession?> = manager.activeSession
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val settings: StateFlow<UserSettings> = manager.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserSettings())

    val message: StateFlow<String?> = _message.asStateFlow()

    fun hasPolicyAccess(): Boolean = manager.hasPolicyAccess()

    /** Called when the screen is resumed: the user may have changed the permission. */
    fun refreshPolicyAccess() {
        _hasPolicyAccess.value = manager.hasPolicyAccess()
    }

    /** The firmware may not offer DND access at all, so the user can mute the reminder. */
    fun hidePolicyHint() {
        viewModelScope.launch {
            store.updateSettings { it.copy(hidePolicyHint = true) }
        }
    }

    fun start(duration: SessionDuration) {
        viewModelScope.launch {
            val started = manager.start(duration)
            if (!started) {
                _message.value = "already_active"
            }
        }
    }

    fun stop() {
        viewModelScope.launch {
            manager.stop(StopReason.CANCELLED)
        }
    }

    fun consumeMessage() {
        _message.value = null
    }
}
