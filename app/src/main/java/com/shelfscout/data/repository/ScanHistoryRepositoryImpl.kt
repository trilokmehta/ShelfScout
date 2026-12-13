package com.shelfscout.data.repository

import com.shelfscout.data.local.db.dao.ScanHistoryDao
import com.shelfscout.data.local.db.entity.ScanHistory
import kotlinx.coroutines.flow.Flow

class ScanHistoryRepositoryImpl(
    private val scanHistoryDao: ScanHistoryDao
) : ScanHistoryRepository {

    override fun getScanHistory(): Flow<List<ScanHistory>> = scanHistoryDao.getAll()

    override suspend fun addScanHistory(scanType: String, matchesFound: Int, durationMs: Long) {
        scanHistoryDao.insert(
            ScanHistory(scanType = scanType, matchesFound = matchesFound, durationMs = durationMs)
        )
    }

    override suspend fun clearScanHistory() = scanHistoryDao.clearAll()
}
