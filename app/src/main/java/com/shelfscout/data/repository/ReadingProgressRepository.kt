package com.shelfscout.data.repository

import com.shelfscout.data.local.db.dao.ReadingProgressDao
import com.shelfscout.data.local.db.entity.ReadingProgress
import com.shelfscout.domain.freebooks.FreeBook
import com.shelfscout.domain.freebooks.ReadingProgressItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Reading positions for free books. Stored locally only. */
interface ReadingProgressRepository {
    /** The most recently read book, or null when nothing has been started. */
    fun observeLatest(): Flow<ReadingProgressItem?>
    suspend fun get(bookKey: String): ReadingProgressItem?
    suspend fun save(book: FreeBook, position: Int)
}

class ReadingProgressRepositoryImpl(private val dao: ReadingProgressDao) : ReadingProgressRepository {

    override fun observeLatest(): Flow<ReadingProgressItem?> =
        dao.observeLatest().map { it?.toItem() }

    override suspend fun get(bookKey: String): ReadingProgressItem? = dao.get(bookKey)?.toItem()

    override suspend fun save(book: FreeBook, position: Int) {
        dao.upsert(
            ReadingProgress(
                bookKey = book.key,
                position = position.coerceAtLeast(0),
                updatedAt = System.currentTimeMillis(),
                title = book.title,
                author = book.primaryAuthor.ifBlank { null },
                textUrl = book.textUrl
            )
        )
    }

    private fun ReadingProgress.toItem() = ReadingProgressItem(
        bookKey = bookKey, title = title, author = author, position = position, updatedAt = updatedAt, textUrl = textUrl
    )
}
