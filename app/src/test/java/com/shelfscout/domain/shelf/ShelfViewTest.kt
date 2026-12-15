package com.shelfscout.domain.shelf

import com.shelfscout.domain.model.BookDomain
import com.shelfscout.domain.model.ShelfItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShelfViewTest {
    private fun item(
        id: Long,
        title: String,
        authors: List<String> = listOf("Author One"),
        status: String = "unread",
        shelf: String? = null,
        addedAt: Long = id,
        isbn13: String? = null
    ) = ShelfItem(
        entryId = id, bookId = id, title = title, authors = authors, isbn13 = isbn13,
        publicationYear = null, coverLocalPath = null, status = status, addedAt = addedAt, shelfName = shelf
    )

    private val shelf = listOf(
        item(1, "Dune", listOf("Frank Herbert"), status = "read", shelf = "Sci-fi", addedAt = 10),
        item(2, "Emma", listOf("Jane Austen"), status = "unread", shelf = null, addedAt = 30),
        item(3, "Persuasion", listOf("Jane Austen"), status = "reading", shelf = "Classics", addedAt = 20),
        item(4, "Analog Days", listOf("Alex Carver"), status = "unread", shelf = "Sci-fi", addedAt = 40)
    )

    @Test fun recentSortsNewestFirst() {
        assertEquals(listOf(4L, 2L, 3L, 1L), shelf.arrange("", null, null, ShelfSort.Recent).map { it.entryId })
    }

    @Test fun titleSortIsCaseInsensitive() {
        assertEquals(listOf("Analog Days", "Dune", "Emma", "Persuasion"), shelf.arrange("", null, null, ShelfSort.Title).map { it.title })
    }

    @Test fun authorSortUsesSurname() {
        // surnames: Austen (Emma, Persuasion), Carver, Herbert
        assertEquals(listOf(2L, 3L, 4L, 1L), shelf.arrange("", null, null, ShelfSort.Author).map { it.entryId })
    }

    @Test fun searchMatchesTitleOrAuthor() {
        assertEquals(listOf(2L, 3L), shelf.arrange("austen", null, null, ShelfSort.Title).map { it.entryId })
        assertEquals(listOf(1L), shelf.arrange("DUNE", null, null, ShelfSort.Title).map { it.entryId })
    }

    @Test fun filtersByStatus() {
        assertEquals(listOf(4L, 2L), shelf.arrange("", "unread", null, ShelfSort.Recent).map { it.entryId })
    }

    @Test fun filtersByShelfAndUnsorted() {
        assertEquals(listOf(4L, 1L), shelf.arrange("", null, "Sci-fi", ShelfSort.Recent).map { it.entryId })
        assertEquals(listOf(2L), shelf.arrange("", null, "", ShelfSort.Recent).map { it.entryId })
    }

    @Test fun shelfNamesAreDistinctAndSorted() {
        assertEquals(listOf("Classics", "Sci-fi"), shelf.shelfNames())
    }

    @Test fun normalizeShelfNameTrimsAndTreatsBlankAsUnsorted() {
        assertEquals("Poetry shelf", normalizeShelfName("  Poetry   shelf "))
        assertNull(normalizeShelfName("   "))
        assertNull(normalizeShelfName(null))
    }

    private fun book(id: Long, title: String, isbn13: String? = null) = BookDomain(
        id = id, providerId = null, title = title, normalizedTitle = title.lowercase(), authors = emptyList(),
        isbn10 = null, isbn13 = isbn13, publisher = null, publicationYear = null, edition = null,
        coverUrl = null, coverLocalPath = null
    )

    @Test fun holdsMatchesSavedBookId() {
        assertTrue(shelf.holds(book(id = 2, title = "Something else")))
    }

    @Test fun holdsMatchesAnyIsbnInTheList() {
        val owned = listOf(item(9, "Edition Two", isbn13 = "9780306406157,9780306406158"))
        assertTrue(owned.holds(book(id = 0, title = "Other title", isbn13 = "9780306406158")))
    }

    @Test fun holdsMatchesTitleIgnoringCase() {
        assertTrue(shelf.holds(book(id = 0, title = "  analog DAYS ")))
    }

    @Test fun holdsIsFalseForUnrelatedBook() {
        assertFalse(shelf.holds(book(id = 0, title = "Unknown", isbn13 = "9780000000002")))
    }
}
