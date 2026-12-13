package com.shelfscout.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.shelfscout.data.local.db.entity.ScanHistory
import kotlinx.coroutines.flow.Flow

@Dao
interface ScanHistoryDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(scanHistory: ScanHistory): Long

    @Query("SELECT * FROM scan_history ORDER BY scan_date DESC")
    fun getAll(): Flow<List<ScanHistory>>

    @Query("DELETE FROM scan_history")
    suspend fun clearAll()
}
