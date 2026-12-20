package com.chanakya4code.sitepilot.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SyncLogDao {
    @Query("SELECT * FROM sync_logs ORDER BY timestampMs DESC LIMIT 200")
    fun observeRecent(): Flow<List<SyncLogEntity>>

    @Insert
    suspend fun insert(log: SyncLogEntity)

    @Query("DELETE FROM sync_logs WHERE id NOT IN (SELECT id FROM sync_logs ORDER BY timestampMs DESC LIMIT 200)")
    suspend fun pruneOldLogs()

    @Query("DELETE FROM sync_logs")
    suspend fun clearAll()
}
