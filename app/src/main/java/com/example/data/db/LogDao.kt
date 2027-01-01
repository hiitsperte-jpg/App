package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LogDao {
    @Query("SELECT * FROM event_logs ORDER BY timestampMs DESC, id DESC LIMIT 1000")
    fun observeRecentLogs(): Flow<List<LogEntryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(entry: LogEntryEntity): Long

    @Query("DELETE FROM event_logs")
    suspend fun clearAll()
}
