package com.shelfscout.domain.shelf

import com.shelfscout.domain.model.BookDomain
import com.shelfscout.domain.model.ShelfItem

enum class ShelfSort { Recent, Title, Author }

object ShelfStatus {
    const val UNREAD = "unread"
    const val READING = "reading"
    const val READ = "read"

    val all: List<String> = listOf(UNREAD, READING, READ)

    fun isValid(status: String): Boolean = status in all

    fun label(status: String): String = when (status) {
        UNREAD -> "Unread"
        READING -> "Reading"
        READ -> "Read"
        else -> status.replaceFirstChar { it.uppercase() }
    }
}

/** Trims and collapses spaces; blank names become null, meaning "unsorted". */
fun normalizeShelfName(raw: String?): String? =
    raw?.trim()?.replace(Regex("\\s+"), " ")?.takeIf { it.isNotEmpty() }

/**
 * Filters then sorts the shelf. A null [status] or [shelf] means no filter; a shelf of "" matches
 * books without a shelf name. The query matches title and author, ignoring case.
 */
fun List<ShelfItem>.arrange(query: String, status: String?, shelf: String?, sort: ShelfSort): List<ShelfItem> {
    val q = query.trim()
    return asSequence()
        .filter { q.isEmpty() || it.title.contains(q, ignoreCase = true) || it.authors.any { a -> a.contains(q, ignoreCase = true) } }
        .filter { status == null || it.status == status }
        .filter { shelf == null || it.shelfName.orEmpty() == shelf }
        .sortedWith(comparatorFor(sort))
        .toList()
}

private fun comparatorFor(sort: ShelfSort): Comparator<ShelfItem> = when (sort) {
    ShelfSort.Recent -> compareByDescending<ShelfItem> { it.addedAt }.thenBy { it.title.lowercase() }
    ShelfSort.Title -> compareBy<ShelfItem> { it.title.lowercase() }
    // sorted by surname (last word of the first author); books without an author go last
    ShelfSort.Author -> compareBy<ShelfItem> { it.authors.firstOrNull()?.let(::surname) ?: "￿" }
        .thenBy { it.title.lowercase() }
}

private fun surname(author: String): String = author.trim().substringAfterLast(' ').lowercase()

/** Shelf names currently in use, sorted, without duplicates. Unsorted books are reported separately by the caller. */
fun List<ShelfItem>.shelfNames(): List<String> =
    mapNotNull { it.shelfName }.distinct().sortedBy { it.lowercase() }

/** True when [book] is already on the shelf: same saved book, same ISBN, or same title. */
fun List<ShelfItem>.holds(book: BookDomain): Boolean = any { item ->
    (book.id != 0L && item.bookId == book.id) ||
        (isbnList(book.isbn13).intersect(isbnList(item.isbn13).toSet()).isNotEmpty()) ||
        item.title.trim().equals(book.title.trim(), ignoreCase = true)
}

internal fun isbnList(raw: String?): List<String> =
    raw.orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }
