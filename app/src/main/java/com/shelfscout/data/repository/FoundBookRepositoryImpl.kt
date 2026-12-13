package com.shelfscout.data.repository

import com.shelfscout.data.local.db.dao.BookDao
import kotlinx.coroutines.flow.first
import com.shelfscout.data.local.db.dao.FoundBookDao
import com.shelfscout.data.local.db.entity.FoundBook
import com.shelfscout.domain.model.FoundRecord
import kotlinx.coroutines.flow.Flow

class FoundBookRepositoryImpl(
    private val foundBookDao: FoundBookDao,
    private val bookDao: BookDao
) : FoundBookRepository {

    override fun getFoundBooks(): Flow<List<FoundBook>> = foundBookDao.getAll()

    override suspend fun getFoundRecords(): List<FoundRecord> =
        foundBookDao.getAll().first().mapNotNull { found ->
            val book = bookDao.getById(found.bookId) ?: return@mapNotNull null
            FoundRecord(
                id = found.id,
                bookId = found.bookId,
                title = book.title,
                authors = book.authors.orEmpty().split(",").filter { it.isNotEmpty() },
                foundAt = found.foundAt.time,
                confidenceScore = found.confidenceScore,
                recognitionMethod = found.recognitionMethod,
                purchaseStatus = found.purchaseStatus
            )
        }

    override suspend fun addFoundRecord(bookId: Long, confidenceScore: Float, recognitionMethod: String): Long {
        foundBookDao.getByBookId(bookId)?.let { return it.id }
        val found = FoundBook(
            bookId = bookId,
            confidenceScore = confidenceScore,
            recognitionMethod = recognitionMethod,
            purchaseStatus = "found"
        )
        return foundBookDao.insert(found)
    }

    override suspend fun getFoundByBookId(bookId: Long): FoundBook? =
        foundBookDao.getByBookId(bookId)

    override suspend fun updatePurchaseStatus(foundBookId: Long, purchaseStatus: String) {
        val found = foundBookDao.getAll().first().firstOrNull { it.id == foundBookId } ?: return
        foundBookDao.update(found.copy(purchaseStatus = purchaseStatus))
    }

    override suspend fun deleteFoundRecord(foundBookId: Long) {
        val found = foundBookDao.getAll().first().firstOrNull { it.id == foundBookId } ?: return
        foundBookDao.delete(found)
    }
}