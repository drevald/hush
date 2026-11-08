package com.flumine.hush.ui.settings

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.flumine.hush.data.prefs.SessionStore
import com.flumine.hush.domain.model.SessionDuration
import com.flumine.hush.domain.model.UserSettings
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val store = SessionStore(application)

    val settings: StateFlow<UserSettings> = store.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserSettings())

    fun setDefaultDuration(duration: SessionDuration) {
        viewModelScope.launch {
            store.updateSettings { it.copy(defaultDuration = duration) }
        }
    }

    fun setMuteAlarms(enabled: Boolean) {
        viewModelScope.launch {
            store.updateSettings { it.copy(muteAlarms = enabled) }
        }
    }

    fun setMuteMedia(enabled: Boolean) {
        viewModelScope.launch {
            store.updateSettings { it.copy(muteMedia = enabled) }
        }
    }

    fun setRestoreSound(enabled: Boolean) {
        viewModelScope.launch {
            store.updateSettings { it.copy(restoreSoundOnStop = enabled) }
        }
    }
}
