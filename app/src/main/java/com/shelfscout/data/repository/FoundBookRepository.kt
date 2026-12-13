package com.shelfscout.data.repository

import com.shelfscout.data.local.db.entity.FoundBook
import com.shelfscout.domain.model.FoundRecord
import kotlinx.coroutines.flow.Flow

interface FoundBookRepository {
    fun getFoundBooks(): Flow<List<FoundBook>>
    suspend fun getFoundRecords(): List<FoundRecord>
    suspend fun addFoundRecord(bookId: Long, confidenceScore: Float, recognitionMethod: String): Long
    suspend fun getFoundByBookId(bookId: Long): FoundBook?
    suspend fun updatePurchaseStatus(foundBookId: Long, purchaseStatus: String)
    suspend fun deleteFoundRecord(foundBookId: Long)
}
