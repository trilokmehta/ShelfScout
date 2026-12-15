package com.shelfscout.data.remote

import com.shelfscout.domain.freebooks.FreeSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Parses made-up sample JSON shaped like the Gutendex /books response. No network. */
class GutendexParserTest {

    private val sample = """
        {
          "count": 2,
          "next": null,
          "results": [
            {
              "id": 1342,
              "title": "Pride and Prejudice",
              "authors": [{"name": "Austen, Jane", "birth_year": 1775, "death_year": 1817}],
              "subjects": ["Love stories"],
              "bookshelves": [],
              "languages": ["en"],
              "download_count": 12345,
              "formats": {
                "text/html": "https://www.gutenberg.org/ebooks/1342.html.images",
                "text/plain; charset=utf-8": "https://www.gutenberg.org/cache/epub/1342/pg1342.txt",
                "image/jpeg": "https://www.gutenberg.org/cache/epub/1342/pg1342.cover.medium.jpg"
              }
            },
            {
              "id": 99,
              "title": "Nothing Readable",
              "authors": [],
              "subjects": [],
              "bookshelves": [],
              "languages": ["en"],
              "download_count": 1,
              "formats": {"image/jpeg": "https://www.gutenberg.org/cache/epub/99/cover.jpg"}
            }
          ]
        }
    """.trimIndent()

    @Test fun parsesPageAndDropsBooksWithoutReadableFormats() {
        val page = GutendexMapper.parsePage(sample)
        assertEquals(2, page.results.size)
        val books = GutendexMapper.toFreeBooks(page)
        assertEquals(1, books.size)
        val book = books.single()
        assertEquals("gutenberg-1342", book.key)
        assertEquals("Pride and Prejudice", book.title)
        assertEquals("Austen, Jane", book.primaryAuthor)
        assertEquals(FreeSource.Gutenberg, book.source)
        assertEquals("https://www.gutenberg.org/cache/epub/1342/pg1342.txt", book.textUrl)
        assertTrue(book.hasText)
    }

    @Test fun ignoresUnknownFieldsAndKeepsCoverImage() {
        val book = GutendexMapper.toFreeBooks(GutendexMapper.parsePage(sample)).single()
        assertEquals("https://www.gutenberg.org/cache/epub/1342/pg1342.cover.medium.jpg", book.coverUrl)
    }

    @Test fun upgradesPlainHttpAndRejectsOtherSchemes() {
        assertEquals("https://example.org/book.txt", GutendexMapper.httpsOnly("http://example.org/book.txt"))
        assertEquals("https://example.org/book.txt", GutendexMapper.httpsOnly("https://example.org/book.txt"))
        assertNull(GutendexMapper.httpsOnly("ftp://example.org/book.txt"))
    }
}
