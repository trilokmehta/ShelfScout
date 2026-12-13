package com.shelfscout.recognition.match

import com.shelfscout.recognition.model.BookReference
import com.shelfscout.recognition.model.MatchLevel
import com.shelfscout.recognition.model.TextBox
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IsbnMatcherTest {
    private fun code(text: String) = TextBox(text, 0f, 0f, 1f, 1f)

    private fun book(id: Long = 1, isbn10: String? = null, isbn13: String? = null, isbns: List<String> = emptyList()) =
        BookReference(id, "Title $id", "title $id", listOf("Author"), isbn10, isbn13, isbns)

    @Test fun matchesIsbn13Barcode() {
        val r = IsbnMatcher.match(listOf(code("9780306406157")), listOf(book(isbn13 = "9780306406157")))
        assertEquals(1, r.size)
        assertEquals(100f, r[0].confidence, 0f)
        assertEquals(MatchLevel.Strong, r[0].level)
        assertEquals("barcode", r[0].method)
    }

    @Test fun ignoresHyphensInBarcodeText() {
        val r = IsbnMatcher.match(listOf(code("978-0-306-40615-7")), listOf(book(isbn13 = "9780306406157")))
        assertEquals(1, r.size)
    }

    @Test fun isbn13BarcodeMatchesBookStoredAsIsbn10() {
        val r = IsbnMatcher.match(listOf(code("9780306406157")), listOf(book(isbn10 = "0306406152")))
        assertEquals(1, r.size)
    }

    @Test fun isbn10CheckDigitXIsHandled() {
        val r = IsbnMatcher.match(listOf(code("9780804429573")), listOf(book(isbn10 = "080442957X")))
        assertEquals(1, r.size)
    }

    @Test fun matchesAnyEditionInIsbnsList() {
        val r = IsbnMatcher.match(listOf(code("9780306406157")), listOf(book(isbns = listOf("9780306406157"))))
        assertEquals(1, r.size)
    }

    @Test fun isbn10BarcodeMatchesDirectly() {
        val r = IsbnMatcher.match(listOf(code("0306406152")), listOf(book(isbn10 = "0306406152")))
        assertEquals(1, r.size)
    }

    @Test fun nonMatchingAndWrongLengthBarcodesAreIgnored() {
        val books = listOf(book(isbn13 = "9780306406157"))
        assertTrue(IsbnMatcher.match(listOf(code("9781234567897")), books).isEmpty())
        assertTrue(IsbnMatcher.match(listOf(code("12345")), books).isEmpty())
        assertTrue(IsbnMatcher.match(emptyList(), books).isEmpty())
    }

    @Test fun sameBookScannedTwiceIsReportedOnce() {
        val b = book(isbn13 = "9780306406157")
        val r = IsbnMatcher.match(listOf(code("9780306406157"), code("9780306406157")), listOf(b))
        assertEquals(1, r.size)
    }

    @Test fun onlyTheMatchingBookIsReturned() {
        val books = listOf(book(1, isbn13 = "9780306406157"), book(2, isbn13 = "9780804429573"))
        val r = IsbnMatcher.match(listOf(code("9780804429573")), books)
        assertEquals(listOf(2L), r.map { it.bookId })
    }
}
