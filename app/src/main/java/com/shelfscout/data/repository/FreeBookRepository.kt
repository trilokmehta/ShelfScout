package com.shelfscout.data.repository

import com.shelfscout.domain.freebooks.FreeBook
import com.shelfscout.domain.freebooks.FreeCategory
import com.shelfscout.domain.freebooks.FreeMood

/** Free (public domain) books: browse, search, lookup for matching, and text for the reader. */
interface FreeBookRepository {
    /** Books in [category], optionally filtered by [query]. Gutendex first, then the Open Library fallback. */
    suspend fun browse(category: FreeCategory, language: String, query: String? = null): Result<List<FreeBook>>
    /** Free books for a mood chip. Gutendex first, then the Open Library fallback. */
    suspend fun browseMood(mood: FreeMood, language: String): Result<List<FreeBook>>
    /** Free books matching [query] in all categories. */
    suspend fun search(query: String, language: String): Result<List<FreeBook>>
    /** A random popular free book, never [excludeKey]. */
    suspend fun surprise(excludeKey: String?): Result<FreeBook>
    /** The free edition of a book the user is looking at, matched by title and author. Null when none or offline. */
    suspend fun findFreeEdition(title: String, authors: List<String>): FreeBook?
    /** A free book by key: from what the app has already listed, or fetched from Gutendex. */
    suspend fun getBook(key: String): FreeBook?
    /** Plain text for the reader: the offline copy when kept, otherwise downloaded. Throws on failure. */
    suspend fun loadText(book: FreeBook): String
    suspend fun isKeptOffline(book: FreeBook): Boolean
    /** Keeps (downloads) or removes the offline copy of a book's text. */
    suspend fun setKeptOffline(book: FreeBook, keep: Boolean)
}
