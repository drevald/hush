package com.flumine.hush.domain.model

/**
 * Why a session ended. Persisted to the history table.
 */
enum class StopReason {
    /** The timer expired and settings were restored automatically. */
    COMPLETED,

    /** The user stopped the session manually. */
    CANCELLED,

    /** The session was active across a reboot and handled during boot restore. */
    BOOT_RESTORED
}
