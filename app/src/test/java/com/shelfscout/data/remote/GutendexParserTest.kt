package com.shelfscout.data.remote

import com.shelfscout.domain.freebooks.FreeSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    @Test fun archiveItemsUsePlainTextDownloadUrl() {
        assertEquals(
            "https://archive.org/download/meditations00aure/meditations00aure_djvu.txt",
            GutendexMapper.archiveTextUrl("meditations00aure")
        )
        val book = GutendexMapper.fromOpenLibrary(
            title = "Meditations", authors = listOf("Marcus Aurelius"), languages = listOf("eng"),
            ebookAccess = "public", archiveIds = listOf("meditations00aure")
        )!!
        assertEquals("https://archive.org/download/meditations00aure/meditations00aure_djvu.txt", book.textUrl)
        assertEquals("https://archive.org/details/meditations00aure", book.pageUrl)
        assertEquals(FreeSource.ArchiveOrg, book.source)
    }

    @Test fun openLibraryQueryIncludesSelectedLanguage() {
        assertEquals(
            "ebook_access:public AND language:eng",
            GutendexMapper.openLibraryPublicQuery(null, "en")
        )
        assertEquals(
            "ebook_access:public AND (marcus aurelius) AND language:ger",
            GutendexMapper.openLibraryPublicQuery("marcus aurelius", "de")
        )
    }

    @Test fun openLibraryQueryHasNoLanguageFilterForAnyLanguage() {
        assertEquals("ebook_access:public", GutendexMapper.openLibraryPublicQuery(null, ""))
        assertEquals("ebook_access:public AND (plato)", GutendexMapper.openLibraryPublicQuery("plato", " "))
        assertEquals("ebook_access:public AND (plato)", GutendexMapper.openLibraryPublicQuery("plato", "xx"))
    }

    @Test fun openLibraryResultsAreFilteredToSelectedLanguage() {
        assertTrue(GutendexMapper.matchesOpenLibraryLanguage(listOf("eng"), "en"))
        assertTrue(GutendexMapper.matchesOpenLibraryLanguage(listOf("ENG", "lat"), "en"))
        assertFalse(GutendexMapper.matchesOpenLibraryLanguage(listOf("gre"), "en"))
        assertFalse(GutendexMapper.matchesOpenLibraryLanguage(listOf("rus"), "en"))
        assertTrue(GutendexMapper.matchesOpenLibraryLanguage(emptyList(), "en"))
        assertTrue(GutendexMapper.matchesOpenLibraryLanguage(listOf("gre"), ""))
    }

    @Test fun upgradesPlainHttpAndRejectsOtherSchemes() {
        assertEquals("https://example.org/book.txt", GutendexMapper.httpsOnly("http://example.org/book.txt"))
        assertEquals("https://example.org/book.txt", GutendexMapper.httpsOnly("https://example.org/book.txt"))
        assertNull(GutendexMapper.httpsOnly("ftp://example.org/book.txt"))
    }
}
