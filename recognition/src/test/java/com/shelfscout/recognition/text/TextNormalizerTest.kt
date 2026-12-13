package com.shelfscout.recognition.text

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TextNormalizerTest {
    @Test fun normalize_stripsAccentsPunctuationAndCase() {
        assertEquals("cafe deja vu", TextNormalizer.normalize("  Café  Déjà-Vu!! "))
    }

    @Test fun normalize_emptyStaysEmpty() {
        assertEquals("", TextNormalizer.normalize("  !!! "))
    }

    @Test fun tokens_dropsStopWordsAndSingleLetters() {
        assertEquals(listOf("lord", "rings"), TextNormalizer.tokens("The Lord of the Rings"))
        assertEquals(listOf("tale"), TextNormalizer.tokens("A Tale"))
    }

    @Test fun tokens_keepsEverythingWhenNotSignificantOnly() {
        assertEquals(listOf("the", "lord"), TextNormalizer.tokens("The Lord", significantOnly = false))
    }

    @Test fun wordSimilarity_identicalAndEmpty() {
        assertEquals(1f, TextNormalizer.wordSimilarity("dune", "dune"), 0f)
        assertEquals(0f, TextNormalizer.wordSimilarity("", "dune"), 0f)
        assertEquals(0f, TextNormalizer.wordSimilarity("dune", ""), 0f)
    }

    @Test fun wordSimilarity_usesEditDistance() {
        // kitten -> sitting is 3 edits over max length 7
        assertEquals(1f - 3f / 7f, TextNormalizer.wordSimilarity("kitten", "sitting"), 0.0001f)
    }

    @Test fun coverage_fullWhenAllWordsPresent() {
        assertEquals(1f, TextNormalizer.coverage("Dune", "dune messiah frank herbert"), 0.0001f)
    }

    @Test fun coverage_toleratesOcrTypo() {
        val c = TextNormalizer.coverage("Hobbit", "H0bbit")
        assertTrue("expected partial credit, got $c", c in 0.7f..0.95f)
    }

    @Test fun coverage_zeroWhenUnrelatedOrEmpty() {
        assertEquals(0f, TextNormalizer.coverage("Dune", "Neuromancer cyberspace"), 0f)
        assertEquals(0f, TextNormalizer.coverage("", "anything"), 0f)
        assertEquals(0f, TextNormalizer.coverage("Dune", ""), 0f)
    }

    @Test fun similarity_equalAfterNormalizationIsOne() {
        assertEquals(1f, TextNormalizer.similarity("Dune", "dune!"), 0f)
    }

    @Test fun similarity_nonIdenticalIsCappedBelowOne() {
        assertEquals(0.99f, TextNormalizer.similarity("Dune", "Dune Messiah"), 0.0001f)
    }

    @Test fun similarity_emptyIsZero() {
        assertEquals(0f, TextNormalizer.similarity("", "Dune"), 0f)
    }
}
