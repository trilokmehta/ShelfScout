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
    /** A random, well-rated English book with a cover (for "Surprise me"); never the book with [excludeProviderId]. */
    suspend fun getRandomBook(excludeProviderId: String? = null): Result<BookDomain>
    /** Downloads the search-result cover right away so a freshly added book shows its cover immediately. */
    suspend fun cacheCover(book: BookDomain): String?
    /** Currently trending books: [period] is "daily", "weekly" or "monthly". */
    /** Well-rated books matching a free-form Open Library subject query (genres and moods). */
    suspend fun getByTaste(subjects: List<String>, limit: Int = 30): Result<List<BookDomain>>
    suspend fun getTrending(period: String, limit: Int = 20): Result<List<BookDomain>>
    /** Full metadata for a search result (one search lookup + the work record for its description). */
    suspend fun getBookDetails(providerId: String): Result<com.shelfscout.domain.model.BookDetails>
}
