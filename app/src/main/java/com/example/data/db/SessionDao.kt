package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SessionDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSessions(sessions: List<SessionEntity>)

    @Query("SELECT * FROM scroll_sessions WHERE dateKey = :dateKey ORDER BY startTimeMillis DESC")
    fun observeSessionsForDate(dateKey: String): Flow<List<SessionEntity>>

    @Query("SELECT * FROM scroll_sessions WHERE dateKey = :dateKey ORDER BY startTimeMillis DESC")
    suspend fun getSessionsForDateSnapshot(dateKey: String): List<SessionEntity>

    @Query(
        "SELECT * FROM scroll_sessions WHERE dateKey >= :startDateKey AND dateKey <= :endDateKey ORDER BY startTimeMillis DESC"
    )
    fun observeSessionsInRange(startDateKey: String, endDateKey: String): Flow<List<SessionEntity>>

    @Query("SELECT * FROM scroll_sessions ORDER BY startTimeMillis DESC")
    fun observeAllSessions(): Flow<List<SessionEntity>>

    @Query("SELECT * FROM scroll_sessions ORDER BY startTimeMillis ASC")
    suspend fun getAllSessionsForExport(): List<SessionEntity>

    @Query("DELETE FROM scroll_sessions")
    suspend fun deleteAllSessions()
}
