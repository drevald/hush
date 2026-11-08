package com.flumine.hush.data.history

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * A completed session record.
 */
@Entity(tableName = "sessions")
data class SessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startTime: Long,
    val endTime: Long,
    val plannedMinutes: Int,
    val stopReason: String
)
