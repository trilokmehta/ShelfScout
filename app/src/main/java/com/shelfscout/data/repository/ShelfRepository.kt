package com.shelfscout.data.repository

import com.shelfscout.data.local.db.entity.ShelfBook
import com.shelfscout.domain.model.ShelfItem
import kotlinx.coroutines.flow.Flow

interface ShelfRepository {
    /** Live list of owned books: re-emits when a book is added, moved, or its status changes. */
    fun observeShelf(): Flow<List<ShelfItem>>
    suspend fun getShelf(): List<ShelfItem>
    suspend fun getEntryByBookId(bookId: Long): ShelfBook?
    /** Adds an owned book. Returns the existing entry id if the book is already on the shelf. */
    suspend fun addToShelf(bookId: Long, status: String = "unread", shelfName: String? = null): Long
    suspend fun updateStatus(entryId: Long, status: String)
    /** Moves the entry to another shelf; null or blank means unsorted. */
    suspend fun moveToShelf(entryId: Long, shelfName: String?)
    suspend fun remove(entryId: Long)
}
