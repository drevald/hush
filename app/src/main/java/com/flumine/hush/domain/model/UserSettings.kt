package com.flumine.hush.domain.model

/**
 * User preferences.
 *
 * @param defaultDuration duration used by the quick settings tile and the widget
 * @param muteAlarms whether alarms should be silenced too (affects the chosen interruption filter)
 * @param muteMedia whether media playback should be silenced
 * @param restoreSoundOnStop play a short sound when the session is stopped
 * @param hidePolicyHint do not nag about the missing DND access (firmware may not support it)
 */
data class UserSettings(
    val defaultDuration: SessionDuration = SessionDuration.FIFTEEN,
    val muteAlarms: Boolean = false,
    val muteMedia: Boolean = false,
    val restoreSoundOnStop: Boolean = false,
    val hidePolicyHint: Boolean = false
)
