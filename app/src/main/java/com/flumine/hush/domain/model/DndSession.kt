package com.flumine.hush.domain.model

/**
 * An active mute session.
 *
 * @param startTime session start moment (epoch millis)
 * @param durationMinutes planned duration in minutes
 * @param savedRingerMode ringer mode captured before muting (AudioManager.RINGER_MODE_*)
 * @param savedInterruptionFilter interruption filter captured before muting
 *        (NotificationManager.INTERRUPTION_FILTER_*)
 * @param usedPolicyAccess true when full DND was applied, false when the silent fallback was used
 */
data class DndSession(
    val startTime: Long,
    val durationMinutes: Int,
    val savedRingerMode: Int,
    val savedInterruptionFilter: Int,
    val usedPolicyAccess: Boolean
) {
    val endTime: Long get() = startTime + durationMinutes * 60_000L

    fun remainingMillis(now: Long = System.currentTimeMillis()): Long =
        (endTime - now).coerceAtLeast(0L)

    fun isExpired(now: Long = System.currentTimeMillis()): Boolean = now >= endTime
}
