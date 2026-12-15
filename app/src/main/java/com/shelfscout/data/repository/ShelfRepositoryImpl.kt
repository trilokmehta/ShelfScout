package com.shelfscout.data.repository

import com.shelfscout.data.local.db.dao.ShelfBookDao
import com.shelfscout.data.local.db.dao.ShelfRow
import com.shelfscout.data.local.db.entity.ShelfBook
import com.shelfscout.domain.model.ShelfItem
import com.shelfscout.domain.shelf.ShelfStatus
import com.shelfscout.domain.shelf.normalizeShelfName
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class ShelfRepositoryImpl(private val shelfBookDao: ShelfBookDao) : ShelfRepository {

    override fun observeShelf(): Flow<List<ShelfItem>> =
        shelfBookDao.observeItems().map { rows -> rows.map(::toItem) }

    override suspend fun getShelf(): List<ShelfItem> = observeShelf().first()

    override suspend fun getEntryByBookId(bookId: Long): ShelfBook? = shelfBookDao.getByBookId(bookId)

    override suspend fun addToShelf(bookId: Long, status: String, shelfName: String?): Long {
        require(ShelfStatus.isValid(status)) { "Unknown shelf status: $status" }
        shelfBookDao.getByBookId(bookId)?.let { return it.id }
        return shelfBookDao.insert(ShelfBook(bookId = bookId, status = status, shelfName = normalizeShelfName(shelfName)))
    }

    override suspend fun updateStatus(entryId: Long, status: String) {
        require(ShelfStatus.isValid(status)) { "Unknown shelf status: $status" }
        shelfBookDao.updateStatus(entryId, status)
    }

    override suspend fun moveToShelf(entryId: Long, shelfName: String?) =
        shelfBookDao.updateShelfName(entryId, normalizeShelfName(shelfName))

    override suspend fun remove(entryId: Long) = shelfBookDao.delete(entryId)

    private fun toItem(row: ShelfRow): ShelfItem = ShelfItem(
        entryId = row.entryId,
        bookId = row.bookId,
        title = row.title,
        authors = row.authors.orEmpty().split(",").filter { it.isNotEmpty() },
        isbn13 = row.isbn13,
        publicationYear = row.publicationYear,
        coverLocalPath = row.coverLocalPath,
        status = row.status,
        addedAt = row.addedAt.time,
        shelfName = row.shelfName
    )
}
