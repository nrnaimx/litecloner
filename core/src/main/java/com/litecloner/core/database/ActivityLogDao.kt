package com.litecloner.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.litecloner.core.model.ActivityLogEntry
import kotlinx.coroutines.flow.Flow

@Dao
interface ActivityLogDao {
    @Query("SELECT * FROM activity_logs ORDER BY timestampEpochMs DESC LIMIT 200")
    fun observeRecent(): Flow<List<ActivityLogEntry>>

    @Insert
    suspend fun insert(entry: ActivityLogEntry)

    @Query("DELETE FROM activity_logs")
    suspend fun clearAll()
}
