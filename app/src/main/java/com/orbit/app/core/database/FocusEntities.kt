package com.orbit.app.core.database

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

enum class FocusSessionStatus {
    RUNNING,
    PAUSED,
    COMPLETED,
    ABANDONED
}

@Entity(tableName = "focus_sessions")
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val label: String,
    val plannedDurationSeconds: Int,
    val elapsedSeconds: Int = 0,
    val status: FocusSessionStatus = FocusSessionStatus.RUNNING,
    val startedAtEpochMs: Long,
    val endedAtEpochMs: Long? = null,
    val notes: String = "",
    val linkedTaskId: Long? = null
)

@Dao
interface FocusDao {
    @Query("SELECT * FROM focus_sessions ORDER BY startedAtEpochMs DESC LIMIT 50")
    fun observeHistory(): Flow<List<FocusSessionEntity>>

    @Query("SELECT * FROM focus_sessions ORDER BY startedAtEpochMs DESC")
    suspend fun getAllSessions(): List<FocusSessionEntity>

    @Query("SELECT * FROM focus_sessions WHERE status IN ('RUNNING', 'PAUSED') ORDER BY startedAtEpochMs DESC LIMIT 1")
    suspend fun getActiveSession(): FocusSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(session: FocusSessionEntity): Long

    @Update
    suspend fun update(session: FocusSessionEntity)

    @Query("DELETE FROM focus_sessions WHERE id = :id")
    suspend fun deleteById(id: Long)
}
