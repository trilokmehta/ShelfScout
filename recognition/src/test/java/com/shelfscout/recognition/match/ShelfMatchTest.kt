package com.shelfscout.recognition.match

import com.shelfscout.recognition.model.BookReference
import com.shelfscout.recognition.model.MatchLevel
import com.shelfscout.recognition.model.TextBox
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Shelf books are passed to the matcher as ordinary references, so an owned book must match like any other. */
class ShelfMatchTest {
    private fun code(text: String) = TextBox(text, 0f, 0f, 1f, 1f)

    private val shelfBook = BookReference(
        id = 42, title = "Owned Book", normalizedTitle = "owned book", authors = listOf("A. Writer"),
        isbn10 = null, isbn13 = "9780306406157", isbns = listOf("9780306406157")
    )
    private val wishlistBook = BookReference(
        id = 7, title = "Other Book", normalizedTitle = "other book", authors = listOf("B. Writer"),
        isbn10 = null, isbn13 = "9780804429573", isbns = listOf("9780804429573")
    )

    @Test fun scanningAShelfBookMatchesItsId() {
        val matches = IsbnMatcher.match(listOf(code("9780306406157")), listOf(shelfBook, wishlistBook))
        assertEquals(1, matches.size)
        assertEquals(42L, matches[0].bookId)
        assertEquals(MatchLevel.Strong, matches[0].level)
    }

    @Test fun shelfAndWishlistBooksCanBothMatchInOneScan() {
        val matches = IsbnMatcher.match(
            listOf(code("9780306406157"), code("9780804429573")),
            listOf(shelfBook, wishlistBook)
        )
        assertTrue(matches.any { it.bookId == 42L })
        assertTrue(matches.any { it.bookId == 7L })
    }
}
