package com.shelfscout.domain.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SuggestionMergerTest {
    private fun h(t: String) = Suggestion(t, SuggestionSource.History)
    private fun w(t: String) = Suggestion(t, SuggestionSource.Wishlist)
    private fun f(t: String) = Suggestion(t, SuggestionSource.Found)
    private fun o(t: String) = Suggestion(t, SuggestionSource.Online)

    @Test fun queryShorterThanTwoCharactersGivesNothing() {
        assertEquals(emptyList<Suggestion>(), SuggestionMerger.merge("d", listOf(h("Dune")), listOf(o("Dune Messiah"))))
        assertEquals(emptyList<Suggestion>(), SuggestionMerger.merge("  ", listOf(h("Dune")), emptyList()))
        assertEquals(emptyList<Suggestion>(), SuggestionMerger.merge("é", listOf(h("é")), emptyList()))
    }

    @Test fun matchIgnoresCaseAndAccents() {
        val local = listOf(w("Café Noir"), w("Dune"))
        assertEquals(listOf(w("Café Noir")), SuggestionMerger.merge("CAFE", local, emptyList()))
        assertEquals(listOf(w("Café Noir")), SuggestionMerger.merge("cafè", local, emptyList()))
    }

    @Test fun nonMatchingLocalItemsAreDropped() {
        assertEquals(emptyList<Suggestion>(), SuggestionMerger.merge("zzz", listOf(h("Dune"), f("Emma")), emptyList()))
    }

    @Test fun rankingPutsPrefixThenWordStartThenInsideWord() {
        val local = listOf(f("Highland Tales"), f("The Land of Hope"), f("Land Rover Guide"))
        val result = SuggestionMerger.merge("land", local, emptyList()).map { it.text }
        assertEquals(listOf("Land Rover Guide", "The Land of Hope", "Highland Tales"), result)
    }

    @Test fun onDeviceComesBeforeOnlineWithSourcePriorityOnTies() {
        val local = listOf(f("Dune Found"), w("Dune Wish"), h("Dune History"))
        val online = listOf(o("Dune Online"))
        val result = SuggestionMerger.merge("dune", local, online)
        assertEquals(listOf(h("Dune History"), w("Dune Wish"), f("Dune Found"), o("Dune Online")), result)
    }

    @Test fun duplicatesKeepHighestPrioritySource() {
        val local = listOf(w("Dune"), h("dune"), f("DUNE"))
        val result = SuggestionMerger.merge("dune", local, listOf(o("Dune")))
        assertEquals(listOf(h("dune")), result)
    }

    @Test fun duplicatesAcrossOnlineAndLocalShowOnce() {
        val result = SuggestionMerger.merge("hobbit", listOf(w("The Hobbit")), listOf(o("the hobbit"), o("The Hobbit: Illustrated")))
        assertEquals(listOf(w("The Hobbit"), o("The Hobbit: Illustrated")), result)
    }

    @Test fun onlineIsLimitedToFive() {
        val online = (1..9).map { o("Book $it") }
        val result = SuggestionMerger.merge("book", emptyList(), online)
        assertEquals(5, result.size)
        assertEquals(online.take(5), result)
    }

    @Test fun localIsLimitedToSix() {
        val local = (1..10).map { h("Story $it") }
        val result = SuggestionMerger.merge("story", local, emptyList())
        assertEquals(SuggestionMerger.MaxLocal, result.size)
        assertEquals(local.take(6), result)
    }

    @Test fun blankTextIsIgnored() {
        assertEquals(listOf(h("Dune")), SuggestionMerger.merge("du", listOf(h("   "), h("Dune")), listOf(o(""))))
    }

    @Test fun didYouMeanCorrectsCloseWords() {
        assertEquals("harry potter", SuggestionMerger.didYouMean("hary potter", listOf("Harry Potter and the Chamber")))
    }

    @Test fun didYouMeanIsNullWhenWordsAreKnownOrUnrelated() {
        assertNull(SuggestionMerger.didYouMean("harry potter", listOf("Harry Potter")))
        assertNull(SuggestionMerger.didYouMean("qwertyuiop", listOf("Harry Potter")))
        assertNull(SuggestionMerger.didYouMean("hary", emptyList()))
    }

    @Test fun matchRangeMapsBackToOriginalText() {
        assertEquals(4..7, SuggestionMerger.matchRange("The Dune Chronicles", "dune"))
        assertEquals(0..3, SuggestionMerger.matchRange("Café Noir", "cafe"))
        assertNull(SuggestionMerger.matchRange("Emma", "dune"))
    }
}
