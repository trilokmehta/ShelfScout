package com.shelfscout.domain.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IsbnTermTest {
    @Test
    fun `hyphenated 13 digit isbn normalises to digits`() {
        assertEquals("9780141439518", IsbnTerm.normalize("978-0-14-143951-8"))
    }

    @Test
    fun `10 digit isbn with trailing X is accepted`() {
        assertEquals("080442957X", IsbnTerm.normalize("0-8044-2957-x"))
    }

    @Test
    fun `spaces around digits are ignored`() {
        assertEquals("9780141439518", IsbnTerm.normalize(" 9780141439518 "))
    }

    @Test
    fun `wrong lengths and plain words are not isbns`() {
        assertNull(IsbnTerm.normalize("123456789"))
        assertNull(IsbnTerm.normalize("978014143951"))
        assertNull(IsbnTerm.normalize("1984"))
        assertNull(IsbnTerm.normalize("Dune"))
        assertNull(IsbnTerm.normalize(""))
    }

    @Test
    fun `x is only valid as the last character of a 10 digit isbn`() {
        assertNull(IsbnTerm.normalize("X804429570"))
        assertNull(IsbnTerm.normalize("978014143951X"))
    }

    @Test
    fun `search query uses the isbn field`() {
        assertEquals("isbn:9780141439518", IsbnTerm.searchQuery("9780141439518"))
    }
}
