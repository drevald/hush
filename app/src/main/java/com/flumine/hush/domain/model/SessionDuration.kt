package com.flumine.hush.domain.model

/**
 * Available mute session durations.
 */
enum class SessionDuration(val minutes: Int) {
    FIVE(5),
    FIFTEEN(15),
    THIRTY(30),
    SIXTY(60);

    val millis: Long get() = minutes * 60_000L

    companion object {
        fun fromMinutes(minutes: Int): SessionDuration =
            entries.firstOrNull { it.minutes == minutes } ?: FIFTEEN
    }
}
