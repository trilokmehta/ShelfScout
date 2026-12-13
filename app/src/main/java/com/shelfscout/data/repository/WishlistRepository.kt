package com.shelfscout.data.repository

import com.shelfscout.data.local.db.entity.WishlistEntry
import com.shelfscout.domain.model.WishlistItem
import kotlinx.coroutines.flow.Flow

interface WishlistRepository {
    fun getWishlistEntries(): Flow<List<WishlistEntry>>
    /** Live list of wishlist books: re-emits when a book is added, changed, or its cover finishes downloading. */
    fun observeWishlistItems(): Flow<List<WishlistItem>>
    suspend fun getWishlistItems(): List<WishlistItem>
    suspend fun getWishlistItemsByStatus(status: String): List<WishlistItem>
    suspend fun addBookToWishlist(bookId: Long, status: String = "wishlist", notes: String? = null): Long
    suspend fun getEntryByBookId(bookId: Long): WishlistEntry?
    suspend fun getEntryById(id: Long): WishlistEntry?
    suspend fun updateStatus(entryId: Long, status: String)
    suspend fun updateNotes(entryId: Long, notes: String?)
    suspend fun removeFromWishlist(entryId: Long)
    suspend fun removeFromWishlistByBookId(bookId: Long)
}
