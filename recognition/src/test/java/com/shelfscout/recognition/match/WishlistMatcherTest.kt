package com.shelfscout.recognition.match

import com.shelfscout.recognition.model.BookReference
import com.shelfscout.recognition.model.MatchLevel
import com.shelfscout.recognition.model.TextBox
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WishlistMatcherTest {
    private fun box(text: String, l: Float = 0.1f, t: Float = 0.1f, r: Float = 0.4f, b: Float = 0.2f) =
        TextBox(text, l, t, r, b)

    private fun book(id: Long, title: String, vararg authors: String, isbn13: String? = null) =
        BookReference(id, title, title.lowercase(), authors.toList(), null, isbn13)

    private val dune = book(1, "Dune", "Frank Herbert")

    private fun matcher(vararg books: BookReference) = WishlistMatcher(books.toList())

    @Test fun titleAndAuthorGiveStrongMatchCappedAt99() {
        val r = matcher(dune).findMatches(listOf(box("DUNE"), box("Frank Herbert", t = 0.5f, b = 0.6f)))
        assertEquals(1, r.size)
        assertEquals(MatchLevel.Strong, r[0].level)
        assertEquals(99f, r[0].confidence, 0f)
        assertEquals("ocr", r[0].method)
    }

    @Test fun titleOnlyIsStillStrongForShortTitles() {
        val r = matcher(dune).findMatches(listOf(box("DUNE")))
        assertEquals(MatchLevel.Strong, r[0].level)
        assertEquals(85f, r[0].confidence, 0.01f)
    }

    @Test fun partialTitleGivesPossibleMatch() {
        val b = book(2, "The Left Hand of Darkness", "Ursula Le Guin")
        val r = matcher(b).findMatches(listOf(box("Darkness Hand")))
        assertEquals(1, r.size)
        assertEquals(MatchLevel.Possible, r[0].level)
        assertTrue(r[0].confidence in WishlistMatcher.POSSIBLE..WishlistMatcher.STRONG)
    }

    @Test fun titleBelowThresholdIsRejected() {
        val b = book(2, "The Left Hand of Darkness", "Ursula Le Guin")
        assertTrue(matcher(b).findMatches(listOf(box("Left Hand"))).isEmpty())
    }

    @Test fun tolerantOfOcrTypo() {
        val b = book(3, "Frankenstein", "Mary Shelley")
        val r = matcher(b).findMatches(listOf(box("Frankensteln"), box("Mary Shelley", t = 0.5f, b = 0.6f)))
        assertEquals(1, r.size)
        assertEquals(MatchLevel.Strong, r[0].level)
    }

    @Test fun unrelatedTextAndEmptyInputGiveNoMatches() {
        assertTrue(matcher(dune).findMatches(listOf(box("Neuromancer"))).isEmpty())
        assertTrue(matcher(dune).findMatches(emptyList()).isEmpty())
    }

    @Test fun isbnPrintedOnCoverGivesFullConfidenceEvenWithoutTitle() {
        val b = book(4, "Some Book", "Someone", isbn13 = "9780306406157")
        val r = matcher(b).findMatches(listOf(box("ISBN 978-0-306-40615-7")))
        assertEquals(1, r.size)
        assertEquals(100f, r[0].confidence, 0f)
        assertEquals(MatchLevel.Strong, r[0].level)
    }

    @Test fun resultsAreSortedByConfidence() {
        val b = book(2, "The Left Hand of Darkness", "Ursula Le Guin")
        val r = matcher(b, dune).findMatches(listOf(box("Darkness Hand"), box("DUNE", t = 0.6f, b = 0.7f)))
        assertEquals(listOf(1L, 2L), r.map { it.bookId })
    }

    @Test fun matchedBoxesContainOnlyTitleText() {
        val r = matcher(dune).findMatches(listOf(box("DUNE"), box("Frank Herbert", t = 0.5f, b = 0.6f)))
        assertEquals(listOf("DUNE"), r[0].matchedBoxes.map { it.text })
    }

    @Test fun candidatesParameterRestrictsSearch() {
        val other = book(5, "Neuromancer", "William Gibson")
        val r = matcher(dune, other).findMatches(listOf(box("DUNE")), candidates = listOf(other))
        assertTrue(r.isEmpty())
        assertNull(r.firstOrNull())
        assertNotNull(matcher(dune, other).findMatches(listOf(box("DUNE"))).firstOrNull())
    }
}
