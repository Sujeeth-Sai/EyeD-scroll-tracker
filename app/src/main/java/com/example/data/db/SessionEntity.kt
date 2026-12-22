package com.example.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "scroll_sessions",
    indices = [
        Index(value = ["dateKey"]),
        Index(value = ["startTimeMillis"])
    ]
)
data class SessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val app: String, // "REELS" or "SHORTS"
    val startTimeMillis: Long,
    val endTimeMillis: Long,
    val durationMillis: Long,
    val videoCount: Int,
    val dateKey: String, // yyyy-MM-dd in local timezone
    val hourOfDay: Int, // 0..23
    val timezoneId: String
)
