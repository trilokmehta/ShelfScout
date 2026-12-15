package com.shelfscout.domain.freebooks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FreeBookLogicTest {

    private fun book(id: String, title: String, vararg authors: String, text: String? = "https://example.org/$id.txt") = FreeBook(
        key = id,
        title = title,
        authors = authors.toList(),
        languages = listOf("en"),
        subjects = emptyList(),
        downloads = 0,
        textUrl = text,
        epubUrl = null,
        pdfUrl = null,
        coverUrl = null,
        source = FreeSource.Gutenberg,
        pageUrl = null
    )

    @Test fun detectsHtmlBodiesSoMarkupIsNeverRendered() {
        assertTrue(GutenbergText.looksLikeHtml("<!DOCTYPE html>\n<html><head>"))
        assertTrue(GutenbergText.looksLikeHtml("  \n<!doctype HTML>"))
        assertTrue(GutenbergText.looksLikeHtml("\uFEFF<html lang=\"en\">"))
        assertFalse(GutenbergText.looksLikeHtml("The Project Gutenberg eBook of Sample\n\nReal text."))
        assertFalse(GutenbergText.looksLikeHtml(""))
        assertFalse(GutenbergText.looksLikeHtml("Text that mentions <html> later on"))
    }

    @Test fun trimsGutenbergHeaderAndFooter() {
        val raw = """
            The Project Gutenberg eBook of Sample
            *** START OF THE PROJECT GUTENBERG EBOOK SAMPLE ***
            Real opening line.

            Second paragraph.
            *** END OF THE PROJECT GUTENBERG EBOOK SAMPLE ***
            Licence text that must not appear.
        """.trimIndent()
        val body = GutenbergText.trimBoilerplate(raw)
        assertTrue(body.contains("Real opening line."))
        assertTrue(body.contains("Second paragraph."))
        assertFalse(body.contains("The Project Gutenberg eBook of Sample"))
        assertFalse(body.contains("Licence text"))
    }

    @Test fun leavesTextWithoutMarkersAlone() {
        val body = GutenbergText.trimBoilerplate("Just some text.\n\nAnother.")
        assertTrue(body.contains("Just some text."))
        assertTrue(body.contains("Another."))
    }

    @Test fun splitsParagraphsOnBlankLinesAndJoinsWrappedLines() {
        val paragraphs = GutenbergText.splitParagraphs("First line that\nwraps here.\n\nSecond one.\n\n\n\nThird.")
        assertEquals(listOf("First line that wraps here.", "Second one.", "Third."), paragraphs)
    }

    @Test fun dropsStrayMarksButKeepsWords() {
        val kept = GutenbergText.dropStrayMarks(listOf("I", "v", "vi", "...", "a", "CHAPTER I", "Hello there."))
        assertEquals(listOf("a", "CHAPTER I", "Hello there."), kept)
    }

    @Test fun detectsChapterHeadings() {
        val paragraphs = listOf("Intro text.", "CHAPTER I", "It was a day.", "Chapter II. The Road", "More.")
        val chapters = GutenbergText.detectChapters(paragraphs)
        assertEquals(listOf(1, 3), chapters.map { it.paragraphIndex })
        assertEquals("CHAPTER I", chapters[0].title)
    }

    @Test fun categoriesHaveUniqueLabelsAndTopics() {
        val all = FreeCategory.values()
        assertEquals(18, all.size)
        assertEquals(all.size, all.map { it.label }.toSet().size)
        assertEquals(all.size, all.map { it.topic }.toSet().size)
        assertEquals(FreeCategory.Classics, FreeCategory.fromKey("Classics"))
        assertNull(FreeCategory.fromKey("nope"))
    }

    @Test fun matchesFreeEditionByTitleAndAuthor() {
        val candidates = listOf(
            book("gutenberg-1342", "Pride and Prejudice", "Austen, Jane"),
            book("gutenberg-2", "Emma", "Austen, Jane")
        )
        val match = FreeEditionMatcher.findBest("Pride and Prejudice", listOf("Jane Austen"), candidates)
        assertEquals("gutenberg-1342", match?.key)
    }

    @Test fun rejectsDifferentTitleEvenWithSameAuthor() {
        val candidates = listOf(book("gutenberg-2", "Emma", "Austen, Jane"))
        assertNull(FreeEditionMatcher.findBest("Pride and Prejudice", listOf("Jane Austen"), candidates))
    }

    @Test fun ignoresCandidatesWithoutAnyReadableFormat() {
        val candidates = listOf(book("gutenberg-9", "Dracula", "Stoker, Bram", text = null))
        assertNull(FreeEditionMatcher.findBest("Dracula", listOf("Bram Stoker"), candidates))
    }

    @Test fun sortsByTitleAndAuthorLocally() {
        val books = listOf(book("a", "Zeta", "Brown"), book("b", "Alpha", "Adams"))
        assertEquals(listOf("Alpha", "Zeta"), FreeSort.Title.apply(books).map { it.title })
        assertEquals(listOf("Adams", "Brown"), FreeSort.Author.apply(books).map { it.primaryAuthor })
    }
}
