package com.shelfscout.data.repository

import com.shelfscout.data.local.db.dao.BookDao
import kotlinx.coroutines.flow.first
import com.shelfscout.data.local.db.dao.WishlistDao
import com.shelfscout.data.local.db.entity.WishlistEntry
import com.shelfscout.domain.model.WishlistItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class WishlistRepositoryImpl(
    private val wishlistDao: WishlistDao,
    private val bookDao: BookDao
) : WishlistRepository {

    override fun getWishlistEntries(): Flow<List<WishlistEntry>> = wishlistDao.getAll()

    override suspend fun getWishlistItems(): List<WishlistItem> =
        toItems(wishlistDao.getAll().first())

    override suspend fun getWishlistItemsByStatus(status: String): List<WishlistItem> =
        toItems(wishlistDao.getByStatus(status).first())

    override fun observeWishlistItems(): Flow<List<WishlistItem>> =
        combine(wishlistDao.getAll(), bookDao.getAllSortedByDate()) { entries, books ->
            buildItems(entries, books.associateBy { it.id })
        }

    private suspend fun toItems(entries: List<WishlistEntry>): List<WishlistItem> {
        // one batched query instead of a lookup per entry (SQLite variable limit: chunk large lists)
        val booksById = entries.map { it.bookId }.distinct().chunked(500)
            .flatMap { bookDao.getByIds(it) }.associateBy { it.id }
        return buildItems(entries, booksById)
    }

    private fun buildItems(entries: List<WishlistEntry>, booksById: Map<Long, com.shelfscout.data.local.db.entity.Book>): List<WishlistItem> =
        entries.mapNotNull { entry ->
            val book = booksById[entry.bookId] ?: return@mapNotNull null
            WishlistItem(
                entryId = entry.id,
                bookId = entry.bookId,
                title = book.title,
                authors = book.authors.orEmpty().split(",").filter { it.isNotEmpty() },
                isbn13 = book.isbn13,
                publicationYear = book.publicationYear,
                coverLocalPath = book.coverLocalPath,
                status = entry.status,
                addedAt = entry.addedAt.time,
                notes = entry.notes
            )
        }

    override suspend fun addBookToWishlist(bookId: Long, status: String, notes: String?): Long {
        wishlistDao.getByBookId(bookId)?.let { return it.id }
        val entry = WishlistEntry(bookId = bookId, status = status, notes = notes)
        return wishlistDao.insert(entry)
    }

    override suspend fun getEntryByBookId(bookId: Long): WishlistEntry? =
        wishlistDao.getByBookId(bookId)

    override suspend fun getEntryById(id: Long): WishlistEntry? =
        wishlistDao.getById(id)

    override suspend fun updateStatus(entryId: Long, status: String) =
        wishlistDao.updateStatus(entryId, status)

    override suspend fun updateNotes(entryId: Long, notes: String?) =
        wishlistDao.updateNotes(entryId, notes)

    override suspend fun removeFromWishlist(entryId: Long) {
        val entry = wishlistDao.getById(entryId) ?: return
        wishlistDao.delete(entry)
    }

    override suspend fun removeFromWishlistByBookId(bookId: Long) =
        wishlistDao.deleteByBookId(bookId)
}
