package com.shelfscout.data.repository

import com.shelfscout.domain.model.BookDomain

interface BookRepository {
    suspend fun searchOpenLibrary(query: String): Result<List<BookDomain>>
    suspend fun getBookByProviderId(providerId: String): BookDomain?
    suspend fun saveBook(book: BookDomain): Long
    suspend fun getBook(bookId: Long): BookDomain?
    suspend fun searchLocalBooks(query: String): List<BookDomain>
    suspend fun getAllBooks(): List<BookDomain>
    suspend fun updateCoverPath(bookId: Long, coverLocalPath: String?)
    suspend fun getCoverPath(bookId: Long): String?
    /** Downloads a high-resolution cover and every known ISBN for the book (used by barcode and cover matching). */
    suspend fun enrichBook(bookId: Long)
}
