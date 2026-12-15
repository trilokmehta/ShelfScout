package com.shelfscout.domain.trending

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TasteSuggesterTest {
    private val order = listOf("Fantasy", "SciFi", "Mystery")

    @Test fun emptyOrBadInputGivesNoCounts() {
        assertEquals(emptyMap<String, Int>(), TasteSuggester.parse(null))
        assertEquals(emptyMap<String, Int>(), TasteSuggester.parse(""))
        assertEquals(mapOf("Fantasy" to 2), TasteSuggester.parse("Fantasy:2,,Bad,Mystery:x,SciFi:0"))
    }

    @Test fun bumpAddsOneViewPerCall() {
        var raw: String? = null
        raw = TasteSuggester.bump(raw, "Fantasy")
        raw = TasteSuggester.bump(raw, "Mystery")
        raw = TasteSuggester.bump(raw, "Fantasy")
        assertEquals(mapOf("Fantasy" to 2, "Mystery" to 1), TasteSuggester.parse(raw))
    }

    @Test fun topTasteIsTheMostOpened() {
        assertEquals("Mystery", TasteSuggester.topTaste(mapOf("Fantasy" to 1, "Mystery" to 4), order))
    }

    @Test fun tieGoesToTheEarlierTaste() {
        assertEquals("Fantasy", TasteSuggester.topTaste(mapOf("Mystery" to 2, "Fantasy" to 2), order))
    }

    @Test fun nothingOpenedGivesNoSuggestion() {
        assertNull(TasteSuggester.topTaste(emptyMap(), order))
    }

    @Test fun unknownTasteNamesAreIgnored() {
        assertEquals("Mystery", TasteSuggester.topTaste(mapOf("Removed" to 9, "Mystery" to 1), order))
        assertNull(TasteSuggester.topTaste(mapOf("Removed" to 9), order))
    }
}
