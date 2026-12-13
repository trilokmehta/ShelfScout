package com.shelfscout.data.repository

import com.shelfscout.data.local.db.entity.ScanHistory
import kotlinx.coroutines.flow.Flow

interface ScanHistoryRepository {
    fun getScanHistory(): Flow<List<ScanHistory>>
    suspend fun addScanHistory(scanType: String, matchesFound: Int, durationMs: Long)
    suspend fun clearScanHistory()
}
